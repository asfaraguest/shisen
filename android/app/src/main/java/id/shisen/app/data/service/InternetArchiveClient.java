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
    private static final Pattern EXPLICIT_EP_RE = Pattern.compile("(?i)(?:^|[\\s._-]|(?<=\\bs\\d)|(?<=\\bs\\d\\d))(?:ep(?:isode)?|e|dp)[\\s._-]*0*(\\d{1,4})(?=[\\s._-]|$)");
    private static final Pattern JP_HASH_EP_RE = Pattern.compile("(?:第0*(\\d{1,4})話|#0*(\\d{1,4})(?=[\\s._\\]-]|$))");
    private static final Pattern SEPARATOR_EP_RE = Pattern.compile("(?:^|[\\s._-])0*(\\d{1,4})(?:v\\d+)?(?=[\\s._-]|$)");

    /** Pemetaan kurasi Archive.org Raw Original (audio Jepang) untuk judul, sequel, movie, dan side story. */
    private static final String[][] CURATED_RAW_ARCHIVES = {
            {"tekken chinmi", "1988-chinmi__tv", "SubRoroTekkenChinmi15MASSIUploadTeam"},
            {"iron fist chinmi", "1988-chinmi__tv", "SubRoroTekkenChinmi15MASSIUploadTeam"},
            {"ghost stories", "gakkou-no-kaidan_202306"},
            {"gakkou no kaidan", "gakkou-no-kaidan_202306"},
            {"chousoku spinner", "18-d-chousoku-spinner-super-yo-yo"},
            {"super yoyo", "18-d-chousoku-spinner-super-yo-yo"},
            {"super yo yo", "18-d-chousoku-spinner-super-yo-yo"},
            {"fighting foodons", "bistro-recipe"},
            {"bistro recipe", "bistro-recipe"},
            {"kakutou ryouri densetsu", "bistro-recipe"},
            {"deltora quest", "deltoraquesttoransubs", "deltora-quest-episode-14-english-subbed_202306"},
            {"battle of adventurers", "digimon-tamers-battle-of-adventurers-2002-japanese-vhs"},
            {"boukensha tachi no tatakai", "digimon-tamers-battle-of-adventurers-2002-japanese-vhs"},
            {"runaway locomon", "digimon-tamers-runaway-digimon-express-2002-japanese-vhs"},
            {"bousou digimon", "digimon-tamers-runaway-digimon-express-2002-japanese-vhs"},
            {"digimon adventure tri", "digimon-adventure-tri."},
            {"last evolution kizuna", "digimon-adventure-last-evolution-kizuna-sub-indo", "digimon.-adventure.-last.-evolution.-kizuna.-2020.-japanese.-1080p.-blu-ray.x-265-vxt"},
            {"digimon xros wars", "digimon-xros-wars"},
            {"digimon fusion", "digimon-xros-wars"},
            {"digimon tamers", "digimon-tamers-vol-1-12-2001-2002-japanese-vhs"},
            {"digimon frontier", "digimon-frontier-vol-1-12-2002-2003-japanese-vhs"},
            {"digimon adventure 02", "digimon-adventure-02-web-dl", "digimon-adventure-02-vol-1-12-2000-2001-japanese-vhs"},
            {"bakugan battle brawlers", "bakugan-japan-dvd-1"},
            {"bakugan", "bakugan-japan-dvd-1"},
            {"tenkai knights", "tenkai_knights_2014_japanese_dub"},
            {"mushrambo", "tv-japan-mushrambo-02-raw-dvd-640x-480-x-264-ac-3"},
            {"shinzo", "tv-japan-mushrambo-02-raw-dvd-640x-480-x-264-ac-3"},
            {"yokuryuu densetsu", "httpsarchive.orgdetailsalfansubdinosaurkingpljapanese"},
            {"pterosaur", "httpsarchive.orgdetailsalfansubdinosaurkingpljapanese"},
            {"dinosaur king season 2", "httpsarchive.orgdetailsalfansubdinosaurkingpljapanese"},
            {"dinosaur king", "kodai-ouja-kyouryuu-king"},
            {"kodai ouja kyouryuu king", "kodai-ouja-kyouryuu-king"},
            {"idaten jump", "r-raws-idaten-jump-20-dvd-640x-480-x-264-10bit-aac-0-fe-1844-e_20211022"},
            {"pokemon chronicles", "winx-bloom-1980-pocket-monsters-side-story-raw-480p"},
            {"pocket monsters side story", "winx-bloom-1980-pocket-monsters-side-story-raw-480p"},
            {"mewtwo returns", "pokemon-specials-1"},
            {"ware wa koko ni ari", "pokemon-specials-1"},
            {"legend of thunder", "pokemon-specials-1"},
            {"raikou ikazuchi", "pokemon-specials-1"},
            {"winter vacation", "pokemon-specials-1"},
            {"fuyuyasumi", "pokemon-specials-1"},
            {"pichu", "pikachu-short-pichu-brothers-jpn", "pokemon-specials-1"},
            {"secrets of the jungle", "some-stuffs-pocket-monsters-movie-23-koko-1080p-hevc-10-bit-flac-5.1-23-f-0263-d"},
            {"koko", "some-stuffs-pocket-monsters-movie-23-koko-1080p-hevc-10-bit-flac-5.1-23-f-0263-d"},
            {"mewtwo no gyakushuu", "movie-4-celebi-an-encounter-beyond-time-extended-version-2001", "PokemonMovie1Japanese"},
            {"lugia bakutan", "movie-4-celebi-an-encounter-beyond-time-extended-version-2001"},
            {"kesshoutou no teiou", "movie-4-celebi-an-encounter-beyond-time-extended-version-2001"},
            {"celebi", "movie-4-celebi-an-encounter-beyond-time-extended-version-2001"},
            {"latias", "movie-4-celebi-an-encounter-beyond-time-extended-version-2001"},
            {"nanayo", "movie-4-celebi-an-encounter-beyond-time-extended-version-2001"},
            {"jirachi", "movie-4-celebi-an-encounter-beyond-time-extended-version-2001"},
            {"deoxys", "movie-4-celebi-an-encounter-beyond-time-extended-version-2001"},
            {"lucario", "movie-4-celebi-an-encounter-beyond-time-extended-version-2001"},
            {"manaphy", "movie-4-celebi-an-encounter-beyond-time-extended-version-2001"},
            {"best wishes season 2", "pm-pocket-monsters-best-wishes-season-2-001-024-h-264-720-p", "pm-pocket-monsters-best-wishes-season-2-episode-n-h-264-720-p"},
            {"best wishes", "pm-pocket-monsters-best-wishes-h-264-720-p-2"},
            {"advanced generation", "stitchix-pokemon-pocket-monsters-advanced-generation-ag-001-193-raw"},
            {"diamond pearl", "nyaa-199859", "pm-pocket-monsters-diamond-pearl-614-660-dp-145-dp-191-sub-720-p-h-264", "pm-pocket-monsters-diamond-pearl-601-dp-132-full-battle-shinji-vs-satoshi-part-2", "pocket-monsters-diamond-pearl-516-dp-047-eng-fansub-480p_20250806"},
            {"pocket monsters", "stitchix-pokemon-pocket-monsters-001-276-raw_202107"},
            {"pokemon", "stitchix-pokemon-pocket-monsters-001-276-raw_202107"},
            {"metal fight beyblade zero g", "metal-fight-beyblade-zerog-tv-rips"},
            {"shogun steel", "metal-fight-beyblade-zerog-tv-rips"},
            {"sol blaze", "metal-fight-beyblade-vs-the-sun-sol-blaze-the-scorching-hot-invader"},
            {"shakunetsu no shinryakusha", "metal-fight-beyblade-vs-the-sun-sol-blaze-the-scorching-hot-invader"},
            {"duel monsters gx", "yu-gi-oh-duel-monsters-generation-x"},
            {"yu gi oh gx", "yu-gi-oh-duel-monsters-generation-x"},
            {"yu gi oh 5d", "NW-sartiend-Yu-Gi-Oh-5Ds"},
            {"yu gi oh zexal", "yu-gi-oh-zexal-sub"},
            {"bonds beyond time", "yu-gi-oh-bonds-beyond-time-jpn-subbed-final"},
            {"jikuu wo koeta omoi", "yu-gi-oh-bonds-beyond-time-jpn-subbed-final"},
            {"battle city special", "yu-gi-oh-duel-monsters-new-years-special-2002"},
            {"ougon no chichi", "Gash-Bell-OVA"},
            {"ubawareta umagon", "Gash-Bell-OVA"},
            {"konjiki no gash bell", "KalaacomKonjikiNoGashBellDVD"},
            {"zatch bell", "KalaacomKonjikiNoGashBellDVD"},
            {"crayon shin chan", "158_20231208", "anime-time-crayon-shin-chan-movie-01-1993", "anime-time-crayon-shin-chan-movie-28-2020"}
    };

    private static final String[][] RAW_SEARCH_ALIASES = {
            {"ghost stories", "Gakkou no Kaidan"},
            {"super yoyo", "Chousoku Spinner"},
            {"super yo yo", "Chousoku Spinner"},
            {"fighting foodons", "Bistro Recipe"},
            {"monster rancher", "Monster Farm"},
            {"yokuryuu densetsu", "Kodai Ouja Kyouryuu King - Dinosaur King"},
            {"dinosaur king", "Kodai Ouja Kyouryuu King"},
            {"zatch bell", "Konjiki no Gash Bell!!"},
            {"shinzo", "Mushrambo"},
            {"pokemon chronicles", "Pocket Monsters Side Story"},
            {"pokemon diamond", "Pokemon Diamond And Perl"},
            {"pokemon black", "Pocket Monsters Best Wishes"},
            {"best wishes", "Pokemon Best Wishes"},
            {"pokemon journeys", "Pocket Monsters 2019"},
            {"digimon adventure 02", "Digimon Adventure Zero Two"},
            {"digimon fusion", "Digimon Xros Wars"},
            {"metal fusion", "Metal Fight Beyblade"},
            {"metal masters", "Metal Fight Beyblade Baku"},
            {"metal fury", "Metal Fight Beyblade 4D"},
            {"shogun steel", "Metal Fight Beyblade Zero-G"},
            {"medabots", "Medarot"},
            {"b daman crossfire", "Cross Fight B-Daman"},
            {"b daman fireblast", "Cross Fight B-Daman eS"},
            {"yu gi oh", "Yu-Gi-Oh! Duel Monsters"},
            {"pokemon", "Pocket Monsters"}
    };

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
                Set<String> identifiers = new LinkedHashSet<>(getCuratedIdentifiersForAnime(anime, episode.number));

                if (!terms.isEmpty() && !(isBakugan2007(anime) && !identifiers.isEmpty())) {
                    StringBuilder q = new StringBuilder("(");
                    for (int i = 0; i < terms.size(); i++) {
                        if (i > 0) q.append(" OR ");
                        q.append("\"").append(terms.get(i).replace("\"", "")).append("\"");
                    }
                    q.append(") AND mediatype:movies");

                    String searchUrl = ARCHIVE_BASE + "/advancedsearch.php?q=" + URLEncoder.encode(q.toString(), "UTF-8")
                            + "&fl[]=identifier,title,description,downloads&sort[]=downloads+desc&rows=8&output=json";
                    try {
                        String searchBody = fetchString(searchUrl);
                        identifiers.addAll(parseCandidateIdentifiers(searchBody, anime));
                    } catch (Exception ignored) {}
                }

                if (identifiers.isEmpty()) {
                    callback.onError(new IOException("Anime tidak ditemukan di Internet Archive"));
                    return;
                }

                for (String ident : identifiers) {
                    try {
                        String metaBody = fetchString(ARCHIVE_BASE + "/metadata/" + URLEncoder.encode(ident, "UTF-8"));
                        StreamSource source = resolveEpisodeFromMetadata(ident, metaBody, episode.number, anime);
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

    public static boolean isBakugan2007(Anime anime) {
        if (anime == null) return false;
        String combined = ((anime.title != null ? anime.title : "") + " "
                + (anime.romajiTitle != null ? anime.romajiTitle : "") + " "
                + (anime.nativeTitle != null ? anime.nativeTitle : "")).toLowerCase(Locale.US);
        if (!combined.contains("bakugan") && !combined.contains("爆丸")) return false;
        return !combined.contains("new vestroia") && !combined.contains("gundalian")
                && !combined.contains("mechtanium") && !combined.contains("battle planet")
                && !combined.contains("geogan") && !combined.contains("armored alliance")
                && !combined.contains("evolutions") && !combined.contains("legends");
    }

    /** True jika sumber aggregator dub-dominan / tanpa sub terverifikasi sementara koleksi Raw JP tersedia di Archive.org. */
    public static boolean shouldPreferRawArchiveOverAggregator(Anime anime) {
        if (anime == null) return false;
        if (isBakugan2007(anime)) return true;
        String combined = ((anime.title != null ? anime.title : "") + " "
                + (anime.romajiTitle != null ? anime.romajiTitle : "") + " "
                + (anime.nativeTitle != null ? anime.nativeTitle : "")).toLowerCase(Locale.US)
                .replaceAll("[-_:☆★!'.]+", " ").replaceAll("\\s+", " ").trim();
        if (combined.contains("tenkai knights") || combined.contains("dinosaur king")
                || combined.contains("kodai ouja kyouryuu king") || combined.contains("yokuryuu densetsu")
                || combined.contains("bistro recipe") || combined.contains("fighting foodons")
                || combined.contains("chousoku spinner") || combined.contains("super yoyo") || combined.contains("super yo yo")
                || combined.contains("idaten jump") || combined.contains("tekken chinmi") || combined.contains("iron fist chinmi")
                || combined.contains("mushrambo") || combined.contains("shinzo")
                || combined.contains("metal fight beyblade zero g") || combined.contains("shogun steel")
                || combined.contains("digimon adventure tri")
                || combined.contains("advanced generation") || combined.contains("diamond pearl")
                || combined.contains("best wishes") || combined.contains("pokemon chronicles")
                || combined.contains("pocket monsters side story") || combined.contains("mewtwo returns")
                || combined.contains("ware wa koko ni ari") || combined.contains("fuyuyasumi")
                || combined.contains("winter vacation")) {
            return !getCuratedIdentifiersForAnime(anime, 1).isEmpty();
        }
        return false;
    }

    public static List<String> getCuratedIdentifiersForAnime(Anime anime) {
        return getCuratedIdentifiersForAnime(anime, 1);
    }

    private static boolean isMovieOrSpecial(Anime anime, String combined) {
        if (anime == null) return combined != null && combined.contains("movie");
        return "MOVIE".equalsIgnoreCase(anime.format)
                || "OVA".equalsIgnoreCase(anime.format)
                || "SPECIAL".equalsIgnoreCase(anime.format)
                || anime.episodesCount == 1
                || (combined != null && combined.contains("movie"));
    }

    public static List<String> getCuratedIdentifiersForAnime(Anime anime, int episodeNumber) {
        if (anime == null) return Collections.emptyList();
        if (isBakugan2007(anime) && episodeNumber >= 1 && episodeNumber <= 52) {
            int dvdIndex = ((episodeNumber - 1) / 4) + 1;
            return Collections.singletonList("bakugan-japan-dvd-" + dvdIndex);
        }
        String combined = ((anime.title != null ? anime.title : "") + " "
                + (anime.romajiTitle != null ? anime.romajiTitle : "") + " "
                + (anime.nativeTitle != null ? anime.nativeTitle : "")).toLowerCase(Locale.US)
                .replaceAll("[-_:☆★!'.]+", " ").replaceAll("\\s+", " ").trim();
        if (combined.isEmpty()) return Collections.emptyList();

        Set<String> matched = new LinkedHashSet<>();
        boolean movieOrSpecial = isMovieOrSpecial(anime, combined);
        if (combined.contains("crayon shin") && movieOrSpecial) {
            if (anime.year >= 2003) {
                matched.add("anime-time-crayon-shin-chan-movie-28-2020");
                matched.add("anime-time-crayon-shin-chan-movie-01-1993");
            } else {
                matched.add("anime-time-crayon-shin-chan-movie-01-1993");
                matched.add("anime-time-crayon-shin-chan-movie-28-2020");
            }
            return new ArrayList<>(matched);
        }
        if (anime.year == 1998 && (combined.contains("yu gi oh") || combined.contains("yugioh"))) {
            matched.add("yu-gi-oh-season-zero-0");
            matched.add("yugiohseason0completeandmovie");
        } else if (movieOrSpecial && (combined.contains("yu gi oh") || combined.contains("yugioh")) && anime.year == 1999) {
            matched.add("yugiohseason0completeandmovie");
        }

        boolean isDinoS2 = combined.contains("yokuryuu") || combined.contains("pterosaur")
                || combined.contains("season 2") || (combined.contains("dinosaur king") && anime.year == 2008);
        boolean isDigimonMovieOrSpin = combined.contains("battle of adventurers") || combined.contains("boukensha")
                || combined.contains("runaway locomon") || combined.contains("bousou digimon")
                || combined.contains("tri") || combined.contains("kizuna")
                || combined.contains("hurricane") || combined.contains("diablomon") || combined.contains("diaboromon");
        boolean isBw2 = combined.contains("best wishes season 2") || combined.contains("episode n") || combined.contains("decolora");
        boolean isPokemonSub = combined.contains("advanced generation") || combined.contains("diamond pearl")
                || combined.contains("best wishes") || combined.contains("chronicles") || combined.contains("side story")
                || combined.contains("mewtwo") || combined.contains("legend of thunder") || combined.contains("raikou")
                || combined.contains("winter vacation") || combined.contains("fuyuyasumi") || combined.contains("pichu")
                || combined.contains("koko") || combined.contains("secrets of the jungle") || movieOrSpecial;
        boolean hasGashOva = combined.contains("ougon no chichi") || combined.contains("ubawareta umagon");

        for (String[] entry : CURATED_RAW_ARCHIVES) {
            String key = entry[0];
            if (isPokemonSub && ("pocket monsters".equals(key) || "pokemon".equals(key))) continue;
            if (isBw2 && "best wishes".equals(key)) continue;
            if (isDinoS2 && ("dinosaur king".equals(key) || "kodai ouja kyouryuu king".equals(key))) continue;
            if (isDigimonMovieOrSpin && ("digimon tamers".equals(key) || "digimon frontier".equals(key) || "digimon adventure 02".equals(key))) continue;
            if (hasGashOva && ("konjiki no gash bell".equals(key) || "zatch bell".equals(key))) continue;
            if ("bakugan".equals(key) || "bakugan battle brawlers".equals(key)) continue;
            if ("crayon shin chan".equals(key) && movieOrSpecial) continue;

            if (combined.contains(key)) {
                for (int i = 1; i < entry.length; i++) {
                    matched.add(entry[i]);
                }
            }
        }
        return new ArrayList<>(matched);
    }

    /** Mengembalikan alias judul Jepang/Romaji terkurasi untuk judul anime Barat/dub-heavy. */
    public static List<String> getRawSearchAliases(String raw) {
        if (raw == null || raw.trim().isEmpty()) return Collections.emptyList();
        String norm = raw.toLowerCase(Locale.US)
                .replaceAll("[-_:☆★!'.]+", " ").replaceAll("\\s+", " ").trim();
        Set<String> aliases = new LinkedHashSet<>();
        for (String[] pair : RAW_SEARCH_ALIASES) {
            if (norm.contains(pair[0])) {
                aliases.add(pair[1]);
            }
        }
        return new ArrayList<>(aliases);
    }

    static List<String> collectSearchTerms(Anime anime) {
        Set<String> set = new LinkedHashSet<>();
        addTermWithAliases(set, anime.romajiTitle);
        addTermWithAliases(set, anime.title);
        if (anime.nativeTitle != null && !anime.nativeTitle.trim().isEmpty() && !"null".equalsIgnoreCase(anime.nativeTitle)) {
            set.add(anime.nativeTitle.trim());
        }
        return new ArrayList<>(set);
    }

    private static void addTermWithAliases(Set<String> out, String raw) {
        if (raw == null) return;
        String clean = TitleMatcher.cleanSearchQuery(raw).trim();
        if (!clean.isEmpty() && !"null".equalsIgnoreCase(clean)) {
            out.add(clean);
            out.addAll(getRawSearchAliases(clean));
        }
    }

    /** Urutkan identifier kandidat: prioritaskan rilis Raw/Audio Jepang & tolak berat rilisan Eng/Non-JP Dub. */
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
                if (low.contains("japanese audio") || low.contains("jp audio") || low.contains("japanese raw")) pref += 75;
                else if (low.contains("japanese")) pref += 55;
                if (low.contains("[raw]") || low.matches(".*\\braw\\b.*")) pref += 45;
                if (low.contains("undub")) pref += 45;
                if (low.contains("subbed") || low.contains("w/subs") || low.contains("dual audio")) pref += 25;

                // Penalti berat untuk rilisan dubbing Inggris / bahasa lain agar audio Jepang asli selalu didahulukan
                if (low.contains("english dub") || low.contains("eng dub") || low.contains("english language series")
                        || low.contains("4kids") || low.contains("southeast english") || low.contains("dubbing")
                        || low.contains("cartoon network") || low.contains("nelvana")
                        || low.contains("[c-w]") || low.contains("fandub")
                        || low.contains("bakuganbattlebrawlerss1e51") || low.contains("norsk tale")
                        || low.contains("arabic dub") || low.contains("cantonese dub")
                        || low.contains("german dub") || low.contains("spanish dub") || low.contains("valencian dub")
                        || low.matches(".*\\bdubbed\\b.*")) {
                    pref -= 250;
                }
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
        return resolveEpisodeFromMetadata(identifier, metadataJson, targetEp, null);
    }

    /** Ekstrak URL MP4/MKV episode target / film di dalam koleksi kompilasi sesuai konteks judul & tahun Anime. */
    public static StreamSource resolveEpisodeFromMetadata(String identifier, String metadataJson, int targetEp, Anime anime) {
        if (identifier == null || identifier.isEmpty() || metadataJson == null || metadataJson.isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(metadataJson);
            JSONArray files = root.optJSONArray("files");
            if (files == null) return null;

            String bestVideoName = null;
            int bestVideoScore = Integer.MIN_VALUE;
            List<String> subFiles = new ArrayList<>();

            // Pola khusus volume R2J bakugan-japan-dvd-1..13 (4 episode per DVD pada track 2..5 berdurasi ~23m)
            if (identifier.startsWith("bakugan-japan-dvd-") && targetEp >= 1 && targetEp <= 52) {
                int targetTrack = ((targetEp - 1) % 4) + 2;
                String trackSuffix = ")" + targetTrack + ".mp4";
                List<String> epLengthMp4s = new ArrayList<>();
                for (int i = 0; i < files.length(); i++) {
                    JSONObject f = files.optJSONObject(i);
                    if (f == null) continue;
                    String name = f.optString("name", "");
                    if (name.isEmpty() || name.contains(".thumbs/")) continue;
                    String low = name.toLowerCase(Locale.US);
                    if (low.endsWith(".srt") || low.endsWith(".vtt") || low.endsWith(".ass")) {
                        subFiles.add(name);
                        continue;
                    }
                    if (!low.endsWith(".mp4")) continue;
                    if (low.endsWith(trackSuffix)) {
                        bestVideoName = name;
                        break;
                    }
                    try {
                        double len = Double.parseDouble(f.optString("length", "0"));
                        if (len >= 1200.0 && len <= 1650.0) {
                            epLengthMp4s.add(name);
                        }
                    } catch (NumberFormatException ignored) {}
                }
                if (bestVideoName == null && !epLengthMp4s.isEmpty()) {
                    Collections.sort(epLengthMp4s);
                    int localIdx = (targetEp - 1) % 4;
                    if (localIdx < epLengthMp4s.size()) {
                        bestVideoName = epLengthMp4s.get(localIdx);
                    }
                }
            }

            if (bestVideoName == null) {
                boolean isMultiWorkBundle = "movie-4-celebi-an-encounter-beyond-time-extended-version-2001".equals(identifier)
                        || "pokemon-specials-1".equals(identifier)
                        || "pikachu-short-pichu-brothers-jpn".equals(identifier)
                        || identifier.startsWith("anime-time-crayon-shin-chan-movie-")
                        || "digimon-adventure-tri.".equals(identifier)
                        || "Gash-Bell-OVA".equals(identifier)
                        || "yugiohseason0completeandmovie".equals(identifier);
                boolean singleFilmOrSpecial = anime != null && targetEp == 1 && isMovieOrSpecial(anime, "");

                for (int i = 0; i < files.length(); i++) {
                    JSONObject f = files.optJSONObject(i);
                    if (f == null) continue;
                    String name = f.optString("name", "");
                    if (name.isEmpty() || name.contains(".thumbs/")) continue;
                    String low = name.toLowerCase(Locale.US);

                    if (low.endsWith(".srt") || low.endsWith(".vtt") || low.endsWith(".ass")) {
                        if (isMultiWorkBundle && anime != null && matchMultiWorkVideoScore(name, anime) <= 0) {
                            continue;
                        }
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
                    int workMatch = (anime != null && (isMultiWorkBundle || singleFilmOrSpecial))
                            ? matchMultiWorkVideoScore(name, anime) : 0;

                    if (isMultiWorkBundle && anime != null) {
                        if (workMatch <= 0) continue;
                    } else if (singleFilmOrSpecial) {
                        if (epNum != 0 && epNum != targetEp && workMatch <= 0) continue;
                    } else {
                        if (epNum != targetEp) continue;
                    }

                    int score = isMp4 ? 100 : 50;
                    if (isMp4 && low.endsWith(".ia.mp4")) score -= 5;
                    if ("original".equalsIgnoreCase(f.optString("source", ""))) score += 20;
                    if (low.contains("/japanese/")) score += 120;
                    if (low.contains("/english/") || low.contains("(fandub)") || low.contains("[c-w]") || low.contains("english dub")) score -= 500;
                    if (low.contains("trailer") || low.contains("/trailers/")) score -= 600;
                    score += workMatch * 25;

                    if (score > bestVideoScore) {
                        bestVideoScore = score;
                        bestVideoName = name;
                    }
                }
            }

            if (bestVideoName == null) return null;
            String videoUrl = buildDownloadUrl(identifier, bestVideoName);
            String qualityLabel = identifier.startsWith("bakugan-japan-dvd-") ? "DVD" : "SD";
            StreamSource source = new StreamSource(videoUrl, qualityLabel, "Internet Archive (" + identifier + ")", false);
            source.provider = "archive";
            source.audioType = "raw";
            final String chosenVideo = bestVideoName;
            Collections.sort(subFiles, (a, b) -> Integer.compare(
                    rankSubtitleAffinity(b, chosenVideo),
                    rankSubtitleAffinity(a, chosenVideo)));
            for (String subName : subFiles) {
                String subUrl = buildDownloadUrl(identifier, subName);
                String lang = SubtitleTrack.inferLanguage(subName, "");
                if ("id".equals(lang) || "en".equals(lang) || "ja".equals(lang)) {
                    source.subtitles.add(new SubtitleTrack(subUrl, lang, subName, false, ARCHIVE_BASE + "/"));
                }
            }
            return source;
        } catch (Exception e) {
            return null;
        }
    }

    private static int matchMultiWorkVideoScore(String fileName, Anime anime) {
        if (fileName == null || anime == null) return 0;
        String fileLow = fileName.toLowerCase(Locale.US);
        int score = 0;
        if (anime.year > 1980 && fileLow.contains(String.valueOf(anime.year))) {
            score += 6;
        }
        String qCombined = ((anime.title != null ? anime.title : "") + " "
                + (anime.romajiTitle != null ? anime.romajiTitle : "")).toLowerCase(Locale.US)
                .replaceAll("[^a-z0-9]+", " ").trim();
        for (String tok : qCombined.split("\\s+")) {
            if (tok.length() < 4) continue;
            if ("movie".equals(tok) || "anime".equals(tok) || "pokemon".equals(tok)
                    || "pocket".equals(tok) || "monsters".equals(tok) || "crayon".equals(tok)
                    || "shin".equals(tok) || "chan".equals(tok) || "digimon".equals(tok)
                    || "adventure".equals(tok) || "special".equals(tok) || "specials".equals(tok)
                    || "version".equals(tok) || "extended".equals(tok) || "original".equals(tok)
                    || "yugioh".equals(tok) || "duel".equals(tok) || "season".equals(tok)) {
                continue;
            }
            if (fileLow.contains(tok)) {
                score += 2;
            }
        }
        return score;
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
            if (!"id".equals(lang) && !"en".equals(lang) && !"ja".equals(lang)) continue;
            String prefix = "ja".equals(lang) ? "[JA] " : "id".equals(lang) ? "[ID] " : "[EN] ";
            tracks.add(new SubtitleTrack(fullUrl, lang, prefix + displayName, false, ARCHIVE_BASE + "/"));
        }
        return tracks;
    }

    /** Menilai afinitas file subtitle terhadap video terpilih agar subtitle cut yang tepat dipilih duluan. */
    public static int rankSubtitleAffinity(String subName, String bestVideoName) {
        if (subName == null || bestVideoName == null) return 0;
        String subLow = subName.toLowerCase(Locale.US);
        String vidLow = bestVideoName.toLowerCase(Locale.US);
        int score = 0;

        String subDir = subLow.contains("/") ? subLow.substring(0, subLow.lastIndexOf('/')) : "";
        String vidDir = vidLow.contains("/") ? vidLow.substring(0, vidLow.lastIndexOf('/')) : "";
        if (!subDir.isEmpty() && subDir.equals(vidDir)) {
            score += 100;
        }

        String subFile = subLow.contains("/") ? subLow.substring(subLow.lastIndexOf('/') + 1) : subLow;
        String vidFile = vidLow.contains("/") ? vidLow.substring(vidLow.lastIndexOf('/') + 1) : vidLow;
        int sDot = subFile.lastIndexOf('.');
        int vDot = vidFile.lastIndexOf('.');
        String subStem = sDot > 0 ? subFile.substring(0, sDot) : subFile;
        String vidStem = vDot > 0 ? vidFile.substring(0, vDot) : vidFile;
        if (!vidStem.isEmpty() && (subStem.equals(vidStem) || subStem.startsWith(vidStem + "."))) {
            score += 200;
        }

        boolean videoIsJp = vidLow.contains("/japanese/");
        boolean videoIsDub = vidLow.contains("/english/") || vidLow.contains("(fandub)") || vidLow.contains("english dub");
        boolean subIsDub = subLow.contains("/english/") || subLow.contains("(fandub)")
                || subLow.contains("[c-w]") || subLow.contains("english dub");
        if (videoIsJp && subIsDub) {
            score -= 300;
        } else if (!videoIsDub && subIsDub) {
            score -= 120;
        }
        if (subLow.contains("signs") || subLow.contains("songs") || subLow.contains("forced")) {
            score -= 150;
        }
        return score;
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

        Matcher mJpHash = JP_HASH_EP_RE.matcher(cleaned);
        if (mJpHash.find()) {
            String g = mJpHash.group(1) != null ? mJpHash.group(1) : mJpHash.group(2);
            if (g != null) {
                try {
                    int val = Integer.parseInt(g);
                    if (val > 0 && val < 1900) return val;
                } catch (NumberFormatException ignored) {}
            }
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
