package id.shisen.app.data.subtitle;

import android.content.Context;
import android.text.Html;
import id.shisen.app.data.service.HttpClientProvider;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GtxTranslator {

    public interface TranslateCallback {
        void onProgress(int progress, int total);
        void onSuccess(List<SubtitleCue> translatedCues);
        void onError(String error);
        default void onPartialSuccess(List<SubtitleCue> partialCues) {}
    }

    public interface TextTranslateCallback {
        void onSuccess(String translatedText);
        void onError();
    }

    private static final int BATCH_SIZE = 25;
    private static final ConcurrentHashMap<String, String> TEXT_CACHE = new ConcurrentHashMap<>();
    private static final Pattern P_TAG_RE = Pattern.compile("<p\\s+id=[\"']?\\s*(\\d+)\\s*[\"']?\\s*>(.*?)</p>", Pattern.DOTALL);

    private static final String[] ENDPOINTS = {
            "https://clients5.google.com/translate_a/t?client=dict-chrome-ex&sl=en&tl=id",
            "https://clients5.google.com/translate_a/t?client=tw-ob&sl=en&tl=id",
            "https://translate.google.com/translate_a/t?client=dict-chrome-ex&sl=en&tl=id",
            "https://translate.googleapis.com/translate_a/single?client=dict-chrome-ex&sl=en&tl=id&dt=t"
    };

    public static void translateAsync(Context context,
                                      String sourceIdentifier,
                                      List<SubtitleCue> cues,
                                      boolean forceRefresh,
                                      TranslateCallback callback) {
        translateAsync(context, sourceIdentifier, cues, null, forceRefresh, callback);
    }

    public static void translateAsync(Context context,
                                      String sourceIdentifier,
                                      List<SubtitleCue> cues,
                                      List<String> protectedTerms,
                                      boolean forceRefresh,
                                      TranslateCallback callback) {
        translateAsync(context, sourceIdentifier, cues, protectedTerms, "en", forceRefresh, callback);
    }

    public static void translateAsync(Context context,
                                      String sourceIdentifier,
                                      List<SubtitleCue> cues,
                                      List<String> protectedTerms,
                                      String sourceLang,
                                      boolean forceRefresh,
                                      TranslateCallback callback) {
        if (cues == null || cues.isEmpty()) {
            if (callback != null) callback.onError("Tidak ada cue subtitle untuk diterjemahkan");
            return;
        }
        final String resolvedSourceLang = (sourceLang == null || sourceLang.trim().isEmpty())
                ? "en" : sourceLang.trim().toLowerCase(java.util.Locale.US);
        final boolean isEnglishSource = "en".equals(resolvedSourceLang);

        final Map<String, String> canonicalLookup = new HashMap<>();
        final Pattern maskPattern = isEnglishSource
                ? SmartLexicon.compileSafeGtxMaskPattern(protectedTerms, canonicalLookup)
                : null;
        final String glossarySignature = Integer.toHexString(canonicalLookup.keySet().hashCode());

        new Thread(() -> {
            try {
                // 1. Cek Cache Lokal di Disk (v4 dengan masking aman konservatif + kode bahasa sumber)
                File cacheFile = null;
                if (context != null) {
                    String suffix = isEnglishSource ? "_gtx_id_v4" : ("_gtx_id_" + resolvedSourceLang + "_v4");
                    String cacheKey = sha1(sourceIdentifier + "|" + glossarySignature + suffix);
                    File cacheDir = new File(context.getCacheDir(), "sub_cache");
                    if (!cacheDir.exists()) cacheDir.mkdirs();
                    cacheFile = new File(cacheDir, cacheKey + ".json");
                }

                if (!forceRefresh && cacheFile != null && cacheFile.exists() && cacheFile.length() > 0) {
                    try {
                        String jsonStr = readFile(cacheFile);
                        List<SubtitleCue> cachedCues = deserializeCues(jsonStr);
                        if (!cachedCues.isEmpty() && !AiSubtitleService.containsDominantArabicScript(cachedCues)) {
                            // Validasi apakah cache rusak (berisi teks English mentah dari kegagalan translasi terdahulu)
                            int same = 0;
                            for (int ci = 0; ci < cachedCues.size() && ci < cues.size(); ci++) {
                                if (cachedCues.get(ci).text.equalsIgnoreCase(cues.get(ci).text)) {
                                    same++;
                                }
                            }
                            boolean isCorruptEnglishCache = !cues.isEmpty() && (same * 100 / cues.size() > 80);
                            if (isCorruptEnglishCache) {
                                cacheFile.delete();
                            } else {
                                if (callback != null) callback.onSuccess(cachedCues);
                                return;
                            }
                        } else if (AiSubtitleService.containsDominantArabicScript(cachedCues)) {
                            cacheFile.delete();
                        }
                    } catch (Exception ignored) {}
                }

                OkHttpClient client = HttpClientProvider.getClient().newBuilder()
                        .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                        .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                        .build();
                final int totalCues = cues.size();
                List<int[]> batchRanges = new ArrayList<>();
                for (int startIdx = 0; startIdx < totalCues; startIdx += BATCH_SIZE) {
                    batchRanges.add(new int[]{startIdx, Math.min(startIdx + BATCH_SIZE, totalCues)});
                }

                final int numBatches = batchRanges.size();
                @SuppressWarnings("unchecked")
                final List<SubtitleCue>[] batchResults = new List[numBatches];
                final AtomicInteger completedCues = new AtomicInteger(0);
                final AtomicInteger translatedTotalCount = new AtomicInteger(0);
                final Object progressLock = new Object();

                ExecutorService pool = Executors.newFixedThreadPool(Math.min(4, Math.max(1, numBatches)));
                try {
                    List<Callable<Void>> tasks = new ArrayList<>(numBatches);
                    for (int bi = 0; bi < numBatches; bi++) {
                        final int batchIdx = bi;
                        final int sIdx = batchRanges.get(bi)[0];
                        final int eIdx = batchRanges.get(bi)[1];
                        tasks.add(() -> {
                            List<SubtitleCue> batch = cues.subList(sIdx, eIdx);
                            List<String> translatedBatchTexts = translateBatch(client, batch, maskPattern, canonicalLookup, resolvedSourceLang);
                            List<SubtitleCue> outBatch = new ArrayList<>(batch.size());
                            int batchTranslatedCount = 0;
                            for (int j = 0; j < batch.size(); j++) {
                                SubtitleCue orig = batch.get(j);
                                String trText = (j < translatedBatchTexts.size() && !translatedBatchTexts.get(j).isEmpty())
                                        ? translatedBatchTexts.get(j)
                                        : orig.text;
                                if (!trText.equalsIgnoreCase(orig.text)) {
                                    batchTranslatedCount++;
                                    translatedTotalCount.incrementAndGet();
                                }
                                outBatch.add(new SubtitleCue(orig.startMs, orig.endMs, trText));
                            }
                            synchronized (progressLock) {
                                batchResults[batchIdx] = outBatch;
                                int doneNow = completedCues.addAndGet(batch.size());
                                if (callback != null) {
                                    callback.onProgress(doneNow, totalCues);
                                    if (batchTranslatedCount > 0
                                            && (translatedTotalCount.get() * 100 / Math.max(1, doneNow)) > 25) {
                                        List<SubtitleCue> contiguous = new ArrayList<>();
                                        for (int k = 0; k < numBatches && batchResults[k] != null; k++) {
                                            contiguous.addAll(batchResults[k]);
                                        }
                                        if (!contiguous.isEmpty()) {
                                            callback.onPartialSuccess(contiguous);
                                        }
                                    }
                                }
                            }
                            return null;
                        });
                    }
                    List<Future<Void>> futures = pool.invokeAll(tasks);
                    for (Future<Void> f : futures) {
                        f.get();
                    }
                } finally {
                    pool.shutdownNow();
                }

                List<SubtitleCue> translated = new ArrayList<>(totalCues);
                for (int bi = 0; bi < numBatches; bi++) {
                    if (batchResults[bi] != null) {
                        translated.addAll(batchResults[bi]);
                    }
                }

                // Terapkan Sliding Window Scene Context Sanitizer (Kamus Leksikon Universal, Overgeared Satisfy, & Scene Context)
                List<SubtitleCue> sanitizedCues = SmartLexicon.sanitizeCuesWithContext(translated, "gtx+", 3, 15.0);

                // 2. Simpan Hasil ke Disk Cache — HANYA jika terjemahan berhasil
                // Deteksi gagal: jika >80% cue sama persis dengan English input, berarti GTX gagal
                int sameCount = 0;
                for (int ci = 0; ci < sanitizedCues.size() && ci < cues.size(); ci++) {
                    if (sanitizedCues.get(ci).text.equalsIgnoreCase(cues.get(ci).text)) {
                        sameCount++;
                    }
                }
                boolean translationSuccessful = cues.isEmpty()
                        || (sameCount * 100 / cues.size()) <= 80;

                if (cacheFile != null && translationSuccessful && !AiSubtitleService.containsDominantArabicScript(sanitizedCues)) {
                    try {
                        String jsonOut = serializeCues(sanitizedCues);
                        writeFile(cacheFile, jsonOut);
                    } catch (Exception ignored) {}
                }

                if (callback != null) {
                    if (translationSuccessful) {
                        callback.onSuccess(sanitizedCues);
                    } else {
                        callback.onError("Terjemahan GTX tidak berhasil");
                    }
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.onError("Gagal menerjemahkan subtitle: " + e.getMessage());
                }
            }
        }).start();
    }

    public static List<String> translateBatchSync(Context context, List<SubtitleCue> cues) {
        if (cues == null || cues.isEmpty()) return new ArrayList<>();
        OkHttpClient client = HttpClientProvider.getClient().newBuilder()
                .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                .build();
        List<String> results = new ArrayList<>();
        for (int i = 0; i < cues.size(); i += BATCH_SIZE) {
            int end = Math.min(i + BATCH_SIZE, cues.size());
            List<SubtitleCue> batch = cues.subList(i, end);
            List<String> tr = translateBatch(client, batch);
            results.addAll(tr);
        }
        return results;
    }

    private static List<String> translateBatch(OkHttpClient client, List<SubtitleCue> batch) {
        Map<String, String> canonicalLookup = new HashMap<>();
        Pattern maskPattern = SmartLexicon.compileSafeGtxMaskPattern(null, canonicalLookup);
        return translateBatch(client, batch, maskPattern, canonicalLookup, "en");
    }

    private static List<String> translateBatch(OkHttpClient client,
                                               List<SubtitleCue> batch,
                                               Pattern maskPattern,
                                               Map<String, String> canonicalLookup,
                                               String sourceLang) {
        Map<String, Integer> termIndexMap = new HashMap<>();
        List<String> slotList = new ArrayList<>();
        StringBuilder joined = new StringBuilder();
        boolean isEn = sourceLang == null || sourceLang.isEmpty() || "en".equalsIgnoreCase(sourceLang);
        for (int i = 0; i < batch.size(); i++) {
            String rawText = batch.get(i).text;
            String pre = isEn ? SmartLexicon.preprocessEnglishForGtx(rawText) : rawText;
            String masked = maskPattern != null
                    ? SmartLexicon.maskProtectedTerms(pre, maskPattern, canonicalLookup, termIndexMap, slotList)
                    : pre;
            String escaped = masked.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\n", "<br>");
            joined.append("<p id=\"").append(i).append("\">").append(escaped).append("</p>");
        }

        String safeSl = (sourceLang != null && !sourceLang.trim().isEmpty())
                ? sourceLang.trim().toLowerCase(java.util.Locale.US) : "en";
        for (String baseEndpoint : ENDPOINTS) {
            String endpoint = "en".equals(safeSl)
                    ? baseEndpoint
                    : baseEndpoint.replace("sl=en", "sl=" + safeSl);
            try {
                FormBody formBody = new FormBody.Builder()
                        .add("q", joined.toString())
                        .build();

                Request request = new Request.Builder()
                        .url(endpoint)
                        .post(formBody)
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0")
                        .header("Sec-Fetch-Site", "none")
                        .header("Sec-Fetch-Mode", "no-cors")
                        .header("Accept", "*/*")
                        .build();

                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        String respBody = response.body().string();
                        String rawOut = extractJsonPayload(respBody);

                        Matcher m = P_TAG_RE.matcher(rawOut);
                        Map<Integer, String> map = new HashMap<>();
                        while (m.find()) {
                            try {
                                int id = Integer.parseInt(m.group(1));
                                String rawVal = m.group(2);
                                String val;
                                try {
                                    val = Html.fromHtml(rawVal.replace("\n", "<br>"), Html.FROM_HTML_MODE_LEGACY).toString();
                                } catch (Throwable ignored) {
                                    val = rawVal.replaceAll("(?i)<br\\s*/?>", "\n")
                                            .replace("&nbsp;", " ")
                                            .replace("&amp;", "&")
                                            .replace("&quot;", "\"")
                                            .replace("&lt;", "<")
                                            .replace("&gt;", ">");
                                }
                                map.put(id, SmartLexicon.unmaskProtectedTerms(val.trim(), slotList));
                            } catch (Exception ignored) {}
                        }

                        if (!map.isEmpty()) {
                            List<String> res = new ArrayList<>();
                            for (int i = 0; i < batch.size(); i++) {
                                String text = map.get(i);
                                res.add(text != null && !text.isEmpty() ? text : batch.get(i).text);
                            }
                            return res;
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        // Fallback jika Google offline: kembalikan teks asli
        List<String> fallback = new ArrayList<>();
        for (SubtitleCue c : batch) {
            fallback.add(c.text);
        }
        return fallback;
    }

    public static String toGtxTargetLang(String appLang) {
        if (appLang == null) return "id";
        String norm = appLang.trim().toLowerCase(java.util.Locale.US);
        if ("en".equals(norm)) return "en";
        if ("ja".equals(norm)) return "ja";
        if ("es".equals(norm)) return "es";
        return "id";
    }

    public static String getCachedText(Context context, String sourceText, String targetLang) {
        if (sourceText == null || sourceText.trim().isEmpty()) return null;
        String safeTarget = toGtxTargetLang("id".equals(targetLang) ? "in" : targetLang);
        String key = safeTarget + "|" + sourceText;
        String mem = TEXT_CACHE.get(key);
        if (mem != null && !mem.isEmpty()) return mem;
        if (context == null) return null;
        try {
            File f = getTextCacheFile(context, key);
            if (f.exists() && f.length() > 0 && f.length() < 65536) {
                String disk = readFile(f).trim();
                if (!disk.isEmpty()) {
                    TEXT_CACHE.put(key, disk);
                    return disk;
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    public static void translateTextAsync(Context context,
                                          String sourceText,
                                          String targetLang,
                                          TextTranslateCallback callback) {
        if (sourceText == null || sourceText.trim().isEmpty()) {
            if (callback != null) callback.onError();
            return;
        }
        final String safeTarget = toGtxTargetLang("id".equals(targetLang) ? "in" : targetLang);
        if ("en".equals(safeTarget)) {
            if (callback != null) callback.onSuccess(sourceText);
            return;
        }
        String cached = getCachedText(context, sourceText, safeTarget);
        if (cached != null && !cached.isEmpty()) {
            if (callback != null) callback.onSuccess(cached);
            return;
        }

        final Context appCtx = context != null ? context.getApplicationContext() : null;
        final String cacheKey = safeTarget + "|" + sourceText;
        new Thread(() -> {
            OkHttpClient client = HttpClientProvider.getClient().newBuilder()
                    .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
                    .build();
            for (String baseEndpoint : ENDPOINTS) {
                String endpoint = baseEndpoint
                        .replace("sl=en", "sl=auto")
                        .replace("tl=id", "tl=" + safeTarget);
                try {
                    FormBody formBody = new FormBody.Builder()
                            .add("q", sourceText)
                            .build();
                    Request request = new Request.Builder()
                            .url(endpoint)
                            .post(formBody)
                            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0")
                            .header("Sec-Fetch-Site", "none")
                            .header("Sec-Fetch-Mode", "no-cors")
                            .header("Accept", "*/*")
                            .build();
                    try (Response response = client.newCall(request).execute()) {
                        if (response.isSuccessful() && response.body() != null) {
                            String respBody = response.body().string();
                            if (respBody != null && respBody.trim().startsWith("[")) {
                                String translated = extractJsonPayload(respBody).trim();
                                if (!translated.isEmpty() && !translated.startsWith("[")) {
                                    TEXT_CACHE.put(cacheKey, translated);
                                    if (appCtx != null) {
                                        try {
                                            File f = getTextCacheFile(appCtx, cacheKey);
                                            if (f.getParentFile() != null && !f.getParentFile().exists()) {
                                                f.getParentFile().mkdirs();
                                            }
                                            writeFile(f, translated);
                                        } catch (Throwable ignored) {}
                                    }
                                    if (callback != null) callback.onSuccess(translated);
                                    return;
                                }
                            }
                        }
                    }
                } catch (Exception ignored) {}
            }
            if (callback != null) callback.onError();
        }).start();
    }

    private static File getTextCacheFile(Context context, String cacheKey) {
        File cacheDir = new File(context.getCacheDir(), "sub_cache");
        return new File(cacheDir, "syn_" + sha1(cacheKey) + ".txt");
    }

    static String extractJsonPayload(String jsonStr) {
        if (jsonStr == null || jsonStr.trim().isEmpty()) return "";
        String trimmed = jsonStr.trim();
        if (trimmed.startsWith("[")) {
            try {
                JSONArray arr = new JSONArray(trimmed);
                StringBuilder sb = new StringBuilder();
                if (arr.length() > 0 && arr.get(0) instanceof JSONArray) {
                    JSONArray inner = arr.getJSONArray(0);
                    for (int i = 0; i < inner.length(); i++) {
                        Object obj = inner.get(i);
                        if (obj instanceof JSONArray) {
                            JSONArray item = (JSONArray) obj;
                            if (item.length() > 0) sb.append(item.optString(0, ""));
                        } else if (obj instanceof String && i == 0) {
                            // Format clients5 sl=auto: [["<terjemahan>", "ja"]]
                            sb.append((String) obj);
                        }
                    }
                } else {
                    for (int i = 0; i < arr.length(); i++) {
                        sb.append(arr.optString(i, ""));
                    }
                }
                return sb.toString();
            } catch (Exception ignored) {}
        }
        return jsonStr;
    }

    private static String serializeCues(List<SubtitleCue> cues) {
        JSONArray arr = new JSONArray();
        for (SubtitleCue c : cues) {
            JSONObject obj = new JSONObject();
            try {
                obj.put("s", c.startMs);
                obj.put("e", c.endMs);
                obj.put("t", c.text);
                arr.put(obj);
            } catch (Exception ignored) {}
        }
        return arr.toString();
    }

    private static List<SubtitleCue> deserializeCues(String json) {
        List<SubtitleCue> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                list.add(new SubtitleCue(obj.getLong("s"), obj.getLong("e"), obj.getString("t")));
            }
        } catch (Exception ignored) {}
        return list;
    }

    private static String sha1(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] bytes = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(text.hashCode());
        }
    }

    private static String readFile(File f) throws Exception {
        try (FileInputStream fis = new FileInputStream(f);
             java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream((int) Math.min(f.length(), 65536))) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = fis.read(buffer)) != -1) {
                bos.write(buffer, 0, read);
            }
            return bos.toString("UTF-8");
        }
    }

    private static void writeFile(File f, String content) throws Exception {
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }
}
