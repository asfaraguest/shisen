# Plan: Fitur "Instant AI Sub Indo" (2-Tahap GTX+ → AI TLC Embedded SmartScene) di Shisen

## Goal Description

Mengimplementasikan opsi terjemahan subtitle **"Instant AI Sub Indo"** di repo **Shisen (`menatap`)** (100% Native Java, tanpa Chaquopy/dependency baru) dengan arsitektur **2-Tahap (*Two-Stage TLC Pipeline*)** dan **prompt *Smart Scene* tertanam (*embedded*)**:

1. **Tahap 1 — Instant GTX+ Draft (`< 1–4 detik`):** Subtitle English sumber dilewatkan terlebih dahulu ke `GtxTranslator` + `SmartLexicon` (`mode = "gtx+"`) agar penonton langsung mendapatkan subtitle Bahasa Indonesia yang layak baca di layar (atau 0 detik jika cache `_gtx_id_v2` sudah tersedia) — menghilangkan jeda layar kosong/loading panjang.
2. **Tahap 2 — AI TLC Selective Refiner (`Embedded Smart Scene`):** Draf GTX+ disandingkan dengan teks sumber English (`N|EN || GTX+`) lalu dilempar ke `AiSubtitleService` dengan *system prompt* **Smart Scene TLC** yang tertanam langsung di kode. AI hanya mengoreksi kalimat, idiom, kata ganti, dan diksi yang terasa aneh/kaku (output selektif `N|teks_final` atau `0|OK` bila sudah alami), memperbarui subtitle secara *live* di layar, lalu menutup dengan `SmartLexicon.sanitizeCuesWithContext(..., "fansub", 3, 15.0)`.

---

## Kontrak & Kepatuhan Arsitektur Shisen (`AGENTS.md`)

- **Pure Native Java:** Seluruh implementasi memakai OkHttp + `org.json` + `GtxTranslator` + `SmartLexicon` yang sudah ada (tanpa dependency eksternal baru, patuh Ponytail Max).
- **Invarian `SubtitleManager` (§3.1 `AGENTS.md`):**
  - Opsi dialog **"Instant AI Sub Indo"** wajib memanggil `subtitleManager.setMode("id", "instant_ai")` sebelum memuat agar state tidak bocor antar opsi.
  - Tidak ada *premature English display* — layar menampilkan loading singkat hingga Tahap 1 GTX+ (Bahasa Indonesia) siap, baru kemudian AI menyempurnakan di latar.
  - Cache AI (`_instant_ai_id_v1`) hanya ditulis bila minimal 1 batch AI benar-benar sukses (jika AI gagal/fallback ke GTX+, cache AI tidak diracuni).
- **Trilingual Support:** String UI opsi & toast disiapkan pada `values`, `values-en`, `values-ja`, dan `values-es`.

---

## Arsitektur Alur Data (`Instant AI Sub Indo`)

```mermaid
flowchart TD
    A["User pilih 'Instant AI Sub Indo'"] --> B["setMode('id', 'instant_ai')"]
    B --> C{"Cek Cache AI<br/>(_instant_ai_id_v1)?"}
    C -- Hit --> Z["Tampilkan AI Cache (0 detik)"]
    C -- Miss --> D["Download Source EN Cues"]
    D --> E["Tahap 1: GtxTranslator.translateAsync<br/>(Cek cache _gtx_id_v2 -> GTX+ + SmartLexicon)"]
    E -- Sukses --> F["setActiveCues(gtxDraft)<br/>Toast: 'Instant AI Sub Indo: GTX+ aktif, AI menyempurnakan...'"]
    E -- Gagal --> G["draftCues = null (AI Direct Fallback)"]
    F --> H{"Cek API Key BYOK<br/>(AiSubtitleService.getKey)?"}
    G --> H
    H -- Kosong --> I["Pertahankan GTX+ (atau DeepTranslateClient jika tersedia)"]
    H -- Ada --> J["Tahap 2: AiSubtitleService TLC Refiner<br/>(Embedded SmartScene Prompt + Batch 60-75 cues)"]
    J --> K["Per batch selesai: Live Update activeCues"]
    K --> L["Final: SmartLexicon.sanitizeCuesWithContext('fansub')"]
    L --> M["Simpan Cache AI (_instant_ai_id_v1)<br/>Toast: '✨ Instant AI Sub Indo selesai disempurnakan!'"]
    J -- Error / 503 / Timeout --> N["Rotasi + Cooldown Model; bila semua gagal<br/>pertahankan GTX+ Draft (Tanpa request GTX ulang!)"]
```

---

## Embedded Prompt SmartScene (TLC Mode)

Prompt berikut ditanam langsung sebagai konstanta `EMBEDDED_SMART_SCENE_TLC_PROMPT_ID` di `AiSubtitleService.java` khusus untuk jalur **"Instant AI Sub Indo"** (ringkas, hemat token input/output ~70%, fokus pada koreksi selektif):

```java
public static final String EMBEDDED_SMART_SCENE_TLC_PROMPT_ID = """
Kamu adalah editor TLC (Translation Checker) fansub anime Indonesia dengan mode SMART SCENE ADAPTIF.
Setiap baris input berformat: N|teks_sumber_english || draf_gtx_indonesia
Draf GTX+ sudah menerjemahkan kata dasar dan kamus anime. Tugasmu:
1. Bandingkan teks English dengan draf GTX+, lalu KOREKSI HANYA baris yang kalimat, idiom, struktur, kata ganti, atau diksinya terasa aneh, kaku, harfiah/calque, atau melenceng dari konteks adegan.
2. Baris yang draf GTX+-nya sudah akurat, alami, dan pas dengan nada adegan JANGAN ditulis ulang (lewati saja). Jika semua baris sudah bagus, balas persis: 0|OK
3. Deteksi adegan secara adaptif (Smart Scene):
   - Adegan Formal / Kerajaan / Bangsawan / Militer / Pelayan ke Tuan: pertahankan bahasa baku, sopan, berwibawa ("saya/Anda", "Yang Mulia", "Paduka", "Hamba", "tidak", "sudah") — DILARANG menyelipkan kata gaul ("nggak", "udah", "kok", "sih", "gue/lo").
   - Adegan Santai / Sekolah / Komedi / Sehari-hari: gunakan bahasa lisan fansub yang luwes ("aku/kamu", "nggak", "udah", "aja", "banget", "kok", "sih"). Di lingkungan sekolah antar teman WAJIB konsisten "aku/kamu" (jangan campur "saya/Anda").
   - Adegan Kasar / Pertarungan / Preman / Musuh: gunakan nada tegas atau agresif wajar ("aku/kau" atau "gue/lo", umpatan wajar).
4. Murni Bahasa Indonesia (ZERO kosakata Melayu seperti "awak", "kerana", "ialah", "sahaja", "tak", "tengok", "pula", "jangan risau", "pelik", "comel").
5. Pertahankan nama orang, honorifik (-san, -kun, -chan, -sama, Senpai, Sensei), gagap ("A-Apa?!"), istilah anime/game (dungeon, guild, party, skill, jutsu), serta token <br> persis pada posisinya.

FORMAT KELUARAN (WAJIB):
- Keluarkan HANYA baris yang diperbaiki dengan format: N|teks_indonesia_final
- Jika semua baris sudah bagus, balas persis: 0|OK
- DILARANG mengulang teks English sumber, tanda ||, atau memberi penjelasan tambahan.""";
```

> **Integrasi Custom Prompt Pengguna:** Jika pengguna menyetel `byok_llm_custom_prompt` sendiri (yang bukan default lama/kosong), prompt kustom ditambahkan di akhir `EMBEDDED_SMART_SCENE_TLC_PROMPT_ID` sebagai bagian `INSTRUKSI TAMBAHAN PENGGUNA (PRIORITAS TINGGI)` (bila panjangnya `<= 320` karakter), sehingga peran *Smart Scene TLC* dan aturan format `N|teks_final` / `0|OK` tetap terjaga.

---

## Proposed Changes

### 1. AI Engine & TLC Refiner (`AiSubtitleService.java`)

#### [MODIFY] [AiSubtitleService.java](file:///home/b-ict/menatap/android/app/src/main/java/id/shisen/app/data/subtitle/AiSubtitleService.java)

1. **Tambah Konstanta Prompt & Cache Key Terpisah:**
   - Tambahkan `EMBEDDED_SMART_SCENE_TLC_PROMPT_ID` dan `buildInstantTlcPrompt(String userCustomPrompt)`.
   - Gunakan suffix cache disk terpisah untuk hasil TLC: `sha1(sourceIdentifier + "_" + effectiveModel + "_instant_ai_id_v1")`.

2. **Tambah Method `refineWithTlcAsync(...)` (atau overload `translateCuesAsync` dengan `List<SubtitleCue> draftCues`):**
   - Signature baru:
     ```java
     public void refineWithTlcAsync(
             Context context,
             String sourceIdentifier,
             List<SubtitleCue> enCues,
             List<SubtitleCue> draftCues,
             String customPrompt,
             String model,
             String apiKey,
             boolean forceRefresh,
             java.util.function.BooleanSupplier isCancelled,
             TranslateCuesCallback callback)
     ```
   - Tambah default method pada `TranslateCuesCallback`:
     ```java
     default void onPartialSuccess(List<SubtitleCue> partialCues, int refinedCount) {}
     ```
     agar setiap selesai 1 batch, subtitle yang sudah disempurnakan langsung terlihat di player tanpa menunggu seluruh episode selesai.

3. **Optimasi Kecepatan TLC (Setara Tatap ~1,5 detik/batch):**
   - **Skip Cue Non-Alfabet:** Regex `[A-Za-z\u00C0-\u024F\u3040-\u30FF\u4E00-\u9FFF]`. Cue seperti `"..."`, `"?!"`, `"♪"` langsung mengambil `draftCues.get(i).text` tanpa dikirim ke LLM.
   - **Format Batch Pasangan & Batch Size 60:**
     - `batchSize = 60` (20 untuk model reasoning seperti `gpt-oss` / `deepseek-r1` / `nemotron`).
     - Konteks 4 baris sebelumnya dikirim ringkas: `- <en> -> <draft_id>`.
     - Baris target dikirim: `N|<en> || <draft_id>`.
   - **Parsing & Deteksi `0|OK`:**
     - Tambah `isTlcNoopOk(String content)` untuk mendeteksi `0|OK` / `OK` / `NONE` sehingga batch yang tidak butuh edit langsung selesai dalam 1 pass tanpa retry.
     - Perkuat `parseIdLines(...)`: bila model mengulang `||` atau prefiks `[ID]` / `DRAFT:` / `->`, bersihkan dan ambil bagian terjemahan paling kanan.
   - **Matikan Hidden Thinking Latency & Pangkas Timeout:**
     - Untuk `Provider.GEMINI` non-reasoning, set `payload.put("reasoning_effort", "none")` dan `temperature = 0.25`. Jika endpoint mengembalikan HTTP 400 terkait `reasoning_effort`, retry sekali tanpa field tersebut.
     - Gunakan `OkHttpClient` khusus TLC dengan `readTimeout(15, TimeUnit.SECONDS)` agar model yang macet/antre cepat berpindah ke cadangan.
   - **Rotasi Model Otomatis + In-Memory Cooldown:**
     - Tambah `private static final ConcurrentHashMap<String, Long> MODEL_COOLDOWN = new ConcurrentHashMap<>();` dan daftar chain model per provider (misal untuk `GEMINI` dahulukan model ringan cepat: `gemini-3.5-flash-lite`, `gemini-flash-lite-latest`, `gemini-3.1-flash-lite`, `gemini-3.5-flash`, `gemini-2.0-flash`, `gemini-3.8-flash`).
     - Bila mendapat `HTTP 429 / 500 / 502 / 503 / 504` atau `SocketTimeoutException`, catat cooldown 180 detik (1800 detik untuk `402/404`) lalu langsung rotasi ke model sehat berikutnya.
   - **Zero Redundant GTX Call & Scene Context Final:**
     - Baris yang tidak dikoreksi oleh AI langsung mempertahankan `draftCues.get(i).text`.
     - Jalankan `SmartLexicon.sanitizeCuesWithContext(mergedAll, "fansub", 3, 15.0)` sebelum menyimpan ke disk cache dan memanggil `callback.onSuccess(...)`.

---

### 2. Orkestrasi 2-Tahap (`SubtitleManager.java`)

#### [MODIFY] [SubtitleManager.java](file:///home/b-ict/menatap/android/app/src/main/java/id/shisen/app/data/subtitle/SubtitleManager.java)

1. **Tambah Jalur `loadInstantAiSubIndoFromTracks(...)` & `loadInstantAiSubIndo(...)`:**
   - Validasi `tracks` dan temukan `sourceEn = SubtitleTrack.findEnglishTrack(tracks)`.
   - Set state eksplisit: `activeLanguage = "id"; activeEngine = "instant_ai"; clearCues();`.
   - Ambil `enCues = fetchCuesFromUrl(sourceEn.url, sourceEn.referer)`.
   - **Cek Cache AI dulu:** Jika cache `_instant_ai_id_v1` ada dan `!forceRefresh`, `AiSubtitleService.refineWithTlcAsync(...)` dapat langsung mengembalikan cache dalam 0 detik tanpa perlu GTX+.
   - **Jika Cache AI Miss → Tahap 1 (`GtxTranslator`):**
     - Jalankan `GtxTranslator.translateAsync(context, sourceUrl, enCues, forceRefresh, ...)`.
     - Saat `onPartialSuccess` atau `onSuccess`:
       - Pastikan `loadId == currentLoadId` dan `"instant_ai".equals(activeEngine)`.
       - `setActiveCues(gtxCues)` langsung memperlihatkan subtitle Indonesia instan di layar!
       - Set `activeLabel = "Instant AI Sub Indo [GTX+ Aktif]"`, panggil `listener.onSubtitleLoaded(activeLabel, activeCues.size())`.
       - Kirim event loading/status ke listener: `"GTX+ aktif · AI menyempurnakan Smart Scene..."`.
     - **Tahap 2 (`AiSubtitleService.refineWithTlcAsync`):**
       - Jika `AiSubtitleService.getKey(context)` terisi: jalankan `refineWithTlcAsync(..., enCues, gtxCues, ...)`.
       - Pada `onPartialSuccess(partialCues, refinedCount)`: perbarui `setActiveCues(partialCues)` secara *live* tanpa mengganggu tampilan video.
       - Pada `onSuccess(finalCues)`: perbarui `setActiveCues(finalCues)`, set `activeLabel = "Instant AI Sub Indo [" + model + "]"`, panggil `listener.onSubtitleLoaded(activeLabel, activeCues.size())`, dan tampilkan notifikasi selesai.
       - Pada `onError(err)`: karena `gtxCues` sudah aktif di layar, pertahankan `gtxCues` (`activeLabel = "Instant AI Sub Indo [GTX+ Fallback]"`) dan kabari user secara non-intrusif (jangan kosongkan subtitle!).
       - Jika `apiKey` kosong: jika `DeepTranslateClient` diinginkan sebagai cadangan opsional atau cukup pertahankan `gtxCues` (sesuai konfigurasi Shisen: pertahankan `gtxCues` agar benar-benar *instant*).

2. **Tambahkan Event Callback Opsional di `SubtitleStateListener`:**
   - Tambah default method `default void onSubtitleStatusToast(String message) {}` pada `SubtitleManager.SubtitleStateListener` untuk memunculkan toast saat AI **mulai menyempurnakan** dan **selesai disempurnakan** (tanpa memaksa implementer lain berubah).

---

### 3. UI Pemutar Video & Pilihan Bahasa (`PlayerActivity.java`, `strings.xml`, `AppSettings.java`)

#### [MODIFY] [PlayerActivity.java](file:///home/b-ict/menatap/android/app/src/main/java/id/shisen/app/ui/player/PlayerActivity.java)

1. **Tambahkan/Ubah Opsi Menu Subtitle (`showSubtitleSelectorDialog`, sekitar baris 2520):**
   - Tambah opsi **`[AI] Instant AI Sub Indo`** (`R.string.player_sub_option_instant_ai`):
     ```java
     boolean isInstantAiSelected = isSubOn && "id".equals(curLang) && "instant_ai".equals(curEngine);
     options.add(getString(R.string.player_sub_option_instant_ai) + (isInstantAiSelected ? activeBadge : ""));
     actions.add(() -> {
         subtitleManager.setSubEnabled(true);
         subtitleManager.setMode("id", "instant_ai");
         if (currentStreamSource != null) {
             subtitleManager.loadInstantAiSubIndoFromTracks(
                     currentStreamSource.subtitles, getSafeAnimeTitle(), getCurrentEpisodeNumberSafe(), false);
         }
     });
     ```
   - Catatan desain: opsi lama `[AI] Bahasa Indonesia (AI Fansub LLM)` dapat diganti langsung menjadi **`[AI] Instant AI Sub Indo`** (rekomendasi Ponytail agar menu tidak duplikat/membingungkan), atau dipertahankan berdampingan bila ingin transisi bertahap.
2. **Dukung Refresh Cache untuk `instant_ai` (baris ~2599):**
   - Saat `"instant_ai".equals(curEngine)`, opsi refresh memanggil `loadInstantAiSubIndoFromTracks(..., true)` (`forceRefresh = true`).
3. **Implementasi Toast di `setupSubtitleManager()`:**
   - Implementasikan `onSubtitleStatusToast(String message)` untuk menampilkan `Toast.makeText(PlayerActivity.this, message, Toast.LENGTH_SHORT).show()` saat GTX+ aktif & AI mulai menyempurnakan, serta saat AI selesai menyempurnakan.

#### [MODIFY] [AppSettings.java](file:///home/b-ict/menatap/android/app/src/main/java/id/shisen/app/util/AppSettings.java) & [SettingsViewController.java](file:///home/b-ict/menatap/android/app/src/main/java/id/shisen/app/ui/home/SettingsViewController.java) *(Opsional jika ingin bisa dijadikan Default Subtitle)*
- Tambahkan `SUB_LANG_INSTANT_AI = "instant_ai"` pada `AppSettings.java`, tangani di `PlayerActivity.loadDefaultSubtitle(...)` (baris 1944) agar memanggil `subtitleManager.loadInstantAiSubIndoFromTracks(...)`, dan tambahkan chip/pilihan **"⚡ Instant AI Sub Indo"** di `SettingsViewController.java`.

#### [MODIFY] [strings.xml](file:///home/b-ict/menatap/android/app/src/main/res/values/strings.xml) *(+ `values-en`, `values-ja`, `values-es`)*
- Tambah resource string:
  - `player_sub_option_instant_ai`: `[AI] Instant AI Sub Indo`
  - `player_sub_toast_instant_ai_start`: `⚡ GTX+ aktif! AI mulai menyempurnakan (Smart Scene)...`
  - `player_sub_toast_instant_ai_done`: `✨ Instant AI Sub Indo selesai disempurnakan!`
  - `player_sub_toast_instant_ai_fallback`: `⚠️ AI terkendala, menampilkan hasil instan GTX+`

---

## Urutan Implementasi yang Disarankan

```text
1. AiSubtitleService.java  -> EMBEDDED_SMART_SCENE_TLC_PROMPT_ID, refineWithTlcAsync,
                              0|OK & selective parseIdLines, reasoning_effort="none",
                              503/timeout rotation + MODEL_COOLDOWN, cache _instant_ai_id_v1
2. SubtitleManager.java    -> loadInstantAiSubIndoFromTracks + orkestrasi GTX+ -> AI TLC +
                              onSubtitleStatusToast + live partial cue updates
3. strings.xml (+ en/ja/es)-> label "Instant AI Sub Indo" & toast notifications
4. PlayerActivity.java     -> opsi menu "[AI] Instant AI Sub Indo", refresh handler, toast hook
5. (Opsional) AppSettings  -> jadikan pilihan default subtitle saat memutar episode baru
6. Unit Tests & Build      -> tambah test TLC + verifikasi compile & assembleRelease
```

---

## Verification Plan

### Automated Tests (`menatap/android`)
Tambahkan unit test di `android/app/src/test/java/id/shisen/app/data/subtitle/AiSubtitleServiceTest.java`:
1. `testEmbeddedSmartScenePromptContainsAllSceneRules()`: memastikan `EMBEDDED_SMART_SCENE_TLC_PROMPT_ID` memuat aturan formal/kerajaan, santai/sekolah, kasar/musuh, zero Melayu, dan format `0|OK` / `N|teks_indonesia_final`.
2. `testBuildInstantTlcPromptMergesShortCustomPrompt()`: memastikan prompt kustom pendek tetap mempertahankan aturan *Smart Scene* tertanam.
3. `testParseIdLinesHandlesTlcEchoAndPrefixes()`: memastikan output seperti `1|How are you? || Kamu gimana?`, `2|[ID] Baik.`, `3|DRAFT: Ayo!` ter-parse bersih, dan `isTlcNoopOk("0|OK")` bernilai `true`.
4. `testModelCooldownSkipsFailingModelOnNextCall()`: memastikan cooldown memindahkan model `503`/timeout ke urutan belakang.

Jalankan verifikasi kompilasi dan unit test Android:
```bash
cd /home/b-ict/menatap/android && ./gradlew testDebugUnitTest compileDebugJavaWithJavac
```

### Manual Verification (Device / Emulator)
1. Setel API key BYOK (misal Google Gemini / Groq) di Pengaturan Shisen, lalu putar anime dengan subtitle sumber English.
2. Buka pemilih subtitle di `PlayerActivity`, pilih **`[AI] Instant AI Sub Indo`**:
   - Verifikasi subtitle Bahasa Indonesia (GTX+) muncul cepat (< 4 detik) diikuti toast `"⚡ GTX+ aktif! AI mulai menyempurnakan (Smart Scene)..."`.
   - Verifikasi dialog formal (kerajaan/militer) tetap menggunakan *"saya/Anda" / "Yang Mulia"* tanpa kata gaul, sedangkan dialog santai/sekolah tetap luwes (*"aku/kamu", "nggak", "udah"*).
   - Verifikasi toast `"✨ Instant AI Sub Indo selesai disempurnakan!"` muncul di akhir dan putar ulang episode memuat hasil cache instan (0 detik).
3. Uji dengan API key invalid / mode offline saat Tahap 2: verifikasi subtitle GTX+ tetap tampil di layar tanpa crash dan tanpa blank screen.
