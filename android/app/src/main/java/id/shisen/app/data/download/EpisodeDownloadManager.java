package id.shisen.app.data.download;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.TrackGroup;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.database.DatabaseProvider;
import androidx.media3.database.StandaloneDatabaseProvider;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.cache.Cache;
import androidx.media3.datasource.cache.NoOpCacheEvictor;
import androidx.media3.datasource.cache.SimpleCache;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.offline.Download;
import androidx.media3.exoplayer.offline.DownloadCursor;
import androidx.media3.exoplayer.offline.DownloadHelper;
import androidx.media3.exoplayer.offline.DownloadManager;
import androidx.media3.exoplayer.offline.DownloadRequest;
import androidx.media3.exoplayer.offline.DownloadService;
import androidx.media3.exoplayer.source.TrackGroupArray;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import id.shisen.app.data.db.MenatapDatabase;
import id.shisen.app.data.db.MenatapDatabase.DownloadRecord;
import id.shisen.app.data.model.Anime;
import id.shisen.app.data.model.Episode;
import id.shisen.app.data.model.StreamSource;
import id.shisen.app.data.model.SubtitleTrack;
import id.shisen.app.data.service.HttpClientProvider;
import id.shisen.app.data.service.NetworkConfig;
import id.shisen.app.data.service.StreamResolver;
import id.shisen.app.data.subtitle.AiSubtitleService;
import id.shisen.app.data.subtitle.AnimeToshoClient;
import id.shisen.app.data.subtitle.GtxTranslator;
import id.shisen.app.data.subtitle.OpenSubtitlesClient;
import id.shisen.app.data.subtitle.SmartLexicon;
import id.shisen.app.data.subtitle.SubtitleCue;
import id.shisen.app.data.subtitle.SubtitleManager;
import id.shisen.app.data.subtitle.SubtitleMergeEngine;
import id.shisen.app.data.subtitle.SubtitleParser;
import id.shisen.app.util.AppSettings;
import id.shisen.app.util.DownloadStorageHelper;

/**
 * Orkestrator unduhan episode offline berbasis Media3 DownloadManager + SimpleCache.
 * Menangani resolusi stream, penyimpanan subtitle lokal (.vtt), sinkronisasi SQLite,
 * serta pelepasan cache saat migrasi storage.
 */
public class EpisodeDownloadManager {

    private static final String TAG = "EpisodeDownloadManager";
    private static final int STOP_REASON_PAUSED = 1;

    private static volatile EpisodeDownloadManager instance;

    private final Context appContext;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService ioExecutor = Executors.newFixedThreadPool(2);
    // Serialisasi tulis SQLite status unduhan di background agar tidak memblokir UI thread atau antre di belakang network prepare
    private final ExecutorService dbExecutor = Executors.newSingleThreadExecutor();
    // Resolusi stream batch diproses satu per satu agar agregator tidak terkena rate-limit
    private final ExecutorService batchResolveExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService subtitleExecutor = Executors.newFixedThreadPool(2);
    private final CopyOnWriteArrayList<DownloadListener> listeners = new CopyOnWriteArrayList<>();
    private final Map<String, Map<String, String>> hostHeadersMap = new ConcurrentHashMap<>();
    private volatile Map<String, String> lastActiveHeaders = java.util.Collections.emptyMap();

    private DatabaseProvider databaseProvider;
    private SimpleCache downloadCache;
    private DataSource.Factory headerInjectingFactory;
    private DownloadManager media3DownloadManager;
    private volatile boolean initialized = false;
    private volatile boolean isPollingProgress = false;

    private final Runnable progressPollRunnable = new Runnable() {
        @Override
        public void run() {
            if (!initialized || media3DownloadManager == null) {
                isPollingProgress = false;
                return;
            }
            List<Download> current = media3DownloadManager.getCurrentDownloads();
            if (current.isEmpty()) {
                isPollingProgress = false;
                return;
            }
            final List<Download> snapshot = new ArrayList<>(current);
            dbExecutor.execute(() -> {
                MenatapDatabase.getInstance(appContext).runInTransaction(() -> {
                    for (Download d : snapshot) {
                        syncDownloadToDb(d, false);
                    }
                });
                notifyListeners();
            });
            mainHandler.postDelayed(this, 1000L);
        }
    };

    private void ensureProgressPolling() {
        mainHandler.post(() -> {
            if (isPollingProgress || !initialized || media3DownloadManager == null) return;
            if (!media3DownloadManager.getCurrentDownloads().isEmpty()) {
                isPollingProgress = true;
                mainHandler.postDelayed(progressPollRunnable, 1000L);
            }
        });
    }

    public interface DownloadListener {
        void onDownloadsChanged();
    }

    public interface EnqueueCallback {
        void onResult(boolean started, String message);
    }

    public static EpisodeDownloadManager getInstance(Context context) {
        if (instance == null) {
            synchronized (EpisodeDownloadManager.class) {
                if (instance == null) {
                    instance = new EpisodeDownloadManager(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    private EpisodeDownloadManager(Context context) {
        this.appContext = context;
        ensureInitializedAsync();
    }

    /** Memastikan Media3 SimpleCache & DownloadManager diinisialisasi di background thread tanpa memblokir UI. */
    public void ensureInitializedAsync() {
        if (initialized) return;
        ioExecutor.execute(() -> {
            synchronized (this) {
                if (!initialized) {
                    initLocked();
                }
            }
        });
    }

    private synchronized void initLocked() {
        if (initialized) return;
        loadPersistedHeaders();

        File cacheDir = DownloadStorageHelper.getMediaCacheDir(appContext);
        databaseProvider = new StandaloneDatabaseProvider(appContext);
        downloadCache = new SimpleCache(cacheDir, new NoOpCacheEvictor(), databaseProvider);

        OkHttpDataSource.Factory baseOkHttp = new OkHttpDataSource.Factory(HttpClientProvider.getClient())
                .setUserAgent(HttpClientProvider.USER_AGENT);

        headerInjectingFactory = () -> {
            DataSource upstream = baseOkHttp.createDataSource();
            return new DataSource() {
                @Override
                public void addTransferListener(@NonNull androidx.media3.datasource.TransferListener transferListener) {
                    upstream.addTransferListener(transferListener);
                }

                @Override
                public long open(@NonNull DataSpec dataSpec) throws java.io.IOException {
                    Map<String, String> mergedHeaders = new HashMap<>(dataSpec.httpRequestHeaders);
                    String host = dataSpec.uri.getHost() != null
                            ? dataSpec.uri.getHost().toLowerCase(Locale.US) : "";
                    Map<String, String> saved = resolveSavedHeadersForHost(hostHeadersMap, lastActiveHeaders, host);
                    if (saved != null) {
                        for (Map.Entry<String, String> e : saved.entrySet()) {
                            if (!mergedHeaders.containsKey(e.getKey())) {
                                mergedHeaders.put(e.getKey(), e.getValue());
                            }
                        }
                    }
                    if (!mergedHeaders.containsKey("Referer")) {
                        String ref = NetworkConfig.resolveAppropriateReferer(host, "", dataSpec.uri.toString());
                        mergedHeaders.put("Referer", ref);
                    }
                    DataSpec patched = dataSpec.buildUpon().setHttpRequestHeaders(mergedHeaders).build();
                    return upstream.open(patched);
                }

                @Override
                public int read(@NonNull byte[] buffer, int offset, int length) throws java.io.IOException {
                    return upstream.read(buffer, offset, length);
                }

                @Override
                public Uri getUri() {
                    return upstream.getUri();
                }

                @Override
                public Map<String, List<String>> getResponseHeaders() {
                    return upstream.getResponseHeaders();
                }

                @Override
                public void close() throws java.io.IOException {
                    upstream.close();
                }
            };
        };

        media3DownloadManager = new DownloadManager(
                appContext,
                databaseProvider,
                downloadCache,
                headerInjectingFactory,
                Executors.newFixedThreadPool(2)
        );
        media3DownloadManager.setMaxParallelDownloads(2);
        media3DownloadManager.addListener(new DownloadManager.Listener() {
            @Override
            public void onDownloadChanged(@NonNull DownloadManager downloadManager,
                                          @NonNull Download download,
                                          Exception finalException) {
                final boolean completed = download.state == Download.STATE_COMPLETED;
                dbExecutor.execute(() -> {
                    syncDownloadToDb(download, completed);
                    notifyListeners();
                });
                if (download.state == Download.STATE_DOWNLOADING || download.state == Download.STATE_QUEUED) {
                    ensureProgressPolling();
                }
            }

            @Override
            public void onDownloadRemoved(@NonNull DownloadManager downloadManager, @NonNull Download download) {
                final String downloadId = download.request.id;
                dbExecutor.execute(() -> {
                    MenatapDatabase.getInstance(appContext).deleteDownload(downloadId);
                    DownloadStorageHelper.invalidateUsedBytesCache();
                    notifyListeners();
                });
            }
        });

        initialized = true;
        ensureProgressPolling();
        dbExecutor.execute(this::syncAllExistingFromMedia3);
    }

    public synchronized DownloadManager getMedia3DownloadManager() {
        if (!initialized) initLocked();
        return media3DownloadManager;
    }

    public synchronized Cache getCache() {
        if (!initialized) initLocked();
        return downloadCache;
    }

    /** Mengambil objek Download Media3 yang sudah selesai penuh agar pemutar offline memakai streamKeys & cache key persis. */
    public synchronized Download getCompletedMedia3Download(String slug, int epNumber) {
        if (slug == null || slug.isEmpty()) return null;
        if (!initialized) initLocked();
        if (media3DownloadManager == null) return null;
        try {
            String id = MenatapDatabase.buildDownloadId(slug, epNumber);
            Download d = media3DownloadManager.getDownloadIndex().getDownload(id);
            if (d != null && d.state == Download.STATE_COMPLETED) {
                return d;
            }
        } catch (Throwable e) {
            Log.w(TAG, "Gagal membaca indeks unduhan Media3: " + e.getMessage());
        }
        return null;
    }

    public void addListener(DownloadListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
        ensureInitializedAsync();
    }

    public void removeListener(DownloadListener listener) {
        listeners.remove(listener);
    }

    private void notifyListeners() {
        mainHandler.post(() -> {
            for (DownloadListener l : listeners) {
                try {
                    l.onDownloadsChanged();
                } catch (Throwable ignored) {}
            }
        });
    }

    public interface BatchEnqueueCallback {
        void onBatchQueued(int queuedCount, int skippedCount);
    }

    public void enqueueDownload(Anime anime, Episode episode, EnqueueCallback callback) {
        enqueueDownload(anime, episode, AppSettings.getPreferredDownloadQuality(appContext), callback);
    }

    public void enqueueDownload(Anime anime, Episode episode, String targetQuality, EnqueueCallback callback) {
        if (anime == null || episode == null) {
            if (callback != null) mainHandler.post(() -> callback.onResult(false, "Data episode tidak valid"));
            return;
        }
        String resolvedQuality = AppSettings.normalizeDownloadQuality(targetQuality);
        String id = MenatapDatabase.buildDownloadId(anime.slug, episode.number);
        DownloadRecord existing = MenatapDatabase.getInstance(appContext).getDownloadById(id);
        if (existing != null && existing.status == DownloadRecord.STATUS_COMPLETED) {
            if (callback != null) mainHandler.post(() -> callback.onResult(false, "Episode sudah diunduh"));
            return;
        }

        upsertPendingRecord(anime, episode, id);
        notifyListeners();

        StreamResolver.resolve(anime, episode, new StreamResolver.Callback() {
            @Override
            public void onSuccess(StreamSource source) {
                if (source == null || source.url == null || source.url.isEmpty()) {
                    MenatapDatabase.getInstance(appContext).updateDownloadState(
                            id, DownloadRecord.STATUS_FAILED, 0, 0, 0);
                    notifyListeners();
                    if (callback != null) mainHandler.post(() -> callback.onResult(false, "Stream tidak ditemukan"));
                    return;
                }
                ioExecutor.execute(() -> startMedia3Download(anime, episode, source, id, resolvedQuality, callback));
            }

            @Override
            public void onError(Throwable t) {
                MenatapDatabase.getInstance(appContext).updateDownloadState(
                        id, DownloadRecord.STATUS_FAILED, 0, 0, 0);
                notifyListeners();
                String msg = (t != null && t.getMessage() != null) ? t.getMessage() : "Gagal resolve stream";
                if (callback != null) mainHandler.post(() -> callback.onResult(false, msg));
            }
        });
    }

    /** Mengantrekan beberapa episode sekaligus secara berurutan dengan target resolusi pilihan pengguna. */
    public void enqueueBatchDownloads(Anime anime, List<Episode> episodes, String targetQuality, BatchEnqueueCallback callback) {
        if (anime == null || episodes == null || episodes.isEmpty()) {
            if (callback != null) mainHandler.post(() -> callback.onBatchQueued(0, 0));
            return;
        }
        String resolvedQuality = AppSettings.normalizeDownloadQuality(targetQuality);
        MenatapDatabase db = MenatapDatabase.getInstance(appContext);
        List<Episode> eligible = new ArrayList<>();
        final int[] skippedArr = {0};
        db.runInTransaction(() -> {
            for (Episode ep : episodes) {
                if (ep == null) continue;
                String id = MenatapDatabase.buildDownloadId(anime.slug, ep.number);
                DownloadRecord existing = db.getDownloadById(id);
                if (existing != null && (existing.status == DownloadRecord.STATUS_COMPLETED
                        || existing.status == DownloadRecord.STATUS_DOWNLOADING
                        || existing.status == DownloadRecord.STATUS_QUEUED)) {
                    skippedArr[0]++;
                    continue;
                }
                upsertPendingRecord(anime, ep, id);
                eligible.add(ep);
            }
        });
        int skipped = skippedArr[0];
        if (!eligible.isEmpty()) {
            notifyListeners();
        }
        if (callback != null) {
            final int qCount = eligible.size();
            final int sCount = skipped;
            mainHandler.post(() -> callback.onBatchQueued(qCount, sCount));
        }

        for (Episode ep : eligible) {
            final String dlId = MenatapDatabase.buildDownloadId(anime.slug, ep.number);
            batchResolveExecutor.execute(() -> {
                DownloadRecord current = MenatapDatabase.getInstance(appContext).getDownloadById(dlId);
                if (current == null || current.status == DownloadRecord.STATUS_COMPLETED) {
                    return;
                }
                final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
                StreamResolver.resolve(anime, ep, new StreamResolver.Callback() {
                    @Override
                    public void onSuccess(StreamSource source) {
                        if (source == null || source.url == null || source.url.isEmpty()) {
                            MenatapDatabase.getInstance(appContext).updateDownloadState(
                                    dlId, DownloadRecord.STATUS_FAILED, 0, 0, 0);
                            notifyListeners();
                        } else {
                            startMedia3Download(anime, ep, source, dlId, resolvedQuality, null);
                        }
                        latch.countDown();
                    }

                    @Override
                    public void onError(Throwable t) {
                        MenatapDatabase.getInstance(appContext).updateDownloadState(
                                dlId, DownloadRecord.STATUS_FAILED, 0, 0, 0);
                        notifyListeners();
                        latch.countDown();
                    }
                });
                try {
                    latch.await(25, java.util.concurrent.TimeUnit.SECONDS);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            });
        }
    }

    private void upsertPendingRecord(Anime anime, Episode episode, String id) {
        DownloadRecord pending = new DownloadRecord();
        pending.id = id;
        pending.slug = anime.slug;
        pending.animeTitle = anime.title;
        pending.poster = anime.poster;
        pending.epNumber = episode.number;
        pending.epTitle = episode.title != null && !episode.title.isEmpty()
                ? episode.title : "Episode " + episode.number;
        pending.status = DownloadRecord.STATUS_QUEUED;
        pending.progress = 0;
        pending.storageType = DownloadStorageHelper.getEffectiveStorageType(appContext);
        MenatapDatabase.getInstance(appContext).upsertDownload(pending);
    }

    private void startMedia3Download(Anime anime, Episode episode, StreamSource source,
                                     String id, String targetQuality, EnqueueCallback callback) {
        try {
            boolean isHls = source.isHls || (source.url != null && source.url.contains(".m3u8"));
            String chosenUrl = isHls ? source.url : pickUrlForTargetQuality(source, targetQuality);
            if (chosenUrl == null || chosenUrl.isEmpty()) chosenUrl = source.url;

            Uri uri = Uri.parse(chosenUrl);
            String host = uri.getHost() != null ? uri.getHost().toLowerCase(Locale.US) : "";
            Map<String, String> headers = buildDownloadHeaders(chosenUrl, host, source.provider, source.headers);
            if (!host.isEmpty()) {
                hostHeadersMap.put(host, headers);
            }
            lastActiveHeaders = headers;

            JSONObject headersJson = new JSONObject();
            for (Map.Entry<String, String> e : headers.entrySet()) {
                headersJson.put(e.getKey(), e.getValue());
            }

            // Unduh subtitle cepat (ID bawaan / EN asli) ke file lokal sebelum Media3 dimulai,
            // lalu proses AI / Smart Merge Indonesia secara paralel di subtitleExecutor
            FastSubtitleState subState = prepareFastLocalSubtitles(
                    anime.slug, episode.number, id, source, headers.get("Referer"));

            DownloadRecord rec = new DownloadRecord();
            rec.id = id;
            rec.slug = anime.slug;
            rec.animeTitle = anime.title;
            rec.poster = anime.poster;
            rec.epNumber = episode.number;
            rec.epTitle = episode.title != null && !episode.title.isEmpty()
                    ? episode.title : "Episode " + episode.number;
            rec.streamUrl = chosenUrl;
            rec.headersJson = headersJson.toString();
            rec.isHls = isHls || chosenUrl.contains(".m3u8");
            rec.subtitlePath = subState.initialSubtitlePath != null ? subState.initialSubtitlePath : "";
            rec.status = DownloadRecord.STATUS_QUEUED;
            rec.progress = 0;
            rec.storageType = DownloadStorageHelper.getEffectiveStorageType(appContext);
            MenatapDatabase.getInstance(appContext).upsertDownload(rec);
            scheduleIndonesianAndAiSubtitlesAsync(anime, episode, id, source, subState);

            String mimeType = rec.isHls ? MimeTypes.APPLICATION_M3U8 : MimeTypes.VIDEO_MP4;
            if (rec.isHls) {
                enqueueHlsSingleVariantDownload(id, uri, targetQuality, callback);
                return;
            }
            DownloadRequest request = new DownloadRequest.Builder(id, uri)
                    .setMimeType(mimeType)
                    .build();

            DownloadService.sendAddDownload(
                    appContext,
                    EpisodeDownloadService.class,
                    request,
                    false
            );
            notifyListeners();
            if (callback != null) {
                mainHandler.post(() -> callback.onResult(true, null));
            }
        } catch (Throwable e) {
            Log.e(TAG, "Gagal memulai download: " + e.getMessage(), e);
            MenatapDatabase.getInstance(appContext).updateDownloadState(
                    id, DownloadRecord.STATUS_FAILED, 0, 0, 0);
            notifyListeners();
            if (callback != null) {
                mainHandler.post(() -> callback.onResult(false, e.getMessage()));
            }
        }
    }

    /** Ekstrak tinggi resolusi (mis. "720p" -> 720, "auto" -> 0). */
    public static int parseResolutionHeight(String qualityKey) {
        if (qualityKey == null || qualityKey.trim().isEmpty()) return 0;
        String digits = qualityKey.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return 0;
        try {
            int val = Integer.parseInt(digits);
            return val > 0 ? val : 0;
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    /** Pilih URL terbaik untuk sumber non-ABR (qualityUrls) sesuai resolusi pilihan user. */
    public static String pickUrlForTargetQuality(StreamSource source, String targetQuality) {
        if (source == null) return "";
        String fallback = source.url != null ? source.url : "";
        if (source.qualityUrls == null || source.qualityUrls.isEmpty()) {
            return fallback;
        }
        int targetH = parseResolutionHeight(targetQuality);
        String bestAtOrBelow = null;
        int bestAtOrBelowH = -1;
        String bestAbove = null;
        int bestAboveH = Integer.MAX_VALUE;
        String highestUrl = null;
        int highestH = -1;

        for (Map.Entry<String, String> entry : source.qualityUrls.entrySet()) {
            String url = entry.getValue();
            if (url == null || url.trim().isEmpty()) continue;
            int h = parseResolutionHeight(entry.getKey());
            if (h > highestH) {
                highestH = h;
                highestUrl = url;
            }
            if (targetH > 0 && h > 0) {
                if (h <= targetH && h > bestAtOrBelowH) {
                    bestAtOrBelowH = h;
                    bestAtOrBelow = url;
                } else if (h > targetH && h < bestAboveH) {
                    bestAboveH = h;
                    bestAbove = url;
                }
            }
        }
        if (targetH <= 0) {
            return highestUrl != null ? highestUrl : fallback;
        }
        if (bestAtOrBelow != null) return bestAtOrBelow;
        if (bestAbove != null) return bestAbove;
        return fallback;
    }

    /**
     * Memilih hanya 1 track video sesuai target resolusi user dan 1 audio utama Jepang pada playlist HLS multi-varian.
     */
    private void enqueueHlsSingleVariantDownload(String id, Uri uri, String targetQuality, EnqueueCallback callback) {
        final int targetHeight = parseResolutionHeight(targetQuality);
        synchronized (this) {
            if (!initialized) initLocked();
        }
        mainHandler.post(() -> {
            try {
                MediaItem mediaItem = new MediaItem.Builder()
                        .setUri(uri)
                        .setMimeType(MimeTypes.APPLICATION_M3U8)
                        .build();
                DefaultTrackSelector.Parameters.Builder paramBuilder = new DefaultTrackSelector.Parameters.Builder(appContext)
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .setPreferredAudioLanguages("ja", "jpn", "jp");
                if (targetHeight > 0) {
                    int maxW = targetHeight >= 1080 ? 1920
                            : targetHeight >= 720 ? 1280
                            : targetHeight >= 480 ? 854 : 640;
                    paramBuilder.setMaxVideoSize(maxW, targetHeight);
                } else {
                    paramBuilder.setForceHighestSupportedBitrate(true);
                }
                DefaultTrackSelector.Parameters params = paramBuilder.build();

                DownloadHelper helper = DownloadHelper.forMediaItem(
                        mediaItem,
                        params,
                        new DefaultRenderersFactory(appContext),
                        headerInjectingFactory
                );
                helper.prepare(new DownloadHelper.Callback() {
                    @Override
                    public void onPrepared(@NonNull DownloadHelper preparedHelper) {
                        applyExplicitSingleTrackSelection(preparedHelper, params, targetHeight);
                        DownloadRequest request = preparedHelper.getDownloadRequest(id, null);
                        Log.d(TAG, "HLS DownloadRequest siap: id=" + id + " targetH=" + targetHeight
                                + " streamKeys=" + request.streamKeys.size());
                        preparedHelper.release();
                        DownloadService.sendAddDownload(
                                appContext,
                                EpisodeDownloadService.class,
                                request,
                                false
                        );
                        notifyListeners();
                        if (callback != null) callback.onResult(true, null);
                    }

                    @Override
                    public void onPrepareError(@NonNull DownloadHelper preparedHelper, @NonNull java.io.IOException e) {
                        Log.w(TAG, "DownloadHelper prepare gagal, fallback standar: " + e.getMessage());
                        preparedHelper.release();
                        DownloadRequest fallback = new DownloadRequest.Builder(id, uri)
                                .setMimeType(MimeTypes.APPLICATION_M3U8)
                                .build();
                        DownloadService.sendAddDownload(
                                appContext,
                                EpisodeDownloadService.class,
                                fallback,
                                false
                        );
                        notifyListeners();
                        if (callback != null) callback.onResult(true, null);
                    }
                });
            } catch (Throwable e) {
                Log.w(TAG, "Gagal init DownloadHelper, fallback standar: " + e.getMessage());
                DownloadRequest fallback = new DownloadRequest.Builder(id, uri)
                        .setMimeType(MimeTypes.APPLICATION_M3U8)
                        .build();
                DownloadService.sendAddDownload(
                        appContext,
                        EpisodeDownloadService.class,
                        fallback,
                        false
                );
                notifyListeners();
                if (callback != null) callback.onResult(true, null);
            }
        });
    }

    /** Memilih 1 track video terbaik sesuai targetHeight (atau tertinggi jika 0) & 1 track audio Jepang. */
    private static void applyExplicitSingleTrackSelection(
            DownloadHelper helper,
            DefaultTrackSelector.Parameters baseParams,
            int targetHeight) {
        int periodCount = helper.getPeriodCount();
        for (int p = 0; p < periodCount; p++) {
            TrackGroupArray groups = helper.getTrackGroups(p);
            TrackGroup bestAtOrBelowGroup = null;
            int bestAtOrBelowIndex = -1;
            int bestAtOrBelowHeight = -1;
            int bestAtOrBelowBitrate = -1;

            TrackGroup bestAboveGroup = null;
            int bestAboveIndex = -1;
            int bestAboveHeight = Integer.MAX_VALUE;
            int bestAboveBitrate = -1;

            TrackGroup highestGroup = null;
            int highestIndex = -1;
            int highestScore = -1;

            TrackGroup firstAudioGroup = null;
            int firstAudioIndex = -1;
            TrackGroup jpAudioGroup = null;
            int jpAudioIndex = -1;

            for (int g = 0; g < groups.length; g++) {
                TrackGroup tg = groups.get(g);
                for (int t = 0; t < tg.length; t++) {
                    Format f = tg.getFormat(t);
                    if (MimeTypes.isVideo(f.sampleMimeType)) {
                        int h = Math.max(0, f.height);
                        int br = Math.max(0, f.bitrate);
                        int score = (h * 100_000) + (br / 1000);
                        if (score > highestScore) {
                            highestScore = score;
                            highestGroup = tg;
                            highestIndex = t;
                        }
                        if (targetHeight > 0 && h > 0) {
                            if (h <= targetHeight) {
                                if (h > bestAtOrBelowHeight || (h == bestAtOrBelowHeight && br > bestAtOrBelowBitrate)) {
                                    bestAtOrBelowHeight = h;
                                    bestAtOrBelowBitrate = br;
                                    bestAtOrBelowGroup = tg;
                                    bestAtOrBelowIndex = t;
                                }
                            } else {
                                if (h < bestAboveHeight || (h == bestAboveHeight && br > bestAboveBitrate)) {
                                    bestAboveHeight = h;
                                    bestAboveBitrate = br;
                                    bestAboveGroup = tg;
                                    bestAboveIndex = t;
                                }
                            }
                        }
                    } else if (MimeTypes.isAudio(f.sampleMimeType)) {
                        if (firstAudioGroup == null) {
                            firstAudioGroup = tg;
                            firstAudioIndex = t;
                        }
                        if (jpAudioGroup == null
                                && StreamResolver.isJapaneseAudioTrack(f.language, f.label)) {
                            jpAudioGroup = tg;
                            jpAudioIndex = t;
                        }
                    }
                }
            }

            TrackGroup chosenVideoGroup = targetHeight > 0
                    ? (bestAtOrBelowGroup != null ? bestAtOrBelowGroup : (bestAboveGroup != null ? bestAboveGroup : highestGroup))
                    : highestGroup;
            int chosenVideoIndex = targetHeight > 0
                    ? (bestAtOrBelowGroup != null ? bestAtOrBelowIndex : (bestAboveGroup != null ? bestAboveIndex : highestIndex))
                    : highestIndex;

            if (chosenVideoGroup != null) {
                DefaultTrackSelector.Parameters.Builder b = baseParams.buildUpon()
                        .clearOverrides()
                        .setPreferredAudioLanguages("ja", "jpn", "jp")
                        .addOverride(new TrackSelectionOverride(chosenVideoGroup, chosenVideoIndex));
                TrackGroup chosenAudioGroup = jpAudioGroup != null ? jpAudioGroup : firstAudioGroup;
                int chosenAudioIndex = jpAudioGroup != null ? jpAudioIndex : firstAudioIndex;
                if (chosenAudioGroup != null) {
                    b.addOverride(new TrackSelectionOverride(chosenAudioGroup, chosenAudioIndex));
                }
                helper.replaceTrackSelections(p, b.build());
            }
        }
    }

    private static final class FastSubtitleState {
        boolean hasOfficialId = false;
        String initialSubtitlePath = "";
        String sourceIdentifier = "";
        String sourceLang = "en";
        List<SubtitleCue> sourceCues;
    }

    public static SubtitleTrack pickPrimaryIdTrack(List<SubtitleTrack> tracks) {
        return SubtitleTrack.findFullIndonesianTrack(tracks);
    }

    public static SubtitleTrack pickPrimaryEnTrack(List<SubtitleTrack> tracks) {
        if (tracks == null || tracks.isEmpty()) return null;
        SubtitleTrack src = SubtitleTrack.findFallbackSourceTrack(tracks);
        if (src != null) return src;
        return SubtitleTrack.findEnglishTrack(tracks);
    }

    private FastSubtitleState prepareFastLocalSubtitles(String slug, int epNumber, String dlId,
                                                        StreamSource source, String videoReferer) {
        FastSubtitleState state = new FastSubtitleState();
        List<SubtitleTrack> tracks = (source != null) ? source.subtitles : null;

        // 1. Track Indonesia Resmi (jika tersedia bawaan stream)
        SubtitleTrack idTrack = pickPrimaryIdTrack(tracks);
        if (idTrack != null && idTrack.url != null && !idTrack.url.isEmpty()) {
            try {
                String ref = (idTrack.referer != null && !idTrack.referer.isEmpty()) ? idTrack.referer : videoReferer;
                List<SubtitleCue> cues = SubtitleManager.fetchCuesFromUrl(idTrack.url, ref);
                if (cues != null && !cues.isEmpty()) {
                    List<SubtitleCue> lexCues = new ArrayList<>(cues.size());
                    for (SubtitleCue c : cues) {
                        lexCues.add(new SubtitleCue(c.startMs, c.endMs, SmartLexicon.applyUniversalLexicon(c.text)));
                    }
                    File idFile = DownloadStorageHelper.getSubtitleFile(appContext, dlId, ".vtt");
                    writeVttFile(idFile, lexCues);
                    state.hasOfficialId = true;
                    state.initialSubtitlePath = idFile.getAbsolutePath();
                }
            } catch (Throwable e) {
                Log.w(TAG, "Gagal unduh sub ID resmi: " + e.getMessage());
            }
        }

        // 2. Track English / Sumber terjemahan (simpan .en.vtt sebagai cadangan offline)
        SubtitleTrack srcTrack = pickPrimaryEnTrack(tracks);
        if (srcTrack != null && srcTrack.url != null && !srcTrack.url.isEmpty()) {
            try {
                String ref = (srcTrack.referer != null && !srcTrack.referer.isEmpty()) ? srcTrack.referer : videoReferer;
                List<SubtitleCue> cues = SubtitleManager.fetchCuesFromUrl(srcTrack.url, ref);
                if (cues != null && !cues.isEmpty()) {
                    state.sourceCues = cues;
                    state.sourceIdentifier = srcTrack.url;
                    state.sourceLang = (srcTrack.lang != null && !srcTrack.lang.isEmpty()) ? srcTrack.lang : "en";
                    File enFile = DownloadStorageHelper.getSubtitleFile(appContext, dlId, ".en.vtt");
                    writeVttFile(enFile, cues);
                    if (state.initialSubtitlePath.isEmpty()) {
                        state.initialSubtitlePath = enFile.getAbsolutePath();
                    }
                }
            } catch (Throwable e) {
                Log.w(TAG, "Gagal unduh sub EN sumber: " + e.getMessage());
            }
        }

        return state;
    }

    private void scheduleIndonesianAndAiSubtitlesAsync(Anime anime, Episode episode, String dlId,
                                                       StreamSource source, FastSubtitleState fastState) {
        final String animeTitle = anime != null ? anime.getDisplayTitle() : "";
        final boolean isMovie = anime != null && "MOVIE".equalsIgnoreCase(anime.format);
        final int epNumber = episode != null ? episode.number : 1;

        subtitleExecutor.execute(() -> {
            if (MenatapDatabase.getInstance(appContext).getDownloadById(dlId) == null) return;

            List<SubtitleCue> srcCues = fastState.sourceCues;
            String sourceId = fastState.sourceIdentifier;
            String sourceLang = fastState.sourceLang;
            String bestPath = fastState.initialSubtitlePath;

            // A. Jika track bawaan stream tidak ada / gagal diunduh -> cari AnimeTosho / OpenSubtitles
            boolean needIdFromExternal = !fastState.hasOfficialId;
            if ((srcCues == null || srcCues.isEmpty()) && needIdFromExternal && !animeTitle.isEmpty()) {
                List<SubtitleCue> extId = fetchExternalAnimeToshoCues(animeTitle, epNumber, isMovie, false);
                if (extId != null && !extId.isEmpty()) {
                    List<SubtitleCue> cleanExt = applyLexicon(extId);
                    File idFile = DownloadStorageHelper.getSubtitleFile(appContext, dlId, ".vtt");
                    if (writeVttFileSafe(idFile, cleanExt)) {
                        bestPath = idFile.getAbsolutePath();
                        needIdFromExternal = false;
                    }
                }
                if (needIdFromExternal) {
                    List<SubtitleCue> osId = fetchExternalOpenSubtitlesCues(animeTitle, epNumber, isMovie, "id");
                    if (osId != null && !osId.isEmpty()) {
                        List<SubtitleCue> cleanOs = applyLexicon(osId);
                        File idFile = DownloadStorageHelper.getSubtitleFile(appContext, dlId, ".vtt");
                        if (writeVttFileSafe(idFile, cleanOs)) {
                            bestPath = idFile.getAbsolutePath();
                            needIdFromExternal = false;
                        }
                    }
                }
                // Cari track English eksternal bila belum punya file EN
                List<SubtitleCue> extEn = fetchExternalAnimeToshoCues(animeTitle, epNumber, isMovie, true);
                if (extEn == null || extEn.isEmpty()) {
                    extEn = fetchExternalOpenSubtitlesCues(animeTitle, epNumber, isMovie, "en");
                }
                if (extEn != null && !extEn.isEmpty()) {
                    srcCues = extEn;
                    sourceId = "ext_" + dlId + "_en";
                    sourceLang = "en";
                    File enFile = DownloadStorageHelper.getSubtitleFile(appContext, dlId, ".en.vtt");
                    writeVttFileSafe(enFile, extEn);
                    if (bestPath == null || bestPath.isEmpty()) {
                        bestPath = enFile.getAbsolutePath();
                    }
                }
            }

            // B. Jika user sudah set AI API Key dan tersedia source cues -> unduh terjemahan AI (.ai.vtt)
            String aiKey = AiSubtitleService.getKey(appContext);
            boolean hasAiKey = aiKey != null && !aiKey.trim().isEmpty();
            boolean savedAi = false;
            if (hasAiKey && srcCues != null && !srcCues.isEmpty()) {
                List<SubtitleCue> aiCues = translateWithAiBlocking(sourceId, srcCues, aiKey.trim());
                if (aiCues != null && !aiCues.isEmpty()) {
                    File aiFile = DownloadStorageHelper.getSubtitleFile(appContext, dlId, ".ai.vtt");
                    if (writeVttFileSafe(aiFile, aiCues)) {
                        bestPath = aiFile.getAbsolutePath();
                        savedAi = true;
                    }
                }
            }

            // C. Jika belum punya file ID (.vtt) dan punya sumber EN -> Smart Merge AnimeTosho atau GTX
            File idFile = DownloadStorageHelper.getSubtitleFile(appContext, dlId, ".vtt");
            if (!fastState.hasOfficialId && !idFile.exists() && srcCues != null && !srcCues.isEmpty()) {
                boolean savedId = false;
                if (!animeTitle.isEmpty()) {
                    List<SubtitleCue> atId = fetchExternalAnimeToshoCues(animeTitle, epNumber, isMovie, false);
                    if (atId != null && !atId.isEmpty()) {
                        List<SubtitleCue> merged = mergeWithSourceGapsIfValid(srcCues, atId, sourceLang);
                        if (merged != null && !merged.isEmpty() && writeVttFileSafe(idFile, merged)) {
                            if (!savedAi) bestPath = idFile.getAbsolutePath();
                            savedId = true;
                        }
                    }
                }
                if (!savedId) {
                    List<SubtitleCue> gtxCues = translateWithGtxBlocking(sourceId, srcCues, sourceLang);
                    if (gtxCues != null && !gtxCues.isEmpty() && writeVttFileSafe(idFile, gtxCues)) {
                        if (!savedAi) bestPath = idFile.getAbsolutePath();
                    }
                }
            }

            // Persist path subtitle terbaik jika record masih ada
            if (bestPath != null && !bestPath.isEmpty()
                    && MenatapDatabase.getInstance(appContext).getDownloadById(dlId) != null) {
                MenatapDatabase.getInstance(appContext).updateDownloadSubtitlePath(dlId, bestPath);
                DownloadStorageHelper.invalidateUsedBytesCache();
                notifyListeners();
            }
        });
    }

    private List<SubtitleCue> translateWithAiBlocking(String sourceId, List<SubtitleCue> srcCues, String apiKey) {
        final AtomicReference<List<SubtitleCue>> resultRef = new AtomicReference<>();
        final CountDownLatch latch = new CountDownLatch(1);
        new AiSubtitleService().translateCuesAsync(
                appContext,
                sourceId,
                srcCues,
                null,
                null,
                apiKey,
                false,
                new AiSubtitleService.TranslateCuesCallback() {
                    @Override
                    public void onProgress(int processed, int total) {}

                    @Override
                    public void onSuccess(List<SubtitleCue> translatedCues) {
                        resultRef.set(translatedCues);
                        latch.countDown();
                    }

                    @Override
                    public void onError(String error) {
                        latch.countDown();
                    }
                });
        try {
            latch.await(90, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        return resultRef.get();
    }

    private List<SubtitleCue> translateWithGtxBlocking(String sourceId, List<SubtitleCue> srcCues, String sourceLang) {
        final AtomicReference<List<SubtitleCue>> resultRef = new AtomicReference<>();
        final CountDownLatch latch = new CountDownLatch(1);
        GtxTranslator.translateAsync(appContext, sourceId, srcCues, null, sourceLang, false,
                new GtxTranslator.TranslateCallback() {
                    @Override
                    public void onProgress(int progress, int total) {}

                    @Override
                    public void onSuccess(List<SubtitleCue> translatedCues) {
                        resultRef.set(translatedCues);
                        latch.countDown();
                    }

                    @Override
                    public void onError(String error) {
                        latch.countDown();
                    }
                });
        try {
            latch.await(45, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        return resultRef.get();
    }

    private List<SubtitleCue> fetchExternalAnimeToshoCues(String title, int episode, boolean isMovie, boolean includeEnglish) {
        final AtomicReference<String> dlUrlRef = new AtomicReference<>();
        final CountDownLatch searchLatch = new CountDownLatch(1);
        AnimeToshoClient.searchAsync(title, episode, isMovie, includeEnglish, new AnimeToshoClient.SearchCallback() {
            @Override
            public void onSuccess(List<AnimeToshoClient.SubtitleSearchResult> results) {
                if (results != null && !results.isEmpty()) {
                    dlUrlRef.set(results.get(0).downloadUrl);
                }
                searchLatch.countDown();
            }

            @Override
            public void onError(String error) {
                searchLatch.countDown();
            }
        });
        try {
            searchLatch.await(8, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
            return null;
        }
        String dlUrl = dlUrlRef.get();
        if (dlUrl == null || dlUrl.isEmpty()) return null;

        final AtomicReference<List<SubtitleCue>> cuesRef = new AtomicReference<>();
        final CountDownLatch dlLatch = new CountDownLatch(1);
        AnimeToshoClient.downloadAndParseAsync(dlUrl, new AnimeToshoClient.DownloadCallback() {
            @Override
            public void onSuccess(List<SubtitleCue> cues) {
                cuesRef.set(cues);
                dlLatch.countDown();
            }

            @Override
            public void onError(String error) {
                dlLatch.countDown();
            }
        });
        try {
            dlLatch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        return cuesRef.get();
    }

    private List<SubtitleCue> fetchExternalOpenSubtitlesCues(String title, int episode, boolean isMovie, String langMode) {
        final AtomicReference<String> dlUrlRef = new AtomicReference<>();
        final CountDownLatch searchLatch = new CountDownLatch(1);
        OpenSubtitlesClient.searchAsync(title, episode, isMovie, langMode, new OpenSubtitlesClient.SearchCallback() {
            @Override
            public void onSuccess(List<OpenSubtitlesClient.SubtitleSearchResult> results) {
                if (results != null && !results.isEmpty()) {
                    dlUrlRef.set(results.get(0).downloadUrl);
                }
                searchLatch.countDown();
            }

            @Override
            public void onError(String error) {
                searchLatch.countDown();
            }
        });
        try {
            searchLatch.await(8, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
            return null;
        }
        String dlUrl = dlUrlRef.get();
        if (dlUrl == null || dlUrl.isEmpty()) return null;

        final AtomicReference<List<SubtitleCue>> cuesRef = new AtomicReference<>();
        final CountDownLatch dlLatch = new CountDownLatch(1);
        OpenSubtitlesClient.downloadAndParseAsync(dlUrl, new OpenSubtitlesClient.DownloadCallback() {
            @Override
            public void onSuccess(List<SubtitleCue> cues) {
                cuesRef.set(cues);
                dlLatch.countDown();
            }

            @Override
            public void onError(String error) {
                dlLatch.countDown();
            }
        });
        try {
            dlLatch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        return cuesRef.get();
    }

    private List<SubtitleCue> mergeWithSourceGapsIfValid(List<SubtitleCue> srcCues, List<SubtitleCue> idCues, String sourceLang) {
        if (srcCues != null && !srcCues.isEmpty() && "en".equalsIgnoreCase(sourceLang)) {
            long offset = SubtitleMergeEngine.estimateOptimalOffset(srcCues, idCues);
            Map<Integer, String> translatedGaps = new HashMap<>();
            List<int[]> unmatched = SubtitleMergeEngine.findUnmatchedBuiltinIndices(srcCues, idCues, offset);
            if (!unmatched.isEmpty() && unmatched.size() <= 180) {
                List<SubtitleCue> gapCues = new ArrayList<>();
                List<Integer> gapIndices = new ArrayList<>();
                for (int[] pair : unmatched) {
                    gapIndices.add(pair[0]);
                    gapCues.add(srcCues.get(pair[0]));
                }
                List<String> trTexts = GtxTranslator.translateBatchSync(appContext, gapCues);
                for (int g = 0; g < gapIndices.size(); g++) {
                    if (g < trTexts.size() && !trTexts.get(g).equals(gapCues.get(g).text)) {
                        translatedGaps.put(gapIndices.get(g), trTexts.get(g));
                    }
                }
            }
            SubtitleMergeEngine.MergeResult mr = SubtitleMergeEngine.merge(srcCues, idCues, offset, translatedGaps);
            if (!SubtitleMergeEngine.isMatchValid(mr, srcCues.size(), idCues.size())) {
                return null;
            }
            return applyLexicon(mr.mergedCues);
        }
        return applyLexicon(idCues);
    }

    private static List<SubtitleCue> applyLexicon(List<SubtitleCue> raw) {
        if (raw == null) return new ArrayList<>();
        List<SubtitleCue> out = new ArrayList<>(raw.size());
        for (SubtitleCue c : raw) {
            if (c == null) continue;
            out.add(new SubtitleCue(c.startMs, c.endMs, SmartLexicon.applyUniversalLexicon(c.text)));
        }
        return out;
    }

    private static void writeVttFile(File out, List<SubtitleCue> cues) throws Exception {
        String vtt = serializeToVtt(cues);
        try (FileOutputStream fos = new FileOutputStream(out)) {
            fos.write(vtt.getBytes(StandardCharsets.UTF_8));
        }
    }

    private boolean writeVttFileSafe(File out, List<SubtitleCue> cues) {
        try {
            writeVttFile(out, cues);
            return true;
        } catch (Throwable e) {
            Log.w(TAG, "Gagal menulis file subtitle lokal: " + e.getMessage());
            return false;
        }
    }

    public static String serializeToVtt(List<SubtitleCue> cues) {
        StringBuilder sb = new StringBuilder("WEBVTT\n\n");
        if (cues == null) return sb.toString();
        for (SubtitleCue c : cues) {
            if (c == null) continue;
            sb.append(formatVttTime(c.startMs)).append(" --> ").append(formatVttTime(c.endMs)).append('\n');
            String safeText = (c.text != null ? c.text : "")
                    .replace("\r\n", "\n")
                    .replace('\r', '\n')
                    .replaceAll("\\n{2,}", "\n")
                    .trim();
            sb.append(safeText).append("\n\n");
        }
        return sb.toString();
    }

    private static String formatVttTime(long ms) {
        long safe = Math.max(0L, ms);
        long hours = safe / 3_600_000L;
        long mins = (safe % 3_600_000L) / 60_000L;
        long secs = (safe % 60_000L) / 1000L;
        long millis = safe % 1000L;
        return String.format(Locale.US, "%02d:%02d:%02d.%03d", hours, mins, secs, millis);
    }

    public void pauseDownload(String id) {
        if (id == null) return;
        DownloadService.sendSetStopReason(appContext, EpisodeDownloadService.class, id, STOP_REASON_PAUSED, false);
        dbExecutor.execute(() -> {
            MenatapDatabase db = MenatapDatabase.getInstance(appContext);
            MenatapDatabase.DownloadRecord rec = db.getDownloadById(id);
            if (rec != null) {
                db.updateDownloadState(
                        id, DownloadRecord.STATUS_PAUSED, rec.progress, rec.bytesDownloaded, rec.totalBytes);
                notifyListeners();
            }
        });
    }

    public void resumeDownload(String id) {
        if (id == null) return;
        DownloadService.sendSetStopReason(appContext, EpisodeDownloadService.class, id, Download.STOP_REASON_NONE, false);
        dbExecutor.execute(() -> {
            MenatapDatabase db = MenatapDatabase.getInstance(appContext);
            MenatapDatabase.DownloadRecord rec = db.getDownloadById(id);
            if (rec != null) {
                db.updateDownloadState(
                        id, DownloadRecord.STATUS_QUEUED, rec.progress, rec.bytesDownloaded, rec.totalBytes);
                notifyListeners();
            }
        });
    }

    public void removeDownload(String id) {
        if (id == null) return;
        DownloadService.sendRemoveDownload(appContext, EpisodeDownloadService.class, id, false);
        ioExecutor.execute(() -> {
            DownloadRecord rec = MenatapDatabase.getInstance(appContext).getDownloadById(id);
            if (rec != null && rec.subtitlePath != null && !rec.subtitlePath.isEmpty()) {
                File f = new File(rec.subtitlePath);
                if (f.isFile()) {
                    //noinspection ResultOfMethodCallIgnored
                    f.delete();
                }
            }
            for (String ext : new String[]{".vtt", ".ai.vtt", ".en.vtt"}) {
                File sf = DownloadStorageHelper.getSubtitleFile(appContext, id, ext);
                if (sf.isFile()) {
                    //noinspection ResultOfMethodCallIgnored
                    sf.delete();
                }
            }
            MenatapDatabase.getInstance(appContext).deleteDownload(id);
            DownloadStorageHelper.invalidateUsedBytesCache();
            notifyListeners();
        });
    }

    private void syncDownloadToDb(Download d, boolean invalidateStorageCache) {
        int mappedStatus;
        switch (d.state) {
            case Download.STATE_COMPLETED:
                mappedStatus = DownloadRecord.STATUS_COMPLETED;
                break;
            case Download.STATE_DOWNLOADING:
            case Download.STATE_RESTARTING:
                mappedStatus = DownloadRecord.STATUS_DOWNLOADING;
                break;
            case Download.STATE_STOPPED:
                mappedStatus = DownloadRecord.STATUS_PAUSED;
                break;
            case Download.STATE_FAILED:
                mappedStatus = DownloadRecord.STATUS_FAILED;
                break;
            case Download.STATE_REMOVING:
                return;
            default:
                mappedStatus = DownloadRecord.STATUS_QUEUED;
                break;
        }
        int pct = d.getPercentDownloaded() >= 0
                ? Math.round(d.getPercentDownloaded())
                : (mappedStatus == DownloadRecord.STATUS_COMPLETED ? 100 : 0);
        long bytes = d.getBytesDownloaded();
        long total = d.contentLength > 0 ? d.contentLength : bytes;
        if (invalidateStorageCache && mappedStatus == DownloadRecord.STATUS_COMPLETED) {
            DownloadStorageHelper.invalidateUsedBytesCache();
        }
        MenatapDatabase.getInstance(appContext).updateDownloadState(
                d.request.id, mappedStatus, pct, bytes, total);
    }

    private void syncAllExistingFromMedia3() {
        DownloadManager dm = media3DownloadManager;
        if (!initialized || dm == null) return;
        final boolean[] syncedAny = {false};
        try (DownloadCursor cursor = dm.getDownloadIndex().getDownloads()) {
            MenatapDatabase.getInstance(appContext).runInTransaction(() -> {
                while (cursor.moveToNext()) {
                    syncDownloadToDb(cursor.getDownload(), false);
                    syncedAny[0] = true;
                }
            });
        } catch (Throwable e) {
            Log.w(TAG, "Sinkronisasi awal download gagal: " + e.getMessage());
        }
        if (syncedAny[0]) {
            notifyListeners();
        }
    }

    private void loadPersistedHeaders() {
        List<DownloadRecord> all = MenatapDatabase.getInstance(appContext).getAllDownloads();
        for (DownloadRecord rec : all) {
            if (rec.streamUrl == null || rec.streamUrl.isEmpty() || rec.headersJson == null) continue;
            try {
                String host = Uri.parse(rec.streamUrl).getHost();
                if (host == null || host.isEmpty()) continue;
                JSONObject obj = new JSONObject(rec.headersJson);
                Map<String, String> map = new HashMap<>();
                Iterator<String> keys = obj.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    map.put(k, obj.optString(k, ""));
                }
                hostHeadersMap.put(host.toLowerCase(Locale.US), map);
            } catch (Throwable ignored) {}
        }
    }

    /**
     * Dipanggil sebelum migrasi storage: melepas SimpleCache & DownloadManager agar folder tidak terkunci.
     */
    public synchronized void releaseForMigration() {
        if (!initialized) return;
        mainHandler.removeCallbacks(progressPollRunnable);
        isPollingProgress = false;
        try {
            if (media3DownloadManager != null) {
                media3DownloadManager.pauseDownloads();
                media3DownloadManager.release();
                media3DownloadManager = null;
            }
        } catch (Throwable ignored) {}
        try {
            if (downloadCache != null) {
                downloadCache.release();
                downloadCache = null;
            }
        } catch (Throwable ignored) {}
        initialized = false;
    }

    /**
     * Dipanggil setelah migrasi storage selesai: perbarui path subtitle & inisialisasi ulang cache di root baru.
     */
    public synchronized void reinitAfterMigration(String newStorageType) {
        File newSubDir = DownloadStorageHelper.getSubtitlesDir(appContext);
        List<DownloadRecord> all = MenatapDatabase.getInstance(appContext).getAllDownloads();
        for (DownloadRecord rec : all) {
            if (rec == null || rec.id == null) continue;
            File resolved = null;
            if (rec.subtitlePath != null && !rec.subtitlePath.isEmpty()) {
                File oldName = new File(rec.subtitlePath);
                File moved = new File(newSubDir, oldName.getName());
                if (moved.isFile()) {
                    resolved = moved;
                }
            }
            if (resolved == null) {
                for (String ext : new String[]{".ai.vtt", ".vtt", ".en.vtt"}) {
                    File candidate = DownloadStorageHelper.getSubtitleFile(appContext, rec.id, ext);
                    if (candidate.isFile()) {
                        resolved = candidate;
                        break;
                    }
                }
            }
            if (resolved != null) {
                MenatapDatabase.getInstance(appContext).updateDownloadSubtitlePath(rec.id, resolved.getAbsolutePath());
            }
        }
        MenatapDatabase.getInstance(appContext).updateAllDownloadsStorageType(newStorageType);
        DownloadStorageHelper.invalidateUsedBytesCache();
        initLocked();
        notifyListeners();
    }

    public static Map<String, String> buildDownloadHeaders(String chosenUrl, String host,
                                                           String provider, Map<String, String> sourceHeaders) {
        Map<String, String> headers = new HashMap<>();
        if (sourceHeaders != null) headers.putAll(sourceHeaders);
        String safeHost = host != null ? host.toLowerCase(Locale.US) : "";
        if (!headers.containsKey("Referer") || headers.get("Referer") == null || headers.get("Referer").isEmpty()) {
            headers.put("Referer", NetworkConfig.resolveAppropriateReferer(safeHost, provider, chosenUrl));
        }
        boolean isMiruroSource = provider != null && provider.toLowerCase(Locale.US).startsWith("miruro");
        if (!isMiruroSource && (!headers.containsKey("Origin") || headers.get("Origin") == null || headers.get("Origin").isEmpty())) {
            String ref = headers.get("Referer");
            if (ref != null && !ref.isEmpty()) {
                headers.put("Origin", ref.endsWith("/") ? ref.substring(0, ref.length() - 1) : ref);
            }
        }
        return headers;
    }

    public static Map<String, String> resolveSavedHeadersForHost(Map<String, Map<String, String>> hostMap,
                                                                 Map<String, String> fallbackHeaders,
                                                                 String host) {
        if (hostMap != null && host != null && !host.isEmpty()) {
            Map<String, String> exact = hostMap.get(host);
            if (exact != null && !exact.isEmpty()) return exact;
            String base = extractBaseDomain(host);
            if (!base.isEmpty()) {
                for (Map.Entry<String, Map<String, String>> e : hostMap.entrySet()) {
                    if (e.getKey() != null && base.equals(extractBaseDomain(e.getKey()))
                            && e.getValue() != null && !e.getValue().isEmpty()) {
                        return e.getValue();
                    }
                }
            }
        }
        return (fallbackHeaders != null && !fallbackHeaders.isEmpty()) ? fallbackHeaders : null;
    }

    private static String extractBaseDomain(String host) {
        if (host == null || host.isEmpty()) return "";
        String[] parts = host.toLowerCase(Locale.US).split("\\.");
        if (parts.length < 2) return host.toLowerCase(Locale.US);
        return parts[parts.length - 2] + "." + parts[parts.length - 1];
    }

    public static Map<String, String> parseHeadersJson(String json) {
        Map<String, String> map = new HashMap<>();
        if (json == null || json.isEmpty()) return map;
        try {
            JSONObject obj = new JSONObject(json);
            Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                map.put(k, obj.optString(k, ""));
            }
        } catch (Throwable ignored) {}
        return map;
    }
}
