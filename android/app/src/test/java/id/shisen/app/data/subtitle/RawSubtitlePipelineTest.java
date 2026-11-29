package id.shisen.app.data.subtitle;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import id.shisen.app.data.model.SubtitleTrack;

import static org.junit.Assert.*;

public class RawSubtitlePipelineTest {

    @Test
    public void subtitleTrack_detectsJapaneseArchivesAndFallbackSourceTrack() {
        assertEquals("ja", SubtitleTrack.inferLanguage("1988-chinmi__tv sub jp.rar", ""));
        assertEquals("ja", SubtitleTrack.inferLanguage("[JP] Tekken Chinmi 01.srt", ""));
        assertEquals("en", SubtitleTrack.inferLanguage("English (Full)", ""));

        SubtitleTrack ar = new SubtitleTrack("https://example.com/ar.srt", "ar", "Arabic", false);
        SubtitleTrack ja = new SubtitleTrack("https://archive.org/ep1.srt", "ja", "[JA] [kuli][Tekken_Chinmi][01].srt", false);
        SubtitleTrack picked = SubtitleTrack.findFallbackSourceTrack(Arrays.asList(ar, ja));
        assertNotNull(picked);
        assertEquals("ja", picked.lang);
    }

    @Test
    public void gtxTranslator_extractsBoth1dAnd2dAutoPayloads() {
        assertEquals("<p id=\"0\">Halo dunia</p>",
                GtxTranslator.extractJsonPayload("[\"<p id=\\\"0\\\">Halo dunia</p>\"]"));
        assertEquals("<p id=\"0\">Selamat datang di Kuil Dalinji!</p>",
                GtxTranslator.extractJsonPayload("[[\"<p id=\\\"0\\\">Selamat datang di Kuil Dalinji!</p>\",\"ja\"]]"));
    }

    @Test
    public void kitsunekko_parsesDirectoryAndMatchesEpisodeFile() {
        String rootHtml = "<a href=\"/\">kitsunekko.net</a>"
                + "<a href=\"/dirlist.php?dir=subtitles%2Fjapanese%2F\">Japanese subtitles</a>"
                + "<a href=\"/dirlist.php?dir=subtitles%2Fjapanese%2FSlam+Dunk%2F\"><strong>Slam Dunk</strong></a>"
                + "<a href=\"/dirlist.php?dir=subtitles%2Fjapanese%2FAshita+no+Joe%2F\"><strong>Ashita no Joe</strong></a>";

        List<KitsunekkoClient.DirItem> dirs = KitsunekkoClient.parseRootDirectoryHtml(rootHtml);
        assertEquals(2, dirs.size());
        KitsunekkoClient.DirItem matched = KitsunekkoClient.pickBestAnimeDir(dirs, "Slam Dunk");
        assertNotNull(matched);
        assertEquals("Slam Dunk", matched.name);

        String folderHtml = "<a href=\"/subtitles/japanese/Slam%20Dunk/Slam_Dunk_01.srt\">Slam_Dunk_01.srt</a>"
                + "<a href=\"/subtitles/japanese/Slam%20Dunk/Slam_Dunk_02.srt\">Slam_Dunk_02.srt</a>"
                + "<a href=\"/subtitles/japanese/Slam%20Dunk/Slam_Dunk_complete.zip\">Slam_Dunk_complete.zip</a>";
        List<KitsunekkoClient.SubtitleSearchResult> files = KitsunekkoClient.parseAnimeFolderHtml(folderHtml, 1, "ja");
        assertEquals(2, files.size());
        assertEquals("[JP] Slam_Dunk_01.srt", files.get(0).filename);
        assertEquals("[JP] Slam_Dunk_complete.zip", files.get(1).filename);
        assertEquals("ja", files.get(0).lang);
    }
}
