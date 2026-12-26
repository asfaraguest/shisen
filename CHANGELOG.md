# Changelog

Semua perubahan pada Menatap didokumentasikan di berkas ini mengikuti kaidah [Semantic Versioning 2.0.0](https://semver.org/).

## [1.5.13] - 2026-12-27

### Diperbaiki
- **HUD Portrait ExoPlayer & Penempatan Tombol Skip OP/ED (`PlayerActivity.java`, `activity_player.xml`, `custom_exo_control_view.xml`):**
  - Menyesuaikan margin bawah kontrol tengah (`56dp` pada portrait non-TV), tinggi & padding *bottom bar* ringkas (`exo_bottom_controls_row` / `exo_progress`), serta memicu ulang `requestApplyInsets` dan `showController()` saat kembali ke mode portrait agar HUD tidak terpotong atau tertahan.
  - Menaikkan posisi & elevasi (`26dp`) tombol **Skip OP/ED** (`btn_skip_op_ed`, `minHeight="44dp"`) di atas *bottom bar* ExoPlayer agar tidak bertumpuk dengan kontrol pemutar di mode portrait maupun lanskap.

## [1.5.12] - 2026-12-26

### Diperbaiki
- **Poles Pill Detail (`DetailActivity.java`, `layout/activity_detail.xml`, `layout-land/activity_detail.xml`, `tv/res/layout/activity_detail.xml`):**
  - Menyempurnakan padding dan jarak antar-pill pada halaman Detail agar lebih rapi dan proporsional.
- **Fallback Thumbnail & Judul Romaji (`AniListClient.java`, `MenatapDatabase.java`, `ImageLoader.java`, `AnimeAdapter.java`, `PosterHorizontalAdapter.java`, `MainActivity.java`):**
  - Memperbaiki fallback pemuatan thumbnail serta konsistensi tampilan judul Romaji pada katalog, kartu, dan riwayat lokal.
- **Subtitle TV Tanpa HUD (`PlayerActivity.java`):**
  - Memastikan subtitle pada pemutar Android TV tetap terlihat jelas meskipun HUD kontrol pemutaran disembunyikan.

## [1.5.11] - 2026-12-26

### Diperbaiki
- **Jarak Pill Detail & Floating Pagination Bar (`DetailActivity.java`, `MainActivity.java`, `mobile/DeviceNav.java`, `tv/DeviceNav.java`, `layout/activity_detail.xml`, `layout-land/activity_detail.xml`, `tv/res/layout/activity_detail.xml`, `layout/activity_main.xml`):**
  - Merapikan jarak antar-pill tag dan meta pada halaman Detail agar tidak saling bertumpuk/berdempetan saat membungkus baris.
  - Memusatkan *floating pagination bar* di layar utama serta memastikan bar dan tombol navigasinya tidak terpotong di tepi layar maupun bertabrakan dengan elemen di sekitarnya.

## [1.5.10] - 2026-12-26

### Diperbaiki
- **Perbaikan Tombol Terpotong & Pill Tag Menumpuk di Halaman Detail (`MotionHelper.java`, `DetailActivity.java`, `layout/activity_detail.xml`, `layout-land/activity_detail.xml`, `tv/res/layout/activity_detail.xml`):**
  - Menghapus `.withLayer()` pada `MotionHelper.runStaggeredReveal()`, memperkecil pergeseran vertikal (`10dp` Liquid Glass / `8dp` standar), menunda animasi hingga view terpasang dan ter-layout (`view.post`), serta menambahkan pembersihan state otomatis (`resetRevealState`) saat animasi selesai/dibatalkan agar tombol dan elemen tidak pernah tersangkut atau terpotong.
  - Menganimasikan baris tombol aksi (`layout_detail_actions`) sebagai satu kesatuan di `DetailActivity` sehingga tombol utama (**Tonton**) dan **Favorit** muncul sejajar.
  - Menetapkan `chipSpacingVertical="8dp"` pada `chipgroup_detail_meta` & `chipgroup_detail_genres` beserta `layout_marginTop="8dp"` agar pill tag tidak saling menumpuk saat membungkus ke baris baru, membatasi `clipChildren="false"` / `clipToPadding="false"` secara terarah pada wadah konten/hero/aksi, serta menyamakan tinggi tombol pada Dual Action Row (`baselineAligned="false"`, `gravity="center_vertical"`, `layout_height="match_parent"` + `minHeight="44dp"`).

## [1.5.9] - 2026-12-26

### Diperbaiki & Dipoles
- **Audit & Poles Menyeluruh UI/UX Apple HIG pada Layar Utama, Detail, Pemutar, dan Kartu (`MainActivity.java`, `DetailActivity.java`, `PlayerActivity.java`, `SettingsViewController.java`, `mobile/DeviceNav.java`, `tv/DeviceNav.java`, 22 layout & `tv/dimens.xml`):**
  - Menerapkan pola tombol anti-terpotong (`wrap_content`, `minHeight` `40–44dp`, `insetTop/Bottom="0dp"`, `maxLines`, `ellipsize="end"`, `textAllCaps="false"`) pada seluruh tombol CTA `DetailActivity` (Mobile Portrait, Landscape, & TV), banner hero (`item_netflix_hero.xml`), tombol aksi pemutar video (`btn_skip_op_ed`, `layout_safety_unlock`, 6 tombol aksi portrait, tombol sort), dan tab rentang episode / chip sub-filter agar tidak pernah terpotong pada layar sempit `320–360dp`, skala font `1.3x–1.5x`, maupun lokalisasi `id`/`en`/`ja`/`es`.
  - Memperbaiki tata letak `item_netflix_hero.xml` menggunakan `RelativeLayout` terjangkar (`layout_hero_foreground`) agar poster latar tidak pernah membesar mengikuti tinggi intrinsik bitmap di dalam `RecyclerView`, sementara konten hero tetap tertambat rapi di bawah dan meluas aman pada skala font besar tanpa bertabrakan dengan chip peringkat atas.
  - Menyempurnakan responsivitas header & navigasi: `layoutAuroraTop` dan `layoutBottomNavRow` dinamis (`WRAP_CONTENT` + `minHeight`), adaptasi header portrait ringkas (`<400dp` tombol cari ikon-only, `<350dp` menyembunyikan kanji dekoratif), jarak aman pagination terhadap FAB (`72dp`) dengan batas lebar tombol dinamis, grid bahasa `2×2` (`minHeight="44dp"`) lengkap dengan pemetaan fokus D-Pad TV (`btnLangJa`), pelebaran rail Android TV (`180dp` → `212dp`) dan overscan TV (`24dp` H / `16dp` V), serta inset cutout/navigasi lanskap pada kontrol bawah ExoPlayer (`42–44dp`) dan `btn_skip_op_ed`.
- **Audit & Poles Seluruh 14 Dialog & Helper Batas Jendela (`SystemUiHelper.java`, `DownloadSelectionDialog.java`, `SettingsDialog.java`, `SurpriseCardDialog.java`, 14 `dialog_*.xml`):**
  - Menambahkan penguncian tinggi dialog dinamis berbasis `OnGlobalLayoutListener` (dibersihkan saat detach tanpa menimpa listener dismiss), penyesuaian lebar layar kompak (`0.94f` untuk `<=360dp`) dan overscan TV (`0.84f`, maks `560dp`), serta normalisasi tombol `AlertDialog` standar (`minHeight=44dp`, `insetTop/Bottom=0`, `maxLines=2`).
  - Merombak seluruh dialog (`dialog_ai_subtitle_settings`, `dialog_settings`, `dialog_subtitle_sync`, `dialog_catalog_filter`, `dialog_toku_filter`, `dialog_batch_download`, `dialog_genre_selector`, `dialog_downloads`, `dialog_setting_option_picker`, `dialog_player_quick_settings`, `dialog_anime_theme_selector`, `dialog_app_update`, `dialog_app_download`) ke struktur header/footer tertambat dengan area tengah bergulir (`layout_weight="1"`), tombol tutup terstandar `44dp×44dp` (`@drawable/ic_close`), baris tombol aksi fleksibel (`8dp` gap), dan pengalihan `DownloadSelectionDialog` ke `setupCustomDialogBounds()` agar tema kaca tetap jernih tanpa latar ganda.
  - Menyempurnakan `SurpriseCardDialog` dengan dukungan inset status bar/cutout/TV overscan serta penskalaan panggung kartu & kipas cardistry proporsional pada layar lanskap pendek (`360dp`), serta menjaga penuh alur **In-App Update** (`dialog_app_update.xml`, `dialog_app_download.xml`, `AppUpdateManager`), seluruh 10 tema visual, dan motion Apple Liquid Glass.

## [1.5.8] - 2026-12-26

### Diperbarui & Dipoles
- **Penyetelan Tempo & Kurva Pegas Apple Liquid Glass (`MotionHelper.java`, `mobile/DeviceNav.java`, `tv/DeviceNav.java`, `TvFocusHelper.java`, `MainActivity.java`):**
  - Memperbarui rumus pegas teredam `createSpringInterpolator()` agar berangkat dari diam (`v0 = 0`) bergaya SwiftUI `.spring` dengan kurva lebih kental dan ekor mendarat lembut (`LIQUID_SPRING (5.2, 4.9)`, `LIQUID_DROPLET (5.1, 6.2)`, `LIQUID_PRESS_OUT (0.28, 0.88, 0.36, 1.0)`, `LIQUID_SETTLE (0.28, 0.84, 0.32, 1.0)`, serta kurva kilau `LIQUID_SHEEN (0.25, 0.10, 0.25, 1.0)`).
  - Memperlambat seluruh durasi interaksi khusus tema **Liquid Glass** agar terasa berbobot dan elegan: tekan/lepas lensa kaca (`170ms`/`500ms`/`420ms`), sapuan kilau spekular `playGlassSheen` (`580ms`/`680ms`), morph tetesan cair Bottom Dock & Mode Switcher (`520ms`, transisi dock `420ms`, pop ikon & badge `480ms`), Folded Menu (`520ms` stagger `32ms`/`380ms`, tutup `300ms`, FAB `460ms`/`380ms`), panel Dialog (`500ms`), pergantian konten (`460ms`), kotak pencarian (`420ms`), transisi `DetailActivity` (`540ms`/`420ms`, stagger `45ms`/`480ms`), fokus D-Pad Android TV (`380ms`/`280ms`), serta ekspansi rail TV (`320ms`).
  - Seluruh penyetelan tetap digerbang ketat oleh `MotionHelper.isLiquidGlassMotionActive()` (`isLiquidGlassTheme && !isReducedMotion`) sehingga 9 tema lainnya, mode Reduced Motion, dan navigasi D-Pad TV tetap 100% tidak berubah.

## [1.5.7] - 2026-12-26

### Diperbarui & Dipoles
- **Motion & Poles Visual Apple Liquid Glass (`MotionHelper.java`, `AnimeThemeManager.java`, `TvFocusHelper.java`, `SystemUiHelper.java`, `MainActivity.java`, `DetailActivity.java`, `mobile/DeviceNav.java`, `tv/DeviceNav.java`, `AnimeAdapter.java`, `EpisodeAdapter.java`, `SettingsViewController.java`, `SettingsDialog.java`):**
  - Menambahkan lapisan motion ala Apple Liquid Glass 60/120fps berbasis Java murni (`.withLayer()`, kurva pegas teredam `LIQUID_SPRING` / `LIQUID_DROPLET` / `LIQUID_PRESS_OUT` / `LIQUID_SETTLE`, sapuan kilau spekular `ViewOverlay` bebas leak tanpa bitmap/alokasi per-frame, morph tetesan cair pada Bottom Dock & Mode Switcher, kemunculan elastis pada Folded Menu, Dialog, Pencarian, dan `DetailActivity`, serta efek lensa kaca fokus D-Pad Android TV) yang digerbang ketat oleh `AnimeThemeManager.isLiquidGlassTheme()` dan `!MotionHelper.isReducedMotion()` sehingga 9 tema lainnya tetap identik dengan `v1.5.6`.
  - Memoles tampilan visual tema **Liquid Glass** dengan lapisan kaca 3-lapis spekular (`buildLiquidGlassLayer`), cabang khusus tombol frosted, ikon, rail samping Mobile/TV, fokus D-Pad TV, indikator dock Editorial, kontras teks/ikon aktif (`0xFFF0FAFF` / `0xFFCFE6F7` / `0xFFDCEEFB`), garis spekular header, keterbacaan panel dialog, kartu tema, serta menghilangkan kebocoran bayangan elevasi pada elemen kaca transparan di Mobile & Android TV.

## [1.5.6] - 2026-12-26

### Diperbaiki
- **Tampilan & Tombol Dialog In-App Update (`dialog_app_update.xml`, `dialog_app_download.xml`, `SystemUiHelper.java`, `AppUpdateManager.java`, `layout_settings_view.xml`, `dialog_settings.xml`):**
  - Mengganti `android:maxHeight` yang tidak efektif pada `NestedScrollView` (`@+id/sv_update_notes`) dengan `layout_weight="1"`, `minHeight="64dp"`, dan scrollbar vertikal agar catatan rilis panjang dapat digulir rapi sementara tombol aksi (**Nanti** & **Perbarui Sekarang**) tetap tertambat dan selalu terlihat.
  - Menerapkan batas tinggi dialog secara universal di `SystemUiHelper.setupDialogBounds()` pada semua orientasi layar dan Android TV (`85%` tinggi layar di TV, `88%` di Mobile) dengan penjaga `dialog.isShowing()`.
  - Mengubah tombol aksi dialog pembaruan (`btn_update_later`, `btn_update_now`), tombol batal unduhan (`btn_cancel_download`), serta tombol **Cek Update** di Pengaturan dari tinggi tetap ke `wrap_content` + `minHeight` (`44dp`/`48dp`), `insetTop/Bottom="0dp"`, `maxLines="2"`, dan `layout_weight="1"` pada `btn_update_now` agar teks tidak terpotong di layar sempit, skala font besar, maupun lokalisasi panjang.
  - Mengaktifkan fokus D-Pad Android TV pada panel gulir catatan rilis (`sv_update_notes`) serta memindahkan `requestFocus` tombol utama (`btn_update_now` / `btn_cancel_download`) ke setelah `dialog.show()` sambil menjaga alur penuh unduh streaming & auto-install APK (`AppUpdateManager` + `FileProvider` + `REQUEST_INSTALL_PACKAGES`).

## [1.5.5] - 2026-12-26

### Diperbaiki & Dioptimalkan
- **Optimasi Performa Loading Download Manager (`DownloadsDialog.java`, `EpisodeDownloadManager.java`, `DownloadStorageHelper.java`):**
  - Memisahkan query daftar unduhan SQLite (`LIST_IO`) dari pemindaian ukuran disk rekursif (`STORAGE_IO`) agar daftar episode tampil instan saat dialog dibuka, sementara ringkasan penyimpanan diperbarui secara terpisah (*coalesced*) hanya saat jumlah/status unduhan selesai berubah.
  - Memindahkan seluruh operasi tulis/baca SQLite status unduhan (`progressPollRunnable`, `onDownloadChanged`, `onDownloadRemoved`, `pauseDownload`, `resumeDownload`, dan `syncAllExistingFromMedia3`) ke `dbExecutor` latar belakang, mengeluarkan sinkronisasi awal Media3 dari blok `synchronized` agar pemutaran offline tidak tertahan, serta menghilangkan invalidasi cache penyimpanan ganda saat *cold start*.
  - Mengoptimalkan `DownloadsDialog.DownloadAdapter` dengan cache warna/drawable di `onCreateViewHolder()`, mengganti `notifyDataSetChanged()` dengan `DiffUtil` + *identical-snapshot skip* (menjaga fokus D-Pad Android TV), memfilter episode offline di memori (`filterRecordsBySlug`), serta meresolve direktori akar penyimpanan sekali per pemanggilan `loadStorageStatsAsync()`.

## [1.5.4] - 2026-12-26

### Diperbaiki
- **Pemutaran Video Offline Penuh & Mode Pesawat (`PlayerActivity.java`, `EpisodeDownloadManager.java`, `DetailActivity.java`):**
  - Menetapkan `provider = "Offline"` secara eksplisit pada `buildOfflineStreamSource()` (termasuk unduhan `archive.org` dengan `audioType = "raw"`) serta meneruskan objek `Download` Media3 langsung ke `startExoPlayback()` agar seluruh jalur pemutaran offline aktif konsisten tanpa lookup ganda.
  - Mengaktifkan `CacheDataSource.FLAG_BLOCK_ON_CACHE` tanpa *upstream* untuk cache Media3, menambahkan jalur langsung `DefaultDataSource.Factory` untuk URI lokal (`file://` dan `content://`), mereset override/batasan video serta menonaktifkan `C.TRACK_TYPE_TEXT` saat offline agar tidak memicu `PlaceholderDataSource`, dan menangani kondisi cache offline hilang saat tidak ada jaringan dengan pesan jelas (Mobile & Android TV).
  - Melewati sintesis header `Origin` untuk sumber `miruro*` pada `EpisodeDownloadManager.buildDownloadHeaders()` (mencegah HTTP 403 saat unduh) serta menambahkan fallback header lintas host (`resolveSavedHeadersForHost`) untuk segmen/playlist HLS.
  - Menggabungkan episode unduhan lokal yang sudah selesai (`mergeCompletedLocalDownloads`) pada seluruh jalur `DetailActivity` (termasuk Mode Tokusatsu dan kondisi 100% offline tanpa cache feed).

## [1.5.3] - 2026-12-26

### Diperbarui
- **Penyetelan Tempo Motion UX Titik Tengah (`MotionHelper.java`, `res/anim/*`, `mobile/DeviceNav.java`):**
  - Melunakkan kurva *deceleration* `FLUID_OUT` / `interpolator_fluid_out.xml` ke `(0.12, 0.85, 0.25, 1.0)` dan menyetel `SPRING_RELEASE` ke `OvershootInterpolator(1.1f)` agar transisi terasa lebih mengalir namun tetap responsif.
  - Menyelaraskan durasi dan jarak gerak ke titik tengah antara `v1.5.0` dan `v1.5.2` (transisi *shared-element* `380ms` / *fade* `300ms`, *content switch* `11dp`/`260ms`, *staggered reveal* `13dp`/`30ms`/`280ms`, *card fall-in* `8%`/`260ms`, dialog `260ms`/`190ms`, pemutar video `280ms`/`240ms`, dan *dock morph* `260ms` / pantulan ikon `230ms`) sambil mempertahankan seluruh optimasi `v1.5.2` (`.withLayer()`, `TransitionSet` paralel, `isReducedMotion`, dan keamanan fokus D-Pad TV).

## [1.5.2] - 2026-12-26

### Diperbarui
- **Optimasi Motion UX 60/120fps (`MotionHelper.java`, `res/anim/*`, `DetailActivity.java`, `MainActivity.java`, `mobile/DeviceNav.java`):**
  - Menambahkan kurva *fluid* (`FLUID_OUT` / `FLUID_IN` & `interpolator_fluid_out.xml` / `interpolator_fluid_in.xml`), menyetel ulang `SPRING_RELEASE` (`OvershootInterpolator(0.85f)`), serta mengaktifkan akselerasi lapisan GPU (`.withLayer()`) pada transisi konten, *badge pulse*, *press-scale*, *staggered reveal*, dan pantulan ikon dok bawah.
  - Menambahkan transisi paralel jendela & *shared-element* `DetailActivity` (`MotionHelper.configureDetailWindowTransitions`) serta mengganti `AutoTransition` sekuensial dok bawah dengan `TransitionSet` paralel (`ORDERING_TOGETHER`, `ChangeBounds` + `Fade`) yang tetap menghormati `isReducedMotion`, aman D-Pad TV, dan kompatibel API 24–34.
  - Menghilangkan tabrakan animasi ganda saat perpindahan tab di `MainActivity` antara `animateContentSwitch` dan `rvGrid.scheduleLayoutAnimation()`, serta menyelaraskan kurva & rentang animasi XML dialog, pemutar video, dan kartu grid.

## [1.5.1] - 2026-12-26

### Ditambahkan
- **Opsi On/Off Transisi Motion (`AppSettings.java`, `MotionHelper.java`, `MainActivity.java`, `SettingsViewController.java`, `SettingsDialog.java`):**
  - Menambahkan sakelar **Transisi Motion** (`motion_transitions_enabled`, default aktif) di tab Pengaturan (`layout_settings_view.xml`) dan dialog Pengaturan (`dialog_settings.xml`) yang bertema dinamis serta aman fokus D-Pad untuk Mobile dan Android TV, lengkap dengan string multibahasa (`id`/`en`/`ja`/`es`).
  - Menghubungkan `MotionHelper.isReducedMotion(Context)` ke preferensi pengguna `AppSettings.isMotionTransitionsEnabled()`, mengecek status *reduced motion* secara dinamis pada `attachPressScale()`, serta memperbarui animasi grid `MainActivity.applyMotionPreference()` seketika saat sakelar diubah.

## [1.5.0] - 2026-12-26

### Ditambahkan
- **Sistem Motion UX & Micro-Interaction Terpusat (`MotionHelper.java`, `res/anim/*`, `styles.xml`, `SystemUiHelper.java`):**
  - Menambahkan fondasi `MotionHelper` dengan kurva *emphasized decelerate/accelerate* & *spring release*, deteksi *Reduced Motion* sistem (`ValueAnimator.areAnimatorsEnabled()` + `ANIMATOR_DURATION_SCALE`), serta kompatibilitas transisi API 24–34 (`overrideActivityTransition` pada API 34+ dan fallback `overridePendingTransition` pada API 24–33).
  - Menambahkan transisi *shared-element* poster menuju `DetailActivity` dengan `supportPostponeEnterTransition()` + *pre-draw* & fallback timeout 220ms, tombol kembali `supportFinishAfterTransition()`, serta *staggered reveal* konten detail.
  - Menambahkan transisi masuk/keluar pemutar video (`PlayerActivity`, `DetailActivity`, `DownloadsDialog`), animasi dialog global (`Shisen.Dialog.Animation`), transisi pergantian konten tab & *grid stagger* (`MainActivity`), transisi dok navigasi bawah & *micro-bounce* ikon aktif (`mobile/DeviceNav`), serta konsolidasi *press-scale* kartu yang aman bagi fokus D-Pad Android TV (`TvFocusHelper` tidak tersentuh di TV).

## [1.4.5] - 2026-12-26

### Diperbaiki & Dipoles
- **Audit & Poles Menyeluruh 10 Tema Visual (`AnimeThemeManager.java`, `DetailActivity.java`, `SettingsDialog.java`, `AnimeAdapter.java`, `EpisodeAdapter.java`, `TvFocusHelper.java`):**
  - Memperbaiki kontras chip filter terpilih agar tidak tertimpa `remapDialogChildren`, mempertahankan warna merah danger pada tombol reset/hapus, menyelaraskan teks *on-accent* untuk MangaInk, serta mencegah override Mobile SAO membocori helper `*ForTheme(String)`.
  - Menghapus kebocoran warna biru/navy statis pada kartu setelan, scrim backdrop/hero, tombol frosted, rail samping landscape/TV, fokus TV, dan kanvas root TV; melengkapi cabang tema **Sakura** dan dukungan `wrapFocusRipple` untuk navigasi D-Pad di seluruh tema.
  - Menyelaraskan scrim lanskap, `tvRomaji`, dan garis pemisah vertikal (`view_detail_vertical_seam`) di `DetailActivity`, merapikan swatch/chip skala `dp` di `SettingsDialog`, serta memulihkan frame kartu bertema saat kehilangan fokus di `TvFocusHelper`.
- **Poles Tata Letak Mobile & Android TV (`MainActivity.java`, `mobile/DeviceNav.java`, `tv/DeviceNav.java`, layout XML):**
  - Menyinkronkan status `selected` chip filter, mengganti tombol tutup dialog filter ke `ImageButton` terpusat yang aman fokus D-Pad, serta menyelaraskan warna aksi kontekstual (merah danger untuk hapus riwayat, aksen tema untuk filter/reset).
  - Menghilangkan kapsul ganda pada kotak pencarian Android TV (`layout_search_input_box`), menata tema rail samping/divider/logo TV, serta mendaftarkan `btn_clear_search` & `btn_toku_filter` pada skala fokus TV satu kali di `tv/DeviceNav.init()`.

## [1.4.4] - 2026-12-26

### Diperbaiki
- **Penyelarasan Warna Tema Dinamis Switcher Mode Anime/Tokusatsu (`AnimeThemeManager.java`, `mobile/DeviceNav.java`, `tv/DeviceNav.java`):**
  - Menghapus latar pill aktif yang tertinggal pada segmen nonaktif (`setBackground(null)`) dan menambahkan latar track kontainer `createModeSwitcherTrackDrawable` tanpa ripple serta perpaduan aksen aktif pada semua 10 tema di Mobile Portrait/Landscape.
  - Menyelaraskan kontras teks aktif/nonaktif untuk tema Aero & Liquid Glass serta seluruh tema aktif lainnya.
  - Memanggil `applyTheme()` saat inisialisasi `tv/DeviceNav` dan menyinkronkan status `selected`, tint ikon rail, serta warna/ketebalan teks `tv_menu_mode_switch` di Android TV dengan keamanan fokus D-Pad.

## [1.4.3] - 2026-12-26

### Diperbaiki
- **UI Filter & Item Filter Tokusatsu (`MainActivity.java`, `TokuplayClient.java`, `activity_main.xml`):**
  - Menghapus deretan pill sub-filter di Mode Tokusatsu sehingga tab Katalog hanya menampilkan tombol **Filter...** (`btn_toku_filter`) dan tombol **Reset** (`btn_clear_history_all`, muncul hanya saat filter aktif) dengan dukungan fokus D-Pad Android TV serta perbaikan warna teks tombol Filter di TV.
  - Menghapus entri `"Ongoing"` yang keliru pada daftar kategori **Franchise** di `TokuplayClient` (status `ONGOING`/`FINISHED` ditangani penuh oleh bagian **Status**) serta menambahkan fallback aman ke `"Semua"` pada dialog filter katalog Tokusatsu.

## [1.4.2] - 2026-12-26

### Diperbarui
- **Katalog Filter & Klasifikasi Tokusatsu (`TokuplayClient.java`, `MainActivity.java`, `dialog_toku_filter.xml`):**
  - Mengklasifikasikan format tayang Tokusatsu secara akurat (`TV`, `MOVIE`, `SPECIAL` termasuk `TAG Lainnya` & `V-Cinema`) serta status rilis (`RELEASING`/`ONGOING` vs `FINISHED`/`Tamat`) dari feed Tokuplay.
  - Menambahkan indeks katalog penuh paralel dengan cache (`getFullCatalog` / `getCatalogFiltered`) untuk kombinasi filter multi-kriteria (**Franchise**, **Tipe**, **Status**) dan peningkatan akurasi pencarian lokal berperingkat relevansi (fallback ke Blogger `?q=`).
  - Mengganti deretan chip panjang di tab Katalog Tokusatsu dengan UI **Katalog Filter** yang ringkas (bar kontekstual + 3 chip selektor & dialog `dialog_toku_filter.xml` yang aman untuk navigasi D-Pad TV, lengkap dengan string trilingual `id`/`en`/`ja`).

## [1.4.1] - 2026-12-25

### Diperbarui
- **Penyelarasan Tema Mode Switcher (`mobile/DeviceNav.java`, `tv/DeviceNav.java`):**
  - Menyelaraskan warna container `layout_mode_switcher` (Mobile Portrait), `btn_mode_switcher` (Mobile Landscape), dan teks `tv_menu_mode_switch` (Android TV) dengan aksen/surface tema aktif serta memperbarui tampilan saat tema berubah.
- **Pemisahan Tokusatsu Movie vs TV Series (`TokuplayClient.java`, `MainActivity.java`):**
  - Mengklasifikasikan `Anime.format` secara akurat (`MOVIE` vs `TV`) berdasarkan struktur `episodeList` dan `servers` langsung (beserta fallback kategori).
  - Menambahkan chip filter format trilingual (`Semua` / `TV Series` / `Movie`) pada tab Katalog Mode Tokusatsu yang aman untuk navigasi D-Pad TV.

## [1.4.0] - 2026-12-25

### Ditambahkan & Diperbarui
- **Mode Tokusatsu (`TokuplayClient.java`, `StreamResolver.java`, `AppSettings.java`):**
  - Menambahkan Mode Tokusatsu penuh berbasis `TokuplayClient` (pure Java, dekripsi OpenSSL AES-256-CBC `decryptOpener`, bootstrap dinamis `apktokuplay.blogspot.com`, katalog berpaginasi, filter kategori franchise, pencarian, episode/movie, serta resolusi stream `dash.tokuplay.xyz` & `@storage:` dengan cache in-memory + `FeedCache`).
  - Switcher mode `Anime` / `Tokusatsu` terisolasi pada menu navigasi Mobile Portrait, Mobile Landscape, dan Android TV (aman navigasi D-Pad TV tanpa trap fokus) beserta string trilingual (`id`/`en`/`ja`).
  - Dukungan detail & pemutar Tokusatsu (`DetailActivity.java`, `PlayerActivity.java`) dengan `Referer: https://tokuplay.xyz/`, bypass `AniSkipClient`, dan dukungan softsub / hardsub Sub Indo.
- **Stabilitas & Sleep Timer (`PlayerActivity.java`):**
  - Mempertahankan perbaikan sleep timer auto-pause, layar mati otomatis saat pause (`updateKeepScreenOn`), serta penutupan task aplikasi secara bersih (`expireSleepTimer`).

## [1.3.7-beta.4] - 2026-12-25

### Ditambahkan & Diperbarui
- **Integrasi Mode Tokusatsu via Tokuplay (`TokuplayClient.java`, `StreamResolver.java`, `AppSettings.java`):**
  - Menggantikan backend Tokusatsu sebelumnya dengan `TokuplayClient` (pure Java, OpenSSL `Salted__` AES-256-CBC `decryptOpener`, bootstrap dinamis `apktokuplay.blogspot.com`, katalog berpaginasi, kategori franchise, pencarian, episode/movie, serta resolusi stream `dash.tokuplay.xyz` & `@storage:` dengan cache in-memory 10 menit + `FeedCache`).
  - Menambahkan `AppSettings.isTokusatsuMode` / `setTokusatsuMode` dan routing `StreamResolver` untuk provider `tokuplay` tanpa menyentuh jalur fallback Anime.
- **UI Switcher & Menu Tokusatsu Terisolasi (`MainActivity.java`, `DeviceNav.java`, `activity_main.xml`):**
  - Menambahkan switcher mode `Anime` / `Tokusatsu` di menu navigasi/sidebar (Mobile Portrait, Mobile Landscape, dan Android TV dengan fokus D-Pad) serta `TokuTab` terisolasi dari `MainTab` Anime beserta filter kategori Tokuplay & string trilingual (`id`/`en`/`ja`).
- **Detail & Pemutar Tokusatsu (`DetailActivity.java`, `PlayerActivity.java`):**
  - Memuat episode Tokuplay langsung dari `TokuplayClient.getEpisodes`, mengatur `Referer: https://tokuplay.xyz/`, serta mem-bypass `AniSkipClient` dan paksaan SmartSub pada stream Sub Indo hardsub (tetap mendukung softsub bila tersedia).

## [1.3.6] - 2026-12-25

### Diperbarui
- **Sleep Timer Auto-Pause, Layar Mati Otomatis & Tutup Aplikasi (`PlayerActivity.java`):**
  - Menghapus `FLAG_KEEP_SCREEN_ON` permanen dari `onCreate()` dan mengikatnya pada status pemutaran aktif (`onIsPlayingChanged`, `onPause`, `onStop`) via `updateKeepScreenOn(boolean)` agar layar otomatis mati sesuai timeout sistem saat video terpause.
  - Menambahkan `expireSleepTimer()` untuk mem-pause video, melepas flag layar, menyimpan progres tontonan, menghentikan/melepas `player`, `mediaSession`, serta `PlaybackService`, lalu menutup task aplikasi Shisen secara bersih dengan `finishAndRemoveTask()`.

## [1.3.5] - 2026-12-17

### Diperbaiki
- **HTTP 403 pada Miruro & Auto-Server (`MiruroClient.java`, `PlayerActivity.java`):**
  - Menambahkan probe child variant `.m3u8` dan segmen pertama pada `probeHlsStream()` untuk mendeteksi blokir CDN lebih awal.
  - Menghapus paksaan header `Referer`/`Origin` `miruro.cx` pada CDN eksternal saat memutar stream.
  - Memicu failover instan saat pemutar menerima `ERROR_CODE_IO_BAD_HTTP_STATUS` (HTTP 403).

## [1.3.4] - 2026-12-17

### Diperbaiki
- **Rendering Video TV 1080p (`PlayerActivity.java`, `tv/res/values/styles.xml`, `tv/res/values/dimens.xml`):**
  - Memulihkan rendering video TV ala v1.2.4 menggunakan `surface_view`, padding wrapper `0dp`, serta `setVideoScalingMode`/`setResizeMode`/`requestLayout` tanpa skip agar video 1080p tidak zoomed/terpotong.
- **Deteksi Cache Episode Miruro (`DetailActivity.java`):**
  - Memperbaiki deteksi cache `epId` Miruro berdasarkan provider atau pemisah `::` agar episode yang tersimpan terbaca akurat.

## [1.3.3] - 2026-12-17

### Diperbaiki
- **Video TV 1080p Zoomed (`ShisenPlayerView`, `tv/res/values/styles.xml`, `activity_player.xml`):**
  - Menggunakan `surface_type="texture_view"` khusus pada flavor Android TV melalui style `ShisenPlayerView` untuk mengatasi masalah video 1080p terpotong/zoomed.
- **Integrasi Server Miruro & Bypass Cache Lama (`StreamResolver.java`, `DetailActivity.java`, `PlayerActivity.java`):**
  - Mengekspos Miruro sebagai server default serta opsi pada pemilih server di TV dan Mobile (`player_server_miruro_item`), dan melewati cache lama non-Miruro pada Tier 1.

## [1.3.2] - 2026-12-17

### Diperbaiki & Disinkronkan
- **Video Overscan / Zoomed di Android TV (`PlayerActivity.java`, `tv/res/values/dimens.xml`):**
  - Menambahkan padding overscan TV (`12dp` horizontal, `8dp` vertikal) pada `flPlayerWrapper`, menyembunyikan serta menonaktifkan fokus `btnExoFullscreen` di TV, dan memastikan `RESIZE_MODE_FIT` sebagai default.
- **Auto-Server 403 & Probe HLS (`MiruroClient.java`, `PlayerActivity.java`):**
  - Menambahkan probe HLS pada `MiruroClient.probeHlsStream()`, normalisasi header HTTP case-insensitive di `MiruroClient` & `PlayerActivity.startExoPlayback()`, serta failover otomatis di TV saat menerima HTTP 403/error.
- **Sinkronisasi Rilis TV Flavor:**
  - Menyelaraskan rilis stabil Android TV (`v1.3.2`) dengan dukungan penuh Miruro.cx dan tautan unduhan resmi.

## [1.3.1] - 2026-12-16

### Diperbaiki
- **AI Instant Subtitle & Terjemahan TLC (`AiSubtitleService.java`, `GtxTranslator.java`, `SmartLexicon.java`):**
  - Memperketat deteksi kebocoran teks English, ambang batas terjemahan GTX, serta retry akhir TLC agar subtitle Indonesia tidak tercampur English.
- **Guard NPE & Race Condition (`StreamResolver.java`, `DetailActivity.java`):**
  - Menambahkan guard NPE pada pemetaan Otakudesu dan memperbaiki race condition saat `hydrateAnime()`.
- **Navigasi D-Pad Android TV (`DetailActivity.java`, `tv/res/layout/activity_detail.xml`):**
  - Memperbaiki fokus dan navigasi D-Pad TV pada tab range episode di layar detail.

## [1.3.0] - 2026-12-16

### Ditambahkan & Ditingkatkan
- **Miruro.cx sebagai Source Utama (`MiruroClient.java`, `StreamResolver.java`, `DetailActivity.java`):**
  - Menambahkan `MiruroClient` dan menjadikan Miruro.cx sebagai sumber Tier 1 di `DetailActivity` & `StreamResolver`, dengan fallback berjenjang ke HiAnime, AniChan, dan Otakudesu.
- **Gabungan Daftar Anime Non-Otakudesu (`MainActivity.java`):**
  - Menggabungkan daftar anime dari sumber non-Otakudesu di halaman utama (`MainActivity`) untuk cakupan katalog yang lebih lengkap.

### Diperbaiki
- **Normalisasi Bahasa Subtitle (`in` → `id`):**
  - Menormalkan kode bahasa subtitle `in` menjadi `id` agar kompatibel konsisten dengan pelacakan dan seleksi subtitle Indonesia.
- **Navigasi D-Pad Android TV (`DetailActivity.java`):**
  - Memperbaiki fokus dan alur navigasi D-pad pada layar detail di Android TV.

## [1.2.13] - 2026-12-13

### Diperbaiki
- **Garis Aksen Sudut Membulat di Layout Editorial (`AnimeThemeManager.java`):**
  - Mengganti garis atas lurus (`topRule`) pada `createBottomDockItemIndicatorDrawable()` dan `createDialogFrostDrawable()` menjadi border aksen membulat (`1.1dp`, alpha `0x80`) saat tema memiliki sudut membulat (`rDp > 2f`), sehingga tidak lagi memotong sudut dialog, selector tema, maupun dock Editorial.
- **Tombol Double Glyph (`values{,-en,-es,-ja}/strings.xml`):**
  - Menghapus prefix glyph Unicode duplikat (`▶ `, `★ `, `+ `, `☕ `) pada `detail_play_ep1`, `detail_resume_format`, `detail_saved`, `detail_favorite`, dan `settings_support_trakteer` karena tombol sudah memiliki ikon vektor/komponen ikon tersendiri.

## [1.2.12] - 2026-12-13

### Diperbaiki
- **True Floating Dock di Mode Compact (`activity_main.xml`, `mobile/DeviceNav.java`, `MainActivity.java`, `AnimeThemeManager.java`):**
  - Memindahkan `layout_bottom_nav` dari `LinearLayout` ke `FrameLayout` root (`layout_gravity="bottom"`) agar grid dan settings menggulir di belakang dock tanpa terpotong.
  - Menonaktifkan intersepsi klik wrapper luar dock di mode Compact, menambah elevasi `10dp`, radius dasar `24dp` bertema + permukaan semi-transparan `0xE6` di seluruh 10 tema, serta menyesuaikan padding/margin bawah agar grid, pagination split, dan folded menu memiliki jarak bersih di atas dock & navigation bar.

## [1.2.11] - 2026-12-13

### Ditambahkan
- **Tema Cute Pink (`THEME_SAKURA` / `Sakura Pink`):**
  - Menambah tema pastel pink & rose-berry (`#FF8FAB` / `#261322` / `#160B14`) dengan sudut bulat manis (15–18dp), teks kontras tinggi (`0xFF2B0918`), kanvas `bg_anime_canvas_sakura.xml`, hero scrim senada, dan dukungan penuh pada pemilih tema Mobile & Android TV.
- **Sleep Timer di Video Player (`PlayerActivity.java`, `strings_sleep_timer.xml`):**
  - Menambah preset **Mati / 15m / 30m / 45m / 60m / Akhir Episode** di dialog Quick Settings player (mendukung D-pad TV & sentuh Mobile), dengan hitung mundur langsung `MM:SS`, jeda otomatis tanpa auto-next saat waktu habis, serta pembersihan handler aman di `onDestroy()`.

## [1.2.10] - 2026-12-13

### Ditambahkan
- **4 Tema Visual Baru (`AnimeThemeManager.java`):**
  - **Frutiger Aero** (`aero`), **Catppuccin TUI** (`catppuccin`), **YoRHa HUD** (`yorha`), dan **Sumi Manga Ink** (`manga_ink`), melengkapi total 9 tema penuh dengan kontras tombol/chip, sudut khas, gel/glass layer, dan hero scrim masing-masing.
- **4 Mode Layout Beranda (`MainActivity.java`, `mobile/DeviceNav.java`, `AppSettings.java`):**
  - **Original**, **Editorial** (masthead & tipografi berjarak), **Compact** (header ramping + *floating dock* penuh tanpa terpotong), dan **Etalase Sorotan / Spotlight Showcase** (menggantikan Swimlane dengan Hero Banner + grid 2 kolom nyaman).

### Diperbaiki
- **Video Player Resume Pasca Pause + Layar Mati (`PlayerActivity.java`):**
  - Melepas `playerView` sebelum `player.release()` di `backgroundStopRunnable`, menginisialisasi ulang player pada `PlaybackDataHolder.getPositionMs()` saat `onResume()`, serta memanggil `player.prepare()` saat `Player.STATE_IDLE`.
- **Subtitle AI Instant (`AiSubtitleService.java`, `SmartLexicon.java`):**
  - Memperketat deteksi cue campuran EN+ID dan frasa identik di `isLikelyUntranslatedEnglish()`, menangani urutan `ID || EN` terbalik di `parseIdLines()`, membersihkan prefix `EN ->`/`=>` & echo `(EN)`, serta menaikkan ambang cache ke `_instant_ai_id_v8`.
- **Kenyamanan & Navigasi Android TV (`tv/DeviceNav.java`, `DetailActivity.java`, `AnimeAdapter.java`, `tv/res/layout/*`):**
  - Menambah focus ring (`ensureTvFocusRing`) di semua 9 tema pada tombol Detail, Hero, Player, dan Settings, mencegah focus trap saat tombol Play nonaktif, memberi `clipChildren="false"` pada grid TV agar focus scale tidak terpotong, dan memperbaiki `DPAD_RIGHT` dari rail kiri ke area Settings.

## [1.2.9] - 2026-12-08

### Ditambahkan
- **Auto-Sync Audio-ke-Subtitle (VAD) untuk Sumber Internet Archive & Raw (`AudioSpeechSyncEngine.java`, `PlayerActivity.java`, `SubtitleManager.java`, `AppSettings.java`, `dialog_subtitle_sync.xml`):**
  - Menyadap PCM audio yang sudah didekode ExoPlayer via `ForwardingAudioSink` tanpa koneksi HTTP tambahan, menghitung korelasi Pearson antara ledakan vokal pita `300–3400 Hz` dan timeline cue subtitle pada jendela geser 90 detik (meredam zona OP/ED AniSkip & mampu mengadaptasi pergeseran jeda CM/*eyecatch*).
  - Menambah dukungan skalasi tempo FPS (`Normal 1.0x`, `25→23.976fps`, `23.976→25fps`), dialog stepper interaktif `±120s`, tombol **Pindai Ulang**, toggle **Auto-Sync**, serta persistensi offset/tempo terisolasi per `(slug, provider)`.
- **Surprise Card (`SurpriseCardDialog.java`, `SurpriseAnimePicker.java`, `MainActivity.java`):**
  - Kartu acak anime dengan animasi 3D *cardistry* serta keragaman pemilihan lintas katalog & riwayat.

### Ditingkatkan & Diperbaiki
- **Pencocokan Berkas Subtitle Multi-Cut & Eksternal (`InternetArchiveClient.java`, `AnimeToshoClient.java`, `KitsunekkoClient.java`, `SubtitleManager.java`):**
  - Menambah `rankSubtitleAffinity()` untuk mengutamakan track subtitle yang cocok dengan potongan video terpilih serta mendukung track referensi Jepang (`ja`) pada penyelarasan *Smart Merge*.
- **Visual & Navigasi Android TV + Mobile Landscape (`tv/DeviceNav.java`, `mobile/DeviceNav.java`, `EpisodeAdapter.java`, `DetailActivity.java`, `tv/res/*`, `layout-land/activity_detail.xml`):**
  - Menghubungkan `btn_surprise_trigger` & `tv_menu_surprise` di rail kiri Android TV beserta tint tema tombol rail, mengganti batas kolom episode D-Pad `5` tetap ke `spanCount` dinamis di `EpisodeAdapter`, menyaring menu duplikat pada popup *Lainnya* di layout docked Mobile (`isTabShownInFoldedMenu`), serta menyempurnakan proporsi dua panel Detail Landscape/TV dan token fokus *glassmorphism*.

## [1.2.8] - 2026-12-07

### Diperbaiki
- **Portrait Video Player & Transisi Fullscreen → Portrait (`PlayerActivity.java`, `activity_player.xml`, `EpisodeAdapter.java`):**
  - Memperbaiki ukuran video & wrapper yang membesar/terpotong setelah kembali dari Fullscreen + mode rasio (`Zoom`/`Fill`/pinch-to-zoom) ke Portrait lewat `resolvePortraitPlayerHeightPx()`, `applyEffectiveResizeMode()` (memaksa `RESIZE_MODE_FIT` saat Portrait), `clipChildren`/`clipToPadding`, dan verifikasi ulang `OnLayoutChangeListener`.
  - Menghapus penguncian `startedInLandscape` dari `isLandscapeLayoutActive()` agar rotasi fisik ke Portrait selalu menampilkan panel Portrait, serta menjaga `setDecorFitsSystemWindows(false)` konsisten untuk mencegah padding status bar ganda.
  - Merapikan overlay Portrait (`updateControllerResponsiveLayout()`, mengaktifkan tombol `-10s`/`+10s`, memposisikan `layout_buffering` saat controller aktif + label `BUFFERING...`, dan skala subtitle Portrait/PiP di `applySubtitleStyle()`).
  - Menyelaraskan panel bawah & lifecycle: batas ekspansi sinopsis (`maxLines = 7`), sinkronisasi daftar episode pasca-enrichment, progres langsung via `updateEpisodeProgress()`, `btnPortraitServer`, `btnPortraitSub` (`SUB_LANG_OFF`), `onResume()`, `onNewIntent()`, dan `showPlayerUnifiedSettingsDialog()`.
- **Navigasi Android TV (`SettingsViewController.java`, `PlayerActivity.java`):**
  - Memperbaiki guard `isPressed()` pada switch `Auto-Skip` dan `Auto-Next` agar toggle via remote D-pad (`DPAD_CENTER`/`ENTER`) merespons normal, serta menyelaraskan dimensi tombol controller TV/Landscape ke XML asli.

### Ditambahkan
- **Toggle Auto-Next Episode (`AppSettings.java`, `layout_settings_view.xml`, `SettingsViewController.java`, `PlayerActivity.java`):**
  - Menambahkan pengaturan `KEY_AUTO_NEXT_EPISODE` (default aktif) di halaman Settings maupun Quick Settings ExoPlayer (4 bahasa: `id`, `en`, `es`, `ja`), dengan fallback menampilkan kontrol player saat video selesai jika dimatikan.

## [1.2.7] - 2026-12-06

### Diperbaiki
- **Instant AI Subtitle Anti-Campur Bahasa Inggris (`SmartLexicon.java`, `GtxTranslator.java`, `AiSubtitleService.java`, `DeepTranslateClient.java`):**
  - Menambahkan detektor bersama `SmartLexicon.isLikelyUntranslatedEnglish()` dan aturan pembersihan interjeksi English kasual (`sanitizeMixedEnglishFillers()`) di `sanitizeFansubId()` dan `sanitizeGtxPlusId()` tanpa mengganggu istilah game/RPG terlindungi.
  - Memperbaiki `GtxTranslator.translateBatch()` dengan retry sub-chunk (`5` cue) pada endpoint cadangan saat tag `<p id="N">` parsial terlewat atau masih English, validasi kualitas cache (`<=35%`), serta bump cache ke `_gtx_id_v5`.
  - Memperketat `EMBEDDED_INSTANT_AI_PROMPT_ID` terhadap *code-switching* English, menandai draf English sebagai `[BELUM DITERJEMAHKAN]`, menolak gema English maupun `0|OK` palsu di `refineWithTlcAsync()`, me-retry sisa cue English + fallback ke `GtxTranslator.translateBatchSync()`, dan bump cache ke `_instant_ai_id_v7`.
  - Memperketat `DeepTranslateClient` (prompt murni Indonesia, tolak batch >50% English, sanitasi `fansub` penuh, dan bump cache `deeptranslate_v2_`).

## [1.2.6] - 2026-12-06

### Diperbaiki
- **Sinkronisasi Layout Fullscreen Landscape Player (`PlayerActivity.java`):**
  - Menyatukan deteksi mode landscape via `isLandscapeLayoutActive()` agar `setupWindowInsets()`, `updateOrientationLayout()`, `ControllerVisibilityListener`, `showTopBar()`, kontrol gesture, dan kunci layar menggunakan sumber kebenaran yang sama.
  - Mencegah `setupWindowInsets()` menimpa tinggi `fl_player_wrapper` kembali ke tinggi portrait (`9:16`) saat `layout_portrait_bottom` berstatus `GONE` akibat desinkronisasi `Configuration.orientation` atau transisi rotasi/PiP.
  - Menambahkan safeguard `OnLayoutChangeListener` pada `layout_player_root`, perbaikan pembacaan `newConfig.orientation` saat keluar dari mode PiP, serta perhitungan lebar portrait berbasis bounds aktual root view (`calculatePortraitPlayerHeight`).

## [1.2.1-beta.1] - 2026-11-29

### Ditingkatkan
- **Pipeline Soft-Sub Anime Movie (`OpenSubtitlesClient.java`, `AnimeToshoClient.java`, `SubtitleManager.java`, `PlayerActivity.java`):**
  - Menambahkan dukungan endpoint Movie pada Cinemeta/Stremio OpenSubtitles (`/catalog/movie/...` & `/subtitles/movie/{imdbId}.json`) dan kueri Movie pada AnimeTosho tanpa mewajibkan pola `SxxExx`, lengkap dengan dukungan track bahasa Inggris (`eng` / `[EN]`).
  - Memastikan Movie yang berformat *hardsub*/tanpa VTT bawaan otomatis mencari soft-sub English/Indonesia untuk opsi `[EN] English (Original)`, `Smart Merge`, dan `Instant AI Sub Indo`.
- **Fallback Tier 4 Internet Archive & Pipeline Subtitle Anime RAW (`InternetArchiveClient.java`, `StreamResolver.java`, `KitsunekkoClient.java`, `SubtitleTrack.java`, `GtxTranslator.java`, `SubtitleManager.java`, `PlayerActivity.java`):**
  - Menambahkan fallback Tier 4 berbasis Internet Archive (`archive.org`, *guest-only* direct MP4) agar anime klasik seperti *Tekken Chinmi* (20 episode) yang kosong di aggregator modern tetap bisa diputar.
  - Mengekstrak otomatis file `.srt`/`.ass`/`.vtt` di dalam paket `.rar`/`.zip` sisi server via Archive.org View Archive (`/download/{id}/{archive}/`, termasuk `1988-chinmi__tv sub jp.rar` `[JA]`), terintegrasi dengan `KitsunekkoClient` (EN/JP + `.zip`), serta dukungan terjemahan multi-bahasa `GtxTranslator` (`sl=ja`/`auto` → `id`) & AI Stage 2 untuk seri RAW.
- **Dynamic Resolution Selector & Mirror Otakudesu (`StreamSource.java`, `OtakudesuScraper.java`, `PlayerActivity.java`, `strings.xml`):**
  - Membaca track video nyata yang didukung perangkat (`isTrackSupported && height > 0`) dan mirror `qualityUrls` Otakudesu (`1080p`/`720p`/`480p`/`360p`), serta menampilkan status jujur (`%dp (Tunggal dari Server)`) pada stream HLS satu varian agar bebas pilihan resolusi palsu (*placebo*).

### Diperbaiki
- **AniChan Session & Decrypt Keys (`AniChanClient.java`):** Memperbarui kunci rotasi `X-Wk`/`activeO`/`activeB`, memperbaiki format header `Cookie`, dan menambahkan 1x retry `refreshSession()` saat menerima `HTTP 401`.

## [1.2.0] - 2026-11-26

Rilis **Stable `v1.2.0`** (konsolidasi siklus `v1.1.2-beta.1` – `v1.1.2-beta.4`).

### Ditingkatkan
- **Mobile Landscape TV-Layout Parity:** Sidebar kiri *collapsed* (`60dp`) dengan pager vertikal tanpa ikon pada mode landscape Mobile, detail panel dua-kolom dengan cover kiri penuh atas + backdrop horizontal ala Shisen-TV, serta penguncian orientasi `PlayerActivity` (`startedInLandscape`).
- **Instant AI Sub Indo 2-Tahap & SmartScene Detector (`_gtx_id_v4` / `_instant_ai_id_v6`):** Ekstraksi istilah aman pre-GTX, pembersihan gaya mesin kaku, tanda hubung klitik serapan (`Party-mu`, `Cooldown-ku`), dan prompt terintegrasi `EMBEDDED_INSTANT_AI_PROMPT_ID` dengan 6 register konteks adegan otomatis + Custom Prompt aditif opsional.
- **Informasi Jadwal Rilis & Pengaturan Terpadu:** Tab resmi `MainTab.PENGATURAN`, pemilih tema kartu opsi modern, default bahasa subtitle (`id`/`en`/`off`), dan jadwal tayang WIB multi-bahasa di beranda & detail anime.

### Diperbaiki
- **Floating Menu Portrait Mobile:** Isolasi `deviceNav` saat rotasi Landscape → Portrait, penyamaan dimensi pill menu portrait dengan `v1.1.1`, dan pivot animasi `OnPreDrawListener`.
- **Stabilitas Stream, Navigasi TV & Kepatuhan Play Protect:** Pencegahan *race condition* `streamLoadSeq`, perluasan failover HTTP/koneksi/timeout di `onPlayerError`, fokus Back Android TV di tab Pengaturan/jadwal/detail, penghapusan `REQUEST_INSTALL_PACKAGES`/`VIBRATE` TV/reflection `Socket.impl`, serta APK Signature Scheme v3.

## [1.1.2-beta.4] - 2026-11-26

### Ditingkatkan
- **Mobile Landscape TV-Layout Parity (`src/mobile/res/layout-land/activity_main.xml`, `src/mobile/.../DeviceNav.java`, `VerticalTextView.java`, `VerticalPagerScrollView.java`, `MainActivity.java`, `DetailActivity.java`, `PlayerActivity.java`, `AnimeThemeManager.java`, `layout-land/activity_detail.xml`, `dimens.xml`)**:
  - Menghadirkan *sidebar* kiri *collapsed* (`60dp`) di mode landscape Mobile (logo ikon + search ikon → pager vertikal satu-menu-penuh per halaman **tanpa ikon** berteks miring vertikal `-90°` → divider → ikon Pengaturan), serta area kanan ala Shisen-TV (pagination inline di header, tanpa floating FAB/folded menu), tetap bergaya visual Shisen Mobile SAO dan tanpa menyentuh Android TV.
  - Menampilkan cover anime penuh di panel kiri atas (`~55%` tinggi, lebar `280dp`) dengan blok metadata/tombol/sinopsis *compact* di bawahnya tanpa overlap gambar, serta backdrop & scrim horizontal (`LEFT_RIGHT`) identik dengan Shisen-TV + info jadwal rilis (`tv_detail_schedule`).
  - Mengunci `PlayerActivity` saat dibuka dari orientasi landscape (`startedInLandscape`) agar tidak memunculkan Portrait Video Player Mode dan tombol Back langsung kembali ke Detail landscape.
- **Instant AI Sub Indo 2-Tahap — Safe Term Guard, Embedded Prompt Alami & Custom Prompt Aditif (`AiSubtitleService.java`, `SubtitleManager.java`, `SmartLexicon.java`, `GtxTranslator.java`, `SettingsViewController.java`, `SettingsDialog.java`, `PlayerActivity.java`, `strings.xml`)**:
  - **Stage 1 (Instant GTX+ Safe Masking & Clean Lexicon):** Ekstraksi kandidat istilah lokal instan (`extractCandidateTerms`, tanpa jeda Stage 0 jaringan), masking aman konservatif (`compileSafeGtxMaskPattern` untuk nama game/UI & skill unik saja agar tata bahasa tetap utuh, cache `_gtx_id_v4`), disambiguasi pre-GTX 100% English murni, pembersihan regex destruktif (`aku melihat` / `bertahanlah` / `sangat banyak` / kapitalisasi `Anda` tengah kalimat), serta tanda hubung klitik serapan (`Party-mu`, `Cooldown-ku`).
  - **Stage 2 (Embedded Master Prompt Universal + SmartScene Detector Bawaan):** Memakai `EMBEDDED_INSTANT_AI_PROMPT_ID` lintas-model (`[ROLE]`, `[NATURAL INDONESIAN DIALOGUE & SMART SCENE DETECTOR]`, `[ANIME & RPG TERMINOLOGY]`, `[EXAMPLES]`, `[OUTPUT FORMAT]`) dengan 6 register kontekstual otomatis (*Kerajaan/Militer*, *Asimetris Guru/Senpai–Murid*, *Sekolah/Teman*, *Pertarungan*, *Monolog*, *Game UI/Lirik*), menulis ulang **seluruh** baris secara alami (bukan *skip* `0|OK`), batch ramping paralel (`40`/`50` baris, `25s` timeout, fallback per-baris ke draf GTX+), glosarium lokal, Custom Prompt aditif opsional, serta cache `_instant_ai_id_v6`.

### Diperbaiki
- **Floating Menu Portrait Mobile (`MainActivity.java`, `layout/activity_main.xml`, `src/mobile/.../DeviceNav.java`)**:
  - Memutus referensi `deviceNav = null` sebelum `initViews()` pada `rebindOrientationLayout()` agar objek `DeviceNav` Landscape lama tidak merusak view floating menu Portrait baru saat beralih orientasi Landscape → Portrait (`scrollSidebarMenu != null` guard).
  - Menyamakan ukuran kontainer dan tiap pill item floating menu Portrait dengan rilis stabil `v1.1.1` (`230dp` / `match_parent`), menyinkronkan `applyTheme()` pada `DeviceNav.init()`, serta memakai `OnPreDrawListener` agar `pivotX`/`pivotY` diset setelah layout terukur.
- **Stabilitas Stream & Navigasi TV (`PlayerActivity.java`, `src/tv/.../DeviceNav.java`)**:
  - Menambahkan `streamLoadSeq` di `PlayerActivity.playEpisodeWithServer` untuk mencegah *race condition* callback stream/subtitle lama saat berpindah episode/server dengan cepat.
  - Memperluas auto-failover `onPlayerError` untuk status HTTP/koneksi/timeout (`ERROR_CODE_IO_BAD_HTTP_STATUS`, `ERROR_CODE_IO_NETWORK_CONNECTION_FAILED`, `ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT`).
  - Memperbaiki `DeviceNav.getActiveRailItem()` (Android TV) agar tombol Back dari tab Pengaturan memfokuskan kembali item Pengaturan di *side rail*, bukan beranda Musim Ini.

## [1.1.2-beta.3] - 2026-11-22

### Diperbaiki
- **Kepatuhan Keamanan & Mitigasi Google Play Protect (`AndroidManifest.xml`, `src/tv/AndroidManifest.xml`, `AppUpdateManager.java`, `MainActivity.java`, `DesyncSocketWrapper.java`, `build.gradle`)**:
  - Menghapus izin `REQUEST_INSTALL_PACKAGES` serta alur *in-app APK downloader & PackageInstaller* (`ACTION_MANAGE_UNKNOWN_APP_SOURCES` / `application/vnd.android.package-archive`) yang memicu heuristik *dropper* Play Protect pada APK sideloaded; tombol pembaruan kini mengarahkan ke halaman rilis GitHub / browser sistem.
  - Menghapus izin `VIBRATE` pada varian Android TV (`src/tv/AndroidManifest.xml`).
  - Menghapus reflection field internal `Socket.impl` pada `DesyncSocketWrapper` dan mengaktifkan APK Signature Scheme v3 (`enableV3Signing true`) di `build.gradle`.

## [1.1.2-beta.2] - 2026-11-22

### Ditingkatkan
- **Informasi Jadwal Rilis (`AnimeAdapter.java`, `DetailActivity.java`, `activity_detail.xml`)**:
  - Menampilkan jadwal rilis episode berikutnya pada anime card Beranda Musim Ini (`Minggu, 23:00 WIB · TV`) dan Hero Banner atas (`Ep 7/12 · Minggu, 23:00 WIB`), menggantikan label musim statis yang berulang.
  - Menambahkan baris informasi jadwal rilis kontekstual berwarna emas di halaman Detail Anime (`📅 Jadwal Rilis: Ep 8 tayang Minggu, 23:00 WIB`).
  - Mendukung deteksi waktu cerdas (`Hari Ini, 23:00 WIB` / `Besok, 23:00 WIB`) dan terjemahan otomatis dalam 4 bahasa (Indonesia, English, Japanese, Spanish) dengan konversi waktu Asia/Jakarta (WIB).

### Diperbaiki
- **Navigasi D-Pad Android TV (`MainActivity.java`, `DetailActivity.java`, `SettingsDialog.java`)**:
  - Memperbaiki fokus awal grid di `MainActivity.focusFirstGridItem()` agar melompati header seksi (`VIEW_TYPE_HEADER`) pada tab Sedang Tayang sehingga `DPAD_RIGHT` dari side rail langsung mendarat di kartu anime pertama.
  - Menjadikan chip model AI Subtitle (`SettingsDialog.populateModelChips`) `focusable` dengan scale feedback D-Pad pada Android TV.
  - Memindahkan fokus otomatis dari tombol Tonton yang dinonaktifkan ke tombol Favorit/Kembali pada halaman Detail anime yang belum tayang.

## [1.1.2-beta.1] - 2026-11-21

### Ditingkatkan
- **Dedicated Settings View (`MainActivity.java`, `SettingsViewController.java`, `layout_settings_view.xml`, `DeviceNav.java`)**:
  - Mengubah antarmuka Pengaturan (Settings) dari modal dialog popup (`AlertDialog`) menjadi tab resmi `MainTab.PENGATURAN` yang terintegrasi penuh di dalam `MainActivity`.
  - Pada Mobile: Menu folded FAB dock meng-highlight Pengaturan sebagai tab aktif, header badge menampilkan "PENGATURAN", dan tombol Back kembali ke Beranda (Musim Ini).
  - Pada Android TV: Side rail meng-highlight Pengaturan, `DPAD_RIGHT` masuk ke baris pengaturan di panel kanan, dan `DPAD_LEFT` kembali ke menu sidebar remote TV secara mulus.
- **Theme Option Selector Picker (`SettingsViewController.java`, `item_setting_option.xml`)**:
  - Merombak pemilihan tema tampilan dari radio button kaku menjadi kartu baris opsi taktil dengan dialog pemilih bersih (*color swatches + checkmark*), tanpa radio button.
- **Default Subtitle Language Option (`AppSettings.java`, `PlayerActivity.java`, `SettingsViewController.java`)**:
  - Menambahkan opsi konfigurasi bahasa subtitle utama (`id` / `en` / `off`) yang otomatis diterapkan oleh pemutar video `PlayerActivity` saat memulai episode.

## [1.1.1] - 2026-11-20

### Ditingkatkan
- **Glass Premium Shisen-TV UI (`dimens.xml`, `activity_main.xml`, `activity_detail.xml`, drawables)**:
  - Perombakan antarmuka visual edisi Android TV dengan estetika Frosted Glassmorphism berbasis hardware-accelerated vectors & gradient shapes tanpa runtime blur yang membebani GPU TV.
  - Floating Glass Side Rail dengan glass capsules, active tab accent illumination, dan transisi halus.
  - Top Shelf Glass Bar dengan badge frosted glass, tombol paginasi kaca taktil, dan container pencarian yang terintegrasi.
  - Two-Panel Cinematic Detail Screen dengan floating glass poster, luminous glass seam divider, dan kartu sinopsis transparan.
- **Luminous D-Pad Focus Engine (`TvFocusHelper.java`, `DeviceNav.java`)**:
  - Elevasi 3D dinamis 18dp, luminous accent border 3dp, dan skala zoom 1.06x dengan DecelerateInterpolator untuk navigasi remote D-Pad yang responsif dan bebas hambatan.
- **Dukungan Trakteer di Pengaturan (`SettingsDialog.java`, `dialog_settings.xml`)**:
  - Menambahkan tombol donasi "☕ Dukung Pengembang di Trakteer" di dalam dialog Pengaturan untuk varian Mobile dan Android TV (terintegrasi dengan fokus remote TV).

## [1.1.1-beta.6] - 2026-11-17

### Ditingkatkan
- **Header Utama SAO Aincrad HUD (`MainActivity.java`, `AnimeThemeManager.java`, `activity_main.xml`)**:
  - Desain ulang header utama Shisen Mobile dengan frame taktis bergaya Sword Art Online: *top hairline* + aksen blok kiri di bawah status bar, siku **L-bracket** kiri & kanan, **SAO slanted HP/Sync gauge strip** berujung miring 45° dengan sekat segmen dan *telemetry diamond pip*, serta emblem pedang silang (`ic_sword_cross`).
  - Badge kategori aktif, tombol cari, dan terminal input pencarian memakai geometri *chamfered* 45° yang dinamis mengikuti seluruh preset tema aktif (`Shinkai`, `Aincrad`, `Sakura`, `Cyber`, `Ghibli`) serta selaras dengan `topInset` status bar/notch.
- **Estetika SAO S1 Aincrad Night-Clean (Mobile)**:
  - Geometri `0dp` tegas, latar *gray night honeycomb* beraksen tema aktif, garis aksen vertikal + corner bracket `L` pada *hero banner* dan kartu anime (`applySaoCardAccentFrame`), serta gradasi vertikal halus pada halaman Detail Anime.
  - Varian Android TV (`shisen-tv`) tetap terisolasi dengan layout 10-foot UI & fokus D-Pad original.

### Diperbaiki
- **Tombol Play/Pause ExoPlayer (`AnimeThemeManager.java`)**:
  - Menghilangkan border kotak persegi pada tombol play/pause center ExoPlayer di varian Mobile SAO agar tampilan kontrol pemutar video lebih bersih, tanpa mengubah fokus D-Pad pada `shisen-tv`.

## [1.1.1-beta.3] - 2026-11-14

### Diperbaiki
- **Perbaikan Sistem Subtitle End-to-End (`SubtitleParser.java`, `GtxTranslator.java`, `SubtitleMergeEngine.java`, `AnimeToshoClient.java`, `DeepTranslateClient.java`, `AiSubtitleService.java`, `SubtitleManager.java`, `PlayerActivity.java`)**:
  - Mencegah tampilan teks English prematur saat batch GTX gagal dan mengosongkan fallback `English (Cadangan)` dengan status bahasa yang konsisten (`en/raw`), serta memperbaiki hilangnya baris baru (`\n`) akibat `Html.fromHtml()` di Android pada `SubtitleParser` dan `GtxTranslator`.
  - Memperketat filter vector drawing ASS majemuk (`{\an8\p1}`), mengamankan parsing VTT/SRT yang mengandung teks `"-->"`, dan memperluas batas scan mundur `getCurrentText()` sesuai durasi cue agar lirik/sign panjang >15 detik tidak terpotong.
  - Memperbaiki `estimateOptimalOffset()` dengan sampling merata di sepanjang episode agar tidak terjebak karaoke OP, serta menambahkan query fallback nomor episode non-`SxxExx` di `AnimeToshoClient`.
  - Menghapus fallback GTX ganda di `DeepTranslateClient` dan dead network fetch `forcedId` di `SubtitleManager`, menambahkan sinyal pembatalan job `loadId` ke translator AI (`DeepTranslateClient`, `AiSubtitleService`), serta menyinkronkan status `Sub Off`, opsi Refresh, dan filter track bahasa lain di `PlayerActivity`.
- **Perbaikan Navigasi D-Pad Android TV End-to-End (`MainActivity.java`, `DeviceNav.java`, `SettingsDialog.java`, `dialog_genre_selector.xml`, `DetailActivity.java`, `RelatedAnimeAdapter.java`, `PlayerActivity.java`)**:
  - Menetapkan fokus D-Pad awal ke konten grid/banner saat cold-start, fallback fokus pada `onResume`, menjaga fokus chip sub-filter dan pagination agar tetap fokusabel di TV, serta menunda highlight tab Genre hingga genre dipilih dengan fokus awal daftar genre.
  - Memperbaiki handler tombol Back di `DeviceNav` agar fokus kembali ke rail menu TV sebelum keluar aplikasi saat tidak ada view terfokus, serta mengarahkan fokus tombol BYOK AI `SettingsDialog` ke kolom input.
  - Menambahkan fallback fokus di `DetailActivity` (termasuk `rvRelatedSeasons`/`rvRelatedMovies` saat `episodeContainer` kosong) dan jalur `DPAD_LEFT` dari kartu terkait pertama ke tombol aksi detail.
  - Migrasi `PlayerActivity` ke `OnBackPressedCallback`, sinkronisasi visibilitas kontrol TV dengan `layoutTopBar`, menjaga fokus saat `btnPlayerBack`/`btnSkipOpEd` disembunyikan, dan memunculkan kontrol TV saat episode terakhir selesai (`STATE_ENDED`).
- **Highlight Fokus D-Pad & Tombol Frosted Glass Detail (`DetailActivity.java`, `AnimeThemeManager.java`)**:
  - Menambahkan state `state_focused` pada `createFrostedGlassButtonDrawable(...)` dan `createFrostedIconButtonDrawable(...)` melalui helper `buildGlassLayer(...)` dan `wrapFocusRipple(...)` agar tombol aksi memiliki sorotan fokus yang jelas di Android TV.
  - Memperbarui warna ikon tombol kembali (`btnBack`) pada mode TV agar mengikuti aksen tema aktif serta menambahkan `StateListDrawable` fokus pada tab rentang episode.
  - Mempertahankan listener *auto-scroll* `scrollEpisodeRanges` saat `TvFocusHelper.attachFocusScale(...)` dipasang pada tab rentang episode di Android TV.

## [1.1.1-beta.2] - 2026-11-14

### Ditingkatkan
- **Theming Dinamis Berbasis Tema Aktif (`AnimeThemeManager.java`, `MainActivity.java`, `DeviceNav.java`, `SettingsDialog.java`, `TvFocusHelper.java`, Adapter)**:
  - Menyelaraskan seluruh aksen UI utama (ikon, tab/chip aktif, *header aurora*, kotak pencarian, pagination, *hero* & kartu anime, rail TV, dialog pengaturan/filter, serta fokus TV/D-pad) mengikuti tema aktif (`Shinkai`, `Sakura`, `Cyberpunk`, `Ghibli`) secara *real-time* tanpa hardcoded `#38BDF8`.
- **Redesain Hero Cover & Tombol Frosted Glass Halaman Detail (`DetailActivity.java`, `activity_detail.xml`)**:
  - Menampilkan *cover* anime penuh separuh tinggi layar pada mode portrait dengan gradasi vertikal halus ke warna dasar tema aktif, serta gaya tombol aksi semi-transparan *frosted glass* (`Tonton`, `Favorit`, dan tombol kembali) di varian portrait, landscape, dan TV.

### Diperbaiki
- **Safe Mode Dinamis & Blokir Permanen Hentai (`AniListClient.java`, `AppSettings.java`, `MainActivity.java`, `OtakudesuScraper.java`)**:
  - Menyelaraskan status Safe Mode ke kueri GraphQL AniList secara dinamis (`isAdult: false` hanya aktif saat Safe Mode ON; saat OFF, judul dewasa non-Hentai seperti Ecchi tetap tampil), sembari menjaga blokir permanen `Hentai` di seluruh lapisan dan memisahkan kunci `FeedCache` (`_safe1`/`_safe0`).
  - Memastikan cache tab **Musim Ini** menyimpan data mentah sebelum filtering, menambahkan chip **Ecchi** ke pemilih genre saat Safe Mode OFF, serta menghapus false positive filter `"uncensored"` pada judul non-Hentai di `OtakudesuScraper`.
- **Paritas Katalog & Pencarian Dual-Source vs Tatap (`MainActivity.java`, `AniListClient.java`, `HiAnimeClient.java`)**:
  - Pencarian halaman pertama kini menggabungkan hasil **AniList** dan **HiAnime** (*dual-source merge*) dengan deduplikasi judul/slug sebelum filter Safe Mode.
  - Menambahkan fallback `HiAnimeClient.browseByGenre(...)` dan pemetaan alias tag/genre AniList (~20 genre katalog seperti `Isekai`, `Martial Arts`, `Harem`, `Seinen`, `Shounen`) pada tab Genre.
  - Mengecualikan status `NOT_YET_RELEASED` di tab Musim Ini, memperluas cakupan `Masih Tayang` (`ALL` hingga 20 entri + mempertahankan carry-over/seasonless ongoing), memperluas pagination Jadwal hingga 3 halaman, serta menggunakan rentang `startDate` saat filter Katalog Tahun diisi tanpa Musim agar Movie/OVA/ONA/Special tidak terlewat.

## [1.1.1-beta.1] - 2026-11-13

### Baru
- **Debut Perdana Shisen for iOS (`ios/`)**:
  - Aplikasi native Swift & SwiftUI (iOS 16+) dengan tema *Deep Glacial Obsidian* dan GitHub Actions workflow (`.github/workflows/ios-build.yml`) untuk packaging `.ipa`.
  - Integrasi resolusi episode & stream 3-tier (`HiAnimeClient` AES-256-CBC, `AniChanClient` AES-GCM, `OtakudesuClient`, `StreamResolver`), `AVPlayerLayer` dengan kontrol kustom, AniSkip berbasis `idMal`, DoH, serta Smart Merge + AI Subtitle.
- **Katalog Model AI Subtitle & Provider Cerebras (`AiSubtitleService.java`, `SettingsDialog.java`)**:
  - Pembaruan katalog provider & model LLM AI Subtitle (paritas Tatap v2.12.7): penambahan provider **Cerebras** (`csk-`), penggantian Ollama dengan **NVIDIA NIM**, pembaruan model Google AI Studio, Groq Cloud, OpenRouter Free Tier, serta auto-migrasi konfigurasi model lama.

### Diperbaiki
- **Flow Gesture Back ke Beranda (`MainActivity.java`)**:
  - Menekan/melakukan *gesture back* dari menu atau tab mana pun kini mengembalikan pengguna ke tab **Musim Ini** terlebih dahulu sebelum keluar/masuk background, sekaligus menjaga `OnBackPressedCallback` tetap aktif saat dibuka ulang pada Android 12+.
- **Player Media3 & Tampilan Judul (`PlayerActivity.java`, `Anime.java`, Adapter & Layout)**:
  - Mencegah tombol CC Media3 terkunci secara tidak sengaja dan menampilkan judul Romaji dengan subjudul Inggris berukuran lebih kecil pada kartu & detail anime.
- **Sinkronisasi Subtitle Android TV (`SubtitleManager.java`, `SubtitleMergeEngine.java`, `SubtitleParser.java`, `PlayerActivity.java`)**:
  - Memperketat sinkronisasi, snapping timestamp, dan cleanup subtitle saat berpindah episode atau mengganti track.

## [1.1.0] - 2026-11-10

### Rilis Resmi Stable (Mobile & Android TV)
- **Dukungan Penuh Android TV (10-Foot UI & Leanback Banner)**:
  - Antarmuka khusus TV dengan navigasi D-Pad remote intuitif, highlight kontras tinggi, dan sidebar adaptif.
  - Pengaturan buffer streaming stabil (60s min, 300s max) dan adaptasi video 1080p/720p sesuai kemampuan decoder TV.
  - Penanganan jaringan streaming bebas error SSL/connection reset pada Android 9+ TV (Coocaa, Xiaomi TV, Chromecast, dsb).
- **Layout Landscape Teroptimasi untuk Mobile**:
  - Tampilan split 2-panel sinematik pada layar Detail anime saat ponsel dalam orientasi landscape.
  - Perhitungan grid episode adaptif dan proteksi safe display cutout / notch insets.
- **Smart Merge Subtitle & Multi-tier Failover**:
  - Subtitle dwibahasa pintar (Smart Merge ID), fallback VTT resmi, serta terjemahan instan non-English cue.
  - Failover streaming berjenjang otomatis (HiAnime → AniChan → Otakudesu).
- **In-App Update Checker**:
  - Notifikasi otomatis pembaruan versi dengan tombol unduh langsung di dalam dialog aplikasi.

## [1.1.0-beta.34] - 2026-11-09

### Diperbaiki
- **Eliminasi TLS Desync & TCP Reset pada CDN HiAnime Coocaa TV (`DynamicBlockedHosts.java`, `PlayerActivity.java`)**:
  - Menghapus CDN HiAnime (`megacloud`, `megaplay`, `rapid-cloud`, `rabbitstream`) dari daftar `KNOWN_DPI_KEYWORDS` dan `KNOWN_DPI_HOSTS`, serta mendaftarkannya ke `WHITELISTED_HOSTS`. Hal ini mencegah pemotongan paket TLS ClientHello (desync) pada server Cloudflare/Akamai yang menolak fragmentasi TLS dengan `Connection reset by peer` (`ssl=0x861f25a8`).
  - Menghapus `DynamicBlockedHosts.markBlocked(u.getHost())` dari handler error pemutar video `PlayerActivity.java`, menghentikan keracunan dinamis CDN video stream menjadi sasaran desync paksa.

## [1.1.0-beta.33] - 2026-11-09

### Dipulihkan & Diperbaiki
- **Pemulihan Baseline Sukses Jaringan Streaming Coocaa TV (`HttpClientProvider.java`, `DynamicBlockedHosts.java`, `PlayerActivity.java`)**:
  - Mengembalikan `Dynamic DPI-Blocked Host Learner Interceptor` pada `HttpClientProvider.java` persis seperti kondisi sukses 8 November jam 11:57 WIB (`ad48dd6`), sehingga setiap request CDN video yang mengalami `SSLHandshakeException`, `SocketTimeoutException`, atau `ConnectException` langsung otomatis terdaftar ke dynamic blocked set untuk mendapatkan DPI-bypass desync pada koneksi/retry berikutnya.
  - Membersihkan `DynamicBlockedHosts.java` dari whitelist restriktif yang sebelumnya menghalangi host CDN video untuk di-desync.
  - Mengembalikan konfigurasi buffer pemutar video Android TV (`DefaultLoadControl`) ke buffer stabil (`prioritizeTimeOverSizeThresholds: true`, 60s min, 300s max) agar terhindar dari pemutusan throughput segmen video HLS saat terjadi jitter koneksi Wi-Fi TV.

## [1.1.0-beta.32] - 2026-11-09

### Diperbaiki
- **SSL Handshake Aborted & Connection Reset pada Coocaa TV (`PlayerActivity.java`, `DynamicBlockedHosts.java`, `DesyncSocketWrapper.java`)**:
  - Menghapus domain video CDN (`megacloud.tv`, `megaplay.buzz`, `rapid-cloud.co`, `rabbitstream.net`) dari `WHITELISTED_HOSTS` dan mendaftarkannya ke target DPI bypass agar request video yang diblokir oleh ISP terlindungi oleh ClientHello splitting.
  - Memastikan Conscrypt di Android 9+ TV memproses TLS handshake via `ConscryptEngineSocket` dan Java stream wrapper (`DesyncOutputStream`) alih-alih native C file descriptor bypass.
  - Menambahkan auto-marking host yang mengalami connection reset ke daftar DPI-blocked serta **failover berjenjang otomatis** pada `PlayerActivity.onPlayerError` (HiAnime → AniChan → Otakudesu) saat terjadi kegagalan SSL/koneksi tanpa harus crash atau menyuruh user mengulang manual.
- **Tampilan Subtitle Non-English pada Anime Baru (`SubtitleManager.java`)**:
  - Menaikkan timeout unduh VTT di jaringan TV Wi-Fi (`connectTimeout` 10s, `readTimeout` 15s) agar cue sumber tidak putus.
  - Menambahkan graceful fallback ke cue bahasa Inggris asli dengan label cadangan saat translasi background masih berlangsung atau mengalami kendala jaringan TV, mencegah layar video blank tanpa teks sama sekali.

## [1.1.0-beta.31] - 2026-11-09

### Ditambahkan
- **Layout Landscape Teroptimasi untuk Shisen Mobile (`activity_detail.xml`, `MainActivity.java`, `DeviceNav.java`, `DetailActivity.java`)**:
  - Mengimplementasikan antarmuka split 2-panel sinematik pada layar Detail anime saat orientasi landscape (Panel Kiri: Hero backdrop & poster karakter, judul, tombol aksi, sinopsis ringkas; Panel Kanan: Scrollable daftar rentang batch episode, grid episode adaptif, serta rekomendasi season/movie terkait).
  - Menambahkan perhitungan kolom episode adaptif di mode landscape (~4-6 kolom) agar pemanfaatan layar lebar ponsel efisien tanpa memakan ruang vertikal.
  - Menyesuaikan safe display cutout / notch insets di kiri dan kanan layar ponsel secara presisi agar konten detail tidak tertutup lekukan kamera/poni atau navigation bar gesture.
  - Menambahkan dukungan rotasi dinamis in-memory tanpa reload jaringan di `DetailActivity.onConfigurationChanged()` sehingga transisi portrait-landscape berlangsung instan (< 10ms).
  - Membatasi tinggi window dialog di mode landscape mobile via `SystemUiHelper` agar tombol aksi tidak terpotong keluar layar.
  - Membatasi tinggi scrolling menu lipat FAB pada landscape mobile (`DeviceNav.java`) dan memastikan insets FAB terhindar dari tepi layar berponi.

## [1.1.0-beta.30] - 2026-11-09

### Diperbaiki
- **In-App Update & Tombol Unduh Pembaruan Permanen (`AppUpdateManager.java`, `dialog_app_update.xml`, `strings.xml`)**:
  - Mengubah endpoint pemeriksaan rilis dari `/releases/latest` (yang hanya merespons rilis stable dan mengabaikan semua rilis beta) menjadi `https://api.github.com/repos/asfaraguest/shisen/releases?per_page=10` sehingga seluruh rilis beta dapat dideteksi secara akurat oleh perangkat.
  - Mematenkan penemuan URL unduh deterministik resmi berbasis tag rilis agar `downloadUrl` tidak pernah bernilai null dan langsung memicu unduhan streaming in-app tanpa bergantung pada browser eksternal.
  - Memperbarui label tombol dialog menjadi "Unduh Pembaruan" (`Download Update`) serta memastikan tombol selalu tampil aktif dan otomatis terfokus D-Pad pada Android TV.
- **SSL Handshake & Fallback Socket Android 9+ TV (`DesyncSocketWrapper.java`, `DesyncSSLSocketFactory.java`)**:
  - Menambahkan delegasi publik method `getFileDescriptor$()` ke underlying TCP socket agar Conscrypt BoringSSL di Android 9+ TV (Coocaa) dapat mengakses native OS file descriptor tanpa terhalang blacklist hidden API reflection.
  - Membungkus pembentukan socket desync dengan `catch (Throwable)` aman yang otomatis fallback ke native SSL socket standar jika terjadi kendala.
- **Pembersihan Auto-Poisoning & Isolasi DPI Bypass Eksklusif (`DynamicBlockedHosts.java`, `HttpClientProvider.java`)**:
  - Menghapus interceptor learner yang secara agresif menandai host normal sebagai DPI-blocked saat terjadi timeout sesaat pada koneksi Wi-Fi TV.
  - Menambahkan whitelist permanen (Google API/Translate, AniList, AniSkip, HiAnime, MegaCloud, AnimeTosho, OpenSubtitles) agar terisolasi dari desync, menjamin DPI bypass TLS ClientHello splitting berjalan eksklusif hanya untuk domain yang diblokir ISP Indonesia.
- **Header & Timeout Translasi Subtitle Non-English (`GtxTranslator.java`)**:
  - Menambahkan header `Sec-Fetch-Site: none` dan `Accept: */*` pada request Google Translate untuk mencegah error HTTP 403 Forbidden.
  - Menaikkan timeout koneksi (10s) dan baca (15s) agar batch penerjemahan subtitle Bahasa Indonesia untuk anime baru tidak putus di jaringan Wi-Fi TV.

## [1.1.0-beta.29] - 2026-11-09

### Diperbaiki
- **Highlight Fokus & Penanda Opsi Terpilih pada Dialog Subtitle dan Setting Player TV (`SystemUiHelper.java`, `sel_dialog_item.xml`)**:
  - Mengaktifkan kembali `drawSelectorOnTop(true)` dengan mengganti fill solid selector menjadi translucent cyan `#2638BDF8` dan stroke border 2.5dp `#38BDF8`, sehingga kotak sorotan fokus D-Pad tampak menyala di lapisan atas tanpa menutupi teks.
  - Memberikan warna teks biru aksen Glacial Cyan `#38BDF8` pada opsi yang bertanda aktif (seperti `[Aktif]`, `[Active]`) agar opsi yang sedang dipilih langsung terlihat jelas.
  - Menghapus background default child item di dalam ListView agar tidak menghalangi rendering visual selector.
  - Mengarahkan seleksi awal D-Pad TV secara otomatis ke posisi opsi yang sedang aktif saat dialog dibuka.

## [1.1.0-beta.28] - 2026-11-09

### Diperbaiki
- **Navigasi D-Pad & Tombol Back pada Dialog Video Player TV (`PlayerKeys.java`, `PlayerActivity.java`, `SystemUiHelper.java`)**:
  - Memperbaiki pencegatan D-Pad di mana tombol remote (Up, Down, Left, Right, OK) dikonsumsi oleh `PlayerKeys.handle` saat dialog subtitle/pengaturan terbuka, yang sebelumnya menyebabkan kursor dialog macet dan video di latar belakang seek/pause.
  - Memperbaiki tombol remote Back agar menutup dialog aktif terlebih dahulu dan tidak langsung keluar dari `PlayerActivity`.
  - Mencegah ExoPlayer controller visibility listener mencuri fokus saat dialog sedang terbuka.
  - Menjadikan tombol tutup dialog (`btn_close_*`) di seluruh dialog (`dialog_settings`, `dialog_ai_subtitle_settings`, `dialog_catalog_filter`, `dialog_genre_selector`, `dialog_app_update`) `focusable="true"` dan `clickable="true"` agar dapat dijangkau oleh remote D-Pad TV.
  - Mengaktifkan fokus dan efek visual TV pada tombol aksi dialog bawah (`BUTTON_POSITIVE`, `BUTTON_NEGATIVE`, `BUTTON_NEUTRAL`) di `SystemUiHelper.ensureDialogContrast`.

## [1.1.0-beta.1] - 2026-11-04

### Ditambahkan
- **Varian Khusus Shisen TV (視線 TV) dengan APK Terpisah (`shisen-tv-release-*.apk`)**:
  - Gradle Product Flavors (`mobile` dan `tv`) di `:app` menghasilkan dua APK signed terpisah: `shisen-release-v1.1.0-beta.1.apk` (Mobile) dan `shisen-tv-release-v1.1.0-beta.1.apk` (Android TV).
  - Integrasi Android TV Leanback (`android.software.leanback`, `android.hardware.touchscreen` false, banner 16:9 `@drawable/banner_tv`, dan launcher intent-filter `LEANBACK_LAUNCHER`).
  - **Left-Side Navigation Rail**: Menu samping kiri bergaya Android TV modern untuk navigasi instan ke Pencarian, Musim Ini, Sedang Tayang, Jadwal, Riwayat, Favorit, Katalog, Genre, dan Pengaturan.
  - **Fluid UI & TV Focus Engine (`TvFocusHelper.java`)**: Animasi pop-up / scale-up 1.05x–1.08x halus saat kartu atau item menu disorot dengan remote D-Pad, dilengkapi efek elevasi dinamis dan border Glacial Cyan glow (`#38BDF8`).
  - **Layout Lanskap 5 Kolom TV**: Tampilan grid anime optimal untuk resolusi TV 1080p/4K dengan descendant focusability halus.
  - **Bebas Floating Button**: Eliminasi FAB menu pop-up dan floating pagination dock di varian TV; tombol pagination (`< Hal X/Y >`) dipindahkan rapi ke bar header atas agar mudah dijangkau via remote kontrol D-Pad.
  - **D-Pad Player Remote Controls (`PlayerKeys.java`)**: Mendukung tombol D-Pad Center/Play/Pause untuk toggle video, D-Pad Left/Right untuk lompat seek 10 detik, dan D-Pad Up untuk akses cepat pemilihan subtitle / server.
  - **Arsitektur Delegasi Navigasi (`DeviceNav.java`)**: Memisahkan kontrol input perangkat antara mobile dan TV tanpa fork `MainActivity` maupun duplikasi logika backend/data.

## [0.1.0-beta.26] - 2026-10-30

### Diperbaiki
- **Isolasi Musim & Split-Cour Ketat pada Pencocokan Episode/Stream (`TitleMatcher.java`, `DetailActivity.java`, `StreamResolver.java`, `HianimesSeClient.java`, `AniListClient.java`, `FeedCache.java`)**:
  - Memperbaiki bug anime Season 2 / Cour 2 (seperti *Chitose Is in the Ramune Bottle 2nd Cour*, *The Angel Next Door Spoils Me Rotten2*, *Mushoku Tensei Season 2 Part 2*, *Blue Lock Season 2*, *Mashle Season 2*, dll.) yang salah memuat daftar episode Season 1.
  - Melengkapi `extractSeasonNumber()` & `extractPartNumber()` untuk mengenali format `2nd Cour` / `Cour 2`, `2nd Stage`, `Second..Eighth Season`, angka Romawi Unicode (`Ⅱ`–`Ⅷ`), istilah sekuel Romaji (`Ni/San no Shou`, `Sono Ni`), serta angka di akhir judul.
  - Mengunci kompatibilitas season & part di level entitas `Anime` (gabungan judul Inggris & Romaji) serta menggunakan pemilihan kandidat berbasis skor tertinggi (`TitleMatcher.pickBestSlug`) di HiAnime, HiAnimes.se, dan Otakudesu.
  - Menambahkan `nextAiringEpisode` pada `RELATIONS_QUERY` AniList agar sekuel *ongoing* yang dibuka dari *Related Seasons* menerapkan batas episode tayang secara akurat.
  - Memperbarui prefix cache daftar episode (`detail_eps_v2_`) untuk membersihkan cache episode musim yang salah.

## [0.1.0-beta.5] - 2026-10-26

### Diperbaiki
- **Lokalisasi Modal Genre & Modal Cross-Filter (`dialog_genre_selector.xml`, `dialog_catalog_filter.xml`)**:
  - Dialog pemilih genre kini mengikuti bahasa aktif: judul dialog, hint pencarian genre, tombol `Hapus Filter`, dan `Tutup` dipindahkan ke string resources.
  - Dialog cross-filter katalog kini mengikuti bahasa aktif untuk seluruh 6 seksi penyaringan: header & deskripsi, judul seksi (Urutan/Tahun/Musim/Bulan/Tipe/Status), chip sortir (Skor Tertinggi, Terbaru, Trending, Favorit), opsi "Semua", nama musim (Musim Semi/Panas/Gugur/Dingin), 12 bulan, format (TV Series, Movie, Special), status tayang (Sedang Tayang, Sudah Tamat), serta tombol `Hapus Filter` / `Terapkan Filter`.
  - String baru ditambahkan lengkap pada ketiga locale (Indonesia, English, 日本語). Nilai netral bahasa (A-Z, angka tahun, OVA/ONA) sengaja dibiarkan hardcoded.

## [0.1.0-beta.4] - 2026-10-26

### Diperbaiki
- **Penyelarasan Hero Banner dengan Grid Kartu Anime (`item_netflix_hero.xml`, `dimens.xml`)**:
  - **Tepi Kiri-Kanan Presisi**: Margin horizontal hero disamakan dengan margin kartu anime (`@dimen/card_margin` = 6dp) sehingga tepi luar hero berada tepat pada garis grid kartu di bawahnya (sebelumnya menjorok 6dp lebih ke dalam dari kolom kartu).
  - **Sudut Seragam**: `hero_corner_radius` disetel 12dp agar identik dengan `card_corner_radius` kartu anime.
  - **Proporsi Lebih Ringkas**: Tinggi hero diturunkan ke `@dimen/hero_banner_height` (170dp) dengan skala isi dirampingkan (judul 19sp, padding konten 14dp, CTA 38dp, chip tren 24dp, scrim 140dp) sehingga seluruh konten termasuk judul dua baris tetap muat tanpa terpotong.
- **Lokalisasi Menyeluruh Dialog Pengaturan Terpadu (`dialog_settings.xml`, `SettingsDialog.java`, `strings.xml`, `values-en/strings.xml`, `values-ja/strings.xml`)**:
  - Seluruh teks yang sebelumnya hardcoded bahasa Indonesia kini mengikuti bahasa aktif: nama & deskripsi 4 kartu tema, label serta hint `API Key / Endpoint URL`, `Model Selector`, deskripsi & hint pemilihan model, `Prompt Fansub`, hint prompt terjemahan, dan blok info sistem (TLS Desync, DoH, Media3 Runtime).
  - Teks dinamis di `SettingsDialog.java` (badge `Aktif:` / `Terdeteksi:`, fallback nama provider, serta toast Safe Mode, Haptic, reset prompt, validasi kunci, simpan, dan hapus kunci AI) kini dipanggil via `getString()` sehingga langsung berubah saat bahasa diganti.
  - 28 string baru ditambahkan lengkap pada ketiga locale (Indonesia, English, 日本語) termasuk judul tema berbahasa Jepang natural (トワイライト新海, サクラ・ブロッサム, サイバー・ネオ東京, ジブリの森).

## [0.1.0-beta.3] - 2026-10-26

### Diperbaiki
- **Penyelesaian Komprehensif Subtitle Gagal Memuat HTTP 403 / 401 Forbidden (`SubtitleManager.java`, `HttpClientProvider.java`, `SubtitleTrack.java`, `HiAnimeClient.java`, `AnimeToshoClient.java`, `OpenSubtitlesClient.java`)**:
  - **Akar Masalah (Hotlinking CDN & Dynamic Domain 403/401)**: Server streaming (Megaplay/Megacloud) mendistribusikan berkas subtitle VTT melalui dynamic CDN terotasi (`*.eclipseharbor.world`, `*.emeralddrift.world`, `*.buzz`, `*.top`, `*.silverhaze.*`, `*.velvet.*`, `*.aurora.*`, dll.) yang menerapkan proteksi Cloudflare anti-hotlinking (`HTTP 403/401 Forbidden`) jika diunduh tanpa header `Referer` dan `Origin` yang tepat.
  - **Injeksi Cerdas Referer/Origin Multi-Domain (`HttpClientProvider.java`)**: Memperluas filter interceptor anti-403 pada OkHttpClient agar otomatis mendeteksi seluruh domain turunan CDN (`.world`, `.buzz`, `.top`, `.xyz`, `.to`, `.cc`, `.site`), path subtitle (`/subtitles/`, `/subtitle`, `/caption`, `/tracks/`), dan ekstensi `.vtt`/`.srt` untuk menyuntikkan `Referer` dan `Origin` yang tepat serta atribut browser modern (`Sec-Fetch-Dest`, `Sec-Fetch-Mode: cors`, `Sec-Fetch-Site: cross-site`, dan `Accept`).
  - **Mekanisme Retry Multi-Candidate Referer & Heuristik Origin (`SubtitleManager.fetchCuesFromUrl`)**: Menyediakan rantai kandidat referer (`preferredReferer`, host URL itu sendiri, `https://megaplay.buzz/`, `https://hianime.to/`, `https://hianime.at/`, `https://hianime.sx/`, `https://hianime.nz/`, `https://zoro.to/`, `https://aniwave.to/`, `https://zokoanime.video/`, `https://kaido.to/`, `https://animixplay.to/`, dan direct) yang dicoba berurutan secara otomatis apabila server CDN memberikan respons 403 atau 401.
  - **Pemberian Referer pada Sumber Eksternal (`AnimeToshoClient.java`, `OpenSubtitlesClient.java`)**: Menambahkan header `Referer: https://animetosho.net/` dan `Referer: https://opensubtitles.org/` pada pengunduhan berkas subtitle fansub.
  - **Resilient Fallback Tanpa Pemblokiran Pipeline**: Kegagalan pada pengunduhan cue sumber bahasa Inggris tidak lagi menghentikan fatal seluruh pipeline dengan pesan error 403, melainkan tetap melanjutkan pencarian fansub Indonesia langsung di AnimeTosho (Tier 1) dan OpenSubtitles (Tier 2).

## [0.1.0-beta.2] - 2026-10-25
  - **Kueri Spesifik Musim Sebelumnya (`PREV`)**: Mengubah arsitektur pemanggilan sub-filter "Musim Sebelumnya" dari yang sebelumnya hanya memfilter array kueri global `status: RELEASING` (yang 95%-nya berisi anime musim berjalan sehingga hanya menyisakan 1-2 judul) menjadi kueri langsung `season: prev.season, seasonYear: prev.year, sort: POPULARITY_DESC`.
  - **Penyajian 35 Anime Penuh & Paginasi Bersih**: Pengguna kini disuguhkan 35 anime terpopuler musim sebelumnya per halaman secara penuh (seperti *Mushoku Tensei Season 3*, *Bleach TYBW*, *The Exiled Heavy Knight*, dll.) dengan badge status yang tepat (*Ongoing* untuk anime berlanjut dan *Tamat* untuk anime yang telah selesai).
  - **Kueri Multi-Node 3-Jalur pada Tampilan Semua (`ALL`)**: Mengoptimalkan tampilan default "Semua (3 Jalur)" menggunakan kueri multi-node GraphQL (`cur`, `prev`, `longMedia`) dalam 1 HTTP request sehingga ketiga section terisi lengkap, seimbang, dan bebas dari kebocoran antar-musim.

### Ditambahkan
- **Penyeragaman Lokalisasi Hero CTA & Tags Dinamis (`item_netflix_hero.xml`, `AnimeAdapter.java`, `strings.xml`)**:
  - Menghubungkan seluruh elemen Hero Card di Beranda (`TREN HARI INI` / `TRENDING TODAY` / `本日のトレンド`, `▶ Putar Sekarang` / `▶ Watch Now` / `▶ 今すぐ再生`, `ℹ Info Detail` / `ℹ Details` / `ℹ 詳細情報`, dan jumlah episode) dengan string resources dinamis multi-bahasa.
  - Memberikan ID resmi `tv_hero_trending_tag` pada label tren teratas dan memperbarui method `bindHero()` agar bereaksi seketika terhadap perubahan bahasa aktif.
- **Penyeragaman Lokalisasi Status Episode & Badge Kartu Anime (`AnimeAdapter.java`)**:
  - Mengganti teks status hardcoded bahasa Indonesia (`"Belum Tayang"`, `"Ongoing"`, `"Tamat"`, `"SERIAL PANJANG"`, `"Terakhir diputar: Ep X"`) dengan helper method `getLocalizedBadge()` dan `getLocalizedHeroEps()`.
  - Seluruh badge kartu anime (status penayangan, format serial, progres riwayat tontonan) kini secara otomatis mengikuti preferensi bahasa aktif pengguna (Bahasa Indonesia, English, dan 日本語).
- **Perbaikan Kontras Warna Tinggi WCAG AAA pada Tombol & Chip Pengaturan (`dialog_settings.xml`, `SettingsDialog.java`)**:
  - Memperbaiki kontras chip selektor bahasa aktif (`btn_lang_id`, `btn_lang_en`, `btn_lang_ja`): teks disetel hitam pekat `#080C14` di atas latar belakang sian glasial terang (`@color/accent_glacial`), mengeliminasi bug teks cyan di atas cyan yang tidak terbaca.
  - Memperbaiki tombol aksi simpan AI (`btn_settings_save_ai`): menggunakan teks hitam tebal `#080C14` di atas latar sian glasial.
  - Memperbaiki tombol hapus kunci (`btn_settings_clear_ai`) dan cek pembaruan (`btn_settings_check_update`): menggunakan latar elevated frosted `#161F38` dengan stroke kontras `#233252` dan teks putih cerah `#F1F5F9`.
  - Membersihkan duplikasi penutup tag XML pada tombol periksa pembaruan di `dialog_settings.xml`.
- **Dukungan Multi-Endpoint Update Checker & Fallback Repositori GitHub (`AppUpdateManager.java`)**:
  - Menerapkan rantai endpoint pembaruan terpadu: mencoba repositori utama `asfaraguest/shisen`, dan secara otomatis fallback ke `asfaraguest/menatap` jika endpoint pertama belum tersedia.
  - Memperbarui User-Agent ke `Shisen-Android` dan menyelaraskan seluruh dialog perizinan paket serta notifikasi toast dengan identitas resmi **Shisen**.
- **Sistem Trilingual & Language Switcher di Pengaturan Terpadu (`LocaleHelper.java`, `SettingsDialog.java`, `strings.xml`)**:
  - **Bahasa Indonesia Bersih Sebagai Default**: Menghilangkan istilah dan karakter kanji/kana Jepang yang sebelumnya terpasang di antarmuka default. Pengguna kini disuguhkan antarmuka Bahasa Indonesia yang bersih, alami, dan mudah dipahami.
  - **Selector 3 Bahasa (Trilingual)**: Menyediakan selektor bahasa interaktif di dalam modal Pengaturan Terpadu dengan pilihan:
    1. 🇮🇩 **Bahasa Indonesia** (Default aktif)
    2. 🇬🇧 **English** (Antarmuka bahasa Inggris penuh)
    3. 🇯🇵 **日本語** (Antarmuka bahasa Jepang bagi pengguna yang menginginkannya)
  - **Lokalisasi Menyeluruh**: Seluruh label navigasi melayang, lencana kategori, sub-filter jalur airing, jadwal hari (Senin-Minggu), indikator paginasi, aksi kontekstual, halaman detail anime, kontrol pemutar video, dan dialog pengaturan kini dilokalisasikan secara otomatis via `values/strings.xml`, `values-en/strings.xml`, dan `values-ja/strings.xml`.
  - **Penerapan Seamless & Persisten**: Preferensi bahasa disimpan di `SharedPreferences` (`tatap_player_prefs`) dan langsung diperbarui via `LocaleHelper` tanpa perlu me-restart perangkat.
  - **Nama Resmi Aplikasi**: Tetap konsisten mengusung nama resmi **Shisen (視線)**.
- **Harmonisasi Tampilan Floating Page Navigation Senada Floating Menu Button (`activity_main.xml`, `bg_floating_pagination.xml`)**:
  - **Proporsi & Penjajaran Sejajar (Horizontal Alignment)**: Menyelaraskan tinggi bilah navigasi paginasi melayang menjadi **48dp** dengan margin bawah **20dp** dan elevasi **18dp**, sehingga sejajar horizontal secara presisi dan senada dengan floating action button menu (`fab_menu_trigger`, tinggi 54dp, margin bawah 20dp, elevasi 18dp).
  - **Palet Obsidian Frosted Glass Senada**: Mengubah latar belakang `bg_floating_pagination` menggunakan obsidian glass `#E60F1726` dengan stroke sian glasial `1.5dp #8038BDF8` (identik dengan visual `bg_fab_trigger`).
  - **Ergonomi & Haptic Feedback**: Tombol `‹ Sebelumnya` dan `Berikutnya ›` diperluas dengan padding 16dp, ripple effect sian glasial, teks tebal berukuran 12sp, dan getaran haptic taktil saat ditekan.
  - **Indikator Halaman Kontras**: Menampilkan indikator pill berlatar `#E617253D` dengan stroke `1.2dp #6638BDF8` dan teks aksen sian glasial (`@color/accent_glacial`) yang dinamis menyesuaikan bahasa aktif (`Hal %d` / `Page %d` / `第 %d 頁`).

### Diperbaiki
- **Penghapusan Shortcut Tema di Top Bar (`activity_main.xml`, `MainActivity.java`)**:
  - Menghapus tombol shortcut tema (`btn_theme_trigger` / icon palette) dari header top bar untuk menghilangkan redundansi antarmuka dan memperluas capsule input pencarian (*search trigger capsule*).
  - Penggantian tema anime (Shinkai, Sakura, Cyber, Ghibli) tetap terintegrasi secara seamless melalui modal Pengaturan Terpadu (*SettingsDialog*).
- **Identitas Resmi Baru: Shisen (視線 • シセン)**:
  - Mengubah nama aplikasi menjadi **Shisen** dengan kanji **視線** (artinya *Tatapan / Line of Sight*, padanan kata paling pas dan otentik untuk "Menatap", ringkas 2 suku kata, modern, dan belum pernah digunakan oleh aplikasi anime mana pun).
- **Isolasi Musiman Ketat & Eliminasi Kebocoran Antar-Musim (`AniListClient.getCurrentSeasonAiring`, `AniListClient.getMasihTayangDualLane`)**:
  - **Pencegahan Kebocoran Musim Sebelumnya ke Beranda ("Musim Ini")**: Menambahkan validasi ketat `cur.season.equalsIgnoreCase(a.season) && cur.year == a.year && !isLongRunning(a)` pada `getCurrentSeasonAiring` dan fallback-nya. Menjamin tidak ada satupun anime carry-over dari musim sebelumnya (misal Summer 2024 ke Fall 2024) atau serial panjang tanpa batas yang bocor ke daftar anime musim berjalan di tab "MUSIM INI".
  - **Restrukturisasi 3-Jalur Eksklusif pada Tab "SEDANG TAYANG" (`AIRING`)**: Membagi anime on-going yang sedang tayang menjadi 3 jalur yang saling lepas (*mutually exclusive*):
    1. *Musim Berjalan* (`CUR`): Anime musiman yang tayang perdana pada musim & tahun aktif saat ini.
    2. *Lanjutan Musim Sebelumnya* (`PREV`): Anime cour lanjutan/carry-over yang tayang perdana di musim sebelumnya namun masih berstatus rilis aktif.
    3. *Serial Panjang Berkelanjutan* (`LONG`): Serial raksasa non-musiman (>30 episode atau ongoing tahunan seperti *One Piece*, *Detective Conan*, *Doraemon*).
    - Memperbarui chip filter sub-lane di `MainActivity` menjadi `{"Semua (3 Jalur)", "Musim Berjalan", "Musim Sebelumnya", "Serial Panjang"}` sehingga pengguna dapat menyaring tiap jalur secara terisolasi tanpa tercampur.
  - **Penyempurnaan Heuristik `isLongRunning`**: Mengamankan anime musiman 1-2 cour yang memiliki jumlah episode pasti (`episodesCount <= 30`, misal Bleach TYBW, Re:Zero S3) agar tidak salah terdeteksi sebagai serial panjang berkelanjutan hanya karena nama franchise terkenalnya.
- **Akurasi Jumlah & Daftar Episode yang Sudah Tayang (`AniListClient.parseMediaNode`, `DetailActivity`)**:
  - **Penyelarasan `epsCounter` & `airedEpisodesCount`**: Mengoreksi parsing `nextAiringEpisode` di mana `airedEpisodesCount = nextAiringEpisode - 1`. Jika `nextAiringEpisode == 1` atau status `NOT_YET_RELEASED`, anime ditampilkan secara jujur sebagai `"Belum Tayang"` (`airedEpisodesCount = 0`). Untuk anime yang sedang tayang, counter menampilkan `"Ep X/Y"` (hanya menghitung episode yang sudah tayang di TV).
  - **Penyaringan Episode Scraper Sesuai Broadcast TV (`DetailActivity.filterAccurateEpisodes`)**: Memfilter seluruh respon daftar episode dari penyedia/scraper (HiAnime, AniChan, Otakudesu) agar episode yang belum tayang (`ep.number > maxAired`) tidak muncul di daftar episode yang dapat diputar.
  - **Pencegahan Matching Keliru Antar-Season (`DetailActivity.pickBestSlug`)**: Menghilangkan fallback buta `list.get(0).slug` ketika kecocokan judul dan nomor musim tidak valid, mencegah anime Season 2 yang baru rilis 4 episode keliru mengambil daftar 24 episode milik Season 1 yang sudah tamat.
  - **Penanganan State Kosong & Disabled Button**: Jika anime berstatus `NOT_YET_RELEASED` atau belum memiliki episode tayang (`airedEpisodesCount == 0`), daftar episode dikosongkan dan tombol aksi utama disetel menjadi nonaktif dengan teks `"Belum Tayang"`.
- **Pemunculan Musim & Film Terkait di Detail Anime (`AniListClient.getRelations`)**:
  - **Eliminasi HTTP 500 GraphQL AniList**: Menghapus nesting rekursif ilegal `relations { edges { node { relations { ... } } } }` di dalam `RELATIONS_QUERY` yang memicu respon `HTTP 500 Internal Server Error` dari server AniList untuk seluruh anime, yang sebelumnya menyebabkan kontainer Musim dan Film Terkait disembunyikan permanen (`View.GONE`).
  - **Arsitektur Traversal 2-Hop Berbasis GraphQL Aliases**: Menerapkan pengambilan relasi langsung (Hop 1) yang disajikan seketika ke UI, dilanjutkan dengan pengayaan relasi tingkat 2 (Hop 2) secara asinkron menggunakan multi-node aliases (`m0`, `m1`, `m2`) untuk prekuel/sekuel utama. Menjamin seluruh franchise anime (seperti kelanjutan Season 2, Season 3, film kanon, dan movie spin-off) tampil lengkap dan akurat.
- **Pencegahan Terlempar ke View Sebelumnya & Watchdog Crash Saat Menonton / Idle**:
  - **Eliminasi Fatal Foreground Service Crash (`PlayerActivity`, `PlaybackService`)**: Mengganti `startForegroundService` di `PlayerActivity.setupPlayer()` menjadi `startService` aman dengan `sessionIntent` lengkap, meniadakan crash OS `ForegroundServiceDidNotStartInTimeException` yang mematikan activity saat resolusi stream berlangsung.
  - **Eliminasi UI Freeze & ANR pada Main UI Thread (`PlayerActivity`, `MenatapDatabase`)**: Memindahkan operasi penulisan disk SQLite `saveHistory` ke single-thread executor latar belakang (`dbExecutor`) dengan debouncing 10 detik, serta meniadakan `notifyItemChanged` setiap 1000ms pada thread UI utama yang memicu frame drops dan watchdog termination.
  - **Penghapusan `finish()` Tak Disengaja Saat Layar Mati / Idle (`PlayerActivity.onStop`)**: Menghapus pemanggilan `finish()` prematur di `onStop()` saat layar mati atau berpindah sementara, memastikan video/player tetap utuh saat pengguna kembali ke aplikasi.
  - **Restorasi Status Activity Lengkap Saat Memory Reclamation / Idle Timeout (`DetailActivity`, `PlayerActivity`, `MainActivity`)**: Mengimplementasikan `onSaveInstanceState`, pemulihan `savedInstanceState`, serta in-memory data holder (`PlaybackDataHolder`, `DetailDataHolder`) agar view tidak memanggil `finish()` atau kehilangan data saat proses direklamasi sistem Android.
  - **Optimasi Alokasi Memori & Downsampling Gambar (`ImageLoader`, `MenatapApplication`)**: Menerapkan dynamic downsampling `inSampleSize` saat mendecode gambar web/disk, pembersihan memori pada `onTrimMemory` / `onLowMemory`, dan penambahan `android:largeHeap="true"` untuk meniadakan OOM crash pada penayangan berkelanjutan.
  - **Pencegahan Concurrency Race Condition Subtitle (`SubtitleManager`)**: Penggunaan referensi cue snapshot aman dan penanganan `try-catch` terisolasi pada sinkronisasi subtitle real-time (80ms interval).

### Ditambahkan
- **Fitur Haptic Feedback & Getaran Ergonomis (`AppSettings`, `HapticHelper`, `AndroidManifest.xml`)**:
  - Penambahan izin sistem Android `<uses-permission android:name="android.permission.VIBRATE" />` pada `AndroidManifest.xml`.
  - Preferensi toggle getaran haptic terintegrasi (`AppSettings.isHapticEnabled`, default `true`) yang tersimpan aman secara persisten di `SharedPreferences`.
  - Pembungkusan seluruh pemanggilan getaran sentuhan di `HapticHelper` (`performClick`, `performTick`, `performHeavy`, `performSelection`) dengan validasi preferensi pengguna, memberikan fleksibilitas penuh untuk mematikan getaran tanpa kompromi performa.
- **Fitur Safe Mode Tatap & Proteksi Konten Dewasa (`AppSettings`, `MainActivity`)**:
  - Porting logika proteksi konten Safe Mode dari Tatap OG ke Menatap (`AppSettings.isSafeMode`, default `true` aktif).
  - Mode Aman Aktif (*Default*): Menyaring anime dengan konten dewasa non-hardcore (`ecchi`, `erotica`, `magical-sex-shift`, `sexual-violence`, `nudity`) dari feed beranda (Musim Ini & Sedang Tayang) serta kueri pencarian instan.
  - Mode Aman Nonaktif: Menampilkan kembali konten bernuansa ecchi/erotica bagi pengguna yang menginginkannya.
  - **Zero-Tolerance Blacklist Hentai 100% Permanen**: Konten, genre, slug, maupun kueri pencarian bertema `hentai` diblokir permanen dan mutlak di semua level tanpa memandang status Safe Mode aktif maupun nonaktif.
- **Fitur Pemilih Model AI Subtitle Dinamis (*AI Model Selector*) (`AiSubtitleService`, `SettingsDialog`, `PlayerActivity`)**:
  - Menyediakan opsi model selector adaptif berbasis provider BYOK:
    - *Google Gemini*: `gemini-2.5-flash` (default), `gemini-2.0-flash`, `gemini-1.5-flash`, `gemini-1.5-pro`.
    - *Groq Cloud*: `llama-3.3-70b-versatile` (default), `llama-3.1-8b-instant`, `mixtral-8x7b-32768`, `gemma2-9b-it`.
    - *OpenAI*: `gpt-4o-mini` (default), `gpt-4o`, `gpt-3.5-turbo`.
    - *Ollama*: `llama3.2` (default), `qwen2.5:7b`, `gemma2:9b`, serta input model kustom lokal.
  - Chip pilihan model interaktif dan input model kustom tersimpan aman via hardware-backed `SecureStore` (`KEY_PREF_MODEL`).
  - Unit test komprehensif pada `AiSubtitleServiceTest` menguji default fallback dan injeksi model kustom pada URL Gemini serta body request Groq/OpenAI.
- **Konsolidasi Menu Pengaturan Terpadu (*Unified Settings Dialog*) (`SettingsDialog`, `dialog_settings.xml`)**:
  - Merapikan menu floating nav yang sebelumnya terpisah-pisah (Tema, AI Subtitle, Update) menjadi **1 Menu Terpadu: "Pengaturan • 設定" (`menu_item_settings`)**.
  - Desain modal cyber-anime 5-in-1:
    1. *Tampilan & Tema*: Pemilihan interaktif 4 kanvas atmosferik anime (Shinkai, Sakura, Cyber, Ghibli).
    2. *Proteksi Konten*: Toggle Safe Mode Tatap untuk penyaringan konten dewasa.
    3. *Haptic & Getaran*: Toggle getaran haptic dengan live tactile preview.
    4. *AI Subtitle Fansub BYOK*: Konfigurasi API Key AES-256-GCM, chip model selector dinamis, dan kustomisasi prompt fansub.
    5. *Sistem & Pembaruan*: Informasi versi rilis Menatap, status zero-server standalone runtime, dan tombol "Periksa Pembaruan Rilis" seamless.
- **Fitur Musim & Film Terkait di Detail Anime (`Related Seasons & Movies`)**:
  - **Single GraphQL 2-Hop Traversal Query (`AniListClient.getRelations`)**: Mengambil seluruh relasi franchise (prekuel, sekuel, seri utama, spin-off, alternative, film/movie) hingga kedalaman relasi tingkat 2 dalam 1 kali request efisien tanpa memicu rate-limit HTTP 429 AniList.
  - **Pemisahan Kategori Otomatis (`seasons` & `movies`)**:
    - *Musim & Seri Terkait*: Format serial (`TV`, `TV_SHORT`, `ONA`, `OVA`, `SPECIAL`) dengan badge dinamis kontekstual (*Season X*, *Season 1*, *Prekuel*, *Sekuel*, *Seri Utama*, *Side Story*, *Spin-Off*, *OVA*, *Spesial*).
    - *Film & Movie Terkait*: Format layar lebar (`MOVIE`) dengan badge dinamis (*Movie*, *Movie Part X*, *Prekuel Film*, *Sekuel Film*).
  - **Penyaringan Bersih & Zero-Tolerance Blacklist**: Mengecualikan konten non-anime (`MANGA`, `NOVEL`, `ONE_SHOT`), ID anime yang sedang dibuka, duplikasi franchise (`seenIds`), serta penyaringan mutlak terhadap genre Hentai.
  - **Urutan Kronologis (*Chronological Order*)**: Seluruh seri dan film diurutkan secara menaik berdasarkan tahun rilis (`year`) dan relasi alur cerita agar penonton dapat mengikuti urutan rilis secara alami.
  - **Komponen UI Kartu Relasi (`item_related_card.xml` & `RelatedAnimeAdapter`)**: Tampilan kartu kompak berukuran 105dp x 160dp dengan thumbnail karakter, scrim gradasi gelap, badge pill relasi, judul anime tebal, tahun/format, dan animasi spring touch interaktif.
  - **Integrasi Seamless di `DetailActivity`**: Menampilkan kontainer horizontal `rv_detail_seasons` dan `rv_detail_movies` tepat di bawah kartu sinopsis dengan jumlah item ("X Seri" / "X Film"), serta auto-hide (`View.GONE`) jika tidak memiliki relasi terkait. Mengetuk kartu relasi langsung membuka `DetailActivity` baru dengan haptic feedback.
  - **Unit Testing Komprehensif (`AniListRelationsTest`)**: Pengujian unit test untuk multi-season franchise (Jujutsu Kaisen, Kimetsu no Yaiba), deteksi part film (Girls und Panzer Finale Part 2), eksklusi manga/novel, dan verifikasi blacklist genre hentai.
- **Perbaikan Paginasi Musim Ini & Sedang Tayang (`AniListClient` & `MainActivity`)**:
  - Menyertakan metadata resmi `pageInfo { hasNextPage total currentPage }` pada seluruh kueri GraphQL AniList (`PagedCallback`), membebaskan paginasi dari asumsi naif `currentCount >= pageSize`.
  - Pengecualian anime berseri panjang (`isLongRunning`) pada Beranda Musim Ini tidak lagi mematikan tombol "Berikutnya ›" pada halaman 1 ketika jumlah item tersaring menjadi <35.
  - Merestrukturisasi kueri "Sedang Tayang" (Airing) menjadi aliran kontinu anime berstatus `RELEASING` yang dipisahkan secara dinamis ke dalam jalur musiman dan serial panjang, memungkinkan paginasi antar-halaman berjalan mulus dan tanpa batas.
- **Pemunculan Pengaturan AI Subtitle di Beranda & Player**:
  - Menambahkan menu aksi langsung "✨ AI Subtitle • 字幕AI" pada *Folded Floating Menu* di Beranda (`menu_item_ai_subtitle`).
  - Mempromosikan pintasan konfigurasi AI Subtitle ke baris teratas pemilih track subtitle di Pemutar Video (`PlayerActivity`).
- **Fitur Kustomisasi Prompt Terjemahan Fansub (*Custom Translation Prompt*)**:
  - Menambahkan input multiline pada `dialog_ai_subtitle_settings.xml` (`et_ai_custom_prompt`) untuk mengatur persona, register bahasa, dan aturan terjemahan LLM.
  - Dilengkapi tombol reset instan ke default fansub anime populer (`DEFAULT_CUSTOM_PROMPT`).
  - Menyuntikkan custom prompt ke payload Gemini, Groq (`system`), OpenAI (`system`), dan Ollama (`prompt`).
  - Menyimpan preferensi prompt secara aman dan persisten via `SecureStore` (`KEY_PREF_CUSTOM_PROMPT`).
  - Penambahan unit test verifikasi injeksi custom prompt pada `AiSubtitleServiceTest`.
- **Paritas Fitur Inti & DPI-Bypass (Fase 2)**:
  - **TLS ClientHello Desync DPI-Bypass (`TlsDesyncHelper`, `DesyncSocketWrapper`, `DesyncSSLSocketFactory`)**:
    - Implementasi pemecahan TLS record ClientHello RFC-compliant (1 byte data + micro-pause 30ms) untuk meniadakan tanda tangan SNI utuh dari pemindaian firewall DPI ISP (Internet Positif / Sangfor).
    - Mekanisme pembelajaran dinamis (`DynamicBlockedHosts`) yang secara otomatis menandai dan meng-cache domain saat koneksi mengalami reset, timeout, atau handshake error.
    - Dilengkapi pemecah segmen TCP untuk segmentasi di tingkat soket transport.
  - **Multi-Tier DNS Fallback Chain (`DnsFallbackResolver`)**:
    - Rantai resolusi domain komprehensif: In-Memory Cache ➔ System DNS (dengan filter penyaringan sinkhole/poisoning ISP: 10.x, 127.x, 192.168.x, 118.98.x) ➔ Cloudflare DoH (1.1.1.1) ➔ Google DoH (8.8.8.8) ➔ Hardcoded CDN IP (`hls.dramahot.top`).
  - **MediaSession & Background Playback Service (`media3-session`)**:
    - Integrasi `androidx.media3:media3-session` dan implementasi `PlaybackService` sebagai foreground service `mediaPlayback`.
    - Kontrol pemutaran sistem pada notifikasi dan lockscreen Android lengkap dengan metadata (judul episode, anime, artwork).
  - **Porting Provider ZokoAnime & Demuxed Audio (`ZokoAnimeParser`)**:
    - Mengadopsi parser ZokoAnime (`zokoanime.video` dan CDN `dramahot.top`) dari Tatap OG dengan deobfuskasi XOR `otaku-embed-v1`, deteksi halaman 404, ekstraksi subtitle multi-track, dan penanganan demuxed audio tracks `#EXT-X-MEDIA:TYPE=AUDIO`.
  - **AI Subtitle BYOK LLM Engine (`AiSubtitleService`)**:
    - Dukungan penerjemahan subtitle berbasis LLM mandiri (BYOK) untuk Google Gemini, Groq Cloud, OpenAI-compatible, dan Ollama (lokal/remote).
    - Deteksi otomatis provider berdasarkan format kunci (`AIzaSy...`, `gsk_...`, `sk-...`, `http://...`).
    - Penyimpanan kunci aman via `SecureStore` dengan jaminan zero-logging (tidak pernah dicatat ke logcat).
    - Antarmuka dialog pengaturan terpadu `dialog_ai_subtitle_settings.xml`.
  - **Rangkaian Tes Emas TitleMatcher (`TitleMatcherTest`)**:
    - Rangkaian pengujian unit test tanpa regresi untuk kasus multi-season (`Re:Zero`, `Jujutsu Kaisen`, `Oshi no Ko`), apostrof (`Frieren: Beyond Journey's End`), token penomoran romawi (`Season II/III/IV`), dan isolasi Movie/OVA.
- **Hardware-Backed Secret Storage (`SecureStore`)**:
  - Implementasi penyimpanan rahasia terenkripsi berbasis Android Keystore dengan algoritma authenticated encryption AES-256-GCM (`AES/GCM/NoPadding`, 12-byte random IV, 128-bit authentication tag).
  - Integrasi penyimpanan privat `SharedPreferences` terenkripsi dengan proteksi anti-tampering (menolak ciphertext yang diubah).
  - Factory pengujian terisolasi untuk unit test JVM host.
  - Zero-logging policy: tidak pernah mencatat atau menampilkan API key/secret ke logcat atau antarmuka. Dipersiapkan untuk BYOK LLM AI Subtitle (Fase 2).
- **Network Security Configuration (`network_security_config.xml`)**:
  - Konfigurasi keamanan jaringan ketat dengan `cleartextTrafficPermitted="false"`.
  - Pengamanan aplikasi terhadap transmisi data tidak terenkripsi pada seluruh koneksi scraper, stream CDN, dan update checker.
- **Root Gradle Wrapper (`gradlew`)**:
  - Script wrapper eksekusi di root repositori untuk mempermudah eksekusi `./gradlew` langsung dari direktori utama maupun subdirektori `android/`.
- **Floating Pagination Auto-Fold & Crossed Swords Trigger**:
  - Paginasi mengambang melipat otomatis (`folded`) saat scrolling menjadi pill nomor halaman minimalis ("Hal X", alpha 75%) selebar ~56dp untuk memaksimalkan area pandang konten anime.
  - Kembali melebar (*expand*) mulus ke ukuran normal beserta tombol navigasi ("‹ Sebelumnya" dan "Berikutnya ›") saat pengguliran berhenti (`SCROLL_STATE_IDLE`).
  - Ketukan langsung pada pill dalam kondisi folded langsung mengembalikan status expanded.
  - Ikon FAB menu mengambang berganti secara dinamis menjadi ikon pedang bersilang (`ic_sword_cross`) dengan animasi rotasi & scaling halus saat menu aktif/terbuka, dan kembali ke hamburger (`ic_menu`) saat ditutup.
- **Tema UI Anime & Pemilihan Background Atmosferik (`AnimeThemeManager`)**:
  - Penambahan 4 preset kanvas atmosferik anime: 🌌 *Twilight Shinkai (Default)*, 🌸 *Sakura Blossom*, ⚡ *Cyber Neo-Tokyo*, dan 🍃 *Ghibli Forest Night* yang dapat dipilih interaktif via dialog modal `dialog_anime_theme_selector.xml`.
  - Palet warna anime autentik: Glacial Cyan (`#38BDF8`), Electric Neon (`#00F0FF`), Sakura Blossom Pink (`#FB7185`), Twilight Iris (`#818CF8`), Miku Mint (`#10B981`), dan Star Gold (`#FBBF24`).
  - Tipografi anime: logo topbar dengan aksen kanji `見つめる` dan tag `[ アニメ ]`, serta Floating Folded Menu dengan sub-label kanji/katakana (`ホーム`, `放送中`, `目録`, `ジャンル`, dll.).
- **Cover Detail Anime Berfokus Karakter Utama**:
  - Redesain Hero Section pada Detail Anime dengan menghadirkan `card_detail_poster` (105x155dp, rasio 2:3, border hairline glow) yang memfokuskan visual pada karakter utama anime secara utuh tanpa terpotong `centerCrop` horizontal.
  - Menampilkan judul asli Jepang (`title.native` dari AniList, misal `Sousou no Frieren • 葬送のフリーレン`) mendampingi judul Romaji.
  - Ambient backdrop sinematik di latar belakang (`bg_hero_gradient_scrim`).
- **Safety Screen Lock Fullscreen Landscape (Anti-PiP)**:
  - Proteksi penguncian layar ergonomis yang HANYA dapat diaktifkan pada mode Fullscreen Landscape (`ORIENTATION_LANDSCAPE`).
  - Seluruh sentuhan gesture (volume, brightness, seek, double-tap zoom) dan kontrol player diblokir saat terkunci.
  - Sentuhan saat terkunci memunculkan tombol melayang `[ 🔒 Buka Kunci Layar ]` selama 3.5 detik dengan animasi fade-in dan auto-fadeout.
  - **Bypass Mutlak Mode PiP**: Otomatis membuka kunci layar seketika (`unlockScreen(false)`) jika beralih ke Picture-in-Picture, menjamin zero-lock di mode PiP.
  - Otomatis membuka kunci layar seketika jika perangkat diputar kembali ke posisi Portrait.
  - Tombol fisik Back saat terkunci menampilkan tombol buka kunci tanpa menutup video.

### Diubah & Dioptimalkan
- **Build Release Hardening & R8 Shrinking**:
  - Mengaktifkan optimasi R8 code shrinking (`minifyEnabled true`) dan resource shrinking (`shrinkResources true`) pada build release.
  - Menambahkan aturan ProGuard terperinci (`proguard-rules.pro`) untuk OkHttp, jsoup, Media3 (ExoPlayer & HLS), Kotlin Coroutines, Tukaani XZ, dan model serialisasi data Menatap.
  - Mengecualikan artefak `DebugProbesKt.bin` via blok `packaging { resources { excludes += ['DebugProbesKt.bin'] } }` dengan tetap menjaga kelengkapan seluruh berkas lisensi (`LICENSE`, `NOTICE`).
- **Audit Manifest & Keamanan Jaringan**:
  - Menetapkan `android:allowBackup="false"` untuk mencegah kebocoran data aplikasi melalui Android ADB backup.
  - Menghapus atribut `extractNativeLibs` (aplikasi murni 100% Java/Kotlin bytecode tanpa pustaka C/C++ native).
  - Menetapkan `android:usesCleartextTraffic="false"` dan mengikat `android:networkSecurityConfig="@xml/network_security_config"`.
- **Audit Dex Bytecode**:
  - Memverifikasi asal simbol `127.0.0.1` (dari pustaka Google Guava / Media3 `InetAddresses` dan `HttpClientProvider` untuk filter sinkhole ISP) dan `ServerSocket` (dari utilitas `okhttp3.internal.Util.closeQuietly`).
  - Terbukti 100% bebas dari embedded HTTP server (NanoHTTPD, Ktor, atau ServerSocket listener).
- **Sinkronisasi Versi Otomatis**:
  - Pembaruan versi aplikasi ke `0.1.0-beta.2` (versionCode: 10002).
  - Memperbarui `AppUpdateManager.java` agar membaca `BuildConfig.APP_VERSION_NAME` secara dinamis.

## [0.1.0-beta.1] - 2026-10-25

### Ditambahkan
- **Adopsi Penuh Filter Katalog Tatap (Cross-Filter Modal)**:
  - Mengadopsi dialog modal cross-filter resmi Tatap (`dialog_catalog_filter.xml`) dengan 6 kategori penyaringan lengkap:
    1. *Urutan (Sort)*: Terpopuler, Skor Tertinggi, Terbaru, Trending, A-Z, Favorit.
    2. *Tahun Rilis*: Semua Tahun, 2026, 2025, 2024, 2023, 2022, 2021, 2020, rentang dekade 2015-2019, 2010-2014, 2000-2009, dan klasik &lt;2000.
    3. *Musim Penayangan*: Semua Musim, Musim Semi (Spring), Musim Panas (Summer), Musim Gugur (Fall), dan Musim Dingin (Winter).
    4. *Bulan Rilis*: Semua Bulan, Januari (1) hingga Desember (12).
    5. *Format / Tipe*: Semua Format, TV Series, Movie, OVA, ONA, dan Special.
    6. *Status Penayangan*: Semua Status, Sedang Tayang (Releasing), dan Sudah Tamat (Finished).
  - Tombol aksi terpadu *Hapus Filter* dan *Terapkan Filter*.
  - Indikator ringkasan filter aktif di bilah kontekstual (`KATALOG: TERPOPULER · 2024 · TV SERIES`) dengan tombol pintasan reset/filter ulang.
- **Adopsi Alur & Daftar Genre Lengkap Tatap (90+ Kategori)**:
  - Mengadopsi dialog pemilih genre interaktif (`dialog_genre_selector.xml`) yang langsung terbuka otomatis saat tab/menu Genre dipilih.
  - Kolom pencarian genre instan (*real-time filter*) untuk mencari kategori secara cepat (misal: *isekai*, *romance*, *cyberpunk*, *sports*).
  - Menyertakan daftar 90+ genre resmi Tatap (Action, Adventure, Animation, Boys Love, Cars, CGDCT, Childcare, Combat Sports, Comedy, Crossdressing, Delinquents, Dementia, Demons, Detective, Drama, Educational, Fantasy, Gag Humor, Game, Girls Love, Gore, Gourmet, Harem, High Stakes Game, Historical, Horror, Idols, Isekai, Iyashikei, Josei, Kids, Magic, Mahou Shoujo, Martial Arts, Mecha, Military, Music, Mystery, Mythology, Parody, Pets, Police, Psychological, Racing, Reincarnation, Romance, Samurai, School, Sci-Fi, Seinen, Shoujo, Shounen, Slice of Life, Space, Sports, Supernatural, Super Power, Survival, Suspense, Thriller, Time Travel, Vampire, Video Game, Workplace, dll.).
  - Penanganan multi-sumber di backend: otomatis memetakan genre resmi AniList (`genre: $genre`) dan tags tematik AniList (`tag: $tag`) dengan zero hentai blacklist policy.
- **Paritas Katalog Musiman Beranda & Masih Tayang (Dual-Lane)**:
  - **Beranda (Musim Ini)**: Menampilkan daftar anime yang tayang pada musim saat ini (`getCurrentSeasonAiring`) dengan Spotlight Hero anime terpopuler di halaman 1, mengecualikan serial panjang agar Beranda murni anime musiman aktif.
  - **Masih Tayang (Airing)**: Mengadopsi arsitektur Dual-Lane Tatap OG yang memisahkan anime ongoing dari 2 musim sebelumnya (`ANIME 2 MUSIM SEBELUMNYA (ONGOING)`) dan serial panjang berkelanjutan (`SERIAL PANJANG BERKELANJUTAN`) via header pemisah jalur (`item_lane_header`). Dilengkapi sub-filter chip (*Semua Dual-Lane*, *2 Musim Sebelumnya*, *Serial Panjang*).
- **Mode Picture-in-Picture (PiP) Lengkap**:
  - Tombol aksi PiP pada panggung kontrol ExoPlayer (`exo_vr`) dan quick action bar pada Watch Portrait View (`btn_portrait_pip`).
  - Dukungan aspek rasio video native dinamis via `PictureInPictureParams.Builder.setAspectRatio(Rational)` dan animasi halus `setSourceRectHint`.
  - Kontrol remote PiP interaktif: Mundur 10 detik, Putar/Jeda, dan Maju 10 detik via `RemoteAction` & `BroadcastReceiver`.
  - Transisi otomatis ke PiP saat pengguna menekan tombol Home atau berpindah aplikasi (`onUserLeaveHint`).
  - Penanganan lifecycle cerdas di `onPause()`, `onStop()`, dan `onResume()` agar pemutaran video tidak terhenti saat masuk mode PiP.
- **Bilah Paginasi Melayang (Floating Transparent Pagination Bar)**:
  - Bilah navigasi paginasi khas Tatap di bagian tengah bawah (`btn_prev_page`, `tv_page_indicator`, `btn_next_page`).
  - Berfungsi penuh di seluruh tampilan: Musim Ini (Beranda), Masih Tayang (Airing), Riwayat Tontonan, Anime Favorit, Katalog Lengkap, Kategori Genre, dan Hasil Pencarian.
  - Reset otomatis nomor halaman (`currentPage = 1`) saat berganti tab, filter sub-kategori, atau kata kunci pencarian.

### Diubah & Diperbaiki
- **Penyempurnaan Tombol Aksi Watch Portrait View**:
  - Menyamakan proporsi kelima tombol kontrol cepat (`btn_portrait_sub`, `btn_portrait_quality`, `btn_portrait_speed`, `btn_portrait_pip`, `btn_portrait_fullscreen`) dengan distribusi bobot rata (`weight="1"`), menghapus inset default MaterialButton, dan menerapkan tinggi seragam `34dp` berbentuk kapsul presisi.
  - Memperbaiki tombol pengurutan episode `btn_portrait_sort` dengan padding ringkas tanpa pemborosan vertikal.
- **Pembersihan Header ExoPlayer**:
  - Menyembunyikan tombol pil (`btn_aspect`, `btn_quality`, `btn_speed`, `btn_sub_selector`) dari bilah atas (`layout_top_bar`) agar header pemutar video bersih dan tidak berantakan (hanya menampilkan judul episode dan status subtitle), persis seperti Tatap OG.
- **Penyelarasan Ukuran Menu Lipat Melayang (Folded Floating Menu)**:
  - Menyamakan lebar seluruh 8 tombol menu (`layout_width="match_parent"` di dalam kontainer `230dp`) agar simetris, presisi, dan tidak bertingkat-tingkat ukurannya.
- **Desain Ulang Menu Aktif (High-Contrast Solid Frost)**:
  - Mengganti latar belakang semi-transparan (10-17%) pada `bg_folded_menu_pill_active.xml` dengan kartu solid 100% opak `#FF1A2C47` berbingkai sian glasial tebal `1.8dp` (`#38BDF8`), menghasilkan kontras tajam yang elegan dan nyaman di mata.
