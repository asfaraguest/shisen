package id.shisen.app.data.service;

import android.content.Context;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import id.shisen.app.data.cache.FeedCache;
import id.shisen.app.data.model.Anime;
import id.shisen.app.data.model.Episode;
import id.shisen.app.data.model.StreamSource;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Klien Tokuplay (Blogger Atom-JSON + OpenSSL Salted__ AES-256-CBC + dash.tokuplay.xyz)
 * untuk mode Tokusatsu Sub Indo tanpa login.
 */
public class TokuplayClient {

    private static final String BOOTSTRAP_URL =
            "https://apktokuplay.blogspot.com/feeds/pages/default/5616619117030678885?alt=json";
    private static final String DEFAULT_HOST = "https://apktokuplaye.blogspot.com";
    private static final String DASH_STREAM_BASE = "https://dash.tokuplay.xyz/stream/";
    private static final String BLOB_STORAGE_BASE = "https://blob.tokuplay.xyz/f/";
    private static final String PASSPHRASE = "com.androidku.tokuplay";
    private static final String STREAM_REFERER = "https://tokuplay.xyz/";
    private static final String STREAM_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/149.0.0.0 Safari/537.36";

    private static final int PAGE_SIZE = 150;
    private static final long MEMORY_TTL_MS = 10L * 60L * 1000L;
    private static final long CONFIG_TTL_MS = 60L * 60L * 1000L;

    public static final List<String> DEFAULT_CATEGORIES = Collections.unmodifiableList(Arrays.asList(
            "Semua", "Ongoing", "Kamen Rider", "Super Sentai", "Ultraman",
            "Project RED", "Power Rangers", "Toku Lain"
    ));

    private static final Pattern POST_ID_PATTERN = Pattern.compile("post-(\\d+)$");
    private static final Pattern POST_BODY_PATTERN = Pattern.compile(
            "class=['\"]post-body[^'\"]*['\"][^>]*>(.*?)</div>", Pattern.DOTALL);

    private static volatile String activeHost = DEFAULT_HOST;
    private static volatile long hostResolvedAtMs = 0L;
    private static volatile List<String> cachedCategories = null;
    private static volatile long categoriesResolvedAtMs = 0L;
    private static volatile OkHttpClient fastClient;

    private static final String FULL_INDEX_CACHE_KEY = "tokuplay_full_index";
    private static final Object FULL_INDEX_LOCK = new Object();

    private static final Map<String, TimedFeed> FEED_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, TimedEpisodes> EPISODE_CACHE = new ConcurrentHashMap<>();

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Throwable t);
    }

    private static class TimedFeed {
        final List<Anime> items;
        final long timestamp;

        TimedFeed(List<Anime> items) {
            this.items = items;
            this.timestamp = System.currentTimeMillis();
        }

        boolean isFresh() {
            return (System.currentTimeMillis() - timestamp) < MEMORY_TTL_MS;
        }
    }

    private static class TimedEpisodes {
        final List<Episode> episodes;
        final long timestamp;

        TimedEpisodes(List<Episode> episodes) {
            this.episodes = episodes;
            this.timestamp = System.currentTimeMillis();
        }

        boolean isFresh() {
            return (System.currentTimeMillis() - timestamp) < MEMORY_TTL_MS;
        }
    }

    private static OkHttpClient getFastClient() {
        if (fastClient == null) {
            synchronized (TokuplayClient.class) {
                if (fastClient == null) {
                    fastClient = HttpClientProvider.getClient().newBuilder()
                            .connectTimeout(10, TimeUnit.SECONDS)
                            .readTimeout(15, TimeUnit.SECONDS)
                            .writeTimeout(10, TimeUnit.SECONDS)
                            .build();
                }
            }
        }
        return fastClient;
    }

    /** Dekripsi string Opener Tokuplay (OpenSSL Salted__ AES-256-CBC, MD5 EVP_BytesToKey). */
    public static String decryptOpener(String cipherText) throws Exception {
        if (cipherText == null || cipherText.length() < 12) {
            throw new IllegalArgumentException("Cipher Tokusatsu tidak valid");
        }
        String normalized = cipherText.startsWith("U2FsdGVkX1")
                ? cipherText
                : "U2FsdGVkX1" + cipherText.substring(3);
        byte[] raw = Base64.decode(normalized, Base64.DEFAULT);
        if (raw.length < 16 || !new String(raw, 0, 8, StandardCharsets.US_ASCII).equals("Salted__")) {
            throw new IllegalArgumentException("Header Salted__ tidak ditemukan");
        }

        byte[] salt = Arrays.copyOfRange(raw, 8, 16);
        byte[] encrypted = Arrays.copyOfRange(raw, 16, raw.length);
        byte[] passBytes = PASSPHRASE.getBytes(StandardCharsets.UTF_8);

        MessageDigest md5 = MessageDigest.getInstance("MD5");
        byte[] d1 = md5Concat(md5, null, passBytes, salt);
        byte[] d2 = md5Concat(md5, d1, passBytes, salt);
        byte[] d3 = md5Concat(md5, d2, passBytes, salt);

        byte[] key = new byte[32];
        System.arraycopy(d1, 0, key, 0, 16);
        System.arraycopy(d2, 0, key, 16, 16);

        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(d3));
        return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    }

    private static byte[] md5Concat(MessageDigest md5, byte[] prev, byte[] pass, byte[] salt) {
        md5.reset();
        if (prev != null) md5.update(prev);
        md5.update(pass);
        md5.update(salt);
        return md5.digest();
    }

    private static String ensureActiveHost() {
        long now = System.currentTimeMillis();
        if (now - hostResolvedAtMs < CONFIG_TTL_MS && activeHost != null && !activeHost.isEmpty()) {
            return activeHost;
        }
        try {
            String body = httpGet(BOOTSTRAP_URL, null);
            JSONObject root = new JSONObject(body);
            JSONObject entry = root.optJSONObject("entry");
            if (entry != null) {
                String contentEnc = entry.optJSONObject("content") != null
                        ? entry.optJSONObject("content").optString("$t", "") : "";
                if (!contentEnc.isEmpty()) {
                    JSONObject cfg = new JSONObject(decryptOpener(contentEnc.trim()));
                    String kecEnc = cfg.optString("kec", "");
                    if (!kecEnc.isEmpty()) {
                        String host = decryptOpener(kecEnc).trim();
                        if (host.startsWith("http")) {
                            activeHost = host.endsWith("/") ? host.substring(0, host.length() - 1) : host;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            // Fallback ke DEFAULT_HOST agar katalog tetap jalan jika bootstrap timeout
        }
        hostResolvedAtMs = now;
        return activeHost;
    }

    public static void getCategories(Context context, Callback<List<String>> callback) {
        if (callback == null) return;
        if (cachedCategories != null && (System.currentTimeMillis() - categoriesResolvedAtMs) < CONFIG_TTL_MS) {
            callback.onSuccess(new ArrayList<>(cachedCategories));
            return;
        }
        HttpClientProvider.execute(() -> {
            try {
                callback.onSuccess(getCategoriesSync());
            } catch (Throwable t) {
                callback.onSuccess(new ArrayList<>(DEFAULT_CATEGORIES));
            }
        });
    }

    public static List<String> getCategoriesSync() {
        if (cachedCategories != null && (System.currentTimeMillis() - categoriesResolvedAtMs) < CONFIG_TTL_MS) {
            return new ArrayList<>(cachedCategories);
        }
        try {
            String html = httpGet(ensureActiveHost() + "/p/db.html", null);
            Matcher m = POST_BODY_PATTERN.matcher(html);
            if (m.find()) {
                String jsonText = m.group(1).replaceAll("<[^>]+>", "").trim();
                JSONObject db = new JSONObject(jsonText);
                JSONArray cats = db.optJSONArray("cat");
                if (cats != null && cats.length() > 0) {
                    List<String> list = new ArrayList<>();
                    list.add("Semua");
                    list.add("Ongoing");
                    for (int i = 0; i < cats.length(); i++) {
                        JSONObject c = cats.optJSONObject(i);
                        if (c == null) continue;
                        String title = c.optString("title", "").trim();
                        if (title.isEmpty() || "Beranda".equalsIgnoreCase(title)
                                || "Channel TV".equalsIgnoreCase(title)) {
                            continue;
                        }
                        if (!list.contains(title)) {
                            list.add(title);
                        }
                    }
                    cachedCategories = list;
                    categoriesResolvedAtMs = System.currentTimeMillis();
                    return new ArrayList<>(list);
                }
            }
        } catch (Throwable ignored) {}
        return new ArrayList<>(DEFAULT_CATEGORIES);
    }

    public static void getCatalog(Context context, String category, int page, Callback<List<Anime>> callback) {
        if (callback == null) return;
        String catKey = normalizeCategoryKey(category);
        String cacheKey = "tokuplay_cat_" + catKey + "_p" + Math.max(1, page);

        TimedFeed mem = FEED_CACHE.get(cacheKey);
        if (mem != null && mem.isFresh()) {
            callback.onSuccess(new ArrayList<>(mem.items));
            return;
        }
        if (context != null) {
            FeedCache.CachePayload disk = FeedCache.getInstance(context).getImmediate(cacheKey);
            if (disk != null && !disk.items.isEmpty()) {
                FEED_CACHE.put(cacheKey, new TimedFeed(disk.items));
                callback.onSuccess(new ArrayList<>(disk.items));
                if (!FeedCache.isRevalidationNeeded(disk)) {
                    return;
                }
            }
        }

        HttpClientProvider.execute(() -> {
            try {
                List<Anime> list = getCatalogSync(context, category, page);
                callback.onSuccess(list);
            } catch (Throwable t) {
                callback.onError(t);
            }
        });
    }

    public static List<Anime> getCatalogSync(Context context, String category, int page) throws IOException {
        int safePage = Math.max(1, page);
        int startIndex = (safePage - 1) * PAGE_SIZE + 1;
        String cat = category != null ? category.trim() : "";
        String host = ensureActiveHost();
        String url;
        if (cat.isEmpty() || "Semua".equalsIgnoreCase(cat) || "Beranda".equalsIgnoreCase(cat)) {
            url = host + "/feeds/posts/default?start-index=" + startIndex + "&max-results=" + PAGE_SIZE + "&alt=json";
        } else {
            String encoded = URLEncoder.encode(cat, "UTF-8").replace("+", "%20");
            url = host + "/feeds/posts/default/-/" + encoded + "?start-index=" + startIndex + "&max-results=" + PAGE_SIZE + "&alt=json";
        }

        String body = httpGet(url, null);
        List<Anime> items = parseFeedEntries(context, body);
        String cacheKey = "tokuplay_cat_" + normalizeCategoryKey(category) + "_p" + safePage;
        FEED_CACHE.put(cacheKey, new TimedFeed(items));
        if (context != null && !items.isEmpty()) {
            FeedCache.getInstance(context).put(cacheKey, items, items.size() >= PAGE_SIZE, items.size());
        }
        return items;
    }

    /** Memfilter daftar katalog Tokusatsu berdasarkan format ("ALL", "TV", "MOVIE", "SPECIAL"). */
    public static List<Anime> filterByFormat(List<Anime> items, String format) {
        if (items == null) return new ArrayList<>();
        if (format == null || format.trim().isEmpty() || "ALL".equalsIgnoreCase(format.trim())
                || "Semua".equalsIgnoreCase(format.trim())) {
            return items;
        }
        String want = normalizeFormatParam(format);
        List<Anime> out = new ArrayList<>();
        for (Anime a : items) {
            if (a != null && want.equalsIgnoreCase(a.format)) {
                out.add(a);
            }
        }
        return out;
    }

    /** Memuat seluruh indeks katalog Tokuplay (4 halaman paralel + cache memori/disk). */
    public static void getFullCatalog(Context context, Callback<List<Anime>> callback) {
        if (callback == null) return;
        TimedFeed mem = FEED_CACHE.get(FULL_INDEX_CACHE_KEY);
        if (mem != null && mem.isFresh()) {
            callback.onSuccess(new ArrayList<>(mem.items));
            return;
        }
        HttpClientProvider.execute(() -> {
            try {
                callback.onSuccess(getFullCatalogSync(context));
            } catch (Throwable t) {
                callback.onError(t);
            }
        });
    }

    public static List<Anime> getFullCatalogSync(Context context) throws IOException {
        TimedFeed mem = FEED_CACHE.get(FULL_INDEX_CACHE_KEY);
        if (mem != null && mem.isFresh()) {
            return new ArrayList<>(mem.items);
        }
        synchronized (FULL_INDEX_LOCK) {
            mem = FEED_CACHE.get(FULL_INDEX_CACHE_KEY);
            if (mem != null && mem.isFresh()) {
                return new ArrayList<>(mem.items);
            }
            if (context != null) {
                FeedCache.CachePayload disk = FeedCache.getInstance(context).getImmediate(FULL_INDEX_CACHE_KEY);
                if (disk != null && !disk.items.isEmpty()) {
                    FEED_CACHE.put(FULL_INDEX_CACHE_KEY, new TimedFeed(disk.items));
                    if (!FeedCache.isRevalidationNeeded(disk)) {
                        return new ArrayList<>(disk.items);
                    }
                }
            }

            String host = ensureActiveHost();
            List<Future<List<Anime>>> futures = new ArrayList<>(4);
            for (int p = 1; p <= 4; p++) {
                final int startIndex = (p - 1) * PAGE_SIZE + 1;
                final String url = host + "/feeds/posts/default?start-index=" + startIndex
                        + "&max-results=" + PAGE_SIZE + "&alt=json";
                futures.add(HttpClientProvider.getExecutor().submit((Callable<List<Anime>>) () ->
                        parseFeedEntries(context, httpGet(url, null))));
            }

            Map<String, Anime> merged = new LinkedHashMap<>();
            int lastBatchSize = 0;
            Throwable firstError = null;
            for (Future<List<Anime>> f : futures) {
                try {
                    List<Anime> batch = f.get();
                    lastBatchSize = batch.size();
                    for (Anime a : batch) {
                        if (a != null && a.slug != null && !merged.containsKey(a.slug)) {
                            merged.put(a.slug, a);
                        }
                    }
                } catch (Throwable t) {
                    if (firstError == null) firstError = t;
                }
            }

            if (merged.isEmpty() && firstError != null) {
                throw new IOException("Gagal memuat indeks penuh Tokusatsu: " + firstError.getMessage(), firstError);
            }

            // Jika katalog bertambah > 600 entri, lanjutkan halaman berikutnya
            int nextPage = 5;
            while (lastBatchSize >= PAGE_SIZE && nextPage <= 10) {
                int startIndex = (nextPage - 1) * PAGE_SIZE + 1;
                String url = host + "/feeds/posts/default?start-index=" + startIndex
                        + "&max-results=" + PAGE_SIZE + "&alt=json";
                List<Anime> extra = parseFeedEntries(context, httpGet(url, null));
                lastBatchSize = extra.size();
                for (Anime a : extra) {
                    if (a != null && a.slug != null && !merged.containsKey(a.slug)) {
                        merged.put(a.slug, a);
                    }
                }
                nextPage++;
            }

            List<Anime> all = new ArrayList<>(merged.values());
            if (!all.isEmpty()) {
                FEED_CACHE.put(FULL_INDEX_CACHE_KEY, new TimedFeed(all));
                if (context != null) {
                    FeedCache.getInstance(context).put(FULL_INDEX_CACHE_KEY, all, false, all.size());
                }
            }
            return all;
        }
    }

    /** Filter katalog Tokusatsu multi-kriteria (Franchise + Tipe + Status) dengan paginasi 150/halaman. */
    public static void getCatalogFiltered(Context context, String franchise, String format, String status,
                                          int page, Callback<List<Anime>> callback) {
        if (callback == null) return;
        HttpClientProvider.execute(() -> {
            try {
                callback.onSuccess(getCatalogFilteredSync(context, franchise, format, status, page));
            } catch (Throwable t) {
                callback.onError(t);
            }
        });
    }

    public static List<Anime> getCatalogFilteredSync(Context context, String franchise, String format,
                                                     String status, int page) throws IOException {
        List<Anime> full = getFullCatalogSync(context);
        List<Anime> filtered = filterCatalog(full, franchise, format, status);
        if (page <= 0) {
            return filtered;
        }
        int from = (page - 1) * PAGE_SIZE;
        if (from >= filtered.size()) {
            return new ArrayList<>();
        }
        int to = Math.min(filtered.size(), from + PAGE_SIZE);
        return new ArrayList<>(filtered.subList(from, to));
    }

    /** Filter lokal kombinasi Franchise, Tipe ("ALL"/"TV"/"MOVIE"/"SPECIAL"), dan Status ("ALL"/"ONGOING"/"FINISHED"). */
    public static List<Anime> filterCatalog(List<Anime> items, String franchise, String format, String status) {
        if (items == null || items.isEmpty()) return new ArrayList<>();
        String fFranchise = franchise != null ? franchise.trim() : "";
        boolean checkFranchise = !fFranchise.isEmpty()
                && !"Semua".equalsIgnoreCase(fFranchise)
                && !"ALL".equalsIgnoreCase(fFranchise)
                && !"Beranda".equalsIgnoreCase(fFranchise);
        if ("Ongoing".equalsIgnoreCase(fFranchise)) {
            checkFranchise = false;
            if (status == null || status.trim().isEmpty() || "ALL".equalsIgnoreCase(status.trim())
                    || "Semua".equalsIgnoreCase(status.trim())) {
                status = "ONGOING";
            }
        }

        String fFormat = normalizeFormatParam(format);
        boolean checkFormat = !fFormat.isEmpty() && !"ALL".equalsIgnoreCase(fFormat);

        String fStatus = normalizeStatusParam(status);
        boolean checkStatus = !fStatus.isEmpty() && !"ALL".equalsIgnoreCase(fStatus);

        if (!checkFranchise && !checkFormat && !checkStatus) {
            return new ArrayList<>(items);
        }

        List<Anime> out = new ArrayList<>();
        for (Anime a : items) {
            if (a == null) continue;
            if (checkFranchise && !matchesFranchise(a, fFranchise)) continue;
            if (checkFormat && !fFormat.equalsIgnoreCase(a.format)) continue;
            if (checkStatus) {
                boolean isOngoing = "RELEASING".equalsIgnoreCase(a.status)
                        || "AIRING".equalsIgnoreCase(a.status)
                        || "ONGOING".equalsIgnoreCase(a.status);
                if ("ONGOING".equals(fStatus) && !isOngoing) continue;
                if ("FINISHED".equals(fStatus) && isOngoing) continue;
            }
            out.add(a);
        }
        return out;
    }

    private static boolean matchesFranchise(Anime a, String franchise) {
        if (a.genres == null || a.genres.isEmpty()) return false;
        for (String g : a.genres) {
            if (g != null && g.trim().equalsIgnoreCase(franchise)) {
                return true;
            }
        }
        return false;
    }

    private static String normalizeFormatParam(String format) {
        if (format == null) return "ALL";
        String f = format.trim().toUpperCase(Locale.US);
        if (f.isEmpty() || "ALL".equals(f) || "SEMUA".equals(f)) return "ALL";
        if ("SPESIAL".equals(f) || "SPECIAL".equals(f)) return "SPECIAL";
        return f;
    }

    private static String normalizeStatusParam(String status) {
        if (status == null) return "ALL";
        String s = status.trim().toUpperCase(Locale.US);
        if (s.isEmpty() || "ALL".equals(s) || "SEMUA".equals(s)) return "ALL";
        if ("ONGOING".equals(s) || "RELEASING".equals(s) || "AIRING".equals(s)) return "ONGOING";
        if ("FINISHED".equals(s) || "TAMAT".equals(s) || "COMPLETED".equals(s)) return "FINISHED";
        return "ALL";
    }

    public static void search(Context context, String query, Callback<List<Anime>> callback) {
        if (callback == null) return;
        String q = query != null ? query.trim() : "";
        if (q.isEmpty()) {
            callback.onSuccess(new ArrayList<>());
            return;
        }
        String cacheKey = "tokuplay_search_v2_" + normalizeSearchText(q);
        TimedFeed mem = FEED_CACHE.get(cacheKey);
        if (mem != null && mem.isFresh()) {
            callback.onSuccess(new ArrayList<>(mem.items));
            return;
        }
        HttpClientProvider.execute(() -> {
            try {
                callback.onSuccess(searchSync(context, q));
            } catch (Throwable t) {
                callback.onError(t);
            }
        });
    }

    public static List<Anime> searchSync(Context context, String query) throws IOException {
        String q = query != null ? query.trim() : "";
        String normQ = normalizeSearchText(q);
        if (normQ.isEmpty()) return new ArrayList<>();

        String cacheKey = "tokuplay_search_v2_" + normQ;
        TimedFeed mem = FEED_CACHE.get(cacheKey);
        if (mem != null && mem.isFresh()) {
            return new ArrayList<>(mem.items);
        }

        List<Anime> index = Collections.emptyList();
        try {
            index = getFullCatalogSync(context);
        } catch (Throwable ignored) {}

        String[] tokens = normQ.split("\\s+");
        List<ScoredAnime> scored = new ArrayList<>();
        Map<String, Boolean> seen = new LinkedHashMap<>();

        for (int i = 0; i < index.size(); i++) {
            Anime a = index.get(i);
            if (a == null || a.slug == null) continue;
            int score = scoreSearchMatch(a, normQ, tokens);
            if (score > 0) {
                scored.add(new ScoredAnime(a, score, i));
                seen.put(a.slug, Boolean.TRUE);
            }
        }

        scored.sort(Comparator
                .comparingInt((ScoredAnime s) -> -s.score)
                .thenComparingInt(s -> s.anime.title != null ? s.anime.title.length() : 0)
                .thenComparingInt(s -> s.index));

        List<Anime> results = new ArrayList<>(scored.size());
        for (ScoredAnime s : scored) {
            results.add(s.anime);
        }

        // Fallback ke Blogger ?q= jika indeks penuh gagal atau pencocokan judul lokal kosong
        if (index.isEmpty() || results.isEmpty()) {
            try {
                String encoded = URLEncoder.encode(q, "UTF-8");
                String url = ensureActiveHost() + "/feeds/posts/default/?q=" + encoded
                        + "&start-index=1&max-results=" + PAGE_SIZE + "&alt=json";
                List<Anime> remote = parseFeedEntries(context, httpGet(url, null));
                for (Anime a : remote) {
                    if (a != null && a.slug != null && !seen.containsKey(a.slug)) {
                        seen.put(a.slug, Boolean.TRUE);
                        results.add(a);
                    }
                }
            } catch (IOException io) {
                if (index.isEmpty()) throw io;
            }
        }

        FEED_CACHE.put(cacheKey, new TimedFeed(results));
        if (context != null && !results.isEmpty()) {
            FeedCache.getInstance(context).put(cacheKey, results, false, results.size());
        }
        return results;
    }

    private static class ScoredAnime {
        final Anime anime;
        final int score;
        final int index;

        ScoredAnime(Anime anime, int score, int index) {
            this.anime = anime;
            this.score = score;
            this.index = index;
        }
    }

    private static int scoreSearchMatch(Anime a, String normQuery, String[] tokens) {
        int best = scoreField(normalizeSearchText(a.title), normQuery, tokens);
        if (a.romajiTitle != null && !a.romajiTitle.equals(a.title)) {
            best = Math.max(best, scoreField(normalizeSearchText(a.romajiTitle), normQuery, tokens));
        }
        return best;
    }

    private static int scoreField(String field, String normQuery, String[] tokens) {
        if (field.isEmpty()) return 0;
        if (field.equals(normQuery)) return 1000;
        if (field.startsWith(normQuery)) return 800;
        if ((" " + field + " ").contains(" " + normQuery + " ")) return 650;
        if (field.contains(normQuery)) return 500;

        String padded = " " + field + " ";
        boolean allFound = true;
        boolean allWordStarts = true;
        int lastPos = -1;
        boolean inOrder = true;
        for (String tok : tokens) {
            if (tok.isEmpty()) continue;
            int idx = field.indexOf(tok);
            if (idx < 0) {
                allFound = false;
                break;
            }
            if (!padded.contains(" " + tok)) {
                allWordStarts = false;
            }
            if (idx < lastPos) {
                inOrder = false;
            }
            lastPos = idx;
        }
        if (allFound) {
            return (allWordStarts ? 400 : 300) + (inOrder ? 50 : 0);
        }

        String compactField = field.replace(" ", "");
        String compactQuery = normQuery.replace(" ", "");
        if (!compactQuery.isEmpty() && compactField.contains(compactQuery)) {
            return 250;
        }
        return 0;
    }

    private static String normalizeSearchText(String text) {
        if (text == null) return "";
        return text.toLowerCase(Locale.US)
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
    }

    public static void getEpisodes(Context context, String postIdOrSlug, Callback<List<Episode>> callback) {
        if (callback == null) return;
        String postId = extractPostId(postIdOrSlug);
        if (postId.isEmpty()) {
            callback.onError(new IllegalArgumentException("Post ID Tokusatsu tidak valid"));
            return;
        }
        TimedEpisodes mem = EPISODE_CACHE.get(postId);
        if (mem != null && mem.isFresh()) {
            callback.onSuccess(new ArrayList<>(mem.episodes));
            return;
        }
        if (context != null) {
            List<Episode> disk = FeedCache.getInstance(context).getCachedEpisodes("tokuplay_" + postId);
            if (disk != null && !disk.isEmpty()) {
                EPISODE_CACHE.put(postId, new TimedEpisodes(disk));
                callback.onSuccess(new ArrayList<>(disk));
                return;
            }
        }
        HttpClientProvider.execute(() -> {
            try {
                callback.onSuccess(getEpisodesSync(context, postId));
            } catch (Throwable t) {
                callback.onError(t);
            }
        });
    }

    public static List<Episode> getEpisodesSync(Context context, String postIdOrSlug) throws IOException {
        String postId = extractPostId(postIdOrSlug);
        if (postId.isEmpty()) {
            throw new IOException("Post ID Tokusatsu kosong");
        }
        TimedEpisodes mem = EPISODE_CACHE.get(postId);
        if (mem != null && mem.isFresh()) {
            return new ArrayList<>(mem.episodes);
        }

        String url = ensureActiveHost() + "/feeds/posts/default/" + postId + "?alt=json";
        String body = httpGet(url, null);
        try {
            JSONObject root = new JSONObject(body);
            JSONObject entry = root.optJSONObject("entry");
            if (entry == null) {
                throw new IOException("Entry Tokusatsu tidak ditemukan");
            }
            List<Episode> eps = parseEpisodesFromEntry(entry, postId);
            if (eps.isEmpty()) {
                throw new IOException("Daftar episode Tokusatsu kosong");
            }
            cacheEpisodes(context, postId, eps);
            return eps;
        } catch (IOException io) {
            throw io;
        } catch (Throwable t) {
            throw new IOException("Gagal parse episode Tokusatsu: " + t.getMessage(), t);
        }
    }

    public static void resolveStream(Episode episode, Callback<StreamSource> callback) {
        if (callback == null) return;
        if (episode == null) {
            callback.onError(new IllegalArgumentException("Episode kosong"));
            return;
        }
        HttpClientProvider.execute(() -> {
            try {
                callback.onSuccess(resolveStreamSync(episode));
            } catch (Throwable t) {
                callback.onError(t);
            }
        });
    }

    public static StreamSource resolveStreamSync(Episode episode) throws IOException {
        if (episode == null || episode.epId == null || episode.epId.trim().isEmpty()) {
            throw new IOException("Data server episode Tokusatsu kosong");
        }
        JSONArray servers;
        try {
            servers = new JSONArray(episode.epId);
        } catch (Throwable t) {
            throw new IOException("Format server Tokusatsu tidak valid", t);
        }

        // Prioritaskan server "11" (@mpd) lalu "77" (@storage), kemudian server lain
        List<JSONObject> ordered = orderServers(servers);
        Map<String, String> qualityUrls = new LinkedHashMap<>();
        String primaryUrl = null;
        String primaryQuality = "Auto";
        String lastErr = "Tidak ada stream valid";

        for (JSONObject srv : ordered) {
            JSONArray sources = srv.optJSONArray("sources");
            if (sources == null) continue;
            for (int i = 0; i < sources.length(); i++) {
                JSONObject src = sources.optJSONObject(i);
                if (src == null) continue;
                String encKey = src.optString("key", "").trim();
                String quality = src.optString("quality", "Auto").trim();
                if (encKey.isEmpty()) continue;

                try {
                    String decrypted = decryptOpener(encKey).trim();
                    String resolved = resolveDecryptedTarget(decrypted);
                    if (resolved != null && resolved.startsWith("http")) {
                        if (primaryUrl == null) {
                            primaryUrl = resolved;
                            primaryQuality = quality.isEmpty() ? "Auto" : quality;
                        }
                        if (!quality.isEmpty() && !qualityUrls.containsKey(quality)) {
                            qualityUrls.put(quality, resolved);
                        }
                    }
                } catch (Throwable t) {
                    lastErr = t.getMessage();
                }
            }
            if (primaryUrl != null) {
                break;
            }
        }

        if (primaryUrl == null) {
            throw new IOException("Stream Tokusatsu gagal diresolve: " + lastErr);
        }

        boolean isHls = primaryUrl.contains(".m3u8");
        StreamSource ss = new StreamSource(primaryUrl, primaryQuality, "Tokusatsu", isHls);
        ss.provider = "tokuplay";
        ss.audioType = "sub";
        ss.qualityUrls.putAll(qualityUrls);
        return ss;
    }

    private static List<JSONObject> orderServers(JSONArray servers) {
        List<JSONObject> server11 = new ArrayList<>();
        List<JSONObject> server77 = new ArrayList<>();
        List<JSONObject> others = new ArrayList<>();
        for (int i = 0; i < servers.length(); i++) {
            JSONObject srv = servers.optJSONObject(i);
            if (srv == null) continue;
            String id = srv.optString("id", "");
            if ("11".equals(id)) {
                server11.add(srv);
            } else if ("77".equals(id)) {
                server77.add(srv);
            } else {
                others.add(srv);
            }
        }
        List<JSONObject> out = new ArrayList<>(servers.length());
        out.addAll(server11);
        out.addAll(server77);
        out.addAll(others);
        return out;
    }

    private static String resolveDecryptedTarget(String decrypted) throws IOException {
        if (decrypted.startsWith("@mpd:")) {
            String streamId = decrypted.substring(5).trim();
            if (streamId.isEmpty()) return null;
            Map<String, String> headers = new LinkedHashMap<>();
            headers.put("Referer", STREAM_REFERER);
            headers.put("User-Agent", STREAM_UA);
            String json = httpGet(DASH_STREAM_BASE + streamId, headers);
            try {
                JSONObject obj = new JSONObject(json);
                String url = obj.optString("url", "").trim();
                return url.startsWith("http") ? url : null;
            } catch (Throwable t) {
                throw new IOException("Respon dash.tokuplay.xyz tidak valid", t);
            }
        }
        if (decrypted.startsWith("@storage:")) {
            String rest = decrypted.substring(9).trim();
            int pipe = rest.indexOf('|');
            String path = pipe >= 0 ? rest.substring(0, pipe).trim() : rest;
            if (path.isEmpty()) return null;
            return path.startsWith("http") ? path : BLOB_STORAGE_BASE + (path.startsWith("/") ? path.substring(1) : path);
        }
        if (decrypted.startsWith("http://") || decrypted.startsWith("https://")) {
            return decrypted;
        }
        return null;
    }

    private static List<Anime> parseFeedEntries(Context context, String body) throws IOException {
        List<Anime> list = new ArrayList<>();
        try {
            JSONObject root = new JSONObject(body);
            JSONObject feed = root.optJSONObject("feed");
            if (feed == null) return list;
            JSONArray entries = feed.optJSONArray("entry");
            if (entries == null) return list;

            for (int i = 0; i < entries.length(); i++) {
                JSONObject entry = entries.optJSONObject(i);
                if (entry == null) continue;
                Anime a = parseEntryToAnime(context, entry);
                if (a != null) {
                    list.add(a);
                }
            }
            return list;
        } catch (Throwable t) {
            throw new IOException("Gagal parse feed Tokusatsu: " + t.getMessage(), t);
        }
    }

    private static Anime parseEntryToAnime(Context context, JSONObject entry) {
        String idRaw = entry.optJSONObject("id") != null ? entry.optJSONObject("id").optString("$t", "") : "";
        String postId = extractPostId(idRaw);
        if (postId.isEmpty()) return null;

        String contentRaw = entry.optJSONObject("content") != null
                ? entry.optJSONObject("content").optString("$t", "").trim() : "";
        if (!contentRaw.startsWith("{")) return null;

        try {
            JSONObject cj = new JSONObject(contentRaw);
            String title = cj.optString("title", "").trim();
            if (title.isEmpty() && entry.optJSONObject("title") != null) {
                title = entry.optJSONObject("title").optString("$t", "").trim();
            }
            if (title.isEmpty()) return null;

            Anime a = new Anime();
            a.slug = "tokuplay:" + postId;
            a.title = title;
            a.romajiTitle = title;

            String poster = cj.optString("poster", "").trim();
            String thumb = cj.optString("thumb", "").trim();
            a.poster = !poster.isEmpty() ? poster : thumb;
            a.banner = !thumb.isEmpty() ? thumb : a.poster;

            double rating = cj.optDouble("rating", 0.0);
            if (!Double.isNaN(rating) && rating > 0.0) {
                a.score = rating;
            }
            a.synopsis = cj.optString("description", "").trim();
            a.epsCounter = cj.optString("info", "").trim();

            String aired = cj.optString("aired", "").trim();
            if (aired.length() >= 4) {
                try {
                    a.year = Integer.parseInt(aired.substring(0, 4));
                } catch (NumberFormatException ignored) {}
            }

            JSONArray cats = entry.optJSONArray("category");
            boolean ongoing = false;
            boolean hasTagMovie = false;
            boolean hasTagSpecial = false;
            boolean hasTagSeries = false;
            if (cats != null) {
                for (int i = 0; i < cats.length(); i++) {
                    JSONObject c = cats.optJSONObject(i);
                    if (c == null) continue;
                    String term = c.optString("term", "").trim();
                    if (term.isEmpty() || term.startsWith("@")) continue;
                    if ("Ongoing".equalsIgnoreCase(term)) {
                        ongoing = true;
                        continue;
                    }
                    if ("TAG Movie".equalsIgnoreCase(term) || "Movie".equalsIgnoreCase(term)
                            || (term.startsWith("#") && term.toLowerCase(Locale.US).endsWith(" movie"))) {
                        hasTagMovie = true;
                    } else if ("TAG Lainnya".equalsIgnoreCase(term) || "V-Cinema".equalsIgnoreCase(term)) {
                        hasTagSpecial = true;
                    } else if ("TAG Series".equalsIgnoreCase(term)) {
                        hasTagSeries = true;
                    }
                    if (term.startsWith("#") || term.startsWith("TAG ")) {
                        continue;
                    }
                    a.genres.add(term);
                }
            }
            a.status = ongoing ? "RELEASING" : "FINISHED";
            JSONArray epArr = cj.optJSONArray("episodeList");
            JSONArray srvArr = cj.optJSONArray("servers");
            boolean hasEpisodeList = epArr != null && epArr.length() > 0;
            boolean hasDirectServers = srvArr != null && srvArr.length() > 0;
            if (hasTagMovie) {
                a.format = "MOVIE";
            } else if (hasTagSpecial) {
                a.format = "SPECIAL";
            } else if (hasTagSeries) {
                a.format = "TV";
            } else {
                a.format = (hasDirectServers && !hasEpisodeList) ? "MOVIE" : "TV";
            }

            List<Episode> eps = parseEpisodesFromContent(cj, postId);
            if (!eps.isEmpty()) {
                a.episodesCount = eps.size();
                a.airedEpisodesCount = eps.size();
                if (a.epsCounter.isEmpty()) {
                    a.epsCounter = eps.size() + " Ep";
                }
                cacheEpisodes(context, postId, eps);
            }
            return a;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static List<Episode> parseEpisodesFromEntry(JSONObject entry, String postId) {
        String contentRaw = entry.optJSONObject("content") != null
                ? entry.optJSONObject("content").optString("$t", "").trim() : "";
        if (!contentRaw.startsWith("{")) return new ArrayList<>();
        try {
            return parseEpisodesFromContent(new JSONObject(contentRaw), postId);
        } catch (Throwable t) {
            return new ArrayList<>();
        }
    }

    private static List<Episode> parseEpisodesFromContent(JSONObject cj, String postId) {
        List<Episode> list = new ArrayList<>();
        JSONArray epArr = cj.optJSONArray("episodeList");
        if (epArr != null && epArr.length() > 0) {
            for (int i = 0; i < epArr.length(); i++) {
                JSONObject eo = epArr.optJSONObject(i);
                if (eo == null) continue;
                JSONArray servers = eo.optJSONArray("servers");
                if (servers == null || servers.length() == 0) continue;
                Episode ep = new Episode(i + 1);
                String epTitle = eo.optString("title", "").trim();
                ep.title = epTitle.isEmpty() ? ("Episode " + (i + 1)) : epTitle;
                ep.slug = postId;
                ep.epId = servers.toString();
                ep.provider = "tokuplay";
                list.add(ep);
            }
        } else {
            JSONArray movieServers = cj.optJSONArray("servers");
            if (movieServers != null && movieServers.length() > 0) {
                Episode ep = new Episode(1);
                ep.title = "Full Movie";
                ep.slug = postId;
                ep.epId = movieServers.toString();
                ep.provider = "tokuplay";
                list.add(ep);
            }
        }
        return list;
    }

    private static void cacheEpisodes(Context context, String postId, List<Episode> eps) {
        if (postId == null || postId.isEmpty() || eps == null || eps.isEmpty()) return;
        EPISODE_CACHE.put(postId, new TimedEpisodes(eps));
        if (context != null) {
            FeedCache.getInstance(context).saveEpisodeList("tokuplay_" + postId, eps);
        }
    }

    public static String extractPostId(String idOrSlug) {
        if (idOrSlug == null) return "";
        String s = idOrSlug.trim();
        if (s.startsWith("tokuplay:")) {
            return s.substring(9).trim();
        }
        Matcher m = POST_ID_PATTERN.matcher(s);
        if (m.find()) {
            return m.group(1);
        }
        return s.matches("\\d+") ? s : "";
    }

    private static String normalizeCategoryKey(String category) {
        if (category == null || category.trim().isEmpty() || "Semua".equalsIgnoreCase(category.trim())) {
            return "all";
        }
        return category.trim().toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", "_");
    }

    private static String httpGet(String url, Map<String, String> headers) throws IOException {
        Request.Builder req = new Request.Builder()
                .url(url)
                .header("User-Agent", STREAM_UA);
        if (headers != null) {
            for (Map.Entry<String, String> e : headers.entrySet()) {
                req.header(e.getKey(), e.getValue());
            }
        }
        try (Response resp = getFastClient().newCall(req.build()).execute()) {
            if (!resp.isSuccessful()) {
                throw new IOException("HTTP " + resp.code() + " untuk " + url);
            }
            return resp.body() != null ? resp.body().string() : "";
        }
    }
}
