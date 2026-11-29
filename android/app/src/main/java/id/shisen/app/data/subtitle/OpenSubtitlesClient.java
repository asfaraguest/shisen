package id.shisen.app.data.subtitle;

import id.shisen.app.data.service.HttpClientProvider;
import id.shisen.app.util.TitleMatcher;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public class OpenSubtitlesClient {

    public static class SubtitleSearchResult {
        public String fileId;
        public String filename;
        public String downloadUrl;
        public int downloads;

        public SubtitleSearchResult(String fileId, String filename, String downloadUrl, int downloads) {
            this.fileId = fileId;
            this.filename = filename;
            this.downloadUrl = downloadUrl;
            this.downloads = downloads;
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

    private static final Pattern AD_PATTERN = Pattern.compile(
            "(?i)(opensubtitles|subdl|subtitles downloaded from|sync and correct|synchronize|advertisement|www\\.)"
    );

    public static void searchIndonesianAsync(String title, int episode, SearchCallback callback) {
        searchAsync(title, episode, false, "id", callback);
    }

    public static void searchAsync(String title, int episode, boolean isMovie, String langMode, SearchCallback callback) {
        new Thread(() -> {
            try {
                int season = TitleMatcher.extractSeasonNumber(title);
                OkHttpClient client = HttpClientProvider.getClient().newBuilder()
                        .connectTimeout(3, TimeUnit.SECONDS)
                        .readTimeout(3, TimeUnit.SECONDS)
                        .build();
                String cleanTitle = cleanAnimeTitle(title);
                String imdbId = resolveImdbId(client, cleanTitle, isMovie);

                List<SubtitleSearchResult> results = new ArrayList<>();
                if (!imdbId.isEmpty()) {
                    // Movie memakai /subtitles/movie/{imdbId}.json; series memakai /subtitles/series/{imdbId}:S:E.json
                    String stremioUrl = isMovie
                            ? "https://opensubtitles-v3.strem.io/subtitles/movie/" + imdbId + ".json"
                            : "https://opensubtitles-v3.strem.io/subtitles/series/" + imdbId + ":" + season + ":" + episode + ".json";
                    Request req = new Request.Builder()
                            .url(stremioUrl)
                            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/124.0.0.0")
                            .build();

                    try (Response resp = client.newCall(req).execute()) {
                        if (resp.isSuccessful() && resp.body() != null) {
                            results.addAll(parseStremioSubtitles(resp.body().string(), langMode));
                        }
                    } catch (Exception ignored) {}
                }

                if (callback != null) {
                    callback.onSuccess(results);
                }
            } catch (Exception e) {
                if (callback != null) callback.onError("Gagal mencari OpenSubtitles: " + e.getMessage());
            }
        }).start();
    }

    public static List<SubtitleSearchResult> parseStremioSubtitles(String jsonStr, String langMode) {
        List<SubtitleSearchResult> idList = new ArrayList<>();
        List<SubtitleSearchResult> enList = new ArrayList<>();
        if (jsonStr == null || jsonStr.isEmpty()) return idList;
        try {
            JSONObject json = new JSONObject(jsonStr);
            JSONArray subs = json.optJSONArray("subtitles");
            if (subs == null) return idList;
            boolean wantId = "id".equalsIgnoreCase(langMode) || "both".equalsIgnoreCase(langMode);
            boolean wantEn = "en".equalsIgnoreCase(langMode) || "eng".equalsIgnoreCase(langMode) || "both".equalsIgnoreCase(langMode);
            for (int i = 0; i < subs.length(); i++) {
                JSONObject sub = subs.optJSONObject(i);
                if (sub == null) continue;
                String lang = sub.optString("lang", "").toLowerCase(Locale.US);
                String fileId = sub.optString("id", String.valueOf(i));
                String dlUrl = sub.optString("url", "");
                if (dlUrl.isEmpty()) continue;

                boolean isId = "id".equals(lang) || "ind".equals(lang) || "indonesian".equals(lang);
                boolean isEn = "en".equals(lang) || "eng".equals(lang) || "english".equals(lang);
                if (wantId && isId) {
                    idList.add(new SubtitleSearchResult(fileId, "[ID] OpenSubtitles #" + fileId, dlUrl, 100));
                } else if (wantEn && isEn) {
                    enList.add(new SubtitleSearchResult(fileId, "[EN] OpenSubtitles #" + fileId, dlUrl, 90));
                }
            }
        } catch (Exception ignored) {}
        idList.addAll(enList);
        return idList;
    }

    public static void downloadAndParseAsync(String downloadUrl, DownloadCallback callback) {
        new Thread(() -> {
            try {
                OkHttpClient client = HttpClientProvider.getClient();
                Request req = new Request.Builder()
                        .url(downloadUrl)
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/124.0.0.0")
                        .header("Referer", "https://opensubtitles.org/")
                        .build();

                try (Response resp = client.newCall(req).execute()) {
                    if (!resp.isSuccessful() || resp.body() == null) {
                        if (callback != null) callback.onError("Gagal mengunduh subtitle OpenSubtitles: HTTP " + resp.code());
                        return;
                    }

                    String rawContent = resp.body().string();
                    List<SubtitleCue> cues = SubtitleParser.parse(rawContent);
                    if (cues.isEmpty()) {
                        if (callback != null) callback.onError("Subtitle OpenSubtitles kosong");
                        return;
                    }

                    // Hapus watermark/iklan dan terapkan leksikon universal
                    List<SubtitleCue> cleanCues = SmartLexicon.sanitizeAdsAndWatermarks(cues);
                    for (SubtitleCue c : cleanCues) {
                        c.text = SmartLexicon.applyUniversalLexicon(c.text);
                    }

                    if (callback != null) callback.onSuccess(cleanCues);
                }
            } catch (Exception e) {
                if (callback != null) callback.onError("Error mengunduh OpenSubtitles: " + e.getMessage());
            }
        }).start();
    }

    private static String resolveImdbId(OkHttpClient client, String cleanTitle, boolean isMovie) {
        String catalogType = isMovie ? "movie" : "series";
        try {
            String cinemetaUrl = "https://v3-cinemeta.strem.io/catalog/" + catalogType + "/top/search=" + URLEncoder.encode(cleanTitle, "UTF-8") + ".json";
            Request req = new Request.Builder().url(cinemetaUrl).build();
            try (Response resp = client.newCall(req).execute()) {
                if (resp.isSuccessful() && resp.body() != null) {
                    JSONObject json = new JSONObject(resp.body().string());
                    JSONArray metas = json.optJSONArray("metas");
                    if (metas != null && metas.length() > 0) {
                        for (int i = 0; i < Math.min(metas.length(), 4); i++) {
                            JSONObject m = metas.getJSONObject(i);
                            String imdb = m.optString("imdb_id", m.optString("id", ""));
                            String name = m.optString("name", "");
                            if (imdb.startsWith("tt")) {
                                if (name.isEmpty() || TitleMatcher.isTitleMatch(cleanTitle, name)) {
                                    return imdb;
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    private static String cleanAnimeTitle(String title) {
        if (title == null) return "";
        String t = title.replaceAll("(?i)\\b(season\\s*\\d+|\\d+(?:nd|rd|th|st)\\s*season|part\\s*\\d+|cour\\s*\\d+|s\\d+)\\b", "");
        t = t.replaceAll("\\([^)]*\\)", " ");
        t = t.replaceAll("\\[[^\\]]*\\]", " ");
        return t.replaceAll("\\s+", " ").trim();
    }
}
