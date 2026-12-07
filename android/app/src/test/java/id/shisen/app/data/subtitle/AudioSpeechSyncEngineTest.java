package id.shisen.app.data.subtitle;

import androidx.media3.common.C;

import org.junit.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

import id.shisen.app.data.service.AniSkipClient;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Pengujian deterministik mesin Auto-Sync VAD + skalasi tempo subtitle. */
public class AudioSpeechSyncEngineTest {

    private static List<SubtitleCue> buildIrregularDialogue(long[] startEndPairsMs) {
        List<SubtitleCue> cues = new ArrayList<>();
        for (int i = 0; i < startEndPairsMs.length; i += 2) {
            cues.add(new SubtitleCue(startEndPairsMs[i], startEndPairsMs[i + 1], "Dialog #" + (i / 2)));
        }
        return cues;
    }

    private static long[] sampleDialoguePatternMs() {
        return new long[]{
                12_000, 14_800,
                16_200, 18_100,
                21_500, 25_000,
                26_400, 27_900,
                31_000, 34_600,
                37_800, 39_500,
                43_100, 46_900,
                50_200, 52_000,
                55_400, 58_700,
                62_000, 64_400
        };
    }

    private static void feedSyntheticWindow(AudioSpeechSyncEngine engine,
                                            List<SubtitleCue> cues,
                                            long trueOffsetMs,
                                            long mediaStartMs,
                                            long mediaEndMs) {
        long startBin = mediaStartMs / AudioSpeechSyncEngine.FRAME_MS;
        long endBin = mediaEndMs / AudioSpeechSyncEngine.FRAME_MS;
        for (long b = startBin; b <= endBin; b++) {
            long mediaMs = b * AudioSpeechSyncEngine.FRAME_MS;
            long subMs = mediaMs + trueOffsetMs;
            boolean speaking = false;
            for (SubtitleCue c : cues) {
                if (subMs >= c.startMs && subMs <= c.endMs) {
                    speaking = true;
                    break;
                }
            }
            float db = speaking ? -14.0f : -28.0f;
            engine.pushObservedBinForTest(b, db);
        }
    }

    @Test
    public void detectsLargeNegativeOffsetFromTvBumper() {
        List<SubtitleCue> cues = buildIrregularDialogue(sampleDialoguePatternMs());
        AudioSpeechSyncEngine engine = new AudioSpeechSyncEngine(null);
        try {
            engine.setSubtitleTimeline(cues, 1.0);
            // Audio terlambat 18.4s dibanding sub -> effectivePos = mediaMs - 18400ms
            feedSyntheticWindow(engine, cues, -18_400L, 25_000L, 85_000L);

            AudioSpeechSyncEngine.EvaluationResult res = engine.evaluateNow(true);
            assertTrue("Harus konvergen yakin", res.confident);
            assertTrue("Offset harus dekat -18400ms (actual=" + res.bestOffsetMs + ")",
                    Math.abs(res.bestOffsetMs - (-18_400L)) <= 200L);
            assertTrue("Skor korelasi harus kuat", res.bestCorrelation >= 0.65);
        } finally {
            engine.shutdown();
        }
    }

    @Test
    public void detectsLargePositiveOffset() {
        List<SubtitleCue> cues = buildIrregularDialogue(sampleDialoguePatternMs());
        AudioSpeechSyncEngine engine = new AudioSpeechSyncEngine(null);
        try {
            engine.setSubtitleTimeline(cues, 1.0);
            feedSyntheticWindow(engine, cues, +27_200L, 0L, 42_000L);

            AudioSpeechSyncEngine.EvaluationResult res = engine.evaluateNow(true);
            assertTrue("Harus konvergen yakin untuk offset positif", res.confident);
            assertTrue("Offset harus dekat +27200ms (actual=" + res.bestOffsetMs + ")",
                    Math.abs(res.bestOffsetMs - 27_200L) <= 200L);
        } finally {
            engine.shutdown();
        }
    }

    @Test
    public void adaptsMidEpisodeShiftAfterEyecatchCut() {
        List<SubtitleCue> partA = buildIrregularDialogue(sampleDialoguePatternMs());
        List<SubtitleCue> partB = buildIrregularDialogue(new long[]{
                700_000, 702_600,
                704_200, 706_100,
                710_000, 713_800,
                716_500, 718_200,
                722_000, 725_500,
                729_000, 731_200,
                735_500, 738_900,
                742_100, 744_600
        });
        List<SubtitleCue> all = new ArrayList<>();
        all.addAll(partA);
        all.addAll(partB);

        AudioSpeechSyncEngine engine = new AudioSpeechSyncEngine(null);
        try {
            engine.setSubtitleTimeline(all, 1.0);
            feedSyntheticWindow(engine, partA, -12_000L, 20_000L, 80_000L);
            AudioSpeechSyncEngine.EvaluationResult r1 = engine.evaluateNow(true);
            assertTrue(r1.confident);
            assertTrue(Math.abs(r1.bestOffsetMs - (-12_000L)) <= 200L);

            // Lompat ke pasca jeda CM (menit 12) dimana offset bergeser menjadi -7.0s
            feedSyntheticWindow(engine, partB, -7_000L, 705_000L, 755_000L);
            AudioSpeechSyncEngine.EvaluationResult r2 = engine.evaluateNow(true);
            assertTrue("Jendela baru harus mengadaptasi cut CM tengah episode", r2.confident);
            assertTrue("Offset baru harus dekat -7000ms (actual=" + r2.bestOffsetMs + ")",
                    Math.abs(r2.bestOffsetMs - (-7_000L)) <= 200L);
        } finally {
            engine.shutdown();
        }
    }

    @Test
    public void rejectsContinuousBgmAndMaskedOpeningSinging() {
        List<SubtitleCue> cues = buildIrregularDialogue(sampleDialoguePatternMs());
        AudioSpeechSyncEngine engine = new AudioSpeechSyncEngine(null);
        try {
            engine.setSubtitleTimeline(cues, 1.0);
            // Musik BGM konstan tanpa jeda silabel
            for (long b = 0; b <= 350; b++) {
                engine.pushObservedBinForTest(b, -18.0f + ((b % 3) * 0.2f));
            }
            AudioSpeechSyncEngine.EvaluationResult bgmRes = engine.evaluateNow(true);
            assertFalse("BGM konstan tidak boleh lolos gerbang ledakan vokal", bgmRes.confident);

            // Tes masking OP AniSkip: audio punya burst hanya di zona OP (10s..85s)
            engine.resetEpisode();
            AniSkipClient.SkipResult skip = new AniSkipClient.SkipResult();
            skip.intro = new AniSkipClient.SkipInterval(10.0, 85.0, "op");
            engine.setMaskedIntervals(skip);
            feedSyntheticWindow(engine, cues, 0L, 12_000L, 65_000L);
            AudioSpeechSyncEngine.EvaluationResult opRes = engine.evaluateNow(true);
            assertFalse("Zona OP yang termasking tidak boleh memicu auto-sync", opRes.confident);
        } finally {
            engine.shutdown();
        }
    }

    @Test
    public void endToEndPcmIngestionThroughBandpassAlignsOffset() {
        List<SubtitleCue> cues = buildIrregularDialogue(sampleDialoguePatternMs());
        AudioSpeechSyncEngine engine = new AudioSpeechSyncEngine(null);
        try {
            final int sampleRate = 16000;
            engine.configureFormat(sampleRate, 1, C.ENCODING_PCM_16BIT);
            engine.setSubtitleTimeline(cues, 1.0);
            engine.setActive(true);

            // Bangkitkan PCM 16-bit mono 100ms per chunk selama 60 detik dengan sinyal vokal 1000Hz pada trueOffset = -6000ms
            int samplesPerChunk = sampleRate / 10; // 100ms = 1600 samples
            ByteBuffer chunk = ByteBuffer.allocate(samplesPerChunk * 2).order(ByteOrder.LITTLE_ENDIAN);
            long trueOffsetMs = -6_000L;

            for (long mediaMs = 15_000L; mediaMs <= 72_000L; mediaMs += 100L) {
                long subMs = mediaMs + trueOffsetMs;
                boolean speaking = false;
                for (SubtitleCue c : cues) {
                    if (subMs >= c.startMs && subMs <= c.endMs) {
                        speaking = true;
                        break;
                    }
                }
                chunk.clear();
                for (int s = 0; s < samplesPerChunk; s++) {
                    double t = s / (double) sampleRate;
                    double amp = speaking ? 9000.0 * Math.sin(2.0 * Math.PI * 1000.0 * t)
                            : 120.0 * Math.sin(2.0 * Math.PI * 60.0 * t); // dengung bass 60Hz saat diam
                    chunk.putShort((short) amp);
                }
                chunk.flip();
                engine.ingestPcm(mediaMs, chunk, 0, samplesPerChunk * 2);
            }

            AudioSpeechSyncEngine.EvaluationResult res = engine.evaluateNow(true);
            assertTrue("Pipeline PCM end-to-end harus konvergen yakin", res.confident);
            assertTrue("Offset PCM harus dekat -6000ms (actual=" + res.bestOffsetMs + ")",
                    Math.abs(res.bestOffsetMs - (-6_000L)) <= 300L);
        } finally {
            engine.shutdown();
        }
    }

    @Test
    public void subtitleManagerRateScaleCompensatesPalNtscDrift() {
        SubtitleManager manager = new SubtitleManager(null);
        List<SubtitleCue> cues = new ArrayList<>();
        cues.add(new SubtitleCue(575_400L, 578_400L, "Garis Terkalibrasi"));
        manager.setCustomCues(cues, "Test", "id", "custom");

        // Video 25fps berada di 600_000ms; subtitle 23.976fps ada di 600_000 * (23.976/25) = 575_424ms
        assertEquals("", manager.getCurrentText(600_000L));
        manager.setSubtitleRateScale(23.976 / 25.0);
        assertEquals("Garis Terkalibrasi", manager.getCurrentText(600_000L));
    }
}
