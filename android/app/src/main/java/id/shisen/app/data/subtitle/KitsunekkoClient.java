package id.shisen.app.data.subtitle;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import id.shisen.app.data.model.Anime;
import id.shisen.app.data.service.HttpClientProvider;
import id.shisen.app.util.TitleMatcher;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Client ringan (guest-only) untuk repositori subtitle komunitas Kitsunekko (English & Japanese).
 * Mendukung berkas teks (.srt/.ass/.vtt) dan paket .zip via ZipInputStream bawaan Java.
 */
public class KitsunekkoClient {

    public static final String BASE_URL = "https://kitsunekko.net";
    private static final String DIR_EN = BASE_URL + "/dirlist.php?dir=subtitles%2F";
    private static final String DIR_JP = BASE_URL + "/dirlist.php?dir=subtitles%2Fjapanese%2F";
    private static final long CACHE_TTL_MS = 30L * 60L * 1000L;

    private static final Pattern EP_FILE_RE = Pattern.compile(
            "(?i)(?:ep(?:isode)?|e|[-_\\s.\\[])0*(\\d{1,4})(?:v\\d+)?(?=[\\s._\\]-]|$)");
    private static final Pattern YEAR_RE = Pattern.compile("\\b(?:19|20)\\d{2}\\b");

    private static final Map<String, DirCacheEntry> dirCache = new ConcurrentHashMap<>();

    public static class SubtitleSearchResult {
        public final String filename;
        public final String downloadUrl;
        public final String lang; // "en" atau "ja"

        public SubtitleSearchResult(String filename, String downloadUrl, String lang) {
            this.filename = filename;
            this.downloadUrl = downloadUrl;
            this.lang = lang;
        }
    }

    static final class DirItem {
        final String name;
        final String href;

        DirItem(String name, String href) {
            this.name = name;
            this.href = href;
        }
    }

    private static final class DirCacheEntry {
        final List<DirItem> items;
        final long fetchedAtMs;

        DirCacheEntry(List<DirItem> items, long fetchedAtMs) {
            this.items = items;
            this.fetchedAtMs = fetchedAtMs;
        }
    }

    public interface SearchCallback {
        void onSuccess(List<SubtitleSearchResult> results);
        void onError(String error);
    }

    public interface DownloadCallback {
        void onSuccess(List<SubtitleCue> cues);
        void onError(String error);
    }

    public static void searchAsync(String title, int episode, boolean includeJapanese, SearchCallback callback) {
        new Thread(() -> {
            try {
                List<SubtitleSearchResult> enResults = searchInRoot(DIR_EN, "en", title, episode);
                List<SubtitleSearchResult> combined = new ArrayList<>(enResults);
                if (includeJapanese) {
                    combined.addAll(searchInRoot(DIR_JP, "ja", title, episode));
                }
                if (callback != null) callback.onSuccess(combined);
            } catch (Exception e) {
                if (callback != null) callback.onError("Gagal mencari di Kitsunekko: " + e.getMessage());
            }
        }).start();
    }

    private static List<SubtitleSearchResult> searchInRoot(String rootUrl, String lang, String title, int episode) throws IOException {
        List<DirItem> dirs = getCachedDirectoryList(rootUrl);
        DirItem bestDir = pickBestAnimeDir(dirs, title);
        if (bestDir == null) return Collections.emptyList();

        String folderUrl = normalizeHref(bestDir.href);
        String html = fetchString(folderUrl);
        return parseAnimeFolderHtml(html, episode, lang);
    }

    private static List<DirItem> getCachedDirectoryList(String rootUrl) throws IOException {
        DirCacheEntry cached = dirCache.get(rootUrl);
        long now = System.currentTimeMillis();
        if (cached != null && (now - cached.fetchedAtMs) < CACHE_TTL_MS) {
            return cached.items;
        }
        String html = fetchString(rootUrl);
        List<DirItem> parsed = parseRootDirectoryHtml(html);
        if (!parsed.isEmpty()) {
            dirCache.put(rootUrl, new DirCacheEntry(parsed, now));
        }
        return parsed;
    }

    public static List<DirItem> parseRootDirectoryHtml(String html) {
        List<DirItem> items = new ArrayList<>();
        if (html == null || html.isEmpty()) return items;
        Document doc = Jsoup.parse(html);
        Elements links = doc.select("a[href*='dirlist.php?dir=subtitles']");
        for (Element a : links) {
            String href = a.attr("href").trim();
            if (href.contains("sort=") || href.endsWith("subtitles%2F") || href.endsWith("subtitles%2Fjapanese%2F")) {
                continue;
            }
            String text = a.text().trim();
            if (!text.isEmpty() && !"Parent Directory".equalsIgnoreCase(text) && !"Japanese subtitles".equalsIgnoreCase(text)) {
                items.add(new DirItem(text, href));
            }
        }
        return items;
    }

    static DirItem pickBestAnimeDir(List<DirItem> dirs, String title) {
        if (dirs == null || dirs.isEmpty() || title == null || title.trim().isEmpty()) return null;
        List<String> variants = new ArrayList<>();
        variants.add(title.trim());
        for (String alias : id.shisen.app.data.service.InternetArchiveClient.getRawSearchAliases(title)) {
            if (!variants.contains(alias)) variants.add(alias);
        }
        String wordReplaced = title.trim().replaceAll("(?i)\\b0?2\\b", "Zero Two");
        if (!variants.contains(wordReplaced)) variants.add(wordReplaced);

        DirItem best = null;
        int bestScore = 0;
        for (String v : variants) {
            Anime queryAnime = new Anime();
            queryAnime.title = v;
            queryAnime.romajiTitle = v;
            String cleanQuery = TitleMatcher.cleanSearchQuery(v);
            String normQuery = TitleMatcher.normalize(cleanQuery);

            for (DirItem d : dirs) {
                Anime cand = new Anime();
                cand.title = d.name;
                cand.romajiTitle = d.name;
                int score = TitleMatcher.matchScore(queryAnime, cand, v, v);
                if (score < 65 && !normQuery.isEmpty()) {
                    String normDir = TitleMatcher.normalize(d.name);
                    if (normDir.equals(normQuery)) {
                        score = 95;
                    } else if ((normQuery.length() >= 8 && normDir.contains(normQuery))
                            || (normDir.length() >= 12 && normQuery.contains(normDir))) {
                        score = 76;
                    }
                }
                if (score > bestScore && score >= 65) {
                    bestScore = score;
                    best = d;
                }
            }
        }
        return best;
    }

    public static List<SubtitleSearchResult> parseAnimeFolderHtml(String html, int episode, String lang) {
        List<SubtitleSearchResult> exact = new ArrayList<>();
        List<SubtitleSearchResult> packs = new ArrayList<>();
        if (html == null || html.isEmpty()) return exact;

        Document doc = Jsoup.parse(html);
        Elements links = doc.select("a[href]");
        String prefix = "ja".equalsIgnoreCase(lang) ? "[JP] " : "[EN] ";
        for (Element a : links) {
            String href = a.attr("href").trim();
            String label = a.text().trim();
            if (href.isEmpty() || href.contains("dirlist.php") || label.isEmpty()) continue;

            String low = (label + " " + href).toLowerCase(Locale.US);
            boolean isSub = low.contains(".srt") || low.contains(".ass") || low.contains(".vtt");
            boolean isZip = low.contains(".zip");
            if (!isSub && !isZip) continue;

            String fullUrl = normalizeHref(href);
            if (isSub) {
                int ep = extractEpisodeNumber(label);
                if (ep == episode || (episode <= 1 && ep == 0)) {
                    exact.add(new SubtitleSearchResult(prefix + label, fullUrl, lang));
                }
            } else {
                packs.add(new SubtitleSearchResult(prefix + label, fullUrl, lang));
            }
        }
        exact.addAll(packs);
        return exact;
    }

    public static void downloadAndParseAsync(String downloadUrl, int targetEpisode, DownloadCallback callback) {
        new Thread(() -> {
            try {
                OkHttpClient client = HttpClientProvider.getClient();
                Request req = new Request.Builder()
                        .url(downloadUrl)
                        .header("User-Agent", HttpClientProvider.USER_AGENT)
                        .header("Referer", BASE_URL + "/")
                        .build();
                try (Response resp = client.newCall(req).execute()) {
                    if (!resp.isSuccessful() || resp.body() == null) {
                        if (callback != null) callback.onError("Gagal unduh Kitsunekko: HTTP " + resp.code());
                        return;
                    }
                    byte[] bytes = resp.body().bytes();
                    String content = null;
                    if (downloadUrl.toLowerCase(Locale.US).contains(".zip")) {
                        content = extractMatchingSubFromZip(bytes, targetEpisode);
                    } else {
                        content = decodeBestEffort(bytes);
                    }
                    if (content == null || content.trim().isEmpty()) {
                        if (callback != null) callback.onError("Subtitle Kitsunekko kosong");
                        return;
                    }
                    List<SubtitleCue> cues = SubtitleParser.parse(content);
                    if (cues.isEmpty()) {
                        if (callback != null) callback.onError("Format subtitle Kitsunekko tidak didukung");
                        return;
                    }
                    if (callback != null) callback.onSuccess(cues);
                }
            } catch (Exception e) {
                if (callback != null) callback.onError("Error Kitsunekko: " + e.getMessage());
            }
        }).start();
    }

    static String extractMatchingSubFromZip(byte[] zipBytes, int targetEpisode) throws IOException {
        String firstFallback = null;
        String exactSignsFallback = null;
        int subEntryCount = 0;
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) continue;
                String name = entry.getName();
                String low = name.toLowerCase(Locale.US);
                if (low.contains("__macosx/") || low.contains("/._") || low.startsWith("._")) continue;
                if (!low.endsWith(".srt") && !low.endsWith(".ass") && !low.endsWith(".vtt")) continue;

                subEntryCount++;
                byte[] entryBytes = readEntryBytes(zis);
                String decoded = decodeBestEffort(entryBytes);
                boolean isSigns = low.contains("signs") || low.contains("songs") || low.contains("forced");
                if (firstFallback == null || (!isSigns && (firstFallback.isEmpty()))) {
                    if (!isSigns || firstFallback == null) firstFallback = decoded;
                }
                int ep = extractEpisodeNumber(name);
                if (ep == targetEpisode) {
                    if (!isSigns) {
                        return decoded;
                    }
                    if (exactSignsFallback == null) {
                        exactSignsFallback = decoded;
                    }
                }
            }
        }
        if (exactSignsFallback != null) return exactSignsFallback;
        return (targetEpisode <= 1 || subEntryCount <= 1) ? firstFallback : null;
    }

    private static byte[] readEntryBytes(ZipInputStream zis) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = zis.read(buf)) != -1) {
            baos.write(buf, 0, n);
        }
        return baos.toByteArray();
    }

    private static String decodeBestEffort(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return "";
        if (bytes.length >= 2 && ((bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xFE)
                || (bytes[0] == (byte) 0xFE && bytes[1] == (byte) 0xFF))) {
            return new String(bytes, StandardCharsets.UTF_16);
        }
        String utf8 = new String(bytes, StandardCharsets.UTF_8);
        if (!utf8.contains("\uFFFD")) {
            return utf8;
        }
        try {
            return new String(bytes, Charset.forName("Shift_JIS"));
        } catch (Exception ignored) {
            return utf8;
        }
    }

    static int extractEpisodeNumber(String filename) {
        if (filename == null || filename.isEmpty()) return 0;
        String base = filename;
        int slash = base.lastIndexOf('/');
        if (slash >= 0) base = base.substring(slash + 1);
        int dot = base.lastIndexOf('.');
        if (dot > 0) base = base.substring(0, dot);
        String cleaned = base.replaceAll("\\[[^\\]]*]|\\([^)]*\\)", " ");
        cleaned = YEAR_RE.matcher(cleaned).replaceAll(" ");
        Matcher m = EP_FILE_RE.matcher(cleaned);
        int last = 0;
        while (m.find()) {
            try {
                int v = Integer.parseInt(m.group(1));
                if (v > 0 && v < 1900) last = v;
            } catch (NumberFormatException ignored) {}
        }
        return last;
    }

    private static String normalizeHref(String href) {
        if (href.startsWith("http://") || href.startsWith("https://")) return href;
        if (href.startsWith("//")) return "https:" + href;
        if (href.startsWith("/")) return BASE_URL + href;
        return BASE_URL + "/" + href;
    }

    private static String fetchString(String url) throws IOException {
        OkHttpClient client = HttpClientProvider.getClient().newBuilder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(18, TimeUnit.SECONDS)
                .build();
        Request req = new Request.Builder()
                .url(url)
                .header("User-Agent", HttpClientProvider.USER_AGENT)
                .header("Referer", BASE_URL + "/")
                .build();
        try (Response resp = client.newCall(req).execute()) {
            if (!resp.isSuccessful() || resp.body() == null) {
                throw new IOException("Kitsunekko HTTP " + resp.code());
            }
            return resp.body().string();
        }
    }
}
