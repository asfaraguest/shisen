package id.shisen.app.data.download;

import org.junit.Test;

import id.shisen.app.data.db.MenatapDatabase.DownloadRecord;
import id.shisen.app.data.model.Episode;
import id.shisen.app.data.model.StreamSource;
import id.shisen.app.data.model.SubtitleTrack;
import id.shisen.app.data.subtitle.SubtitleCue;
import id.shisen.app.data.subtitle.SubtitleParser;
import id.shisen.app.ui.detail.DetailActivity;
import id.shisen.app.ui.dialog.DownloadsDialog;
import id.shisen.app.ui.player.PlayerActivity;
import id.shisen.app.util.AppSettings;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class EpisodeDownloadSelectionTest {

    @Test
    public void parseResolutionHeight_handlesStandardAndInvalidValues() {
        assertEquals(0, EpisodeDownloadManager.parseResolutionHeight(null));
        assertEquals(0, EpisodeDownloadManager.parseResolutionHeight("auto"));
        assertEquals(1080, EpisodeDownloadManager.parseResolutionHeight("1080p"));
        assertEquals(720, EpisodeDownloadManager.parseResolutionHeight("720"));
        assertEquals(480, EpisodeDownloadManager.parseResolutionHeight("480p"));
        assertEquals(360, EpisodeDownloadManager.parseResolutionHeight("360p"));
    }

    @Test
    public void pickUrlForTargetQuality_selectsExactAndFallbackResolutions() {
        StreamSource src = new StreamSource("https://cdn.example.com/default.mp4", "720p", "Mirror", false);
        src.qualityUrls.put("1080p", "https://cdn.example.com/1080.mp4");
        src.qualityUrls.put("720p", "https://cdn.example.com/720.mp4");
        src.qualityUrls.put("360p", "https://cdn.example.com/360.mp4");

        // Pilih persis 720p & 360p
        assertEquals("https://cdn.example.com/720.mp4",
                EpisodeDownloadManager.pickUrlForTargetQuality(src, "720"));
        assertEquals("https://cdn.example.com/360.mp4",
                EpisodeDownloadManager.pickUrlForTargetQuality(src, "360"));

        // Target 480 tidak tersedia -> pilih terbesar di bawahnya (360p)
        assertEquals("https://cdn.example.com/360.mp4",
                EpisodeDownloadManager.pickUrlForTargetQuality(src, "480"));

        // Auto / Tertinggi -> pilih tertinggi (1080p)
        assertEquals("https://cdn.example.com/1080.mp4",
                EpisodeDownloadManager.pickUrlForTargetQuality(src, "auto"));

        // Jika sumber hanya punya resolusi di atas target -> fallback terdekat di atasnya
        StreamSource hdOnly = new StreamSource("https://cdn.example.com/720.mp4", "720p", "Mirror", false);
        hdOnly.qualityUrls.put("1080p", "https://cdn.example.com/1080.mp4");
        hdOnly.qualityUrls.put("720p", "https://cdn.example.com/720.mp4");
        assertEquals("https://cdn.example.com/720.mp4",
                EpisodeDownloadManager.pickUrlForTargetQuality(hdOnly, "480"));

        // Normalisasi nilai preferensi AppSettings
        assertEquals("auto", AppSettings.normalizeDownloadQuality(null));
        assertEquals("720", AppSettings.normalizeDownloadQuality("720p"));
        assertEquals("480", AppSettings.normalizeDownloadQuality("480"));
        assertEquals("auto", AppSettings.normalizeDownloadQuality("invalid"));
    }

    @Test
    public void buildSortedOfflineEpisodes_includesCompletedOnlyAndSortsAscending() {
        DownloadRecord ep5 = new DownloadRecord();
        ep5.epNumber = 5;
        ep5.epTitle = "Ep 5";
        ep5.status = DownloadRecord.STATUS_COMPLETED;

        DownloadRecord ep2 = new DownloadRecord();
        ep2.epNumber = 2;
        ep2.epTitle = "Ep 2";
        ep2.status = DownloadRecord.STATUS_COMPLETED;

        DownloadRecord ep3Downloading = new DownloadRecord();
        ep3Downloading.epNumber = 3;
        ep3Downloading.status = DownloadRecord.STATUS_DOWNLOADING;

        List<Episode> sorted = DownloadsDialog.buildSortedOfflineEpisodes(
                ep2, Arrays.asList(ep5, ep3Downloading, ep2));
        assertEquals(2, sorted.size());
        assertEquals(2, sorted.get(0).number);
        assertEquals(5, sorted.get(1).number);

        List<Episode> fallback = DownloadsDialog.buildSortedOfflineEpisodes(ep5, Collections.emptyList());
        assertEquals(1, fallback.size());
        assertEquals(5, fallback.get(0).number);
    }

    @Test
    public void filterRecordsBySlug_filtersInMemoryWithoutCrossAnimeLeak() {
        DownloadRecord a1 = new DownloadRecord();
        a1.slug = "frieren";
        a1.epNumber = 1;
        a1.status = DownloadRecord.STATUS_COMPLETED;

        DownloadRecord b1 = new DownloadRecord();
        b1.slug = "dandadan";
        b1.epNumber = 1;
        b1.status = DownloadRecord.STATUS_COMPLETED;

        DownloadRecord a2 = new DownloadRecord();
        a2.slug = "frieren";
        a2.epNumber = 2;
        a2.status = DownloadRecord.STATUS_COMPLETED;

        List<DownloadRecord> filtered = DownloadsDialog.filterRecordsBySlug(
                Arrays.asList(a1, b1, a2), "frieren");
        assertEquals(2, filtered.size());
        assertEquals(1, filtered.get(0).epNumber);
        assertEquals(2, filtered.get(1).epNumber);
        assertTrue(DownloadsDialog.filterRecordsBySlug(Arrays.asList(a1, b1), null).isEmpty());
    }

    @Test
    public void pickPrimaryTracks_prefersFullDialogueOverSignsAndArabic() {
        SubtitleTrack signsId = new SubtitleTrack("https://ex/signs_id.vtt", "id", "Indonesian [Signs/Songs]", false);
        SubtitleTrack fullId = new SubtitleTrack("https://ex/full_id.vtt", "id", "Indonesian", true);
        SubtitleTrack signsEn = new SubtitleTrack("https://ex/signs_en.vtt", "en", "English [Forced]", false);
        SubtitleTrack fullEn = new SubtitleTrack("https://ex/full_en.vtt", "en", "English", true);
        SubtitleTrack arab = new SubtitleTrack("https://ex/ar.vtt", "ar", "Arabic", false);

        List<SubtitleTrack> mixed = Arrays.asList(signsId, arab, signsEn, fullEn, fullId);
        assertSame(fullId, EpisodeDownloadManager.pickPrimaryIdTrack(mixed));
        assertSame(fullEn, EpisodeDownloadManager.pickPrimaryEnTrack(mixed));
    }

    @Test
    public void serializeToVtt_roundTripsMultilineCuesWithoutBlankLineSplit() {
        List<SubtitleCue> cues = Arrays.asList(
                new SubtitleCue(1200, 3500, "Halo!\n\nApa kabar?"),
                new SubtitleCue(4000, 6200, "Baik sekali.")
        );
        String vtt = EpisodeDownloadManager.serializeToVtt(cues);
        assertTrue(vtt.startsWith("WEBVTT"));

        List<SubtitleCue> parsed = SubtitleParser.parse(vtt);
        assertEquals(2, parsed.size());
        assertEquals(1200, parsed.get(0).startMs);
        assertEquals(3500, parsed.get(0).endMs);
        assertTrue(parsed.get(0).text.contains("Halo!"));
        assertTrue(parsed.get(0).text.contains("Apa kabar?"));
        assertEquals("Baik sekali.", parsed.get(1).text);
    }

    @Test
    public void buildOfflineStreamSource_keepsOfflineProviderForArchiveOrgAndDetectsLocalUris() {
        StreamSource archiveOffline = PlayerActivity.buildOfflineStreamSource(
                "https://archive.org/download/sample/ep1.mp4", false, null);
        assertEquals("Offline", archiveOffline.provider);
        assertEquals("raw", archiveOffline.audioType);

        StreamSource hlsOffline = PlayerActivity.buildOfflineStreamSource(
                "https://cdn.example.com/master.m3u8", true, Collections.singletonMap("Referer", "https://miruro.tv/"));
        assertEquals("Offline", hlsOffline.provider);
        assertTrue(hlsOffline.isHls);
        assertEquals("https://miruro.tv/", hlsOffline.headers.get("Referer"));

        assertTrue(PlayerActivity.isLocalMediaUri("file:///storage/emulated/0/Download/ep1.mp4"));
        assertTrue(PlayerActivity.isLocalMediaUri("content://com.android.externalstorage.documents/document/ep1.mp4"));
        assertFalse(PlayerActivity.isLocalMediaUri("https://cdn.example.com/master.m3u8"));
        assertFalse(PlayerActivity.isLocalMediaUri(null));
    }

    @Test
    public void buildDownloadHeaders_skipsOriginForMiruroAndResolvesCrossHostFallback() {
        Map<String, String> miruroHeaders = EpisodeDownloadManager.buildDownloadHeaders(
                "https://cdn1.example.com/master.m3u8", "cdn1.example.com", "miruro_kiwi", null);
        assertNotNull(miruroHeaders.get("Referer"));
        assertFalse(miruroHeaders.containsKey("Origin"));

        Map<String, String> nonMiruroHeaders = EpisodeDownloadManager.buildDownloadHeaders(
                "https://cdn1.example.com/master.m3u8", "cdn1.example.com", "hianime", null);
        assertNotNull(nonMiruroHeaders.get("Referer"));
        assertNotNull(nonMiruroHeaders.get("Origin"));

        Map<String, Map<String, String>> hostMap = new HashMap<>();
        hostMap.put("cdn1.example.com", miruroHeaders);
        Map<String, String> sameBase = EpisodeDownloadManager.resolveSavedHeadersForHost(
                hostMap, null, "cdn2.example.com");
        assertSame(miruroHeaders, sameBase);

        Map<String, String> fallback = EpisodeDownloadManager.resolveSavedHeadersForHost(
                hostMap, nonMiruroHeaders, "other-cdn.net");
        assertSame(nonMiruroHeaders, fallback);
    }

    @Test
    public void mergeCompletedLocalDownloads_mergesCompletedOnlyAndSortsAscending() {
        Episode ep1 = new Episode(1);
        ep1.title = "Episode 1";

        DownloadRecord dl1 = new DownloadRecord();
        dl1.epNumber = 1;
        dl1.epTitle = "Duplicate Ep 1";
        dl1.status = DownloadRecord.STATUS_COMPLETED;

        DownloadRecord dl4 = new DownloadRecord();
        dl4.epNumber = 4;
        dl4.epTitle = "Ep 4 Offline";
        dl4.status = DownloadRecord.STATUS_COMPLETED;

        DownloadRecord dl2Queued = new DownloadRecord();
        dl2Queued.epNumber = 2;
        dl2Queued.status = DownloadRecord.STATUS_QUEUED;

        List<Episode> merged = DetailActivity.mergeCompletedLocalDownloads(
                Collections.singletonList(ep1), "tokuplay:kamen-rider", Arrays.asList(dl4, dl1, dl2Queued));
        assertEquals(2, merged.size());
        assertEquals(1, merged.get(0).number);
        assertEquals("Episode 1", merged.get(0).title);
        assertEquals(4, merged.get(1).number);
        assertEquals("Ep 4 Offline", merged.get(1).title);
    }
}
