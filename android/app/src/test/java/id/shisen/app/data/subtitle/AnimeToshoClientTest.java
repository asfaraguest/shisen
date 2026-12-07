package id.shisen.app.data.subtitle;

import org.junit.Test;

import static org.junit.Assert.*;

public class AnimeToshoClientTest {

    @Test
    public void isMatchingTorrent_rejectsBakuganSequelsAndSelectsHnySeason1() {
        assertFalse(AnimeToshoClient.isMatchingTorrent(
                "Bakugan Battle Brawlers Mechtanium Surge 18 SUB - Feelings Out of Sync (854x480 THVL).mkv",
                "Bakugan Battle Brawlers", 1, 18, false, true));

        assertTrue(AnimeToshoClient.isMatchingTorrent(
                "[HnY] Bakugan Battle Brawlers 18 SUB - Flash! (854x480 RAW DVD-Rip).mkv",
                "Bakugan Battle Brawlers", 1, 18, false, true));
    }

    @Test
    public void isFallbackEnglishOrUndLabel_acceptsEnglishFansubGroupsAndRejectsRaws() {
        assertTrue(AnimeToshoClient.isFallbackEnglishOrUndLabel(
                "und [ASS]", "[Flame Kaiser Subs] [Leski Subs] Idaten Jump - Episode 01"));
        assertFalse(AnimeToshoClient.isFallbackEnglishOrUndLabel(
                "und [ASS]", "[Raws-Group] Some Anime - 01"));
    }

    @Test
    public void isAttachmentMatchingEpisode_rejectsWrongBatchEpisodeAndAllowsTrackLabels() {
        assertTrue(AnimeToshoClient.isAttachmentMatchingEpisode("Track 3 (eng, ass)", 14, false));
        assertTrue(AnimeToshoClient.isAttachmentMatchingEpisode("[SubGroup] Frieren - 14 [1080p].ass", 14, false));
        assertFalse(AnimeToshoClient.isAttachmentMatchingEpisode("[SubGroup] Frieren - 01 [1080p].ass", 14, false));
        assertTrue(AnimeToshoClient.isAttachmentMatchingEpisode("Signs & Songs [ID]", 14, false));
        assertTrue(AnimeToshoClient.isSignsOnlyLabel("Signs & Songs [ID]"));
    }
}
