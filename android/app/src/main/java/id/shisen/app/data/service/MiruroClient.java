package id.shisen.app.data.service;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import id.shisen.app.data.model.Anime;
import id.shisen.app.data.model.Episode;
import id.shisen.app.data.model.StreamSource;
import id.shisen.app.data.model.SubtitleTrack;
import id.shisen.app.util.TitleMatcher;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Client HTTP/JSON murni untuk sumber streaming miruro.cx.
 */
public class MiruroClient {

    private static final String TAG = "MiruroClient";
    public static final String BASE_URL = "https://miruro.cx";

    private static final List<String> TRACK_PRIORITY = Arrays.asList("ssub", "sub", "dub");
    private static final List<String> PROVIDER_PRIORITY = Arrays.asList("sun", "hop");

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Throwable t);
    }

    private static Request.Builder newMiruroRequest(String url) {
        return new Request.Builder()
                .url(url)
                .header("User-Agent", HttpClientProvider.USER_AGENT)
                .header("Accept", "*/*")
                .header("Referer", BASE_URL + "/")
                .header("Sec-Fetch-Dest", "empty")
                .header("Sec-Fetch-Mode", "cors")
                .header("Sec-Fetch-Site", "same-origin");
    }

    private static String executeGet(String url) throws IOException {
        OkHttpClient client = HttpClientProvider.getClient();
        try (Response resp = client.newCall(newMiruroRequest(url).build()).execute()) {
            if (!resp.isSuccessful() || resp.body() == null) {
                throw new IOException("Miruro HTTP " + resp.code() + " untuk " + url);
            }
            return resp.body().string();
        }
    }

    /** Cari anime di Miruro berdasarkan AniList ID. */
    public static void searchByAnilistId(int anilistId, Callback<List<Anime>> callback) {
        HttpClientProvider.execute(() -> {
            try {
                callback.onSuccess(searchByAnilistIdSync(anilistId));
            } catch (Throwable t) {
                callback.onError(t);
            }
        });
    }

    public static List<Anime> searchByAnilistIdSync(int anilistId) throws Exception {
        if (anilistId <= 0) {
            throw new IllegalArgumentException("AniList ID tidak valid");
        }
        String url = BASE_URL + "/api/search/browse?anilist_id_in=" + anilistId + "&limit=50";
        return parseBrowseResponse(executeGet(url));
    }

    /** Cari anime di Miruro berdasarkan kata kunci judul. */
    public static void searchAnime(String query, Callback<List<Anime>> callback) {
        HttpClientProvider.execute(() -> {
            try {
                callback.onSuccess(searchAnimeSync(query));
            } catch (Throwable t) {
                callback.onError(t);
            }
        });
    }

    public static List<Anime> searchAnimeSync(String query) throws Exception {
        if (query == null || query.trim().isEmpty()) {
            throw new IllegalArgumentException("Query pencarian kosong");
        }
        String encoded = URLEncoder.encode(query.trim(), "UTF-8");
        String url = BASE_URL + "/api/search/browse?q=" + encoded + "&limit=8&type=ANIME";
        return parseBrowseResponse(executeGet(url));
    }

    /** Ambil daftar anime dari endpoint browse Miruro (limit dinormalisasi ke 8 atau 50). */
    public static void browseAnime(int limit, Callback<List<Anime>> callback) {
        HttpClientProvider.execute(() -> {
            try {
                callback.onSuccess(browseAnimeSync(limit));
            } catch (Throwable t) {
                callback.onError(t);
            }
        });
    }

    public static List<Anime> browseAnimeSync(int limit) throws Exception {
        // API miruro menolak limit sembarang seperti 3; gunakan 8 atau 50
        int safeLimit = (limit >= 25) ? 50 : 8;
        String url = BASE_URL + "/api/search/browse?limit=" + safeLimit + "&type=ANIME";
        return parseBrowseResponse(executeGet(url));
    }

    private static List<Anime> parseBrowseResponse(String body) throws Exception {
        JSONObject root = new JSONObject(body);
        JSONArray data = root.optJSONArray("data");
        List<Anime> results = new ArrayList<>();
        if (data == null) return results;

        for (int i = 0; i < data.length(); i++) {
            JSONObject item = data.optJSONObject(i);
            if (item == null) continue;

            String miruroId = item.optString("id", "").trim();
            if (miruroId.isEmpty()) continue;

            Anime a = new Anime();
            a.slug = miruroId;

            JSONObject titleObj = item.optJSONObject("title");
            String romaji = titleObj != null ? cleanStr(titleObj.optString("romaji", "")) : "";
            String english = titleObj != null ? cleanStr(titleObj.optString("english", "")) : "";
            String nativeTitle = titleObj != null ? cleanStr(titleObj.optString("native", "")) : "";

            a.romajiTitle = !romaji.isEmpty() ? romaji : english;
            a.title = !english.isEmpty() ? english : (!romaji.isEmpty() ? romaji : nativeTitle);
            a.nativeTitle = nativeTitle;

            JSONObject extIds = item.optJSONObject("external_ids");
            if (extIds != null) {
                a.anilistId = parseFirstInt(extIds.optJSONArray("anilist"));
                a.id = a.anilistId;
                a.idMal = parseFirstInt(extIds.optJSONArray("mal"));
            }

            int epCount = item.optInt("episode_count", 0);
            if (epCount <= 0) {
                JSONObject counts = item.optJSONObject("episode_counts");
                if (counts != null) {
                    epCount = Math.max(counts.optInt("sub", 0), counts.optInt("raw", 0));
                }
            }
            a.episodesCount = epCount;

            a.poster = firstNonEmpty(
                    cleanStr(item.optString("cover", "")),
                    cleanStr(item.optString("poster", "")),
                    cleanStr(item.optString("image", ""))
            );
            a.banner = cleanStr(item.optString("banner", ""));
            results.add(a);
        }
        return results;
    }

    /** Bangun daftar episode Miruro dari miruroId dan episodeCount. */
    public static void getEpisodes(String miruroId, int episodeCount, Callback<List<Episode>> callback) {
        HttpClientProvider.execute(() -> {
            try {
                callback.onSuccess(getEpisodesSync(miruroId, episodeCount));
            } catch (Throwable t) {
                callback.onError(t);
            }
        });
    }

    public static List<Episode> getEpisodesSync(String miruroId, int episodeCount) throws Exception {
        if (miruroId == null || miruroId.trim().isEmpty()) {
            throw new IllegalArgumentException("Miruro ID kosong");
        }
        int total = episodeCount;
        if (total <= 0) {
            String url = BASE_URL + "/api/search/browse?id_in=" + URLEncoder.encode(miruroId.trim(), "UTF-8") + "&limit=50";
            List<Anime> found = parseBrowseResponse(executeGet(url));
            if (!found.isEmpty()) {
                total = found.get(0).episodesCount;
            }
        }
        if (total <= 0) {
            throw new IOException("Jumlah episode Miruro kosong untuk ID: " + miruroId);
        }

        List<Episode> list = new ArrayList<>(total);
        for (int i = 1; i <= total; i++) {
            Episode ep = new Episode(i);
            ep.slug = miruroId;
            ep.epId = miruroId + "::" + i;
            ep.provider = "miruro";
            list.add(ep);
        }
        return list;
    }

    /** Cocokkan Anime ke Miruro ID: prioritaskan AniList ID, lalu fallback pencarian judul. */
    public static void resolveMiruroId(Anime anime, Callback<String> callback) {
        HttpClientProvider.execute(() -> {
            try {
                callback.onSuccess(resolveMiruroIdSync(anime));
            } catch (Throwable t) {
                callback.onError(t);
            }
        });
    }

    public static String resolveMiruroIdSync(Anime anime) throws Exception {
        if (anime == null) {
            throw new IllegalArgumentException("Anime kosong");
        }

        int anilistId = anime.anilistId > 0 ? anime.anilistId : anime.id;
        if (anilistId > 0) {
            try {
                List<Anime> byId = searchByAnilistIdSync(anilistId);
                if (byId != null && !byId.isEmpty()) {
                    return byId.get(0).slug;
                }
            } catch (Exception e) {
                Log.w(TAG, "Lookup anilist_id_in=" + anilistId + " gagal: " + e.getMessage());
            }
        }

        String primaryTitle = !cleanStr(anime.title).isEmpty() ? anime.title : cleanStr(anime.romajiTitle);
        String altTitle = cleanStr(anime.romajiTitle);
        if (primaryTitle.isEmpty()) {
            throw new IOException("Judul anime kosong untuk pencarian Miruro");
        }

        String cleaned = TitleMatcher.cleanSearchQuery(primaryTitle);
        String query = !cleaned.isEmpty() ? cleaned : primaryTitle;
        List<Anime> candidates = searchAnimeSync(query);
        String picked = TitleMatcher.pickBestSlug(candidates, anime, primaryTitle, altTitle);
        if (picked != null && !picked.isEmpty()) {
            return picked;
        }

        if (!altTitle.isEmpty() && !altTitle.equalsIgnoreCase(query)) {
            String cleanedAlt = TitleMatcher.cleanSearchQuery(altTitle);
            String altQuery = !cleanedAlt.isEmpty() ? cleanedAlt : altTitle;
            List<Anime> altCandidates = searchAnimeSync(altQuery);
            String pickedAlt = TitleMatcher.pickBestSlug(altCandidates, anime, primaryTitle, altTitle);
            if (pickedAlt != null && !pickedAlt.isEmpty()) {
                return pickedAlt;
            }
        }

        throw new IOException("Anime tidak ditemukan di Miruro: " + primaryTitle);
    }

    /** Ambil stream HLS dan subtitle dari /api/sources untuk miruroId & nomor episode. */
    public static void resolveStream(String miruroId, int episodeNumber, String preferredServer, Callback<StreamSource> callback) {
        HttpClientProvider.execute(() -> {
            try {
                callback.onSuccess(resolveStreamSync(miruroId, episodeNumber, preferredServer));
            } catch (Throwable t) {
                callback.onError(t);
            }
        });
    }

    public static StreamSource resolveStreamSync(String miruroId, int episodeNumber, String preferredServer) throws Exception {
        if (miruroId == null || miruroId.trim().isEmpty() || episodeNumber <= 0) {
            throw new IllegalArgumentException("Miruro ID dan nomor episode harus valid");
        }

        String url = BASE_URL + "/api/sources?id=" + URLEncoder.encode(miruroId.trim(), "UTF-8") + "&n=" + episodeNumber;
        JSONObject root = new JSONObject(executeGet(url));
        JSONArray tracks = root.optJSONArray("tracks");
        if (tracks == null || tracks.length() == 0) {
            throw new IOException("Tracks Miruro kosong untuk " + miruroId + " ep " + episodeNumber);
        }

        // Susun urutan track: ssub -> sub -> dub
        List<JSONObject> orderedTracks = new ArrayList<>();
        for (String wantTrack : TRACK_PRIORITY) {
            for (int i = 0; i < tracks.length(); i++) {
                JSONObject t = tracks.optJSONObject(i);
                if (t != null && wantTrack.equalsIgnoreCase(t.optString("track", ""))) {
                    orderedTracks.add(t);
                }
            }
        }
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject t = tracks.optJSONObject(i);
            if (t != null && !orderedTracks.contains(t)) {
                orderedTracks.add(t);
            }
        }

        for (JSONObject trackObj : orderedTracks) {
            String trackType = trackObj.optString("track", "sub").toLowerCase(Locale.US);
            JSONArray providers = trackObj.optJSONArray("providers");
            if (providers == null || providers.length() == 0) continue;

            List<JSONObject> orderedProviders = orderProviders(providers, preferredServer);
            for (JSONObject provObj : orderedProviders) {
                String providerName = provObj.optString("provider", "").trim().toLowerCase(Locale.US);
                // Lewati bee karena membutuhkan rewriting segmen HLS khusus
                if ("bee".equals(providerName)) continue;

                StreamSource candidate = extractStreamFromProvider(provObj, providerName, trackType);
                if (candidate != null) {
                    return candidate;
                }
            }
        }

        throw new IOException("Tidak ada stream HLS Miruro yang valid untuk " + miruroId + " ep " + episodeNumber);
    }

    private static List<JSONObject> orderProviders(JSONArray providers, String preferredServer) {
        List<JSONObject> all = new ArrayList<>();
        for (int i = 0; i < providers.length(); i++) {
            JSONObject p = providers.optJSONObject(i);
            if (p != null) all.add(p);
        }

        List<JSONObject> ordered = new ArrayList<>();
        String pref = preferredServer != null ? preferredServer.trim().toLowerCase(Locale.US) : "";
        if (!pref.isEmpty() && !"miruro".equals(pref) && !"hianime".equals(pref)) {
            for (JSONObject p : all) {
                if (pref.equals(p.optString("provider", "").trim().toLowerCase(Locale.US))) {
                    ordered.add(p);
                }
            }
        }
        for (String want : PROVIDER_PRIORITY) {
            for (JSONObject p : all) {
                if (!ordered.contains(p) && want.equals(p.optString("provider", "").trim().toLowerCase(Locale.US))) {
                    ordered.add(p);
                }
            }
        }
        for (JSONObject p : all) {
            if (!ordered.contains(p)) {
                ordered.add(p);
            }
        }
        return ordered;
    }

    private static StreamSource extractStreamFromProvider(JSONObject provObj, String providerName, String trackType) {
        JSONArray servers = provObj.optJSONArray("servers");
        if (servers == null || servers.length() == 0) return null;

        for (int s = 0; s < servers.length(); s++) {
            JSONObject srv = servers.optJSONObject(s);
            if (srv == null) continue;

            JSONArray streams = srv.optJSONArray("streams");
            if (streams == null || streams.length() == 0) continue;

            String hlsUrl = "";
            for (int st = 0; st < streams.length(); st++) {
                JSONObject streamObj = streams.optJSONObject(st);
                if (streamObj == null) continue;
                String candidateUrl = cleanStr(streamObj.optString("url", ""));
                String format = streamObj.optString("format", "").trim().toLowerCase(Locale.US);
                if (!candidateUrl.isEmpty() && ("hls".equals(format) || candidateUrl.contains(".m3u8"))) {
                    hlsUrl = candidateUrl;
                    break;
                }
            }
            if (hlsUrl.isEmpty()) continue;

            String srvName = cleanStr(srv.optString("server", ""));
            String displayServer = !srvName.isEmpty()
                    ? "Miruro (" + providerName + " - " + srvName + ")"
                    : "Miruro (" + providerName + ")";

            StreamSource source = new StreamSource(hlsUrl, "Auto", displayServer, true);
            source.provider = "miruro";
            source.audioType = "dub".equals(trackType) ? "dub" : "sub";

            // Salin server.headers (Origin, Referer, dll) ke StreamSource apa adanya
            Map<String, String> srvHeaders = parseHeaders(srv.optJSONObject("headers"));
            source.headers.putAll(srvHeaders);

            if (!probeHlsStream(hlsUrl, source.headers)) {
                Log.w(TAG, "Melewati server Miruro " + displayServer + " (probe HLS gagal)");
                continue;
            }

            String subReferer = source.headers.get("Referer");
            source.subtitles = parseSubtitles(provObj.optJSONArray("subtitles"), subReferer);
            source.skipTimes = parseSkipTimes(provObj.optJSONArray("skipTimes"));
            return source;
        }
        return null;
    }

    private static boolean probeHlsStream(String hlsUrl, Map<String, String> headers) {
        OkHttpClient probeClient = HttpClientProvider.getClient().newBuilder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(4, TimeUnit.SECONDS)
                .build();
        try (Response resp = probeClient.newCall(buildProbeRequest(hlsUrl, headers, false)).execute()) {
            if (!resp.isSuccessful() || resp.body() == null) {
                Log.w(TAG, "Probe HLS HTTP " + resp.code() + " untuk " + hlsUrl);
                return false;
            }
            String masterBody = resp.body().string();
            if (!isValidM3u8(masterBody)) {
                Log.w(TAG, "Probe HLS bukan #EXTM3U untuk " + hlsUrl);
                return false;
            }
            String firstUri = findFirstPlaylistUri(masterBody, hlsUrl);
            if (firstUri == null) {
                Log.w(TAG, "Probe HLS tanpa URI anak untuk " + hlsUrl);
                return false;
            }
            boolean isChildPlaylist = firstUri.toLowerCase(Locale.US).contains(".m3u8")
                    || masterBody.contains("#EXT-X-STREAM-INF");
            if (isChildPlaylist) {
                try (Response childResp = probeClient.newCall(buildProbeRequest(firstUri, headers, false)).execute()) {
                    if (!childResp.isSuccessful() || childResp.body() == null) {
                        Log.w(TAG, "Probe child .m3u8 HTTP " + childResp.code() + " untuk " + firstUri);
                        return false;
                    }
                    String childBody = childResp.body().string();
                    if (!isValidM3u8(childBody)) {
                        Log.w(TAG, "Probe child bukan #EXTM3U untuk " + firstUri);
                        return false;
                    }
                    String segUri = findFirstPlaylistUri(childBody, firstUri);
                    if (segUri == null) {
                        Log.w(TAG, "Probe child .m3u8 tanpa segmen untuk " + firstUri);
                        return false;
                    }
                    return probeSegmentRange(probeClient, segUri, headers);
                }
            }
            return probeSegmentRange(probeClient, firstUri, headers);
        } catch (IOException e) {
            Log.w(TAG, "Probe HLS error untuk " + hlsUrl + ": " + e.getMessage());
            return false;
        }
    }

    private static boolean probeSegmentRange(OkHttpClient client, String segUrl, Map<String, String> headers) throws IOException {
        try (Response segResp = client.newCall(buildProbeRequest(segUrl, headers, true)).execute()) {
            if (!segResp.isSuccessful()) {
                Log.w(TAG, "Probe segmen HLS HTTP " + segResp.code() + " untuk " + segUrl);
                return false;
            }
            return true;
        }
    }

    private static Request buildProbeRequest(String url, Map<String, String> headers, boolean rangeZero) {
        Request.Builder rb = new Request.Builder().url(url).get();
        boolean hasUa = false;
        if (headers != null) {
            for (Map.Entry<String, String> e : headers.entrySet()) {
                rb.header(e.getKey(), e.getValue());
                if ("User-Agent".equalsIgnoreCase(e.getKey())) {
                    hasUa = true;
                }
            }
        }
        if (!hasUa) {
            rb.header("User-Agent", HttpClientProvider.USER_AGENT);
        }
        if (rangeZero) {
            rb.header("Range", "bytes=0-0");
        }
        return rb.build();
    }

    private static boolean isValidM3u8(String body) {
        return body != null && body.replace("\uFEFF", "").trim().startsWith("#EXTM3U");
    }

    private static String findFirstPlaylistUri(String body, String baseUrl) {
        if (body == null) return null;
        HttpUrl base = HttpUrl.parse(baseUrl);
        for (String rawLine : body.split("\\r?\\n")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (base != null) {
                HttpUrl resolved = base.resolve(line);
                if (resolved != null) return resolved.toString();
            }
            return line;
        }
        return null;
    }

    private static Map<String, String> parseHeaders(JSONObject headersObj) {
        Map<String, String> map = new HashMap<>();
        if (headersObj == null) return map;
        Iterator<String> keys = headersObj.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            String val = cleanStr(headersObj.optString(key, ""));
            if (val.isEmpty()) continue;
            String normKey = normalizeHeaderKey(key);
            map.entrySet().removeIf(e -> e.getKey().equalsIgnoreCase(normKey));
            map.put(normKey, val);
        }
        return map;
    }

    private static String normalizeHeaderKey(String key) {
        if ("referer".equalsIgnoreCase(key)) return "Referer";
        if ("origin".equalsIgnoreCase(key)) return "Origin";
        if ("user-agent".equalsIgnoreCase(key)) return "User-Agent";
        return key;
    }

    private static List<SubtitleTrack> parseSubtitles(JSONArray subsArray, String referer) {
        List<SubtitleTrack> list = new ArrayList<>();
        if (subsArray == null) return list;

        Set<String> seenUrls = new HashSet<>();
        for (int i = 0; i < subsArray.length(); i++) {
            JSONObject sub = subsArray.optJSONObject(i);
            if (sub == null) continue;

            String fileUrl = cleanStr(sub.optString("file", ""));
            if (fileUrl.isEmpty() || !seenUrls.add(fileUrl)) continue;

            String rawLang = cleanStr(sub.optString("language", ""));
            String label = cleanStr(sub.optString("label", ""));
            String normLang = normalizeLangCode(rawLang, label);
            if (label.isEmpty()) {
                label = "id".equals(normLang) ? "Indonesian" : ("en".equals(normLang) ? "English" : normLang.toUpperCase(Locale.US));
            }
            boolean isDefault = "id".equals(normLang) || sub.optBoolean("default", false);

            // Terima URL berekstensi apa pun termasuk .jpeg yang menyajikan WEBVTT
            list.add(new SubtitleTrack(fileUrl, normLang, label, isDefault, referer));
        }
        return list;
    }

    private static String normalizeLangCode(String rawLang, String label) {
        String rl = rawLang != null ? rawLang.trim().toLowerCase(Locale.US) : "";
        if ("in".equals(rl) || "ind".equals(rl) || "id".equals(rl) || rl.startsWith("id-") || rl.startsWith("in-")) {
            return "id";
        }
        if ("en".equals(rl) || "eng".equals(rl) || rl.startsWith("en-")) {
            return "en";
        }
        String inferred = SubtitleTrack.inferLanguage(label, rawLang);
        return !inferred.isEmpty() ? inferred : (rl.isEmpty() ? "en" : rl);
    }

    private static AniSkipClient.SkipResult parseSkipTimes(JSONArray skipArray) {
        if (skipArray == null || skipArray.length() == 0) return null;
        AniSkipClient.SkipResult result = new AniSkipClient.SkipResult();
        boolean hasAny = false;
        for (int i = 0; i < skipArray.length(); i++) {
            JSONObject item = skipArray.optJSONObject(i);
            if (item == null) continue;
            String kind = item.optString("kind", "").trim().toLowerCase(Locale.US);
            double start = item.optDouble("start", 0);
            double end = item.optDouble("end", 0);
            if (end <= start) continue;
            if ("intro".equals(kind) || "op".equals(kind)) {
                result.intro = new AniSkipClient.SkipInterval(start, end, "op");
                hasAny = true;
            } else if ("outro".equals(kind) || "ed".equals(kind)) {
                result.outro = new AniSkipClient.SkipInterval(start, end, "ed");
                hasAny = true;
            }
        }
        return hasAny ? result : null;
    }

    private static int parseFirstInt(JSONArray arr) {
        if (arr == null || arr.length() == 0) return 0;
        for (int i = 0; i < arr.length(); i++) {
            String raw = cleanStr(arr.optString(i, ""));
            if (!raw.isEmpty()) {
                try {
                    return Integer.parseInt(raw);
                } catch (NumberFormatException ignored) {}
            }
        }
        return 0;
    }

    private static String cleanStr(String s) {
        if (s == null) return "";
        String t = s.trim();
        return "null".equalsIgnoreCase(t) ? "" : t;
    }

    private static String firstNonEmpty(String... values) {
        for (String v : values) {
            if (v != null && !v.isEmpty()) return v;
        }
        return "";
    }
}
