package id.shisen.app.data.subtitle;

import androidx.media3.common.C;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import id.shisen.app.data.service.AniSkipClient;

/**
 * Mesin Auto-Sync audio-ke-subtitle native Java berbasis Voice Activity Detection (VAD).
 * Mengukur korelasi Pearson antara ledakan vokal (300–3400 Hz) dan timeline cue subtitle
 * pada jendela geser 90 detik tanpa mengunduh audio ulang.
 */
public class AudioSpeechSyncEngine {

    public interface SyncListener {
        void onAutoSyncCandidate(long offsetMs, double correlation, int activeBursts);
    }

    public static final long FRAME_MS = 100L;
    public static final int MAX_OFFSET_BINS = 600; // ±60 detik
    public static final int MAX_HISTORY_BINS = 900; // jendela geser 90 detik
    private static final int MIN_OBS_BINS = 180; // minimal 18 detik audio
    private static final int MIN_BURSTS = 4;
    private static final int MIN_CUES_IN_WINDOW = 4;
    private static final double MIN_PEARSON_R = 0.34;
    private static final int PEAK_SEPARATION_BINS = 8; // > 800ms
    private static final double MIN_PEAK_MARGIN = 0.08;
    private static final long MIN_APPLY_DELTA_MS = 300L;
    private static final long CONFIRM_LARGE_JUMP_MS = 2000L;
    private static final long EVAL_THROTTLE_MS = 3000L;

    private final SyncListener listener;
    private final ExecutorService evalExecutor = Executors.newSingleThreadExecutor();

    // Format audio & filter biquad bandpass 300-3400 Hz
    private int sampleRate = 48000;
    private int channelCount = 2;
    private int pcmEncoding = C.ENCODING_PCM_16BIT;
    private float bpB0, bpB2, bpA1, bpA2;
    private float x1, x2, y1, y2;

    // Akumulator frame 100ms saat ini (hanya diakses thread audio / sinkronisasi ringan)
    private long currentBin = -1L;
    private double accumSq = 0.0;
    private int accumSamples = 0;

    // Buffer historis teramati (dilindungi ringLock)
    private final Object ringLock = new Object();
    private final long[] histBin = new long[MAX_HISTORY_BINS];
    private final float[] histDb = new float[MAX_HISTORY_BINS];
    private int histStart = 0;
    private int histCount = 0;
    private long lastCommittedBin = -1L;

    // Timeline subtitle (dilindungi subLock)
    private final Object subLock = new Object();
    private float[] subSignal = new float[0];
    private int[] subCuePrefixCount = new int[0];
    private int subMaxBin = -1;
    private double rateScale = 1.0;

    // Mask interval OP/ED AniSkip (dalam bin 100ms)
    private volatile long opStartBin = -1, opEndBin = -1;
    private volatile long edStartBin = -1, edEndBin = -1;

    // State evaluasi & konfirmasi hysteresis
    private volatile boolean active = false;
    private volatile boolean evaluating = false;
    private volatile long currentAppliedOffsetMs = 0L;
    private volatile double lastCorrelation = 0.0;
    private volatile int lastBurstCount = 0;
    private long lastEvalWallMs = 0L;
    private long pendingConfirmOffsetMs = Long.MIN_VALUE;

    public AudioSpeechSyncEngine(SyncListener listener) {
        this.listener = listener;
        configureBandpass(48000);
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public boolean isActive() {
        return active;
    }

    public void setCurrentAppliedOffsetMs(long offsetMs) {
        this.currentAppliedOffsetMs = offsetMs;
    }

    public double getLastCorrelation() {
        return lastCorrelation;
    }

    public int getLastBurstCount() {
        return lastBurstCount;
    }

    public void configureFormat(int sampleRate, int channelCount, int pcmEncoding) {
        this.sampleRate = Math.max(8000, sampleRate);
        this.channelCount = Math.max(1, channelCount);
        this.pcmEncoding = pcmEncoding;
        configureBandpass(this.sampleRate);
        resetFilterState();
    }

    private void configureBandpass(int sr) {
        double f0 = Math.min(1100.0, sr * 0.25);
        double q = 0.45;
        double w0 = 2.0 * Math.PI * f0 / sr;
        double alpha = Math.sin(w0) / (2.0 * q);
        double a0 = 1.0 + alpha;
        bpB0 = (float) (alpha / a0);
        bpB2 = (float) (-alpha / a0);
        bpA1 = (float) ((-2.0 * Math.cos(w0)) / a0);
        bpA2 = (float) ((1.0 - alpha) / a0);
    }

    private void resetFilterState() {
        x1 = x2 = y1 = y2 = 0f;
        currentBin = -1L;
        accumSq = 0.0;
        accumSamples = 0;
    }

    public void resetEpisode() {
        synchronized (ringLock) {
            histStart = 0;
            histCount = 0;
            lastCommittedBin = -1L;
        }
        resetFilterState();
        pendingConfirmOffsetMs = Long.MIN_VALUE;
        lastCorrelation = 0.0;
        lastBurstCount = 0;
        lastEvalWallMs = 0L;
    }

    public void onAudioFlushed() {
        // Seek/flush: hentikan akumulator frame parsial; riwayat diputus bersih bila loncat > 30s
        resetFilterState();
        pendingConfirmOffsetMs = Long.MIN_VALUE;
    }

    public void setMaskedIntervals(AniSkipClient.SkipResult skipTimes) {
        if (skipTimes != null && skipTimes.intro != null && skipTimes.intro.endTime > skipTimes.intro.startTime) {
            opStartBin = Math.max(0L, Math.round((skipTimes.intro.startTime - 5.0) * 10.0));
            opEndBin = Math.round((skipTimes.intro.endTime + 5.0) * 10.0);
        } else {
            opStartBin = opEndBin = -1L;
        }
        if (skipTimes != null && skipTimes.outro != null && skipTimes.outro.endTime > skipTimes.outro.startTime) {
            edStartBin = Math.max(0L, Math.round((skipTimes.outro.startTime - 5.0) * 10.0));
            edEndBin = Math.round((skipTimes.outro.endTime + 5.0) * 10.0);
        } else {
            edStartBin = edEndBin = -1L;
        }
    }

    public void setSubtitleTimeline(List<SubtitleCue> cues, double rateScale) {
        this.rateScale = (rateScale > 0.5 && rateScale < 2.0) ? rateScale : 1.0;
        if (cues == null || cues.isEmpty()) {
            synchronized (subLock) {
                subSignal = new float[0];
                subCuePrefixCount = new int[0];
                subMaxBin = -1;
            }
            return;
        }

        long maxEndMs = 0L;
        for (SubtitleCue c : cues) {
            if (c != null && c.endMs > maxEndMs && !isMusicOnlyCue(c.text)) {
                maxEndMs = c.endMs;
            }
        }
        int binsLen = (int) Math.min(72000L, (maxEndMs / FRAME_MS) + 16);
        float[] sig = new float[Math.max(1, binsLen)];
        int[] startMarks = new int[sig.length];

        for (SubtitleCue c : cues) {
            if (c == null || c.endMs <= c.startMs || isMusicOnlyCue(c.text)) continue;
            int sBin = (int) Math.max(0, c.startMs / FRAME_MS);
            int eBin = (int) Math.min(sig.length - 1, c.endMs / FRAME_MS);
            if (sBin < sig.length) {
                startMarks[sBin]++;
            }
            for (int b = sBin; b <= eBin; b++) {
                float val = (b <= sBin + 2) ? 1.0f : 0.72f;
                if (val > sig[b]) sig[b] = val;
            }
        }

        int[] prefix = new int[sig.length];
        int running = 0;
        for (int i = 0; i < sig.length; i++) {
            running += startMarks[i];
            prefix[i] = running;
        }

        synchronized (subLock) {
            subSignal = sig;
            subCuePrefixCount = prefix;
            subMaxBin = sig.length - 1;
        }
    }

    static boolean isMusicOnlyCue(String text) {
        if (text == null) return true;
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return true;
        return trimmed.contains("♪") || trimmed.contains("♫") || trimmed.startsWith("#");
    }

    /** Menerima potongan PCM read-only dari AudioSink pada posisi [posBefore..posBefore+bytesConsumed). */
    public void ingestPcm(long mediaTimeMs, ByteBuffer buffer, int posBefore, int bytesConsumed) {
        if (!active || buffer == null || bytesConsumed <= 0 || mediaTimeMs < 0) return;
        if (pcmEncoding != C.ENCODING_PCM_16BIT && pcmEncoding != C.ENCODING_PCM_FLOAT) return;

        int bytesPerSample = (pcmEncoding == C.ENCODING_PCM_FLOAT) ? 4 : 2;
        int frameBytes = bytesPerSample * channelCount;
        if (frameBytes <= 0 || bytesConsumed < frameBytes) return;

        ByteBuffer dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN);
        dup.position(posBefore);
        dup.limit(posBefore + bytesConsumed);

        int totalFrames = bytesConsumed / frameBytes;
        double framesPerMs = sampleRate / 1000.0;
        int stride = sampleRate > 32000 ? 2 : 1; // downsampling 2x hemat CPU tanpa mengubah pita 300-3400Hz

        for (int f = 0; f < totalFrames; f++) {
            float mono = 0f;
            if (pcmEncoding == C.ENCODING_PCM_16BIT) {
                for (int c = 0; c < channelCount; c++) {
                    mono += dup.getShort() / 32768.0f;
                }
            } else {
                for (int c = 0; c < channelCount; c++) {
                    mono += dup.getFloat();
                }
            }
            mono /= channelCount;

            if ((f % stride) != 0) continue;

            float y = bpB0 * mono + bpB2 * x2 - bpA1 * y1 - bpA2 * y2;
            x2 = x1;
            x1 = mono;
            y2 = y1;
            y1 = y;

            long frameMediaMs = mediaTimeMs + Math.round(f / framesPerMs);
            long bin = frameMediaMs / FRAME_MS;
            if (currentBin < 0) {
                currentBin = bin;
            } else if (bin != currentBin) {
                commitCurrentBinIfValid();
                currentBin = bin;
                accumSq = 0.0;
                accumSamples = 0;
            }
            accumSq += (double) y * (double) y;
            accumSamples++;
        }

        maybeScheduleEvaluation();
    }

    /** Memasukkan satu bin dB secara langsung (untuk pengujian JUnit deterministik). */
    void pushObservedBinForTest(long bin, float energyDb) {
        commitBin(bin, energyDb);
    }

    private void commitCurrentBinIfValid() {
        int minSamples = Math.max(8, sampleRate / 80); // >= ~25ms efektif (termasuk stride)
        if (currentBin >= 0 && accumSamples >= minSamples) {
            double meanSq = accumSq / accumSamples;
            float db = (float) (10.0 * Math.log10(meanSq + 1e-10));
            commitBin(currentBin, db);
        }
    }

    private void commitBin(long bin, float db) {
        synchronized (ringLock) {
            if (histCount > 0 && (bin < lastCommittedBin || (bin - lastCommittedBin) > 300L)) {
                // Seek jauh atau mundur: mulai segmen jendela lokal baru agar CM-cut & segmen tidak tercampur
                histStart = 0;
                histCount = 0;
            }
            if (histCount == MAX_HISTORY_BINS) {
                histStart = (histStart + 1) % MAX_HISTORY_BINS;
                histCount--;
            }
            int writeIdx = (histStart + histCount) % MAX_HISTORY_BINS;
            histBin[writeIdx] = bin;
            histDb[writeIdx] = db;
            histCount++;
            lastCommittedBin = bin;
        }
    }

    private void maybeScheduleEvaluation() {
        long now = System.currentTimeMillis();
        if (evaluating || (now - lastEvalWallMs) < EVAL_THROTTLE_MS) return;
        synchronized (ringLock) {
            if (histCount < MIN_OBS_BINS) return;
        }
        lastEvalWallMs = now;
        evaluating = true;
        evalExecutor.execute(() -> {
            try {
                evaluateNow(false);
            } finally {
                evaluating = false;
            }
        });
    }

    /** Jalankan evaluasi segera (dipakai saat user klik Pindai Ulang atau pengujian JUnit). */
    public EvaluationResult evaluateNow(boolean forceImmediate) {
        long[] bins;
        float[] dbs;
        int n;
        synchronized (ringLock) {
            n = histCount;
            if (n < MIN_OBS_BINS) {
                return EvaluationResult.notReady(n);
            }
            bins = new long[n];
            dbs = new float[n];
            for (int i = 0; i < n; i++) {
                int idx = (histStart + i) % MAX_HISTORY_BINS;
                bins[i] = histBin[idx];
                dbs[i] = histDb[idx];
            }
        }

        float[] localSig;
        int[] localPrefix;
        int localMaxBin;
        double localRate;
        synchronized (subLock) {
            if (subSignal.length == 0 || subMaxBin < 0) {
                return EvaluationResult.notReady(n);
            }
            localSig = subSignal;
            localPrefix = subCuePrefixCount;
            localMaxBin = subMaxBin;
            localRate = rateScale;
        }

        EvaluationResult res = evaluateWindow(bins, dbs, localSig, localPrefix, localMaxBin, localRate,
                opStartBin, opEndBin, edStartBin, edEndBin);
        this.lastCorrelation = res.bestCorrelation;
        this.lastBurstCount = res.burstCount;

        if (!res.confident) {
            return res;
        }

        long candidateOffsetMs = res.bestOffsetMs;
        long deltaFromCur = Math.abs(candidateOffsetMs - currentAppliedOffsetMs);
        if (!forceImmediate && deltaFromCur < MIN_APPLY_DELTA_MS) {
            return res;
        }

        if (!forceImmediate && deltaFromCur > CONFIRM_LARGE_JUMP_MS) {
            if (pendingConfirmOffsetMs == Long.MIN_VALUE
                    || Math.abs(candidateOffsetMs - pendingConfirmOffsetMs) > 400L) {
                pendingConfirmOffsetMs = candidateOffsetMs;
                return res;
            }
        }

        pendingConfirmOffsetMs = Long.MIN_VALUE;
        currentAppliedOffsetMs = candidateOffsetMs;
        if (listener != null) {
            listener.onAutoSyncCandidate(candidateOffsetMs, res.bestCorrelation, res.burstCount);
        }
        return res;
    }

    public void shutdown() {
        evalExecutor.shutdownNow();
    }

    public static final class EvaluationResult {
        public final boolean confident;
        public final long bestOffsetMs;
        public final double bestCorrelation;
        public final double secondBestCorrelation;
        public final int burstCount;
        public final int observedBins;

        EvaluationResult(boolean confident, long bestOffsetMs, double bestCorrelation,
                         double secondBestCorrelation, int burstCount, int observedBins) {
            this.confident = confident;
            this.bestOffsetMs = bestOffsetMs;
            this.bestCorrelation = bestCorrelation;
            this.secondBestCorrelation = secondBestCorrelation;
            this.burstCount = burstCount;
            this.observedBins = observedBins;
        }

        static EvaluationResult notReady(int observedBins) {
            return new EvaluationResult(false, 0L, 0.0, 0.0, 0, observedBins);
        }
    }

    static EvaluationResult evaluateWindow(long[] bins, float[] dbs,
                                           float[] subSignal, int[] subCuePrefix, int subMaxBin,
                                           double rateScale,
                                           long opStartBin, long opEndBin,
                                           long edStartBin, long edEndBin) {
        int n = bins.length;
        if (n < MIN_OBS_BINS || subSignal.length == 0) {
            return EvaluationResult.notReady(n);
        }

        // 1. Hitung skor suara relatif terhadap lantai BGM lokal (~3.1 detik) + bobot onset silabel
        float[] vad = new float[n];
        float[] weights = new float[n];
        float[] scratch = new float[33];
        float prevBaseVoice = 0f;
        for (int i = 0; i < n; i++) {
            int lo = Math.max(0, i - 16);
            int hi = Math.min(n - 1, i + 16);
            int len = hi - lo + 1;
            System.arraycopy(dbs, lo, scratch, 0, len);
            java.util.Arrays.sort(scratch, 0, len);
            float floorDb = scratch[Math.min(len - 1, len / 4)];
            float snr = dbs[i] - floorDb;
            float baseVoice = clamp01((snr - 4.5f) / 7.5f);
            float onset = Math.max(0f, baseVoice - prevBaseVoice);
            prevBaseVoice = baseVoice;
            vad[i] = clamp01(baseVoice * 0.85f + onset * 0.35f);

            long b = bins[i];
            boolean inOp = opStartBin >= 0 && b >= opStartBin && b <= opEndBin;
            boolean inEd = edStartBin >= 0 && b >= edStartBin && b <= edEndBin;
            weights[i] = (inOp || inEd) ? 0.15f : 1.0f;
        }

        // 2. Hitung jumlah ledakan dialog agar musik kontinu tidak lolos
        int bursts = countSpeechBursts(vad, weights);
        if (bursts < MIN_BURSTS) {
            return new EvaluationResult(false, 0L, 0.0, 0.0, bursts, n);
        }

        // Pra-hitung statistik VAD (invarian terhadap pergeseran delta)
        double wSum = 0, sumV = 0;
        for (int i = 0; i < n; i++) {
            wSum += weights[i];
            sumV += weights[i] * vad[i];
        }
        if (wSum <= 1.0) {
            return new EvaluationResult(false, 0L, 0.0, 0.0, bursts, n);
        }
        double meanV = sumV / wSum;
        double varV = 0;
        for (int i = 0; i < n; i++) {
            double dv = vad[i] - meanV;
            varV += weights[i] * dv * dv;
        }
        if (varV <= 1e-6) {
            return new EvaluationResult(false, 0L, 0.0, 0.0, bursts, n);
        }

        // 3. Sapu offset [-600..+600] bin (±60 detik) dengan korelasi Pearson terbobot
        double[] corrScores = new double[MAX_OFFSET_BINS * 2 + 1];
        int bestDelta = 0;
        double bestCorr = -1.0;

        for (int d = -MAX_OFFSET_BINS; d <= MAX_OFFSET_BINS; d++) {
            int minSubBin = Math.max(0, (int) Math.round(bins[0] * rateScale) + d);
            int maxSubBin = Math.min(subMaxBin, (int) Math.round(bins[n - 1] * rateScale) + d);
            if (maxSubBin <= minSubBin) {
                corrScores[d + MAX_OFFSET_BINS] = -1.0;
                continue;
            }
            int baseCount = (minSubBin > 0) ? subCuePrefix[minSubBin - 1] : 0;
            int cueCount = subCuePrefix[maxSubBin] - baseCount;
            if (cueCount < MIN_CUES_IN_WINDOW) {
                corrScores[d + MAX_OFFSET_BINS] = -1.0;
                continue;
            }

            double sumS = 0;
            for (int i = 0; i < n; i++) {
                int sIdx = (int) Math.round(bins[i] * rateScale) + d;
                float sVal = (sIdx >= 0 && sIdx < subSignal.length) ? subSignal[sIdx] : 0f;
                sumS += weights[i] * sVal;
            }
            double meanS = sumS / wSum;

            double num = 0, varS = 0;
            for (int i = 0; i < n; i++) {
                int sIdx = (int) Math.round(bins[i] * rateScale) + d;
                float sVal = (sIdx >= 0 && sIdx < subSignal.length) ? subSignal[sIdx] : 0f;
                double dv = vad[i] - meanV;
                double ds = sVal - meanS;
                float w = weights[i];
                num += w * dv * ds;
                varS += w * ds * ds;
            }

            double denom = Math.sqrt(varV * varS);
            double r = (denom > 1e-6) ? (num / denom) : 0.0;
            corrScores[d + MAX_OFFSET_BINS] = r;
            if (r > bestCorr) {
                bestCorr = r;
                bestDelta = d;
            }
        }

        double secondBest = -1.0;
        for (int d = -MAX_OFFSET_BINS; d <= MAX_OFFSET_BINS; d++) {
            if (Math.abs(d - bestDelta) <= PEAK_SEPARATION_BINS) continue;
            double r = corrScores[d + MAX_OFFSET_BINS];
            if (r > secondBest) {
                secondBest = r;
            }
        }

        boolean confident = bestCorr >= MIN_PEARSON_R
                && (bestCorr - Math.max(0.0, secondBest)) >= MIN_PEAK_MARGIN;
        return new EvaluationResult(confident, bestDelta * FRAME_MS, bestCorr, secondBest, bursts, n);
    }

    private static int countSpeechBursts(float[] vad, float[] weights) {
        int bursts = 0;
        boolean inBurst = false;
        int silenceRun = 0;
        for (int i = 0; i < vad.length; i++) {
            if (weights[i] < 0.5f) {
                inBurst = false;
                silenceRun = 2;
                continue;
            }
            if (!inBurst) {
                if (vad[i] >= 0.35f) {
                    bursts++;
                    inBurst = true;
                    silenceRun = 0;
                }
            } else {
                if (vad[i] < 0.20f) {
                    silenceRun++;
                    if (silenceRun >= 2) {
                        inBurst = false;
                    }
                } else {
                    silenceRun = 0;
                }
            }
        }
        return bursts;
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }
}
