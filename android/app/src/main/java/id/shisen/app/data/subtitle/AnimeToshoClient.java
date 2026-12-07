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
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AnimeToshoClient {

    public static class SubtitleSearchResult {
        public String id;
        public String filename;
        public String downloadUrl;
        public String source;
        public int downloads;

        public SubtitleSearchResult(String id, String filename, String downloadUrl, String source, int downloads) {
            this.id = id;
            this.filename = filename;
            this.downloadUrl = downloadUrl;
            this.source = source;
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

    private static final Pattern ATTACHMENT_RE = Pattern.compile(
            "<a[^>]+href=[\"'](/download/\\d+/subs/file/(\\d+))[\"'][^>]*>([^<]+)</a>",
            Pattern.CASE_INSENSITIVE
    );

    public static void searchIndonesianAsync(String title, int episode, SearchCallback callback) {
        searchAsync(title, episode, false, false, callback);
    }

    public static void searchAsync(String title, int episode, boolean isMovie, boolean includeEnglish, SearchCallback callback) {
        new Thread(() -> {
            try {
                int season = TitleMatcher.extractSeasonNumber(title);
                String cleanTitle = cleanAnimeTitle(title);
                List<String> titleVariants = new ArrayList<>();
                titleVariants.add(cleanTitle);
                for (String alias : id.shisen.app.data.service.InternetArchiveClient.getRawSearchAliases(cleanTitle)) {
                    if (!titleVariants.contains(alias)) {
                        titleVariants.add(alias);
                    }
                }
                List<String> queries = new ArrayList<>();
                String epTwo = String.format(Locale.US, "%02d", episode);
                if (!isMovie && includeEnglish && isBakuganSeason1Title(cleanTitle)) {
                    queries.add("HnY Bakugan Battle Brawlers " + epTwo);
                }
                for (String tv : titleVariants) {
                    if (isMovie) {
                        queries.add(tv);
                    } else {
                        if (season > 1) {
                            queries.add(tv + " S" + String.format(Locale.US, "%02d", season) + "E" + epTwo);
                        } else {
                            queries.add(tv + " S01E" + epTwo);
                        }
                        queries.add(tv + " " + epTwo);
                    }
                }

                OkHttpClient client = HttpClientProvider.getClient().newBuilder()
                        .connectTimeout(2, java.util.concurrent.TimeUnit.SECONDS)
                        .readTimeout(2, java.util.concurrent.TimeUnit.SECONDS)
                        .build();
                List<SubtitleSearchResult> idResults = new ArrayList<>();
                List<SubtitleSearchResult> enResults = new ArrayList<>();

                for (String q : queries) {
                    if (!idResults.isEmpty() || (includeEnglish && !enResults.isEmpty())) break;
                    String url = "https://feed.animetosho.net/json?q=" + URLEncoder.encode(q, "UTF-8");
                    Request req = new Request.Builder()
                            .url(url)
                            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/124.0.0.0")
                            .build();

                    try (Response resp = client.newCall(req).execute()) {
                        if (!resp.isSuccessful() || resp.body() == null) continue;
                        String body = resp.body().string();
                        JSONArray items = new JSONArray(body);

                        // Prioritaskan rilis per-episode (non-BATCH) karena attachment .ass/.srt episode lebih terjamin
                        List<String[]> singleEntries = new ArrayList<>();
                        List<String[]> batchEntries = new ArrayList<>();
                        for (int i = 0; i < Math.min(items.length(), 20); i++) {
                            JSONObject it = items.getJSONObject(i);
                            String torrentTitle = it.optString("article_title", it.optString("title", it.optString("torrent_name", "")));
                            String tId = it.optString("id", "");
                            if (tId.isEmpty()) continue;

                            if (!isMatchingTorrent(torrentTitle, cleanTitle, season, episode, isMovie, includeEnglish)) {
                                continue;
                            }
                            if (torrentTitle.toLowerCase(Locale.US).contains("batch")) {
                                batchEntries.add(new String[]{tId, torrentTitle});
                            } else {
                                singleEntries.add(new String[]{tId, torrentTitle});
                            }
                        }
                        List<String[]> orderedEntries = new ArrayList<>(singleEntries.size() + batchEntries.size());
                        orderedEntries.addAll(singleEntries);
                        orderedEntries.addAll(batchEntries);

                        int viewsFetched = 0;
                        for (String[] entry : orderedEntries) {
                            String tId = entry[0];
                            String torrentTitle = entry[1];
                            if (viewsFetched >= 4 || !idResults.isEmpty() || (includeEnglish && !enResults.isEmpty())) break;
                            viewsFetched++;
                            String viewUrl = "https://animetosho.net/view/" + tId;
                            Request viewReq = new Request.Builder().url(viewUrl).build();
                            try (Response viewResp = client.newCall(viewReq).execute()) {
                                if (!viewResp.isSuccessful() || viewResp.body() == null) continue;
                                String html = viewResp.body().string();

                                Matcher m = ATTACHMENT_RE.matcher(html);
                                while (m.find()) {
                                    String href = m.group(1);
                                    String fileId = m.group(2);
                                    String label = m.group(3).trim();
                                    String dlUrl = "https://animetosho.net" + href;

                                    if (isSignsOnlyLabel(label) || !isAttachmentMatchingEpisode(label, episode, isMovie)) {
                                        continue;
                                    }
                                    if (isIndonesianLabel(label)) {
                                        idResults.add(new SubtitleSearchResult("at_" + fileId, "[ID] " + label, dlUrl, "AnimeTosho", 0));
                                    } else if (includeEnglish && isFallbackEnglishOrUndLabel(label, torrentTitle)) {
                                        enResults.add(new SubtitleSearchResult("at_" + fileId, "[EN] " + label, dlUrl, "AnimeTosho", 0));
                                    }
                                }
                            }
                        }
                    } catch (Exception ignored) {}
                }

                idResults.addAll(enResults);
                if (callback != null) {
                    callback.onSuccess(idResults);
                }
            } catch (Exception e) {
                if (callback != null) callback.onError("Gagal mencari subtitle AnimeTosho: " + e.getMessage());
            }
        }).start();
    }

    private static boolean isBakuganSeason1Title(String cleanTitle) {
        if (cleanTitle == null) return false;
        String low = cleanTitle.toLowerCase(Locale.US);
        return (low.contains("bakugan") || low.contains("爆丸")) && !hasSequelTag(low);
    }

    private static boolean hasSequelTag(String textLow) {
        return textLow.contains("mechtanium") || textLow.contains("new vestroia")
                || textLow.contains("gundalian") || textLow.contains("battle planet")
                || textLow.contains("geogan") || textLow.contains("armored alliance")
                || textLow.contains("legends");
    }

    static boolean isMatchingTorrent(String torrentTitle, String cleanTitle, int season, int episode, boolean isMovie, boolean includeEnglish) {
        if (torrentTitle == null || torrentTitle.isEmpty()) return false;
        String tLow = torrentTitle.toLowerCase(Locale.US);
        String cLow = cleanTitle != null ? cleanTitle.toLowerCase(Locale.US) : "";
        String[] sequels = {"mechtanium", "new vestroia", "gundalian", "battle planet", "geogan", "armored alliance", "legends", "yokuryuu", "pterosaur"};
        for (String seq : sequels) {
            if (tLow.contains(seq) && !cLow.contains(seq)) {
                return false;
            }
        }
        if ((tLow.contains(".dubbed.") || tLow.contains(" dub]") || tLow.contains(" eng dub")) && !tLow.contains(" sub")) {
            return false;
        }
        if (isMovie) {
            if (Pattern.compile("\\bs\\d+e\\d+\\b|\\bep(?:isode)?\\s*\\d+\\b", Pattern.CASE_INSENSITIVE).matcher(tLow).find()) {
                return false;
            }
        } else {
            Pattern patSxxExx = Pattern.compile("\\bs0*" + season + "e0*" + episode + "\\b", Pattern.CASE_INSENSITIVE);
            Pattern patEp = Pattern.compile("\\bep(?:isode)?[\\s._-]*0*" + episode + "\\b", Pattern.CASE_INSENSITIVE);
            Pattern patIsolated = Pattern.compile("[\\s._\\[(-]0*" + episode + "(?:v\\d+)?[\\s._\\])-]", Pattern.CASE_INSENSITIVE);
            if (!patSxxExx.matcher(tLow).find() && !patEp.matcher(tLow).find() && !patIsolated.matcher(tLow).find()) {
                return false;
            }
            int torrentSeason = TitleMatcher.extractSeasonNumber(torrentTitle);
            if (season > 1 && torrentSeason == 1 && (tLow.contains("season 1") || tLow.contains("s01") || tLow.contains("1st season"))) {
                return false;
            }
            if (season == 1 && torrentSeason > 1) {
                return false;
            }
        }

        Set<String> cleanTokens = TitleMatcher.cleanTitleTokens(cleanTitle);
        if (!cleanTokens.isEmpty()) {
            Set<String> torrentTokens = TitleMatcher.cleanTitleTokens(torrentTitle);
            boolean matched = hasTokenOverlap(cleanTokens, torrentTokens);
            if (!matched) {
                for (String alias : id.shisen.app.data.service.InternetArchiveClient.getRawSearchAliases(cleanTitle)) {
                    if (hasTokenOverlap(TitleMatcher.cleanTitleTokens(alias), torrentTokens)) {
                        matched = true;
                        break;
                    }
                }
            }
            if (!matched) {
                return false;
            }
        }

        return includeEnglish || isLikelyIndonesianTorrent(tLow);
    }

    private static boolean hasTokenOverlap(Set<String> targetTokens, Set<String> torrentTokens) {
        if (targetTokens.isEmpty()) return true;
        int matchedTokens = 0;
        for (String tok : targetTokens) {
            if (torrentTokens.contains(tok)) matchedTokens++;
        }
        return (double) matchedTokens / targetTokens.size() >= 0.6;
    }

    public static void downloadAndParseAsync(String downloadUrl, DownloadCallback callback) {
        new Thread(() -> {
            try {
                OkHttpClient client = HttpClientProvider.getClient();
                Request req = new Request.Builder()
                        .url(downloadUrl)
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/124.0.0.0")
                        .header("Referer", "https://animetosho.net/")
                        .build();

                try (Response resp = client.newCall(req).execute()) {
                    if (!resp.isSuccessful() || resp.body() == null) {
                        if (callback != null) callback.onError("Gagal mengunduh subtitle: HTTP " + resp.code());
                        return;
                    }

                    byte[] rawBytes = resp.body().bytes();
                    String rawContent;
                    if (rawBytes.length >= 6 && rawBytes[0] == (byte) 0xFD && rawBytes[1] == '7' && rawBytes[2] == 'z' && rawBytes[3] == 'X' && rawBytes[4] == 'Z' && rawBytes[5] == 0x00) {
                        try (java.io.ByteArrayInputStream bais = new java.io.ByteArrayInputStream(rawBytes);
                             org.tukaani.xz.XZInputStream xzIn = new org.tukaani.xz.XZInputStream(bais);
                             java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream()) {
                            byte[] buf = new byte[8192];
                            int read;
                            while ((read = xzIn.read(buf)) != -1) {
                                baos.write(buf, 0, read);
                            }
                            rawContent = baos.toString("UTF-8");
                        }
                    } else {
                        rawContent = new String(rawBytes, java.nio.charset.StandardCharsets.UTF_8);
                    }

                    List<SubtitleCue> cues = SubtitleParser.parse(rawContent);
                    if (cues.isEmpty()) {
                        if (callback != null) callback.onError("Subtitle kosong atau format tidak didukung");
                        return;
                    }

                    // Sanitasi iklan/watermark dan terapkan leksikon universal
                    List<SubtitleCue> cleanCues = SmartLexicon.sanitizeAdsAndWatermarks(cues);
                    for (SubtitleCue c : cleanCues) {
                        c.text = SmartLexicon.applyUniversalLexicon(c.text);
                    }

                    if (callback != null) callback.onSuccess(cleanCues);
                }
            } catch (Exception e) {
                if (callback != null) callback.onError("Error mengunduh subtitle: " + e.getMessage());
            }
        }).start();
    }

    static boolean isAttachmentMatchingEpisode(String label, int targetEpisode, boolean isMovie) {
        if (isMovie || label == null || label.trim().isEmpty()) return true;
        String cleaned = label.replaceAll("(?i)\\btrack\\s*\\d+\\b", " ");
        cleaned = cleaned.replaceAll("(?i)\\b(?:x?264|x?265|h264|h265|10bit|8bit|aac|flac|ac3|1080p|720p|480p|360p)\\b", " ");
        int ep = id.shisen.app.data.service.InternetArchiveClient.extractEpisodeNumber(cleaned);
        return ep <= 0 || ep == targetEpisode;
    }

    private static boolean isIndonesianLabel(String label) {
        if (label == null) return false;
        String l = label.toLowerCase();
        return l.contains("[ind,") || l.contains("[ind ") || l.contains("(ind)") ||
                l.contains("indonesian") || l.contains("bahasa indonesia") ||
                l.contains("cr [ind") || l.contains("[may,") || l.contains("malay");
    }

    static boolean isEnglishLabel(String label) {
        if (label == null) return false;
        String l = label.toLowerCase(Locale.US);
        return l.contains("[eng,") || l.contains("[eng]") || l.contains("[enm,")
                || l.contains("[en]") || l.contains("english");
    }

    static boolean isFallbackEnglishOrUndLabel(String label, String torrentTitle) {
        if (isEnglishLabel(label)) return true;
        if (label == null) return false;
        String l = label.toLowerCase(Locale.US).trim();
        if (!(l.startsWith("und") || l.contains("[und"))) return false;
        String tLow = torrentTitle != null ? torrentTitle.toLowerCase(Locale.US) : "";
        boolean hasFansubHint = tLow.contains("subs") || tLow.contains(" sub");
        boolean nonEnRelease = tLow.contains("raws") || tLow.contains("esp") || tLow.contains("french")
                || tLow.contains("chs") || tLow.contains("cht") || tLow.contains("rus") || tLow.contains("arabic");
        return hasFansubHint && !nonEnRelease;
    }

    static boolean isSignsOnlyLabel(String label) {
        if (label == null) return false;
        String l = label.toLowerCase(Locale.US);
        return l.contains("signs") || l.contains("songs");
    }

    private static boolean isLikelyIndonesianTorrent(String titleLow) {
        if (titleLow == null) return false;
        return titleLow.contains("indonesia")
                || titleLow.contains("indonesian")
                || titleLow.contains("sub indo")
                || titleLow.contains("id-sub")
                || titleLow.contains("id sub")
                || titleLow.contains("[id]")
                || titleLow.contains("[ind]")
                || titleLow.contains("bahasa")
                || titleLow.contains("multi-sub")
                || titleLow.contains("multisub");
    }

    private static String cleanAnimeTitle(String title) {
        if (title == null) return "";
        String t = title.replaceAll("(?i)\\b(season\\s*\\d+|\\d+(?:nd|rd|th|st)\\s*season|part\\s*\\d+|cour\\s*\\d+|s\\d+)\\b", "");
        t = t.replaceAll("\\([^)]*\\)", " ");
        t = t.replaceAll("\\[[^\\]]*\\]", " ");
        return t.replaceAll("\\s+", " ").trim();
    }
}
