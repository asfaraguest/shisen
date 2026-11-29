package id.shisen.app.data.service;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import id.shisen.app.data.model.Anime;
import id.shisen.app.data.model.Episode;
import id.shisen.app.data.model.StreamSource;
import id.shisen.app.data.model.SubtitleTrack;
import id.shisen.app.util.TitleMatcher;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Fallback Tier 4 berbasis Internet Archive (guest-only, direct MP4)
 * untuk judul klasik/langka seperti Tekken Chinmi yang absen di aggregator modern.
 */
public class InternetArchiveClient {

    public static final String ARCHIVE_BASE = "https://archive.org";
    private static final Pattern BRACKET_TAG_RE = Pattern.compile("\\[[^\\]]*]|\\([^)]*\\)");
    private static final Pattern YEAR_RE = Pattern.compile("\\b(?:19|20)\\d{2}\\b");
    private static final Pattern EXPLICIT_EP_RE = Pattern.compile("(?i)(?:ep(?:isode)?|e)[\\s._-]*0*(\\d{1,4})\\b");
    private static final Pattern SEPARATOR_EP_RE = Pattern.compile("(?:^|[\\s._-])0*(\\d{1,4})(?=[\\s._-]|$)");

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Throwable t);
    }

    public static void searchAndResolve(Anime anime, Episode episode, Callback<StreamSource> callback) {
        if (anime == null || episode == null) {
            callback.onError(new IllegalArgumentException("Anime atau episode kosong"));
            return;
        }
        HttpClientProvider.execute(() -> {
            try {
                List<String> terms = collectSearchTerms(anime);
                if (terms.isEmpty()) {
                    callback.onError(new IOException("Judul tidak valid untuk Internet Archive"));
                    return;
                }

                StringBuilder q = new StringBuilder("(");
                for (int i = 0; i < terms.size(); i++) {
                    if (i > 0) q.append(" OR ");
                    q.append("\"").append(terms.get(i).replace("\"", "")).append("\"");
                }
                q.append(") AND mediatype:movies");

                String searchUrl = ARCHIVE_BASE + "/advancedsearch.php?q=" + URLEncoder.encode(q.toString(), "UTF-8")
                        + "&fl[]=identifier,title,description,downloads&sort[]=downloads+desc&rows=8&output=json";
                String searchBody = fetchString(searchUrl);
                List<String> identifiers = parseCandidateIdentifiers(searchBody, anime);
                if (identifiers.isEmpty()) {
                    callback.onError(new IOException("Anime tidak ditemukan di Internet Archive"));
                    return;
                }

                for (String ident : identifiers) {
                    try {
                        String metaBody = fetchString(ARCHIVE_BASE + "/metadata/" + URLEncoder.encode(ident, "UTF-8"));
                        StreamSource source = resolveEpisodeFromMetadata(ident, metaBody, episode.number);
                        if (source != null && !source.url.isEmpty()) {
                            if (source.subtitles.isEmpty()) {
                                attachArchiveBundleSubtitles(ident, metaBody, episode.number, source);
                            }
                            callback.onSuccess(source);
                            return;
                        }
                    } catch (Exception ignored) {}
                }
                callback.onError(new IOException("Episode " + episode.number + " tidak ditemukan di Internet Archive"));
            } catch (Throwable t) {
                callback.onError(t);
            }
        });
    }

    static List<String> collectSearchTerms(Anime anime) {
        Set<String> set = new LinkedHashSet<>();
        addTerm(set, anime.romajiTitle);
        addTerm(set, anime.title);
        if (anime.nativeTitle != null && !anime.nativeTitle.trim().isEmpty() && !"null".equalsIgnoreCase(anime.nativeTitle)) {
            set.add(anime.nativeTitle.trim());
        }
        return new ArrayList<>(set);
    }

    private static void addTerm(Set<String> out, String raw) {
        if (raw == null) return;
        String clean = TitleMatcher.cleanSearchQuery(raw).trim();
        if (!clean.isEmpty() && !"null".equalsIgnoreCase(clean)) {
            out.add(clean);
        }
    }

    /** Urutkan identifier kandidat: cocokkan judul & prioritaskan rilis asli/Inggris di atas dub/sub non-EN/ID. */
    public static List<String> parseCandidateIdentifiers(String searchJson, Anime anime) {
        List<ScoredId> scored = new ArrayList<>();
        try {
            JSONObject root = new JSONObject(searchJson);
            JSONObject resp = root.optJSONObject("response");
            JSONArray docs = resp != null ? resp.optJSONArray("docs") : null;
            if (docs == null) return Collections.emptyList();

            String primary = anime != null ? anime.getDisplayTitle("") : "";
            String secondary = anime != null ? anime.getSecondaryEnglishTitle() : "";
            for (int i = 0; i < docs.length(); i++) {
                JSONObject doc = docs.optJSONObject(i);
                if (doc == null) continue;
                String ident = doc.optString("identifier", "").trim();
                String title = doc.optString("title", "").trim();
                String desc = doc.optString("description", "");
                if (ident.isEmpty()) continue;

                Anime cand = new Anime();
                cand.title = title;
                cand.romajiTitle = title;
                String combined = title + " " + ident + " " + desc;
                int match = anime != null ? TitleMatcher.matchScore(anime, cand, primary, secondary) : 50;
                if (match < 40 && !containsAnyTerm(combined, anime)) {
                    continue;
                }

                String low = combined.toLowerCase(Locale.US);
                int pref = match * 10;
                if (low.contains("japanese") || low.contains("english")) pref += 40;
                if (low.contains("sub-roro") || low.contains("arabic") || low.contains("kor")) pref -= 30;
                scored.add(new ScoredId(ident, pref));
            }
        } catch (Exception ignored) {}

        Collections.sort(scored, (a, b) -> Integer.compare(b.score, a.score));
        List<String> out = new ArrayList<>(scored.size());
        for (ScoredId s : scored) out.add(s.id);
        return out;
    }

    private static boolean containsAnyTerm(String hay, Anime anime) {
        if (anime == null || hay == null) return false;
        String rawLow = hay.toLowerCase(Locale.US);
        String normHay = TitleMatcher.normalize(hay);
        for (String term : collectSearchTerms(anime)) {
            if (!term.isEmpty() && rawLow.contains(term.toLowerCase(Locale.US))) {
                return true;
            }
            String normTerm = TitleMatcher.normalize(term);
            if (!normTerm.isEmpty() && normHay.contains(normTerm)) return true;
        }
        return false;
    }

    /** Ekstrak URL MP4/MKV episode target & subtitle pendamping dari respons metadata Archive.org. */
    public static StreamSource resolveEpisodeFromMetadata(String identifier, String metadataJson, int targetEp) {
        if (identifier == null || identifier.isEmpty() || metadataJson == null || metadataJson.isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(metadataJson);
            JSONArray files = root.optJSONArray("files");
            if (files == null) return null;

            String bestVideoName = null;
            int bestVideoScore = Integer.MIN_VALUE;
            List<String> subFiles = new ArrayList<>();

            for (int i = 0; i < files.length(); i++) {
                JSONObject f = files.optJSONObject(i);
                if (f == null) continue;
                String name = f.optString("name", "");
                if (name.isEmpty() || name.contains(".thumbs/")) continue;
                String low = name.toLowerCase(Locale.US);

                if (low.endsWith(".srt") || low.endsWith(".vtt") || low.endsWith(".ass")) {
                    int subEp = extractEpisodeNumber(name);
                    if (subEp == targetEp || (targetEp == 1 && subEp <= 0)) {
                        subFiles.add(name);
                    }
                    continue;
                }

                boolean isMp4 = low.endsWith(".mp4");
                boolean isMkv = low.endsWith(".mkv");
                if (!isMp4 && !isMkv) continue;

                int epNum = extractEpisodeNumber(name);
                if (epNum != targetEp) continue;

                int score = isMp4 ? 100 : 50;
                if ("original".equalsIgnoreCase(f.optString("source", ""))) score += 20;
                if (score > bestVideoScore) {
                    bestVideoScore = score;
                    bestVideoName = name;
                }
            }

            if (bestVideoName == null) return null;
            String videoUrl = buildDownloadUrl(identifier, bestVideoName);
            StreamSource source = new StreamSource(videoUrl, "SD", "Internet Archive (" + identifier + ")", false);
            source.provider = "archive";
            for (String subName : subFiles) {
                String subUrl = buildDownloadUrl(identifier, subName);
                String lang = SubtitleTrack.inferLanguage(subName, "");
                source.subtitles.add(new SubtitleTrack(subUrl, lang, subName, false, ARCHIVE_BASE + "/"));
            }
            return source;
        } catch (Exception e) {
            return null;
        }
    }

    /** Ekstrak daftar subtitle dari arsip .rar/.zip via Archive.org View Archive (/download/{id}/{archive}/). */
    private static void attachArchiveBundleSubtitles(String identifier, String metadataJson, int targetEp, StreamSource target) {
        try {
            JSONObject root = new JSONObject(metadataJson);
            JSONArray files = root.optJSONArray("files");
            if (files == null) return;
            for (int i = 0; i < files.length(); i++) {
                JSONObject f = files.optJSONObject(i);
                if (f == null) continue;
                String name = f.optString("name", "");
                String low = name.toLowerCase(Locale.US);
                if (!low.endsWith(".rar") && !low.endsWith(".zip")) continue;
                String dirUrl = buildDownloadUrl(identifier, name) + "/";
                try {
                    String html = fetchString(dirUrl);
                    List<SubtitleTrack> found = parseViewArchiveHtml(html, name, targetEp);
                    if (!found.isEmpty()) {
                        target.subtitles.addAll(found);
                        return;
                    }
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
    }

    /** Parser murni HTML Archive.org View Archive untuk menemukan berkas .srt/.ass/.vtt episode target. */
    public static List<SubtitleTrack> parseViewArchiveHtml(String html, String archiveName, int targetEp) {
        List<SubtitleTrack> tracks = new ArrayList<>();
        if (html == null || html.isEmpty()) return tracks;
        org.jsoup.nodes.Document doc = org.jsoup.Jsoup.parse(html);
        for (org.jsoup.nodes.Element a : doc.select("a[href]")) {
            String href = a.attr("href").trim();
            String label = a.text().trim();
            String check = (label + " " + href).toLowerCase(Locale.US);
            if (!check.contains(".srt") && !check.contains(".ass") && !check.contains(".vtt")) continue;

            int epNum = extractEpisodeNumber(label.isEmpty() ? href : label);
            if (epNum != targetEp && !(targetEp == 1 && epNum == 0)) continue;

            String fullUrl = href;
            if (fullUrl.startsWith("//")) {
                fullUrl = "https:" + fullUrl;
            } else if (fullUrl.startsWith("/")) {
                fullUrl = ARCHIVE_BASE + fullUrl;
            } else if (!fullUrl.startsWith("http")) {
                continue;
            }
            String displayName = !label.isEmpty() ? label : href;
            int slash = displayName.lastIndexOf('/');
            if (slash >= 0) displayName = displayName.substring(slash + 1);
            String lang = SubtitleTrack.inferLanguage((archiveName != null ? archiveName : "") + " " + displayName, "");
            String prefix = "ja".equals(lang) ? "[JA] " : "id".equals(lang) ? "[ID] " : "[EN] ";
            tracks.add(new SubtitleTrack(fullUrl, lang, prefix + displayName, false, ARCHIVE_BASE + "/"));
        }
        return tracks;
    }

    /** Ekstrak nomor episode dari nama berkas Archive.org sambil mengabaikan tag CRC/codec/tahun. */
    public static int extractEpisodeNumber(String filename) {
        if (filename == null || filename.isEmpty()) return 0;
        String base = filename;
        int slash = base.lastIndexOf('/');
        if (slash >= 0) base = base.substring(slash + 1);
        int dot = base.lastIndexOf('.');
        if (dot > 0) base = base.substring(0, dot);

        // Cek nomor episode di dalam kurung kotak terlebih dahulu (mis. [01], [Tekken_Chinmi][01])
        Matcher bracketNum = Pattern.compile("\\[0*(\\d{1,3})]").matcher(base);
        while (bracketNum.find()) {
            try {
                int n = Integer.parseInt(bracketNum.group(1));
                if (n > 0 && n < 1900) return n;
            } catch (NumberFormatException ignored) {}
        }

        String cleaned = BRACKET_TAG_RE.matcher(base).replaceAll(" ");
        cleaned = YEAR_RE.matcher(cleaned).replaceAll(" ");

        Matcher mExp = EXPLICIT_EP_RE.matcher(cleaned);
        if (mExp.find()) {
            try { return Integer.parseInt(mExp.group(1)); } catch (NumberFormatException ignored) {}
        }

        Matcher mSep = SEPARATOR_EP_RE.matcher(cleaned);
        int lastNum = 0;
        while (mSep.find()) {
            try {
                int val = Integer.parseInt(mSep.group(1));
                if (val > 0 && val < 1900) lastNum = val;
            } catch (NumberFormatException ignored) {}
        }
        return lastNum;
    }

    static String buildDownloadUrl(String identifier, String filePath) {
        String[] parts = filePath.split("/");
        StringBuilder sb = new StringBuilder(ARCHIVE_BASE).append("/download/").append(identifier);
        for (String p : parts) {
            try {
                sb.append("/").append(URLEncoder.encode(p, "UTF-8").replace("+", "%20"));
            } catch (Exception e) {
                sb.append("/").append(p);
            }
        }
        return sb.toString();
    }

    private static String fetchString(String url) throws IOException {
        OkHttpClient client = HttpClientProvider.getClient();
        Request req = new Request.Builder()
                .url(url)
                .header("User-Agent", HttpClientProvider.USER_AGENT)
                .build();
        try (Response resp = client.newCall(req).execute()) {
            if (!resp.isSuccessful() || resp.body() == null) {
                throw new IOException("Archive HTTP " + resp.code());
            }
            return resp.body().string();
        }
    }

    private static final class ScoredId {
        final String id;
        final int score;
        ScoredId(String id, int score) {
            this.id = id;
            this.score = score;
        }
    }
}
