package id.shisen.app.data.subtitle;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

public class MovieSoftSubTest {

    @Test
    public void openSubtitles_parseStremioMovieSubtitlesSupportsEnglishAndIndonesian() {
        String json = "{\"subtitles\":["
                + "{\"id\":\"101\",\"lang\":\"eng\",\"url\":\"https://subs5.strem.io/en/your-name.srt\"},"
                + "{\"id\":\"102\",\"lang\":\"ind\",\"url\":\"https://subs5.strem.io/id/your-name.srt\"},"
                + "{\"id\":\"103\",\"lang\":\"fre\",\"url\":\"https://subs5.strem.io/fr/your-name.srt\"}"
                + "]}";

        List<OpenSubtitlesClient.SubtitleSearchResult> enOnly = OpenSubtitlesClient.parseStremioSubtitles(json, "en");
        assertEquals(1, enOnly.size());
        assertEquals("101", enOnly.get(0).fileId);
        assertTrue(enOnly.get(0).filename.startsWith("[EN]"));

        List<OpenSubtitlesClient.SubtitleSearchResult> both = OpenSubtitlesClient.parseStremioSubtitles(json, "both");
        assertEquals(2, both.size());
        assertTrue(both.get(0).filename.startsWith("[ID]"));
        assertTrue(both.get(1).filename.startsWith("[EN]"));
    }

    @Test
    public void animeTosho_movieMatcherAcceptsMovieAndRejectsSeriesEpisodes() {
        assertTrue(AnimeToshoClient.isMatchingTorrent(
                "[PHTM] Your Name. (2016) (BD 1080p x265 Opus 5.1)",
                "Your Name", 1, 1, true, true));

        assertFalse(AnimeToshoClient.isMatchingTorrent(
                "[SonicMaster] JUJUTSU KAISEN - S03E03 (BD 1080p HEVC)",
                "Jujutsu Kaisen 0", 1, 1, true, true));

        assertTrue(AnimeToshoClient.isEnglishLabel("Full [MTBB] [eng, ASS]"));
        assertFalse(AnimeToshoClient.isSignsOnlyLabel("Full [MTBB] [eng, ASS]"));
        assertTrue(AnimeToshoClient.isSignsOnlyLabel("Signs & Songs [MTBB] [eng, ASS]"));
    }
}
