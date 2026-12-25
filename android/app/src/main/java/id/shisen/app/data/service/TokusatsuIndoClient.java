package id.shisen.app.data.service;

import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.parser.Parser;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import id.shisen.app.data.cache.FeedCache;
import id.shisen.app.data.model.Anime;
import id.shisen.app.data.model.Episode;
import id.shisen.app.data.model.StreamSource;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class TokusatsuIndoClient {

    private static final String BASE_URL = "https://www.tokusatsuindo.com";
    private static final String WP_API = BASE_URL + "/wp-json/wp/v2";
    private static final String POSTER_CACHE_KEY = "toku_poster_map_v1";
    private static final long MEMORY_CACHE_TTL_MS = 10L * 60L * 1000L;

    public static final int FRANCHISE_KAMEN_RIDER = 1;
    public static final int FRANCHISE_SUPER_SENTAI = 61;
    public static final int FRANCHISE_ULTRAMAN = 96;
    public static final int FRANCHISE_GARO = 21;
    public static final int FRANCHISE_MOVIE = 17;
    public static final int FRANCHISE_OTHER = 76;

    // Kategori non-series (top-level franchise & tag bahasa) yang diabaikan saat memetakan series
    private static final Set<Integer> IGNORED_CATEGORY_IDS = new HashSet<>(Arrays.asList(
            1, 61, 96, 21, 17, 76, 39, 8823, 5025
    ));

    private static final ConcurrentHashMap<Integer, String> POSTER_CACHE = new ConcurrentHashMap<>();
    private static volatile boolean posterDiskLoaded = false;
    private static final ConcurrentHashMap<String, CachedSeriesEntry> SERIES_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, CachedEpisodesEntry> EPISODE_CACHE = new ConcurrentHashMap<>();

    private static volatile OkHttpClient fastClient;
    private static volatile ExecutorService posterExecutor;

    private static final class CachedSeriesEntry {
        final List<Anime> items;
        final long timestamp;
        CachedSeriesEntry(List<Anime> items, long timestamp) {
            this.items = items;
            this.timestamp = timestamp;
        }
    }

    private static final class CachedEpisodesEntry {
        final List<Episode> items;
        final long timestamp;
        CachedEpisodesEntry(List<Episode> items, long timestamp) {
            this.items = items;
            this.timestamp = timestamp;
        }
    }

    private static OkHttpClient getFastClient() {
        if (fastClient == null) {
            synchronized (TokusatsuIndoClient.class) {
                if (fastClient == null) {
                    fastClient = HttpClientProvider.getClient().newBuilder()
                            .connectTimeout(8, TimeUnit.SECONDS)
                            .readTimeout(10, TimeUnit.SECONDS)
                            .writeTimeout(8, TimeUnit.SECONDS)
                            .build();
                }
            }
        }
        return fastClient;
    }

    private static ExecutorService getPosterExecutor() {
        if (posterExecutor == null) {
            synchronized (TokusatsuIndoClient.class) {
                if (posterExecutor == null) {
                    posterExecutor = Executors.newFixedThreadPool(8, r -> {
                        Thread t = new Thread(r, "toku-poster");
                        t.setDaemon(true);
                        return t;
                    });
                }
            }
        }
        return posterExecutor;
    }

    private static final Pattern EMBED_ATTR_PATTERN = Pattern.compile("data-embed=\"([^\"]+)\"");
    private static final Pattern PLAYER_X_URL_PATTERN = Pattern.compile("src=\"(https://player\\.tokusatsuindo\\.com/x/\\?t=[^\"]+)\"");
    private static final Pattern DATA_SRC_PATTERN = Pattern.compile("data-src=\"([^\"]+)\"");
    private static final Pattern PROXY_SOURCES_PATTERN = Pattern.compile("const\\s+proxySources\\s*=\\s*(\\[.*?\\]);", Pattern.DOTALL);
    private static final Pattern IFRAME_SOURCES_PATTERN = Pattern.compile("const\\s+iframeSources\\s*=\\s*(\\[.*?\\]);", Pattern.DOTALL);
    private static final Pattern GDRIVE_FILE_ID_PATTERN = Pattern.compile("/file/d/([a-zA-Z0-9_-]+)");
    private static final Pattern STREAM_PHP_PATTERN = Pattern.compile("(https://player\\.tokusatsuindo\\.com/stream\\.php\\?t=[^\"'\\s]+)");
    private static final Pattern DOWNLOAD_FORM_ACTION_PATTERN = Pattern.compile("<form[^>]*id=\"download-form\"[^>]*action=\"([^\"]+)\"");
    private static final Pattern HIDDEN_INPUT_PATTERN = Pattern.compile("<input[^>]*type=\"hidden\"[^>]*name=\"([^\"]+)\"[^>]*value=\"([^\"]*)\"");
    private static final Pattern EPISODE_NUM_PATTERN = Pattern.compile("(?i)(?:episode|eps?|ep)\\s*0*(\\d+)");

    public interface ListCallback {
        void onSuccess(List<Anime> list);
        void onError(Throwable t);
    }

    public interface EpisodeCallback {
        void onSuccess(List<Episode> list);
        void onError(Throwable t);
    }

    public static void getSeriesByFranchise(int franchiseId, int page, ListCallback callback) {
        HttpClientProvider.getExecutor().execute(() -> {
            try {
                int safePage = Math.max(1, page);
                String memKey = franchiseId + ":" + safePage;
                CachedSeriesEntry mem = SERIES_CACHE.get(memKey);
                if (mem != null && (System.currentTimeMillis() - mem.timestamp) < MEMORY_CACHE_TTL_MS) {
                    callback.onSuccess(new ArrayList<>(mem.items));
                    return;
                }

                ensurePosterCacheLoaded();

                String catUrl = WP_API + "/categories?parent=" + franchiseId + "&per_page=100&page=" + safePage
                        + "&_fields=id,name,count,description";
                JSONArray cats = new JSONArray(httpGet(catUrl, BASE_URL + "/"));

                List<Integer> missingCatIds = new ArrayList<>();
                for (int i = 0; i < cats.length(); i++) {
                    JSONObject c = cats.optJSONObject(i);
                    if (c == null) continue;
                    int count = c.optInt("count", 0);
                    int catId = c.optInt("id", 0);
                    if (count > 0 && catId > 0 && !POSTER_CACHE.containsKey(catId)) {
                        missingCatIds.add(catId);
                    }
                }

                boolean posterUpdated = false;
                // 1. Batch 100 post terbaru untuk mengisi kategori aktif dalam 1 request
                if (safePage == 1 && !missingCatIds.isEmpty()) {
                    try {
                        String postsUrl = WP_API + "/posts?categories=" + franchiseId
                                + "&per_page=100&_embed=wp:featuredmedia&_fields=categories,_links,_embedded";
                        JSONArray posts = new JSONArray(httpGet(postsUrl, BASE_URL + "/"));
                        for (int i = 0; i < posts.length(); i++) {
                            JSONObject post = posts.optJSONObject(i);
                            if (post == null) continue;
                            String poster = extractFeaturedImage(post);
                            if (poster.isEmpty()) continue;
                            JSONArray postCats = post.optJSONArray("categories");
                            if (postCats == null) continue;
                            for (int j = 0; j < postCats.length(); j++) {
                                int cid = postCats.optInt(j, 0);
                                if (cid > 0 && !IGNORED_CATEGORY_IDS.contains(cid) && !POSTER_CACHE.containsKey(cid)) {
                                    POSTER_CACHE.put(cid, poster);
                                    posterUpdated = true;
                                }
                            }
                        }
                    } catch (Exception ignored) {}
                }

                // 2. Parallel fetch untuk kategori yang belum ter-cover batch (e.g. Amazon, Amazons, Black RX)
                List<Integer> stillMissing = new ArrayList<>();
                for (Integer cid : missingCatIds) {
                    if (!POSTER_CACHE.containsKey(cid)) {
                        stillMissing.add(cid);
                    }
                }
                if (!stillMissing.isEmpty()) {
                    if (fetchPostersParallel(stillMissing)) {
                        posterUpdated = true;
                    }
                }

                if (posterUpdated) {
                    persistPosterCache();
                }

                List<Anime> result = new ArrayList<>();
                for (int i = 0; i < cats.length(); i++) {
                    JSONObject c = cats.optJSONObject(i);
                    if (c == null) continue;
                    int count = c.optInt("count", 0);
                    if (count <= 0) continue;
                    int catId = c.optInt("id", 0);
                    if (catId <= 0) continue;
                    result.add(categoryToAnime(c, POSTER_CACHE.get(catId)));
                }
                if (!result.isEmpty()) {
                    SERIES_CACHE.put(memKey, new CachedSeriesEntry(new ArrayList<>(result), System.currentTimeMillis()));
                }
                callback.onSuccess(result);
            } catch (Exception e) {
                callback.onError(e);
            }
        });
    }

    public static void search(String query, ListCallback callback) {
        HttpClientProvider.getExecutor().execute(() -> {
            try {
                String q = query != null ? query.trim() : "";
                if (q.isEmpty()) {
                    callback.onSuccess(new ArrayList<>());
                    return;
                }
                ensurePosterCacheLoaded();
                String encoded = URLEncoder.encode(q, "UTF-8");
                List<Anime> result = new ArrayList<>();

                // Prioritaskan pencarian kategori series agar langsung membuka daftar episode
                String catUrl = WP_API + "/categories?search=" + encoded + "&per_page=30&_fields=id,name,count,description";
                JSONArray cats = new JSONArray(httpGet(catUrl, BASE_URL + "/"));
                List<Integer> missingIds = new ArrayList<>();
                for (int i = 0; i < cats.length(); i++) {
                    JSONObject c = cats.optJSONObject(i);
                    if (c == null) continue;
                    int catId = c.optInt("id", 0);
                    int count = c.optInt("count", 0);
                    if (catId <= 0 || count <= 0 || IGNORED_CATEGORY_IDS.contains(catId)) continue;
                    if (!POSTER_CACHE.containsKey(catId)) {
                        missingIds.add(catId);
                    }
                }
                if (!missingIds.isEmpty() && fetchPostersParallel(missingIds)) {
                    persistPosterCache();
                }
                for (int i = 0; i < cats.length(); i++) {
                    JSONObject c = cats.optJSONObject(i);
                    if (c == null) continue;
                    int catId = c.optInt("id", 0);
                    int count = c.optInt("count", 0);
                    if (catId <= 0 || count <= 0 || IGNORED_CATEGORY_IDS.contains(catId)) continue;
                    result.add(categoryToAnime(c, POSTER_CACHE.get(catId)));
                }

                // Fallback ke pencarian post bila query spesifik (judul movie/episode)
                if (result.isEmpty()) {
                    String postUrl = WP_API + "/posts?search=" + encoded
                            + "&per_page=30&_embed=wp:featuredmedia&_fields=id,title,link,_links,_embedded";
                    JSONArray posts = new JSONArray(httpGet(postUrl, BASE_URL + "/"));
                    for (int i = 0; i < posts.length(); i++) {
                        JSONObject p = posts.optJSONObject(i);
                        if (p == null) continue;
                        int postId = p.optInt("id", 0);
                        if (postId <= 0) continue;
                        String title = cleanPostTitle(p);
                        Anime a = new Anime();
                        a.id = postId;
                        a.slug = "tokusatsu:post:" + postId;
                        a.title = title;
                        a.romajiTitle = title;
                        a.format = "TOKUSATSU";
                        a.episodesCount = 1;
                        a.airedEpisodesCount = 1;
                        a.poster = extractFeaturedImage(p);
                        a.banner = p.optString("link", "");
                        result.add(a);
                    }
                }
                callback.onSuccess(result);
            } catch (Exception e) {
                callback.onError(e);
            }
        });
    }

    public static void getEpisodes(Anime anime, EpisodeCallback callback) {
        HttpClientProvider.getExecutor().execute(() -> {
            try {
                if (anime == null || anime.slug == null) {
                    callback.onSuccess(new ArrayList<>());
                    return;
                }
                CachedEpisodesEntry cached = EPISODE_CACHE.get(anime.slug);
                if (cached != null && (System.currentTimeMillis() - cached.timestamp) < MEMORY_CACHE_TTL_MS) {
                    callback.onSuccess(new ArrayList<>(cached.items));
                    return;
                }

                List<Episode> episodes = new ArrayList<>();
                if (anime.slug.startsWith("tokusatsu:post:")) {
                    String postId = anime.slug.substring("tokusatsu:post:".length()).trim();
                    String url = WP_API + "/posts/" + postId + "?_embed=wp:featuredmedia&_fields=id,title,slug,link,_links,_embedded";
                    JSONObject p = new JSONObject(httpGet(url, BASE_URL + "/"));
                    if (anime.poster == null || anime.poster.isEmpty()) {
                        String poster = extractFeaturedImage(p);
                        if (!poster.isEmpty()) anime.poster = poster;
                    }
                    Episode ep = postToEpisode(p, 1);
                    if (ep != null) episodes.add(ep);
                } else {
                    String catId = anime.slug.startsWith("tokusatsu:")
                            ? anime.slug.substring("tokusatsu:".length()).trim()
                            : String.valueOf(anime.id);
                    boolean needPoster = (anime.poster == null || anime.poster.isEmpty());
                    List<JSONObject> rawPosts = new ArrayList<>();
                    for (int page = 1; page <= 2; page++) {
                        String url = WP_API + "/posts?categories=" + catId + "&per_page=100&page=" + page
                                + (needPoster && page == 1
                                    ? "&_embed=wp:featuredmedia&_fields=id,title,slug,link,_links,_embedded"
                                    : "&_fields=id,title,slug,link");
                        JSONArray arr = new JSONArray(httpGet(url, BASE_URL + "/"));
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject obj = arr.optJSONObject(i);
                            if (obj != null) rawPosts.add(obj);
                        }
                        if (arr.length() < 100) break;
                    }
                    int total = rawPosts.size();
                    for (int i = 0; i < total; i++) {
                        JSONObject p = rawPosts.get(i);
                        if (needPoster && (anime.poster == null || anime.poster.isEmpty())) {
                            String poster = extractFeaturedImage(p);
                            if (!poster.isEmpty()) anime.poster = poster;
                        }
                        Episode ep = postToEpisode(p, total - i);
                        if (ep != null) episodes.add(ep);
                    }
                    Collections.sort(episodes, Comparator.comparingInt(e -> e.number));
                }
                if (!episodes.isEmpty()) {
                    EPISODE_CACHE.put(anime.slug, new CachedEpisodesEntry(new ArrayList<>(episodes), System.currentTimeMillis()));
                }
                callback.onSuccess(episodes);
            } catch (Exception e) {
                callback.onError(e);
            }
        });
    }

    public static void resolveStream(Episode episode, StreamResolver.Callback callback) {
        HttpClientProvider.getExecutor().execute(() -> {
            try {
                StreamSource source = resolveStreamSync(episode);
                callback.onSuccess(source);
            } catch (Exception e) {
                callback.onError(e);
            }
        });
    }

    public static StreamSource resolveStreamSync(Episode episode) throws IOException {
        if (episode == null || episode.url == null || episode.url.trim().isEmpty()) {
            throw new IOException("URL episode TokusatsuIndo kosong");
        }
        String postUrl = episode.url.trim();
        OkHttpClient client = getFastClient();

        // Hop 1: Ambil HTML post dan decode atribut data-embed (Base64) -> player.tokusatsuindo.com/x/?t=...
        String postHtml = httpGet(postUrl, BASE_URL + "/");
        Matcher embedMatcher = EMBED_ATTR_PATTERN.matcher(postHtml);
        String xUrl = null;
        while (embedMatcher.find()) {
            String decoded = decodeBase64(embedMatcher.group(1));
            Matcher xMatcher = PLAYER_X_URL_PATTERN.matcher(decoded);
            if (xMatcher.find()) {
                xUrl = xMatcher.group(1);
                break;
            }
        }
        if (xUrl == null || xUrl.isEmpty()) {
            throw new IOException("Embed player TokusatsuIndo tidak ditemukan");
        }

        // Hop 2: Ambil halaman /x/ untuk mendapatkan cookie GDPLAYERSESSID dan URL /p/
        Request reqX = new Request.Builder()
                .url(xUrl)
                .header("Referer", postUrl)
                .build();
        String pUrl;
        String sessionCookie = "";
        try (Response respX = client.newCall(reqX).execute()) {
            if (!respX.isSuccessful() || respX.body() == null) {
                throw new IOException("HTTP " + respX.code() + " pada player /x/");
            }
            sessionCookie = extractCookieHeader(respX.headers("Set-Cookie"));
            String htmlX = respX.body().string();
            Matcher srcMatcher = DATA_SRC_PATTERN.matcher(htmlX);
            if (!srcMatcher.find()) {
                throw new IOException("data-src player /p/ tidak ditemukan");
            }
            pUrl = unescapeHtml(srcMatcher.group(1));
        }

        // Hop 3: Ambil halaman /p/ dengan cookie sesi untuk mengekstrak URL stream.php
        Request.Builder reqPBuilder = new Request.Builder()
                .url(pUrl)
                .header("Referer", xUrl);
        if (!sessionCookie.isEmpty()) {
            reqPBuilder.header("Cookie", sessionCookie);
        }
        String htmlP;
        try (Response respP = client.newCall(reqPBuilder.build()).execute()) {
            if (!respP.isSuccessful() || respP.body() == null) {
                throw new IOException("HTTP " + respP.code() + " pada player /p/");
            }
            String moreCookie = extractCookieHeader(respP.headers("Set-Cookie"));
            if (!moreCookie.isEmpty() && sessionCookie.isEmpty()) {
                sessionCookie = moreCookie;
            }
            htmlP = respP.body().string();
        }

        List<String> streamUrls = extractStreamPhpUrls(htmlP);
        if (!streamUrls.isEmpty()) {
            // Probe stream.php hingga 3x karena server merotasi token API GDrive yang sebagian bisa kena limit 403
            Map<String, String> proxyHeaders = new HashMap<>();
            proxyHeaders.put("Referer", pUrl);
            proxyHeaders.put("Origin", "https://player.tokusatsuindo.com");
            proxyHeaders.put("User-Agent", HttpClientProvider.USER_AGENT);
            if (!sessionCookie.isEmpty()) {
                proxyHeaders.put("Cookie", sessionCookie);
            }
            for (int attempt = 0; attempt < 3; attempt++) {
                String streamUrl = streamUrls.get(attempt % streamUrls.size());
                if (probePlayableStream(client, streamUrl, proxyHeaders)) {
                    StreamSource source = new StreamSource(streamUrl, "HD", "TokusatsuIndo", false);
                    source.provider = "tokusatsuindo";
                    source.audioType = "sub";
                    source.headers.putAll(proxyHeaders);
                    return source;
                }
            }
        }

        // Fallback: ekstrak URL unduhan langsung Google Drive dari iframeSources bila stream.php terkena kuota 403
        String gdriveDirectUrl = resolveGdriveIframeFallback(client, htmlP);
        if (gdriveDirectUrl != null && !gdriveDirectUrl.isEmpty()) {
            StreamSource source = new StreamSource(gdriveDirectUrl, "HD", "TokusatsuIndo (GDrive)", false);
            source.provider = "tokusatsuindo";
            source.audioType = "sub";
            source.headers.put("Referer", "https://drive.google.com/");
            source.headers.put("Origin", "https://drive.google.com");
            source.headers.put("User-Agent", HttpClientProvider.USER_AGENT);
            return source;
        }

        throw new IOException("Stream TokusatsuIndo gagal: kuota server habis (403) dan fallback Google Drive tidak tersedia");
    }

    private static Anime categoryToAnime(JSONObject c, String poster) {
        int catId = c.optInt("id", 0);
        String name = capitalizeWords(unescapeHtml(c.optString("name", "")));
        int count = c.optInt("count", 0);
        Anime a = new Anime();
        a.id = catId;
        a.slug = "tokusatsu:" + catId;
        a.title = name;
        a.romajiTitle = name;
        a.format = "TOKUSATSU";
        a.episodesCount = count;
        a.airedEpisodesCount = count;
        a.synopsis = unescapeHtml(c.optString("description", ""));
        a.poster = poster != null ? poster : "";
        return a;
    }

    private static Episode postToEpisode(JSONObject p, int fallbackNumber) {
        if (p == null) return null;
        int postId = p.optInt("id", 0);
        String title = cleanPostTitle(p);
        int epNum = fallbackNumber;
        Matcher m = EPISODE_NUM_PATTERN.matcher(title);
        if (m.find()) {
            try {
                epNum = Integer.parseInt(m.group(1));
            } catch (NumberFormatException ignored) {}
        }
        Episode ep = new Episode(epNum, title, p.optString("slug", String.valueOf(postId)));
        ep.epId = String.valueOf(postId);
        ep.provider = "tokusatsuindo";
        ep.url = p.optString("link", "");
        return ep;
    }

    private static List<String> extractStreamPhpUrls(String htmlP) {
        List<String> urls = new ArrayList<>();
        Matcher m = PROXY_SOURCES_PATTERN.matcher(htmlP);
        if (m.find()) {
            try {
                JSONArray arr = new JSONArray(m.group(1));
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject item = arr.optJSONObject(i);
                    if (item == null) continue;
                    String u = item.optString("url", "").trim();
                    if (!u.isEmpty() && !urls.contains(u)) urls.add(u);
                }
            } catch (Exception ignored) {}
        }
        if (urls.isEmpty()) {
            Matcher fallback = STREAM_PHP_PATTERN.matcher(htmlP);
            if (fallback.find()) {
                String u = unescapeHtml(fallback.group(1));
                if (!u.isEmpty()) urls.add(u);
            }
        }
        return urls;
    }

    private static boolean probePlayableStream(OkHttpClient client, String url, Map<String, String> headers) {
        Request.Builder rb = new Request.Builder()
                .url(url)
                .header("Range", "bytes=0-1023");
        if (headers != null) {
            for (Map.Entry<String, String> e : headers.entrySet()) {
                if (e.getKey() != null && e.getValue() != null && !e.getValue().isEmpty()) {
                    rb.header(e.getKey(), e.getValue());
                }
            }
        }
        try (Response resp = client.newCall(rb.build()).execute()) {
            int code = resp.code();
            if (code != 200 && code != 206) return false;
            String ct = resp.header("Content-Type", "");
            if (ct == null) ct = "";
            String ctLower = ct.toLowerCase(Locale.US);
            return ctLower.startsWith("video/") || ctLower.contains("octet-stream") || ctLower.contains("matroska");
        } catch (Exception ignored) {
            return false;
        }
    }

    private static String resolveGdriveIframeFallback(OkHttpClient client, String htmlP) {
        Matcher m = IFRAME_SOURCES_PATTERN.matcher(htmlP);
        if (!m.find()) return null;
        try {
            JSONArray arr = new JSONArray(m.group(1));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                String iframeUrl = item.optString("url", "").trim();
                Matcher idMatcher = GDRIVE_FILE_ID_PATTERN.matcher(iframeUrl);
                if (!idMatcher.find()) continue;
                String fileId = idMatcher.group(1);
                String directUrl = tryGdriveUsercontentUrl(client,
                        "https://drive.usercontent.google.com/download?id=" + fileId + "&export=download&confirm=t");
                if (directUrl != null) return directUrl;
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static String tryGdriveUsercontentUrl(OkHttpClient client, String url) {
        Request req = new Request.Builder()
                .url(url)
                .header("User-Agent", HttpClientProvider.USER_AGENT)
                .header("Range", "bytes=0-1023")
                .build();
        try (Response resp = client.newCall(req).execute()) {
            int code = resp.code();
            String ct = resp.header("Content-Type", "");
            String ctLower = ct != null ? ct.toLowerCase(Locale.US) : "";
            if ((code == 200 || code == 206) && (ctLower.startsWith("video/") || ctLower.contains("octet-stream") || ctLower.contains("matroska"))) {
                return resp.request().url().toString();
            }
            if (code == 200 && ctLower.contains("text/html") && resp.body() != null) {
                String htmlBody = resp.body().string();
                Matcher formMatcher = DOWNLOAD_FORM_ACTION_PATTERN.matcher(htmlBody);
                if (formMatcher.find()) {
                    String action = unescapeHtml(formMatcher.group(1));
                    StringBuilder sb = new StringBuilder(action);
                    sb.append(action.contains("?") ? "&" : "?");
                    Matcher inputMatcher = HIDDEN_INPUT_PATTERN.matcher(htmlBody);
                    boolean first = true;
                    while (inputMatcher.find()) {
                        if (!first) sb.append('&');
                        first = false;
                        sb.append(URLEncoder.encode(inputMatcher.group(1), "UTF-8"))
                                .append('=')
                                .append(URLEncoder.encode(unescapeHtml(inputMatcher.group(2)), "UTF-8"));
                    }
                    String confirmedUrl = sb.toString();
                    if (probePlayableStream(client, confirmedUrl, null)) {
                        return confirmedUrl;
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static void ensurePosterCacheLoaded() {
        if (posterDiskLoaded) return;
        synchronized (TokusatsuIndoClient.class) {
            if (posterDiskLoaded) return;
            posterDiskLoaded = true;
            try {
                FeedCache fc = FeedCache.getInstance(null);
                if (fc == null) return;
                FeedCache.CachePayload payload = fc.getImmediate(POSTER_CACHE_KEY);
                if (payload != null && payload.items != null) {
                    for (Anime a : payload.items) {
                        if (a != null && a.id > 0 && a.poster != null && !a.poster.isEmpty()) {
                            POSTER_CACHE.putIfAbsent(a.id, normalizePosterUrl(a.poster));
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }
    }

    private static void persistPosterCache() {
        try {
            FeedCache fc = FeedCache.getInstance(null);
            if (fc == null || POSTER_CACHE.isEmpty()) return;
            List<Anime> items = new ArrayList<>(POSTER_CACHE.size());
            for (Map.Entry<Integer, String> e : POSTER_CACHE.entrySet()) {
                Anime a = new Anime();
                a.id = e.getKey();
                a.slug = "tokusatsu:" + e.getKey();
                a.poster = e.getValue();
                items.add(a);
            }
            fc.put(POSTER_CACHE_KEY, items, false, items.size());
        } catch (Throwable ignored) {}
    }

    private static boolean fetchPostersParallel(List<Integer> catIds) {
        if (catIds == null || catIds.isEmpty()) return false;
        ExecutorService exec = getPosterExecutor();
        List<Future<Boolean>> futures = new ArrayList<>(catIds.size());
        for (Integer cid : catIds) {
            futures.add(exec.submit((Callable<Boolean>) () -> {
                String url = WP_API + "/posts?categories=" + cid
                        + "&per_page=3&_embed=wp:featuredmedia&_fields=featured_media,_links,_embedded";
                try {
                    JSONArray arr = new JSONArray(httpGet(url, BASE_URL + "/"));
                    for (int i = 0; i < arr.length(); i++) {
                        String poster = extractFeaturedImage(arr.optJSONObject(i));
                        if (!poster.isEmpty()) {
                            POSTER_CACHE.put(cid, poster);
                            return true;
                        }
                    }
                } catch (Exception ignored) {}
                return false;
            }));
        }
        boolean any = false;
        for (Future<Boolean> f : futures) {
            try {
                if (Boolean.TRUE.equals(f.get(12, TimeUnit.SECONDS))) {
                    any = true;
                }
            } catch (Exception ignored) {}
        }
        return any;
    }

    private static String normalizePosterUrl(String url) {
        if (url == null) return "";
        String u = url.trim();
        if (u.isEmpty()) return "";
        if (u.startsWith("//")) return "https:" + u;
        if (u.startsWith("/")) return BASE_URL + u;
        if (u.startsWith("http://")) return "https://" + u.substring(7);
        return u;
    }

    private static String extractFeaturedImage(JSONObject post) {
        if (post == null) return "";
        JSONObject embedded = post.optJSONObject("_embedded");
        if (embedded == null) return "";
        JSONArray media = embedded.optJSONArray("wp:featuredmedia");
        if (media == null || media.length() == 0) return "";
        JSONObject first = media.optJSONObject(0);
        return first != null ? normalizePosterUrl(first.optString("source_url", "")) : "";
    }

    private static String cleanPostTitle(JSONObject post) {
        JSONObject titleObj = post.optJSONObject("title");
        String raw = titleObj != null ? titleObj.optString("rendered", "") : "";
        return unescapeHtml(raw).trim();
    }

    private static String extractCookieHeader(List<String> setCookies) {
        if (setCookies == null || setCookies.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (String sc : setCookies) {
            if (sc == null || sc.isEmpty()) continue;
            int semi = sc.indexOf(';');
            String pair = (semi > 0 ? sc.substring(0, semi) : sc).trim();
            if (!pair.isEmpty()) {
                if (sb.length() > 0) sb.append("; ");
                sb.append(pair);
            }
        }
        return sb.toString();
    }

    private static String httpGet(String url, String referer) throws IOException {
        Request.Builder rb = new Request.Builder().url(url);
        if (referer != null && !referer.isEmpty()) {
            rb.header("Referer", referer);
        }
        try (Response resp = getFastClient().newCall(rb.build()).execute()) {
            if (!resp.isSuccessful()) {
                throw new IOException("HTTP " + resp.code() + " untuk " + url);
            }
            ResponseBody body = resp.body();
            return body != null ? body.string() : "";
        }
    }

    private static String decodeBase64(String b64) {
        if (b64 == null || b64.isEmpty()) return "";
        try {
            return new String(java.util.Base64.getDecoder().decode(b64.trim()), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return new String(Base64.decode(b64.trim(), Base64.DEFAULT), StandardCharsets.UTF_8);
        }
    }

    private static String unescapeHtml(String s) {
        if (s == null || s.isEmpty()) return "";
        return Parser.unescapeEntities(s, false).trim();
    }

    private static String capitalizeWords(String s) {
        if (s == null || s.isEmpty()) return "";
        String[] parts = s.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0)));
            if (p.length() > 1) sb.append(p.substring(1));
        }
        return sb.toString();
    }
}
