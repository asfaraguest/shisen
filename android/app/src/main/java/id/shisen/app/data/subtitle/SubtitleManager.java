package id.shisen.app.data.subtitle;

import android.content.Context;
import id.shisen.app.R;
import id.shisen.app.data.model.SubtitleTrack;
import id.shisen.app.data.service.HttpClientProvider;
import id.shisen.app.data.service.NetworkConfig;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SubtitleManager {

    public interface SubtitleStateListener {
        void onSubtitleLoaded(String label, int count);
        void onSubtitleLoading(String message);
        void onSubtitleError(String error);
        default void onSubtitleStatusToast(String message) {}
    }

    private final Context context;
    private SubtitleStateListener listener;

    private volatile List<SubtitleCue> activeCues = new ArrayList<>();
    private volatile List<SubtitleCue> sourceEnglishCues = new ArrayList<>();

    private boolean subEnabled = true;
    private String activeLanguage = "id"; // "id" | "en" | ...
    private String activeEngine = "smart_merge"; // "smart_merge" | "raw" | "custom"
    private long subtitleOffsetMs = 0L;
    private volatile double subtitleRateScale = 1.0;
    private volatile boolean unalignedExternalSource = false;
    private String activeLabel = "Bahasa Indonesia";

    private int currentLoadId = 0;
    private volatile long maxCueDurationMs = 15_000L;
    private volatile boolean movieContext = false;
    private volatile boolean rawFallbackContext = false;

    public void setMovieContext(boolean isMovie) {
        this.movieContext = isMovie;
    }

    public boolean isMovieContext() {
        return movieContext;
    }

    public void setRawFallbackContext(boolean enabled) {
        this.rawFallbackContext = enabled;
    }

    private boolean isExternalFallbackEnabled() {
        return movieContext || rawFallbackContext;
    }

    public SubtitleManager(Context context) {
        this.context = context != null ? context.getApplicationContext() : null;
    }

    public void setListener(SubtitleStateListener listener) {
        this.listener = listener;
    }

    public boolean isSubEnabled() {
        return subEnabled;
    }

    public void setSubEnabled(boolean enabled) {
        this.subEnabled = enabled;
        if (!enabled) {
            synchronized (this) {
                ++currentLoadId;
                clearCues();
            }
        }
    }

    public String getActiveLanguage() {
        return activeLanguage;
    }

    public String getActiveEngine() {
        return activeEngine;
    }

    public String getActiveLabel() {
        return activeLabel;
    }

    /**
     * Set mode subtitle secara eksplisit sebelum load.
     * Dipanggil oleh PlayerActivity saat user pilih opsi subtitle.
     */
    public void setMode(String language, String engine) {
        this.activeLanguage = language;
        this.activeEngine = engine;
    }

    public long getSubtitleOffsetMs() {
        return subtitleOffsetMs;
    }

    public void setSubtitleOffsetMs(long offsetMs) {
        this.subtitleOffsetMs = offsetMs;
    }

    public double getSubtitleRateScale() {
        return subtitleRateScale;
    }

    public void setSubtitleRateScale(double rateScale) {
        this.subtitleRateScale = (rateScale >= 0.5 && rateScale <= 2.0) ? rateScale : 1.0;
    }

    public boolean isUnalignedExternalSource() {
        return unalignedExternalSource;
    }

    public synchronized List<SubtitleCue> getActiveCuesSnapshot() {
        return activeCues != null ? new ArrayList<>(activeCues) : new ArrayList<>();
    }

    public synchronized int getCurrentLoadId() {
        return currentLoadId;
    }

    public synchronized int getActiveCuesCount() {
        return activeCues != null ? activeCues.size() : 0;
    }

    public synchronized void clearCues() {
        activeCues = new ArrayList<>();
        sourceEnglishCues = new ArrayList<>();
        unalignedExternalSource = false;
        lastCueIndex = -1;
        maxCueDurationMs = 15_000L;
    }

    private void setActiveCues(List<SubtitleCue> cues) {
        List<SubtitleCue> target = cues != null ? cues : new ArrayList<>();
        long maxDur = 15_000L;
        for (SubtitleCue c : target) {
            if (c != null && c.endMs > c.startMs) {
                long dur = c.endMs - c.startMs;
                if (dur > maxDur) maxDur = dur;
            }
        }
        maxCueDurationMs = Math.min(120_000L, maxDur);
        activeCues = target;
        lastCueIndex = -1;
    }

    /**
     * Pointer cue terakhir yang terlihat (urutan cue terjamin sorted oleh SubtitleParser).
     * Hit aktif berikutnya memakai pointer; kalau tidak aktif kita binary startMs (O(log n)).
     */
    private int lastCueIndex = -1;

    public synchronized String getCurrentText(long currentPositionMs) {
        if (!subEnabled) return "";
        List<SubtitleCue> cues = activeCues;
        if (cues == null || cues.isEmpty()) return "";

        long effectivePos = Math.round(currentPositionMs * subtitleRateScale) + subtitleOffsetMs;
        int size = cues.size();

        // Binary search: cue terakhir dengan startMs <= pos
        int lo = 0, hi = size - 1, idx = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            SubtitleCue c = cues.get(mid);
            if (c == null) { lo++; continue; }
            if (c.startMs <= effectivePos) { idx = mid; lo = mid + 1; }
            else { hi = mid - 1; }
        }
        lastCueIndex = idx;
        if (idx < 0) return "";

        List<String> activeTexts = new ArrayList<>();
        // Periksa mundur dari idx untuk mengumpulkan semua cue yang masih aktif pada effectivePos
        for (int i = idx; i >= 0; i--) {
            SubtitleCue c = cues.get(i);
            if (c == null) continue;
            if (c.isActive(effectivePos)) {
                if (c.text != null && !c.text.isEmpty() && !activeTexts.contains(c.text)) {
                    activeTexts.add(0, c.text); // Pertahankan urutan kronologis
                }
            }
            // Batasi pengecekan mundur sesuai durasi cue terpanjang pada track aktif
            if (effectivePos - c.startMs > maxCueDurationMs) {
                break;
            }
        }

        if (activeTexts.isEmpty()) return "";
        if (activeTexts.size() == 1) return activeTexts.get(0);

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < activeTexts.size(); i++) {
            if (i > 0) sb.append("\n");
            sb.append(activeTexts.get(i));
        }
        return sb.toString();
    }

    public void loadFromTracks(List<SubtitleTrack> tracks, String title, int episode) {
        loadFromTracks(tracks, title, episode, false);
    }

    public void loadFromTracks(List<SubtitleTrack> tracks, String title, int episode, boolean forceRefresh) {
        if (tracks == null || tracks.isEmpty()) {
            if (isExternalFallbackEnabled()) {
                loadExternalSoftSubToIndonesian(title, episode, forceRefresh);
                return;
            }
            if (listener != null) listener.onSubtitleLoading("Tidak ada subtitle bawaan");
            return;
        }

        // 1. Prioritas Utama: Subtitle Resmi Indonesia (Asli Bawaan Penuh)
        final SubtitleTrack fullId = SubtitleTrack.findFullIndonesianTrack(tracks);
        if (fullId != null) {
            final int loadId = ++currentLoadId;
            synchronized (this) {
                activeLanguage = "id";
                activeEngine = "smart_merge";
                clearCues();
            }
            if (listener != null) listener.onSubtitleLoading("Memuat Bahasa Indonesia (Resmi Bawaan)...");
            new Thread(() -> {
                try {
                    List<SubtitleCue> cues = fetchCuesFromUrl(fullId.url, fullId.referer);
                    if (loadId != currentLoadId) return;
                    List<SubtitleCue> lexCues = new ArrayList<>(cues.size());
                    for (SubtitleCue c : cues) {
                        lexCues.add(new SubtitleCue(c.startMs, c.endMs, SmartLexicon.applyUniversalLexicon(c.text)));
                    }
                    synchronized (SubtitleManager.this) {
                        if (loadId != currentLoadId) return;
                        setActiveCues(lexCues);
                        activeLabel = "Bahasa Indonesia [Official Bawaan]";
                        activeLanguage = "id";
                        activeEngine = "smart_merge";
                        if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
                    }
                } catch (Exception e) {
                    if (loadId == currentLoadId) {
                        loadFromEnglishSource(tracks, title, episode, forceRefresh);
                    }
                }
            }).start();
            return;
        }

        loadFromEnglishSource(tracks, title, episode, forceRefresh);
    }

    private void loadFromEnglishSource(List<SubtitleTrack> tracks, String title, int episode, boolean forceRefresh) {
        final SubtitleTrack sourceTrack = SubtitleTrack.findFallbackSourceTrack(tracks);
        if (sourceTrack == null) {
            if (isExternalFallbackEnabled()) {
                loadExternalSoftSubToIndonesian(title, episode, forceRefresh);
                return;
            }
            if (listener != null) listener.onSubtitleLoading("Tidak ada subtitle bawaan");
            return;
        }
        final String sourceLang = (sourceTrack.lang != null && !sourceTrack.lang.isEmpty())
                ? sourceTrack.lang : "en";
        final int loadId = ++currentLoadId;
        synchronized (this) {
            activeLanguage = "id";
            activeEngine = "smart_merge";
            clearCues();
        }

        if (listener != null) listener.onSubtitleLoading("Menyiapkan subtitle...");

        new Thread(() -> {
            List<SubtitleCue> srcCues = new ArrayList<>();
            try {
                srcCues = fetchCuesFromUrl(sourceTrack.url, sourceTrack.referer);
                if (loadId != currentLoadId) return;

                if (!srcCues.isEmpty()) {
                    synchronized (SubtitleManager.this) {
                        if ("en".equalsIgnoreCase(sourceLang)) {
                            sourceEnglishCues = srcCues;
                        }
                        activeLabel = "Menerjemahkan ke Bahasa Indonesia...";
                        if (listener != null) listener.onSubtitleLoading(activeLabel);
                    }
                }
            } catch (Exception ignored) {
                // Jangan fatal jika download source gagal! Lanjutkan pencarian fansub Indonesia!
            }

            final List<SubtitleCue> finalSrcCues = srcCues;
            if (finalSrcCues.isEmpty()) {
                unalignedExternalSource = true;
            }

            // Coba cari rilis subtitle Indonesia dari AnimeTosho (Tier 1)
            AnimeToshoClient.searchAsync(title, episode, movieContext, false, new AnimeToshoClient.SearchCallback() {
                @Override
                public void onSuccess(List<AnimeToshoClient.SubtitleSearchResult> results) {
                    if (loadId != currentLoadId) return;
                    if (!results.isEmpty()) {
                        tryAnimeToshoCandidate(results, 0, finalSrcCues, title, episode, sourceTrack, sourceLang, loadId, forceRefresh);
                    } else {
                        runOpenSubtitlesFallback(finalSrcCues, title, episode, sourceTrack.url, sourceLang, loadId, forceRefresh);
                    }
                }

                @Override
                public void onError(String error) {
                    runOpenSubtitlesFallback(finalSrcCues, title, episode, sourceTrack.url, sourceLang, loadId, forceRefresh);
                }
            });
        }).start();
    }

    static boolean isSaneDialogueSubtitle(List<SubtitleCue> cues, boolean isMovie) {
        if (cues == null || cues.isEmpty()) return false;
        return isMovie || cues.size() >= 12;
    }

    private void tryAnimeToshoCandidate(List<AnimeToshoClient.SubtitleSearchResult> results, int idx,
                                        List<SubtitleCue> finalSrcCues, String title, int episode,
                                        SubtitleTrack sourceTrack, String sourceLang, int loadId, boolean forceRefresh) {
        if (loadId != currentLoadId) return;
        int limit = Math.min(results.size(), 3);
        if (idx >= limit) {
            runOpenSubtitlesFallback(finalSrcCues, title, episode, sourceTrack.url, sourceLang, loadId, forceRefresh);
            return;
        }
        AnimeToshoClient.downloadAndParseAsync(results.get(idx).downloadUrl, new AnimeToshoClient.DownloadCallback() {
            @Override
            public void onSuccess(List<SubtitleCue> atCues) {
                if (loadId != currentLoadId) return;
                if (!isSaneDialogueSubtitle(atCues, movieContext)) {
                    tryAnimeToshoCandidate(results, idx + 1, finalSrcCues, title, episode, sourceTrack, sourceLang, loadId, forceRefresh);
                    return;
                }
                List<SubtitleCue> cleanedCues;
                boolean hasTimingRef = !finalSrcCues.isEmpty()
                        && ("en".equalsIgnoreCase(sourceLang) || "ja".equalsIgnoreCase(sourceLang));
                if (hasTimingRef) {
                    long offset = SubtitleMergeEngine.estimateOptimalOffset(finalSrcCues, atCues);
                    Map<Integer, String> translatedGaps = new HashMap<>();
                    if ("en".equalsIgnoreCase(sourceLang)) {
                        List<int[]> unmatched = SubtitleMergeEngine.findUnmatchedBuiltinIndices(finalSrcCues, atCues, offset);
                        if (!unmatched.isEmpty() && unmatched.size() <= 180) {
                            List<SubtitleCue> gapCues = new ArrayList<>();
                            List<Integer> gapIndices = new ArrayList<>();
                            for (int[] pair : unmatched) {
                                gapIndices.add(pair[0]);
                                gapCues.add(finalSrcCues.get(pair[0]));
                            }
                            List<String> trTexts = GtxTranslator.translateBatchSync(context, gapCues);
                            for (int g = 0; g < gapIndices.size(); g++) {
                                if (g < trTexts.size() && !trTexts.get(g).equals(gapCues.get(g).text)) {
                                    translatedGaps.put(gapIndices.get(g), trTexts.get(g));
                                }
                            }
                        }
                    }

                    SubtitleMergeEngine.MergeResult mr = SubtitleMergeEngine.merge(finalSrcCues, atCues, offset, translatedGaps);
                    if (!SubtitleMergeEngine.isMatchValid(mr, finalSrcCues.size(), atCues.size())) {
                        tryAnimeToshoCandidate(results, idx + 1, finalSrcCues, title, episode, sourceTrack, sourceLang, loadId, forceRefresh);
                        return;
                    }
                    cleanedCues = new ArrayList<>(mr.mergedCues.size());
                    for (SubtitleCue c : mr.mergedCues) {
                        cleanedCues.add(new SubtitleCue(c.startMs, c.endMs, SmartLexicon.applyUniversalLexicon(c.text)));
                    }
                } else {
                    cleanedCues = new ArrayList<>(atCues.size());
                    for (SubtitleCue c : atCues) {
                        cleanedCues.add(new SubtitleCue(c.startMs, c.endMs, SmartLexicon.applyUniversalLexicon(c.text)));
                    }
                }

                synchronized (SubtitleManager.this) {
                    if (loadId != currentLoadId) return;
                    setActiveCues(cleanedCues);
                    activeLabel = "Bahasa Indonesia [Fansub & Merge]";
                    activeLanguage = "id";
                    activeEngine = "smart_merge";
                    if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
                }
            }

            @Override
            public void onError(String error) {
                tryAnimeToshoCandidate(results, idx + 1, finalSrcCues, title, episode, sourceTrack, sourceLang, loadId, forceRefresh);
            }
        });
    }

    private void runOpenSubtitlesFallback(List<SubtitleCue> enCues, String title, int episode, String sourceUrl, String sourceLang, int loadId, boolean forceRefresh) {
        if (listener != null) listener.onSubtitleLoading("Mencari di OpenSubtitles...");
        OpenSubtitlesClient.searchAsync(title, episode, movieContext, "id", new OpenSubtitlesClient.SearchCallback() {
            @Override
            public void onSuccess(List<OpenSubtitlesClient.SubtitleSearchResult> results) {
                if (loadId != currentLoadId) return;
                if (!results.isEmpty()) {
                    tryOpenSubtitlesCandidate(results, 0, enCues, title, episode, sourceUrl, sourceLang, loadId, forceRefresh);
                } else {
                    runGtxFallback(enCues, sourceUrl, sourceLang, loadId, forceRefresh);
                }
            }

            @Override
            public void onError(String error) {
                runGtxFallback(enCues, sourceUrl, sourceLang, loadId, forceRefresh);
            }
        });
    }

    private void tryOpenSubtitlesCandidate(List<OpenSubtitlesClient.SubtitleSearchResult> results, int idx,
                                           List<SubtitleCue> enCues, String title, int episode,
                                           String sourceUrl, String sourceLang, int loadId, boolean forceRefresh) {
        if (loadId != currentLoadId) return;
        int limit = Math.min(results.size(), 3);
        if (idx >= limit) {
            runGtxFallback(enCues, sourceUrl, sourceLang, loadId, forceRefresh);
            return;
        }
        OpenSubtitlesClient.downloadAndParseAsync(results.get(idx).downloadUrl, new OpenSubtitlesClient.DownloadCallback() {
            @Override
            public void onSuccess(List<SubtitleCue> osCues) {
                if (loadId != currentLoadId) return;
                if (!isSaneDialogueSubtitle(osCues, movieContext)) {
                    tryOpenSubtitlesCandidate(results, idx + 1, enCues, title, episode, sourceUrl, sourceLang, loadId, forceRefresh);
                    return;
                }
                List<SubtitleCue> cleanedCues;
                boolean hasTimingRef = !enCues.isEmpty()
                        && ("en".equalsIgnoreCase(sourceLang) || "ja".equalsIgnoreCase(sourceLang));
                if (hasTimingRef) {
                    long offset = SubtitleMergeEngine.estimateOptimalOffset(enCues, osCues);
                    Map<Integer, String> translatedGaps = new HashMap<>();
                    if ("en".equalsIgnoreCase(sourceLang)) {
                        List<int[]> unmatched = SubtitleMergeEngine.findUnmatchedBuiltinIndices(enCues, osCues, offset);
                        if (!unmatched.isEmpty() && unmatched.size() <= 180) {
                            List<SubtitleCue> gapCues = new ArrayList<>();
                            List<Integer> gapIndices = new ArrayList<>();
                            for (int[] pair : unmatched) {
                                gapIndices.add(pair[0]);
                                gapCues.add(enCues.get(pair[0]));
                            }
                            List<String> trTexts = GtxTranslator.translateBatchSync(context, gapCues);
                            for (int g = 0; g < gapIndices.size(); g++) {
                                if (g < trTexts.size() && !trTexts.get(g).equals(gapCues.get(g).text)) {
                                    translatedGaps.put(gapIndices.get(g), trTexts.get(g));
                                }
                            }
                        }
                    }

                    SubtitleMergeEngine.MergeResult mr = SubtitleMergeEngine.merge(enCues, osCues, offset, translatedGaps);
                    if (!SubtitleMergeEngine.isMatchValid(mr, enCues.size(), osCues.size())) {
                        tryOpenSubtitlesCandidate(results, idx + 1, enCues, title, episode, sourceUrl, sourceLang, loadId, forceRefresh);
                        return;
                    }

                    List<SubtitleCue> pronounAdjusted = SmartLexicon.automateOpenSubtitlesPronouns(mr.mergedCues, "id", 2, 10.0);
                    cleanedCues = new ArrayList<>(pronounAdjusted.size());
                    for (SubtitleCue c : pronounAdjusted) {
                        cleanedCues.add(new SubtitleCue(c.startMs, c.endMs, SmartLexicon.applyUniversalLexicon(c.text)));
                    }
                } else {
                    List<SubtitleCue> pronounAdjusted = SmartLexicon.automateOpenSubtitlesPronouns(osCues, "id", 2, 10.0);
                    cleanedCues = new ArrayList<>(pronounAdjusted.size());
                    for (SubtitleCue c : pronounAdjusted) {
                        cleanedCues.add(new SubtitleCue(c.startMs, c.endMs, SmartLexicon.applyUniversalLexicon(c.text)));
                    }
                }

                synchronized (SubtitleManager.this) {
                    if (loadId != currentLoadId) return;
                    setActiveCues(cleanedCues);
                    activeLabel = "Bahasa Indonesia [OpenSubtitles & Merge]";
                    activeLanguage = "id";
                    activeEngine = "smart_merge";
                    if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
                }
            }

            @Override
            public void onError(String error) {
                tryOpenSubtitlesCandidate(results, idx + 1, enCues, title, episode, sourceUrl, sourceLang, loadId, forceRefresh);
            }
        });
    }

    private void runGtxFallback(List<SubtitleCue> enCues, String sourceUrl, int loadId, boolean forceRefresh) {
        runGtxFallback(enCues, sourceUrl, "en", loadId, forceRefresh);
    }

    private void runGtxFallback(List<SubtitleCue> enCues, String sourceUrl, String sourceLang, int loadId, boolean forceRefresh) {
        if (enCues.isEmpty()) {
            if (listener != null) listener.onSubtitleError("Subtitle Indonesia belum tersedia");
            return;
        }
        GtxTranslator.translateAsync(context, sourceUrl, enCues, null, sourceLang, forceRefresh, new GtxTranslator.TranslateCallback() {
            @Override
            public void onProgress(int progress, int total) {
                if (loadId != currentLoadId) return;
                int pct = total > 0 ? (progress * 100 / total) : 0;
                if (listener != null) listener.onSubtitleLoading("Menerjemahkan (" + pct + "%)...");
            }

            @Override
            public void onPartialSuccess(List<SubtitleCue> partialCues) {
                if (loadId != currentLoadId) return;
                synchronized (SubtitleManager.this) {
                    if (loadId != currentLoadId) return;
                    if ("id".equals(activeLanguage) && ("smart_merge".equals(activeEngine) || "ai".equals(activeEngine))) {
                        setActiveCues(partialCues);
                        activeLabel = "Bahasa Indonesia [Smart Lexicon]";
                        if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
                    }
                }
            }

            @Override
            public void onSuccess(List<SubtitleCue> translatedCues) {
                if (loadId != currentLoadId) return;
                synchronized (SubtitleManager.this) {
                    if (loadId != currentLoadId) return;
                    setActiveCues(translatedCues);
                    activeLabel = "Bahasa Indonesia [Smart Lexicon]";
                    activeLanguage = "id";
                    activeEngine = "smart_merge";
                    if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
                }
            }

            @Override
            public void onError(String error) {
                if (loadId != currentLoadId) return;
                synchronized (SubtitleManager.this) {
                    if (loadId != currentLoadId) return;
                    if (activeCues.isEmpty() && !enCues.isEmpty() && "en".equalsIgnoreCase(sourceLang)) {
                        setActiveCues(new ArrayList<>(enCues));
                        activeLabel = "English (Cadangan)";
                        activeLanguage = "en";
                        activeEngine = "raw";
                        if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
                    } else if (listener != null) {
                        listener.onSubtitleError("Gagal menerjemahkan subtitle: " + error);
                    }
                }
            }
        });
    }

    public void loadAiSubtitleFromTracks(List<SubtitleTrack> tracks, String title, int episode) {
        loadAiSubtitleFromTracks(tracks, title, episode, false);
    }

    public void loadAiOrMimicSubtitleFromTracks(List<SubtitleTrack> tracks, String title, int episode, boolean forceRefresh) {
        final SubtitleTrack sourceTrack = SubtitleTrack.findFallbackSourceTrack(tracks);
        if (sourceTrack == null) {
            if (isExternalFallbackEnabled()) {
                loadExternalSoftSubWithAi(title, episode, forceRefresh);
                return;
            }
            synchronized (this) {
                ++currentLoadId;
                clearCues();
            }
            if (listener != null) listener.onSubtitleError("Tidak ada subtitle bawaan untuk AI Fansub");
            return;
        }

        final String sourceLang = (sourceTrack.lang != null && !sourceTrack.lang.isEmpty())
                ? sourceTrack.lang : "en";
        final int loadId = ++currentLoadId;
        synchronized (this) {
            activeLanguage = "id";
            activeEngine = "ai";
            clearCues();
        }

        final String apiKey = AiSubtitleService.getKey(context);
        final boolean hasByokKey = apiKey != null && !apiKey.trim().isEmpty();
        final String activeCustomPrompt = AiSubtitleService.getCustomPrompt(context);
        if (listener != null) listener.onSubtitleLoading("Menyiapkan sumber subtitle...");

        new Thread(() -> {
            try {
                List<SubtitleCue> srcCues = fetchCuesFromUrl(sourceTrack.url, sourceTrack.referer);
                if (loadId != currentLoadId) return;
                if (srcCues == null || srcCues.isEmpty()) {
                    if (listener != null) listener.onSubtitleError("Gagal mengambil teks subtitle sumber");
                    return;
                }
                startAiPipelineFromSourceCues(srcCues, sourceTrack.url, sourceLang, hasByokKey, activeCustomPrompt, forceRefresh, loadId);
            } catch (Exception e) {
                if (loadId == currentLoadId && listener != null) {
                    listener.onSubtitleError("Gagal mengunduh subtitle sumber: " + e.getMessage());
                }
            }
        }).start();
    }

    private void startAiPipelineFromSourceCues(List<SubtitleCue> srcCues, String sourceUrl, String sourceLang, boolean hasByokKey,
                                               String activeCustomPrompt, boolean forceRefresh, int loadId) {
        if (hasByokKey && !forceRefresh && AiSubtitleService.hasInstantAiCache(context, sourceUrl, null, activeCustomPrompt)) {
            runInstantAiTlc(srcCues, null, null, sourceUrl, forceRefresh, loadId, false);
            return;
        }

        final List<String> episodeGlossary = "en".equalsIgnoreCase(sourceLang)
                ? SmartLexicon.extractCandidateTerms(srcCues, 40)
                : new ArrayList<>();
        if (listener != null) listener.onSubtitleLoading("Instant AI (GTX+ 0%)...");
        GtxTranslator.translateAsync(context, sourceUrl, srcCues, episodeGlossary, sourceLang, forceRefresh, new GtxTranslator.TranslateCallback() {
            @Override
            public void onProgress(int progress, int total) {
                if (loadId != currentLoadId) return;
                int pct = total > 0 ? (progress * 100 / total) : 0;
                if (listener != null) listener.onSubtitleLoading("Instant AI (GTX+ " + pct + "%)...");
            }

            @Override
            public void onPartialSuccess(List<SubtitleCue> partialCues) {
                if (loadId != currentLoadId) return;
                synchronized (SubtitleManager.this) {
                    if (loadId != currentLoadId || !"ai".equals(activeEngine)) return;
                    setActiveCues(partialCues);
                    activeLabel = "Bahasa Indonesia [Instant GTX+]";
                    if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
                }
            }

            @Override
            public void onSuccess(List<SubtitleCue> gtxCues) {
                if (loadId != currentLoadId) return;
                synchronized (SubtitleManager.this) {
                    if (loadId != currentLoadId || !"ai".equals(activeEngine)) return;
                    setActiveCues(gtxCues);
                    activeLabel = "Bahasa Indonesia [Instant GTX+]";
                    activeLanguage = "id";
                    activeEngine = "ai";
                    if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
                }

                if (hasByokKey) {
                    if (listener != null && context != null) {
                        listener.onSubtitleStatusToast(context.getString(R.string.player_sub_toast_instant_ai_start));
                    }
                    runInstantAiTlc(srcCues, gtxCues, episodeGlossary, sourceUrl, forceRefresh, loadId, true);
                } else {
                    loadMimicSubtitle(srcCues, sourceUrl, forceRefresh, loadId, true);
                }
            }

            @Override
            public void onError(String error) {
                if (loadId != currentLoadId) return;
                if (hasByokKey) {
                    loadAiSubtitle(srcCues, sourceUrl, forceRefresh, loadId);
                } else {
                    loadMimicSubtitle(srcCues, sourceUrl, forceRefresh, loadId, false);
                }
            }
        });
    }

    /** Memuat soft-sub English online (OpenSubtitles / AnimeTosho / Kitsunekko EN) ke mode EN mentah. */
    public void loadEnglishOnlineFallback(String title, int episode) {
        final int loadId = ++currentLoadId;
        synchronized (this) {
            activeLanguage = "en";
            activeEngine = "raw";
            clearCues();
            unalignedExternalSource = true;
        }
        if (listener != null) listener.onSubtitleLoading("Mencari soft-sub English...");
        resolveExternalSourceCues(title, episode, movieContext, false, (enCues, sourceLabel, sourceUrl, lang) -> {
            if (loadId != currentLoadId) return;
            if (enCues == null || enCues.isEmpty()) {
                if (listener != null) listener.onSubtitleError("Soft-sub English tidak ditemukan online");
                return;
            }
            synchronized (SubtitleManager.this) {
                if (loadId != currentLoadId) return;
                sourceEnglishCues = enCues;
                setActiveCues(enCues);
                activeLabel = sourceLabel;
                activeLanguage = "en";
                activeEngine = "raw";
                if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
            }
        });
    }

    private void loadExternalSoftSubToIndonesian(String title, int episode, boolean forceRefresh) {
        final int loadId = ++currentLoadId;
        synchronized (this) {
            activeLanguage = "id";
            activeEngine = "smart_merge";
            clearCues();
            unalignedExternalSource = true;
        }
        if (listener != null) listener.onSubtitleLoading("Mencari subtitle online (AnimeTosho/OpenSubtitles/Kitsunekko)...");
        AnimeToshoClient.searchAsync(title, episode, movieContext, false, new AnimeToshoClient.SearchCallback() {
            @Override
            public void onSuccess(List<AnimeToshoClient.SubtitleSearchResult> idRes) {
                if (loadId != currentLoadId) return;
                if (idRes != null && !idRes.isEmpty()) {
                    AnimeToshoClient.downloadAndParseAsync(idRes.get(0).downloadUrl, new AnimeToshoClient.DownloadCallback() {
                        @Override
                        public void onSuccess(List<SubtitleCue> cues) {
                            if (loadId != currentLoadId) return;
                            if (!isSaneDialogueSubtitle(cues, movieContext)) {
                                fallbackOnlineIdOpenSubtitles(title, episode, loadId, forceRefresh);
                                return;
                            }
                            synchronized (SubtitleManager.this) {
                                if (loadId != currentLoadId) return;
                                setActiveCues(cues);
                                activeLabel = "Bahasa Indonesia [AnimeTosho]";
                                activeLanguage = "id";
                                activeEngine = "smart_merge";
                                if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
                            }
                        }

                        @Override
                        public void onError(String err) {
                            fallbackOnlineIdOpenSubtitles(title, episode, loadId, forceRefresh);
                        }
                    });
                } else {
                    fallbackOnlineIdOpenSubtitles(title, episode, loadId, forceRefresh);
                }
            }

            @Override
            public void onError(String error) {
                fallbackOnlineIdOpenSubtitles(title, episode, loadId, forceRefresh);
            }
        });
    }

    private void fallbackOnlineIdOpenSubtitles(String title, int episode, int loadId, boolean forceRefresh) {
        if (loadId != currentLoadId) return;
        OpenSubtitlesClient.searchAsync(title, episode, movieContext, "id", new OpenSubtitlesClient.SearchCallback() {
            @Override
            public void onSuccess(List<OpenSubtitlesClient.SubtitleSearchResult> osId) {
                if (loadId != currentLoadId) return;
                if (osId != null && !osId.isEmpty()) {
                    OpenSubtitlesClient.downloadAndParseAsync(osId.get(0).downloadUrl, new OpenSubtitlesClient.DownloadCallback() {
                        @Override
                        public void onSuccess(List<SubtitleCue> cues) {
                            if (loadId != currentLoadId) return;
                            if (!isSaneDialogueSubtitle(cues, movieContext)) {
                                resolveOnlineSourceThenGtx(title, episode, loadId, forceRefresh);
                                return;
                            }
                            synchronized (SubtitleManager.this) {
                                if (loadId != currentLoadId) return;
                                setActiveCues(cues);
                                activeLabel = "Bahasa Indonesia [OpenSubtitles]";
                                activeLanguage = "id";
                                activeEngine = "smart_merge";
                                if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
                            }
                        }

                        @Override
                        public void onError(String err) {
                            resolveOnlineSourceThenGtx(title, episode, loadId, forceRefresh);
                        }
                    });
                } else {
                    resolveOnlineSourceThenGtx(title, episode, loadId, forceRefresh);
                }
            }

            @Override
            public void onError(String err) {
                resolveOnlineSourceThenGtx(title, episode, loadId, forceRefresh);
            }
        });
    }

    private void resolveOnlineSourceThenGtx(String title, int episode, int loadId, boolean forceRefresh) {
        if (loadId != currentLoadId) return;
        resolveExternalSourceCues(title, episode, movieContext, rawFallbackContext, (srcCues, sourceLabel, sourceUrl, resolvedLang) -> {
            if (loadId != currentLoadId) return;
            if (srcCues == null || srcCues.isEmpty()) {
                if (listener != null) listener.onSubtitleLoading("Tidak ada subtitle bawaan");
                return;
            }
            if ("en".equalsIgnoreCase(resolvedLang)) {
                synchronized (SubtitleManager.this) {
                    sourceEnglishCues = srcCues;
                }
            }
            runGtxFallback(srcCues, sourceUrl, resolvedLang, loadId, forceRefresh);
        });
    }

    private void loadExternalSoftSubWithAi(String title, int episode, boolean forceRefresh) {
        final int loadId = ++currentLoadId;
        synchronized (this) {
            activeLanguage = "id";
            activeEngine = "ai";
            clearCues();
            unalignedExternalSource = true;
        }
        final String apiKey = AiSubtitleService.getKey(context);
        final boolean hasByokKey = apiKey != null && !apiKey.trim().isEmpty();
        final String activeCustomPrompt = AiSubtitleService.getCustomPrompt(context);
        if (listener != null) listener.onSubtitleLoading("Mencari soft-sub online untuk AI...");
        resolveExternalSourceCues(title, episode, movieContext, rawFallbackContext, (srcCues, sourceLabel, sourceUrl, resolvedLang) -> {
            if (loadId != currentLoadId) return;
            if (srcCues == null || srcCues.isEmpty()) {
                if (listener != null) listener.onSubtitleError("Tidak ada subtitle bawaan atau online untuk AI Fansub");
                return;
            }
            startAiPipelineFromSourceCues(srcCues, sourceUrl, resolvedLang, hasByokKey, activeCustomPrompt, forceRefresh, loadId);
        });
    }

    private interface ExternalSubCallback {
        void onResult(List<SubtitleCue> cues, String label, String syntheticUrl, String lang);
    }

    private void resolveExternalSourceCues(String title, int episode, boolean isMovie, boolean includeJapanese, ExternalSubCallback cb) {
        String safeKey = "ext_src://" + (isMovie ? "movie/" : "series/") + (title != null ? title.toLowerCase(java.util.Locale.US).trim() : "") + "/" + episode;
        OpenSubtitlesClient.searchAsync(title, episode, isMovie, "en", new OpenSubtitlesClient.SearchCallback() {
            @Override
            public void onSuccess(List<OpenSubtitlesClient.SubtitleSearchResult> osRes) {
                if (osRes != null && !osRes.isEmpty()) {
                    OpenSubtitlesClient.downloadAndParseAsync(osRes.get(0).downloadUrl, new OpenSubtitlesClient.DownloadCallback() {
                        @Override
                        public void onSuccess(List<SubtitleCue> cues) {
                            cb.onResult(cues, "English [OpenSubtitles]", safeKey, "en");
                        }

                        @Override
                        public void onError(String err) {
                            tryAnimeToshoEnglish(title, episode, isMovie, includeJapanese, safeKey, cb);
                        }
                    });
                } else {
                    tryAnimeToshoEnglish(title, episode, isMovie, includeJapanese, safeKey, cb);
                }
            }

            @Override
            public void onError(String error) {
                tryAnimeToshoEnglish(title, episode, isMovie, includeJapanese, safeKey, cb);
            }
        });
    }

    private void tryAnimeToshoEnglish(String title, int episode, boolean isMovie, boolean includeJapanese, String safeKey, ExternalSubCallback cb) {
        AnimeToshoClient.searchAsync(title, episode, isMovie, true, new AnimeToshoClient.SearchCallback() {
            @Override
            public void onSuccess(List<AnimeToshoClient.SubtitleSearchResult> atRes) {
                if (atRes != null && !atRes.isEmpty()) {
                    AnimeToshoClient.downloadAndParseAsync(atRes.get(0).downloadUrl, new AnimeToshoClient.DownloadCallback() {
                        @Override
                        public void onSuccess(List<SubtitleCue> cues) {
                            cb.onResult(cues, "English [AnimeTosho]", safeKey, "en");
                        }

                        @Override
                        public void onError(String err) {
                            tryKitsunekkoFallback(title, episode, includeJapanese, safeKey, cb);
                        }
                    });
                } else {
                    tryKitsunekkoFallback(title, episode, includeJapanese, safeKey, cb);
                }
            }

            @Override
            public void onError(String error) {
                tryKitsunekkoFallback(title, episode, includeJapanese, safeKey, cb);
            }
        });
    }

    private void tryKitsunekkoFallback(String title, int episode, boolean includeJapanese, String safeKey, ExternalSubCallback cb) {
        KitsunekkoClient.searchAsync(title, episode, includeJapanese, new KitsunekkoClient.SearchCallback() {
            @Override
            public void onSuccess(List<KitsunekkoClient.SubtitleSearchResult> kRes) {
                if (kRes != null && !kRes.isEmpty()) {
                    KitsunekkoClient.SubtitleSearchResult pick = kRes.get(0);
                    String lang = (pick.lang != null && !pick.lang.isEmpty()) ? pick.lang : "en";
                    String lbl = ("ja".equals(lang) ? "Japanese" : "English") + " [Kitsunekko]";
                    KitsunekkoClient.downloadAndParseAsync(pick.downloadUrl, episode, new KitsunekkoClient.DownloadCallback() {
                        @Override
                        public void onSuccess(List<SubtitleCue> cues) {
                            cb.onResult(cues, lbl, safeKey + "_" + lang, lang);
                        }

                        @Override
                        public void onError(String error) {
                            cb.onResult(null, "", safeKey, "en");
                        }
                    });
                } else {
                    cb.onResult(null, "", safeKey, "en");
                }
            }

            @Override
            public void onError(String error) {
                cb.onResult(null, "", safeKey, "en");
            }
        });
    }

    private void runInstantAiTlc(List<SubtitleCue> enCues,
                                 List<SubtitleCue> gtxDraftCues,
                                 List<String> episodeGlossary,
                                 String sourceUrl,
                                 boolean forceRefresh,
                                 int loadId,
                                 boolean keepDraftOnError) {
        String apiKey = AiSubtitleService.getKey(context);
        if (apiKey.isEmpty()) return;

        AiSubtitleService.Provider prov = AiSubtitleService.getActiveProvider(context);
        String model = AiSubtitleService.getEffectiveModel(context, prov);
        String customPrompt = AiSubtitleService.getCustomPrompt(context);

        AiSubtitleService aiService = new AiSubtitleService();
        if (keepDraftOnError && listener != null) {
            listener.onSubtitleLoading("Menyempurnakan AI (0%)...");
        }
        aiService.refineWithTlcAsync(context, sourceUrl, enCues, gtxDraftCues, episodeGlossary, customPrompt, model, apiKey, forceRefresh, () -> loadId != currentLoadId, new AiSubtitleService.TranslateCuesCallback() {
            @Override
            public void onProgress(int progress, int total) {
                if (loadId != currentLoadId) return;
                int pct = total > 0 ? (progress * 100 / total) : 0;
                if (listener != null) {
                    listener.onSubtitleLoading("Menyempurnakan AI (" + pct + "%)...");
                }
            }

            @Override
            public void onPartialSuccess(List<SubtitleCue> partialCues, int refinedCount) {
                if (loadId != currentLoadId) return;
                synchronized (SubtitleManager.this) {
                    if (loadId != currentLoadId || !"ai".equals(activeEngine)) return;
                    setActiveCues(partialCues);
                }
            }

            @Override
            public void onSuccess(List<SubtitleCue> finalCues) {
                if (loadId != currentLoadId) return;
                synchronized (SubtitleManager.this) {
                    if (loadId != currentLoadId) return;
                    setActiveCues(finalCues);
                    activeLabel = "Instant AI Sub Indo [" + model + "]";
                    activeLanguage = "id";
                    activeEngine = "ai";
                    if (listener != null) {
                        listener.onSubtitleLoaded(activeLabel, activeCues.size());
                        if (keepDraftOnError && context != null) {
                            listener.onSubtitleStatusToast(context.getString(R.string.player_sub_toast_instant_ai_done));
                        }
                    }
                }
            }

            @Override
            public void onError(String error) {
                if (loadId != currentLoadId) return;
                synchronized (SubtitleManager.this) {
                    if (loadId != currentLoadId) return;
                    if (keepDraftOnError && gtxDraftCues != null && !gtxDraftCues.isEmpty()) {
                        activeLabel = "Instant AI Sub Indo [GTX+]";
                        if (listener != null) {
                            listener.onSubtitleLoaded(activeLabel, activeCues.size());
                            if (context != null) {
                                listener.onSubtitleStatusToast(context.getString(R.string.player_sub_toast_instant_ai_fallback));
                            }
                        }
                    } else if (listener != null) {
                        listener.onSubtitleError("AI Fansub error: " + error);
                    }
                }
            }
        });
    }

    public void loadMimicSubtitle(List<SubtitleCue> enCues, String sourceUrl, boolean forceRefresh, int loadId) {
        loadMimicSubtitle(enCues, sourceUrl, forceRefresh, loadId, false);
    }

    private void loadMimicSubtitle(List<SubtitleCue> enCues, String sourceUrl, boolean forceRefresh, int loadId, boolean keepGtxOnError) {
        if (listener != null) {
            listener.onSubtitleLoading(keepGtxOnError
                    ? "Menyempurnakan AI Mimic (0%)..."
                    : "Menerjemahkan AI Mimic (GPT-4.1)...");
        }

        DeepTranslateClient.translateAsync(context, sourceUrl, enCues, forceRefresh, () -> loadId != currentLoadId, new DeepTranslateClient.Callback() {
            @Override
            public void onProgress(int progress, int total) {
                if (loadId != currentLoadId) return;
                int pct = total > 0 ? (progress * 100 / total) : 0;
                if (listener != null) {
                    listener.onSubtitleLoading((keepGtxOnError
                            ? "Menyempurnakan AI Mimic ("
                            : "Menerjemahkan AI Mimic (") + pct + "%)...");
                }
            }

            @Override
            public void onSuccess(List<SubtitleCue> translatedCues) {
                if (loadId != currentLoadId) return;
                synchronized (SubtitleManager.this) {
                    if (loadId != currentLoadId) return;
                    setActiveCues(translatedCues);
                    activeLabel = "Bahasa Indonesia [AI Mimic · GPT-4.1]";
                    activeLanguage = "id";
                    activeEngine = "ai";
                    if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
                }
            }

            @Override
            public void onError(String error) {
                if (loadId != currentLoadId) return;
                if (keepGtxOnError) {
                    synchronized (SubtitleManager.this) {
                        if (loadId != currentLoadId) return;
                        activeLabel = "Bahasa Indonesia [Instant GTX+]";
                        if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
                    }
                    return;
                }
                // Failover otomatis ke Google GTX bila AI Mimic gagal/error dan GTX belum aktif
                if (listener != null) listener.onSubtitleLoading("AI Mimic terkendala, beralih ke Smart Translator...");
                runGtxFallback(enCues, sourceUrl, loadId, forceRefresh);
            }
        });
    }

    public void loadAiSubtitleFromTracks(List<SubtitleTrack> tracks, String title, int episode, boolean forceRefresh) {
        if (tracks == null || tracks.isEmpty()) {
            synchronized (this) {
                ++currentLoadId;
                clearCues();
            }
            if (listener != null) listener.onSubtitleError("Tidak ada subtitle bawaan untuk AI Fansub");
            return;
        }

        final SubtitleTrack sourceEn = SubtitleTrack.findEnglishTrack(tracks);
        if (sourceEn == null) {
            synchronized (this) {
                ++currentLoadId;
                clearCues();
            }
            if (listener != null) listener.onSubtitleError("Tidak ada subtitle bawaan untuk AI Fansub");
            return;
        }
        final int loadId = ++currentLoadId;
        synchronized (this) {
            activeLanguage = "id";
            activeEngine = "ai";
            clearCues();
        }

        if (listener != null) listener.onSubtitleLoading("Menyiapkan sumber subtitle English...");

        new Thread(() -> {
            try {
                List<SubtitleCue> enCues = fetchCuesFromUrl(sourceEn.url, sourceEn.referer);
                if (loadId != currentLoadId) return;
                if (enCues == null || enCues.isEmpty()) {
                    if (listener != null) listener.onSubtitleError("Gagal mengambil teks subtitle sumber");
                    return;
                }
                loadAiSubtitle(enCues, sourceEn.url, forceRefresh, loadId);
            } catch (Exception e) {
                if (loadId == currentLoadId && listener != null) {
                    listener.onSubtitleError("Gagal mengunduh subtitle sumber: " + e.getMessage());
                }
            }
        }).start();
    }

    public void loadAiSubtitle(List<SubtitleCue> enCues, String sourceUrl, boolean forceRefresh) {
        final int loadId = ++currentLoadId;
        loadAiSubtitle(enCues, sourceUrl, forceRefresh, loadId);
    }

    public void loadAiSubtitle(List<SubtitleCue> enCues, String sourceUrl, boolean forceRefresh, int loadId) {
        String apiKey = AiSubtitleService.getKey(context);
        if (apiKey.isEmpty()) {
            if (listener != null) listener.onSubtitleError("Kunci API LLM belum diatur");
            return;
        }

        AiSubtitleService.Provider prov = AiSubtitleService.getActiveProvider(context);
        String model = AiSubtitleService.getEffectiveModel(context, prov);
        String customPrompt = AiSubtitleService.getCustomPrompt(context);

        AiSubtitleService aiService = new AiSubtitleService();
        aiService.translateCuesAsync(context, sourceUrl, enCues, customPrompt, model, apiKey, forceRefresh, () -> loadId != currentLoadId, new AiSubtitleService.TranslateCuesCallback() {
            @Override
            public void onProgress(int progress, int total) {
                if (loadId != currentLoadId) return;
                int pct = total > 0 ? (progress * 100 / total) : 0;
                if (listener != null) listener.onSubtitleLoading("Menerjemahkan AI (" + pct + "%)...");
            }

            @Override
            public void onSuccess(List<SubtitleCue> translatedCues) {
                if (loadId != currentLoadId) return;
                synchronized (SubtitleManager.this) {
                    if (loadId != currentLoadId) return;
                    setActiveCues(translatedCues);
                    activeLabel = "Bahasa Indonesia [AI Fansub · " + model + "]";
                    activeLanguage = "id";
                    activeEngine = "ai";
                    if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
                }
            }

            @Override
            public void onError(String error) {
                if (loadId != currentLoadId) return;
                if (listener != null) listener.onSubtitleError("AI Fansub error: " + error);
            }
        });
    }

    public void loadRawTrack(String url, String label, String lang) {
        loadRawTrack(url, label, lang, "");
    }

    public void loadRawTrack(String url, String label, String lang, String referer) {
        final String normalizedLang = (lang != null && "in".equalsIgnoreCase(lang.trim()))
                ? "id"
                : (lang != null ? lang : "en");
        final int loadId = ++currentLoadId;
        synchronized (this) {
            activeLanguage = normalizedLang;
            activeEngine = "raw";
            clearCues();
        }
        if (listener != null) listener.onSubtitleLoading("Memuat track: " + label);

        new Thread(() -> {
            try {
                List<SubtitleCue> cues = fetchCuesFromUrl(url, referer);
                if (loadId != currentLoadId) return;

                String lowerLang = normalizedLang.toLowerCase(java.util.Locale.US);
                if (lowerLang.contains("id") || lowerLang.contains("ind")) {
                    List<SubtitleCue> lexCues = new ArrayList<>(cues.size());
                    for (SubtitleCue c : cues) {
                        lexCues.add(new SubtitleCue(c.startMs, c.endMs, SmartLexicon.applyUniversalLexicon(c.text)));
                    }
                    cues = lexCues;
                }

                synchronized (SubtitleManager.this) {
                    if (loadId != currentLoadId) return;
                    setActiveCues(cues);
                    activeLabel = label;
                    activeLanguage = normalizedLang;
                    activeEngine = "raw";
                    if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
                }
            } catch (Exception e) {
                if (loadId == currentLoadId && listener != null) {
                    listener.onSubtitleError("Gagal memuat track: " + e.getMessage());
                }
            }
        }).start();
    }

    public void setCustomCues(List<SubtitleCue> cues, String label) {
        setCustomCues(cues, label, "custom", "custom");
    }

    public void setCustomCues(List<SubtitleCue> cues, String label, String lang, String engine) {
        synchronized (this) {
            ++currentLoadId;
            activeLanguage = (lang != null && !lang.isEmpty()) ? lang : "custom";
            activeEngine = (engine != null && !engine.isEmpty()) ? engine : "custom";
            clearCues();

            List<SubtitleCue> target = cues != null ? cues : new ArrayList<>();
            if ("id".equalsIgnoreCase(activeLanguage)
                    || (label != null && label.toLowerCase().contains("indo"))) {
                List<SubtitleCue> lexCues = new ArrayList<>(target.size());
                for (SubtitleCue c : target) {
                    lexCues.add(new SubtitleCue(c.startMs, c.endMs, SmartLexicon.applyUniversalLexicon(c.text)));
                }
                target = lexCues;
            }
            setActiveCues(target);
            activeLabel = label;
            subEnabled = true;
            if (listener != null) listener.onSubtitleLoaded(activeLabel, activeCues.size());
        }
    }

    public static List<SubtitleCue> fetchCuesFromUrl(String url) throws Exception {
        return fetchCuesFromUrl(url, "");
    }

    public static List<SubtitleCue> fetchCuesFromUrl(String url, String preferredReferer) throws Exception {
        OkHttpClient client = HttpClientProvider.getClient().newBuilder()
                .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                .build();

        // Rantai referer anti-403 ringkas (maks 4 kandidat paling efektif)
        List<String> refererCandidates = new ArrayList<>();
        if (preferredReferer != null && !preferredReferer.isEmpty()) {
            refererCandidates.add(preferredReferer);
        }
        // Coba gunakan host URL itu sendiri sebagai referer/origin
        try {
            okhttp3.HttpUrl u = okhttp3.HttpUrl.parse(url);
            if (u != null) {
                String scheme = u.scheme();
                String host = u.host();
                if (scheme != null && host != null) {
                    String base = scheme + "://" + host + "/";
                    if (!refererCandidates.contains(base)) {
                        refererCandidates.add(base);
                    }
                }
            }
        } catch (Exception ignored) {}

        if (!refererCandidates.contains("https://megaplay.buzz/")) {
            refererCandidates.add("https://megaplay.buzz/");
        }
        if (!refererCandidates.contains("")) {
            refererCandidates.add(""); // direct request tanpa referer
        }

        Exception lastErr = null;
        for (String ref : refererCandidates) {
            try {
                Request.Builder reqB = new Request.Builder().url(url);
                reqB.header("User-Agent", HttpClientProvider.USER_AGENT);
                reqB.header("Accept", "text/vtt,text/plain,application/x-subrip,*/*;q=0.8");
                reqB.header("Accept-Language", "en-US,en;q=0.9,id;q=0.8");
                reqB.header("Connection", "keep-alive");
                reqB.header("Sec-Fetch-Dest", "empty");
                reqB.header("Sec-Fetch-Mode", "cors");
                reqB.header("Sec-Fetch-Site", "cross-site");

                if (!ref.isEmpty()) {
                    reqB.header("Referer", ref);
                    String origin = ref.endsWith("/") ? ref.substring(0, ref.length() - 1) : ref;
                    reqB.header("Origin", origin);
                } else {
                    reqB.header("Sec-Fetch-Site", "none");
                }

                try (Response resp = client.newCall(reqB.build()).execute()) {
                    if (resp.isSuccessful() && resp.body() != null) {
                        String content = resp.body().string();
                        List<SubtitleCue> cues = SubtitleParser.parse(content);
                        if (cues != null && !cues.isEmpty()) {
                            return cues;
                        }
                    } else if (resp.code() == 403 || resp.code() == 401) {
                        lastErr = new Exception("HTTP " + resp.code());
                        continue;
                    } else {
                        lastErr = new Exception("HTTP " + resp.code());
                    }
                }
            } catch (Exception e) {
                lastErr = e;
            }
        }

        throw (lastErr != null ? lastErr : new Exception("Gagal mengunduh subtitle"));
    }
}
