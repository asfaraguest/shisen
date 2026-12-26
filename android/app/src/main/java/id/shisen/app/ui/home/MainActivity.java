package id.shisen.app.ui.home;

import androidx.appcompat.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewStub;
import android.view.Window;
import android.view.animation.OvershootInterpolator;
import android.transition.AutoTransition;
import android.transition.Transition;
import android.transition.TransitionManager;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import id.shisen.app.data.subtitle.AiSubtitleService;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

import id.shisen.app.R;
import id.shisen.app.data.cache.FeedCache;
import id.shisen.app.data.db.MenatapDatabase;
import id.shisen.app.ui.dialog.SettingsDialog;
import id.shisen.app.util.AppSettings;
import id.shisen.app.data.model.Anime;
import id.shisen.app.data.service.AniListClient;
import id.shisen.app.data.service.HiAnimeClient;
import id.shisen.app.data.service.TokuplayClient;
import id.shisen.app.data.service.MiruroClient;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import id.shisen.app.util.AnimeThemeManager;
import id.shisen.app.ui.adapter.AnimeAdapter;
import id.shisen.app.util.AppUpdateManager;
import id.shisen.app.util.HapticHelper;
import id.shisen.app.util.LocaleHelper;
import id.shisen.app.util.SystemUiHelper;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    public enum MainTab {
        MUSIM, AIRING, JADWAL, RIWAYAT, FAVORIT, KATALOG, GENRE, PENGATURAN
    }

    public enum TokuTab {
        KATALOG, RIWAYAT, FAVORIT, PENGATURAN
    }

    // Root Layout & Theme Support
    private View layoutMainRoot;

    // Top Aurora Bar & Dynamic Fluid Search Views
    private FrameLayout layoutAuroraTop;
    private LinearLayout layoutTopNormal;
    private ImageView ivHeaderEmblem;
    private TextView tvAppLogo;
    private TextView tvAppLogoKanji;
    public TextView tvCurrentMenuBadge;
    private ProgressBar pbLoading;
    private LinearLayout btnSearchTrigger;
    private int currentHeaderTopInset = 0;

    private LinearLayout layoutTopSearchFluid;
    private ImageButton btnCollapseSearch;
    private EditText etSearch;
    private ImageView btnClearSearch;

    // Contextual Action Bar (Riwayat / Favorit)
    private LinearLayout layoutContextualBar;
    private TextView tvContextualTitle;
    private TextView btnClearHistoryAll;
    private TextView btnTokuFilter;

    // Sub-Filter Container (Jadwal, Katalog, Genre)
    private HorizontalScrollView scrollSubFilters;
    private LinearLayout layoutSubChips;

    // Main Feed Views
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView rvGrid;
    private boolean pendingGridLayoutAnim = false;
    private LinearLayout layoutEmpty;
    private TextView tvEmptyTitle;
    private TextView tvEmptyDesc;

    private id.shisen.app.ui.DeviceNav deviceNav;

    // Menu Items in Folded Floating Menu / TV Left Rail
    public View menuItemMusim, menuItemAiring, menuItemJadwal, menuItemRiwayat, menuItemFavorit, menuItemKatalog, menuItemGenre, menuItemSettings;
    public TextView tvMenuMusim, tvMenuAiring, tvMenuJadwal, tvMenuRiwayat, tvMenuFavorit, tvMenuKatalog, tvMenuGenre, tvMenuSettings;

    // Dedicated Settings View Container & Controller (Lazy ViewStub)
    private ViewStub stubSettingsView;
    private View scrollSettingsView;
    private SettingsViewController settingsViewController;
    private int lastAppliedThemeVersion = -1;
    private int feedLoadSeq = 0;

    public MainTab getCurrentTab() {
        return currentTab;
    }

    private AnimeAdapter gridAdapter;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable searchDebounceRunnable;
    private boolean suppressSearchWatch = false;

    // Floating Transparent Pagination Bar Components
    private LinearLayout layoutPagination;
    private TextView btnPrevPage;
    private TextView tvPageIndicator;
    private TextView btnNextPage;
    private int currentPage = 1;
    private boolean isPaginationFolded = false;
    private final Runnable expandPaginationRunnable = () -> setPaginationFolded(false);
    private int lastPaginationCount = 0;
    private int lastPaginationPageSize = 35;
    private boolean lastPaginationHasNext = false;
    private boolean lastPaginationVisible = false;
    private int lastBoundOrientation = -1;

    // Split Individual 1:1 Floating Page Buttons (Bottom-Dock Alternative Layouts)
    private TextView btnSplitPrevPage;
    private TextView tvSplitPageIndicator;
    private TextView btnSplitNextPage;

    private MainTab currentTab = MainTab.MUSIM;
    private boolean isTokusatsuMode = false;
    private TokuTab currentTokuTab = TokuTab.KATALOG;
    private String selectedTokuCategory = "Semua";
    private String selectedTokuFormat = "ALL";
    private String selectedTokuStatus = "ALL";
    private final List<String> tokuCategories = new ArrayList<>(TokuplayClient.DEFAULT_CATEGORIES);
    private boolean isSearchExpanded = false;
    private boolean focusGridOnNextLoad = false;

    public boolean isTokusatsuMode() {
        return isTokusatsuMode;
    }

    public TokuTab getCurrentTokuTab() {
        return currentTokuTab;
    }

    public boolean isSearchExpanded() {
        return isSearchExpanded;
    }

    public boolean focusFirstGridItem() {
        if (isTokusatsuMode ? (currentTokuTab == TokuTab.PENGATURAN) : (currentTab == MainTab.PENGATURAN)) {
            if (settingsViewController != null) {
                settingsViewController.focusFirstItem();
                return true;
            }
            return false;
        }
        if (rvGrid == null || rvGrid.getVisibility() != View.VISIBLE || rvGrid.getChildCount() <= 0) {
            return false;
        }
        for (int i = 0; i < rvGrid.getChildCount(); i++) {
            View child = rvGrid.getChildAt(i);
            if (child == null) continue;
            View heroBtn = child.findViewById(R.id.btn_hero_play);
            if (heroBtn != null && heroBtn.getVisibility() == View.VISIBLE && heroBtn.isFocusable()) {
                return heroBtn.requestFocus();
            }
            if (child.isFocusable() && child.requestFocus()) {
                return true;
            }
        }
        return false;
    }

    // Contextual Sub-Filter States
    private int selectedDayOfWeek = Calendar.MONDAY;
    private String selectedGenre = "Action";
    private String selectedAiringLane = "ALL";

    // Full Tatap Catalog Cross-Filter States
    private String filterCatalogSort = "popularity";
    private String filterCatalogYear = "";
    private String filterCatalogSeason = "";
    private String filterCatalogMonth = "";
    private String filterCatalogType = "";
    private String filterCatalogStatus = "";

    public static class GenreItem {
        public final String title;
        public final String slug;
        public GenreItem(String title, String slug) {
            this.title = title;
            this.slug = slug;
        }
    }

    // Complete 90+ Genre List (Full Tatap Parity, Zero-Tolerance Hentai)
    public static final List<GenreItem> TATAP_GENRES = Arrays.asList(
            new GenreItem("Action", "action"),
            new GenreItem("Action & Adventure", "action-adventure"),
            new GenreItem("Adult Cast", "adult-cast"),
            new GenreItem("Adventure", "adventure"),
            new GenreItem("Animation", "animation"),
            new GenreItem("Anthropomorphic", "anthropomorphic"),
            new GenreItem("Avant Garde", "avant-garde"),
            new GenreItem("Award Winning", "award-winning"),
            new GenreItem("Boys Love", "boys-love"),
            new GenreItem("Cars", "cars"),
            new GenreItem("CGDCT", "cgdct"),
            new GenreItem("Childcare", "childcare"),
            new GenreItem("Combat Sports", "combat-sports"),
            new GenreItem("Comedy", "comedy"),
            new GenreItem("Crossdressing", "crossdressing"),
            new GenreItem("Delinquents", "delinquents"),
            new GenreItem("Dementia", "dementia"),
            new GenreItem("Demons", "demons"),
            new GenreItem("Detective", "detective"),
            new GenreItem("Drama", "drama"),
            new GenreItem("Ecchi", "ecchi"),
            new GenreItem("Educational", "educational"),
            new GenreItem("Fantasy", "fantasy"),
            new GenreItem("Gag Humor", "gag-humor"),
            new GenreItem("Game", "game"),
            new GenreItem("Girls Love", "girls-love"),
            new GenreItem("Gore", "gore"),
            new GenreItem("Gourmet", "gourmet"),
            new GenreItem("Harem", "harem"),
            new GenreItem("High Stakes Game", "high-stakes-game"),
            new GenreItem("Historical", "historical"),
            new GenreItem("Horror", "horror"),
            new GenreItem("Idols (Female)", "idols-female"),
            new GenreItem("Idols (Male)", "idols-male"),
            new GenreItem("Isekai", "isekai"),
            new GenreItem("Iyashikei", "iyashikei"),
            new GenreItem("Josei", "josei"),
            new GenreItem("Kids", "kids"),
            new GenreItem("Love Polygon", "love-polygon"),
            new GenreItem("Love Status Quo", "love-status-quo"),
            new GenreItem("Magic", "magic"),
            new GenreItem("Mahou Shoujo", "mahou-shoujo"),
            new GenreItem("Martial Arts", "martial-arts"),
            new GenreItem("Mecha", "mecha"),
            new GenreItem("Medical", "medical"),
            new GenreItem("Military", "military"),
            new GenreItem("Music", "music"),
            new GenreItem("Mystery", "mystery"),
            new GenreItem("Mythology", "mythology"),
            new GenreItem("Organized Crime", "organized-crime"),
            new GenreItem("Otaku Culture", "otaku-culture"),
            new GenreItem("Parody", "parody"),
            new GenreItem("Performing Arts", "performing-arts"),
            new GenreItem("Pets", "pets"),
            new GenreItem("Police", "police"),
            new GenreItem("Psychological", "psychological"),
            new GenreItem("Racing", "racing"),
            new GenreItem("Reincarnation", "reincarnation"),
            new GenreItem("Reverse Harem", "reverse-harem"),
            new GenreItem("Romance", "romance"),
            new GenreItem("Samurai", "samurai"),
            new GenreItem("School", "school"),
            new GenreItem("Sci-Fi", "sci-fi"),
            new GenreItem("Sci-Fi & Fantasy", "sci-fi-fantasy"),
            new GenreItem("Seinen", "seinen"),
            new GenreItem("Shoujo", "shoujo"),
            new GenreItem("Shoujo Ai", "shoujo-ai"),
            new GenreItem("Shounen", "shounen"),
            new GenreItem("Shounen Ai", "shounen-ai"),
            new GenreItem("Showbiz", "showbiz"),
            new GenreItem("Slice of Life", "slice-of-life"),
            new GenreItem("Space", "space"),
            new GenreItem("Sports", "sports"),
            new GenreItem("Strategy Game", "strategy-game"),
            new GenreItem("Supernatural", "supernatural"),
            new GenreItem("Super Power", "super-power"),
            new GenreItem("Survival", "survival"),
            new GenreItem("Suspense", "suspense"),
            new GenreItem("Team Sports", "team-sports"),
            new GenreItem("Thriller", "thriller"),
            new GenreItem("Time Travel", "time-travel"),
            new GenreItem("Urban Fantasy", "urban-fantasy"),
            new GenreItem("Vampire", "vampire"),
            new GenreItem("Video Game", "video-game"),
            new GenreItem("Villainess", "villainess"),
            new GenreItem("Visual Arts", "visual-arts"),
            new GenreItem("Workplace", "workplace")
    );

    private String[] getDayNames() {
        return new String[]{
                getString(R.string.day_mon),
                getString(R.string.day_tue),
                getString(R.string.day_wed),
                getString(R.string.day_thu),
                getString(R.string.day_fri),
                getString(R.string.day_sat),
                getString(R.string.day_sun)
        };
    }

    private final int[] DAYS_CALENDAR = {
            Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
            Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        lastBoundOrientation = getResources().getConfiguration().orientation;
        setContentView(R.layout.activity_main);
        SystemUiHelper.applySystemBarsTheme(this);

        // Auto-select today in Jakarta / WIB timezone
        Calendar wibCal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"));
        selectedDayOfWeek = wibCal.get(Calendar.DAY_OF_WEEK);

        initViews();
        deviceNav = new id.shisen.app.ui.DeviceNav(this);
        deviceNav.init(getWindow().getDecorView());
        setupWindowInsets();
        setupRecyclerView();
        setupListeners();
        setupBackHandler();
        AniListClient.setSafeModeEnabled(AppSettings.isSafeMode(this));

        // Bersihkan sisa APK pembaruan lama di subfolder updates/ cache
        AppUpdateManager.cleanupAtStart(this);
        // Bersihkan entri cache lama (> 14 hari) di latar belakang
        FeedCache.getInstance(this).cleanupOldCache();

        isTokusatsuMode = AppSettings.isTokusatsuMode(this);
        MainTab targetTab = MainTab.MUSIM;
        TokuTab targetTokuTab = TokuTab.KATALOG;
        if (savedInstanceState != null) {
            isTokusatsuMode = savedInstanceState.getBoolean("saved_toku_mode", isTokusatsuMode);
            String tabName = savedInstanceState.getString("saved_tab");
            if (tabName != null) {
                try {
                    targetTab = MainTab.valueOf(tabName);
                } catch (Exception ignored) {}
            }
            String tokuTabName = savedInstanceState.getString("saved_toku_tab");
            if (tokuTabName != null) {
                try {
                    targetTokuTab = TokuTab.valueOf(tokuTabName);
                } catch (Exception ignored) {}
            }
            String savedCat = savedInstanceState.getString("saved_toku_cat");
            if (savedCat != null && !savedCat.isEmpty()) {
                selectedTokuCategory = savedCat;
            }
            String savedFmt = savedInstanceState.getString("saved_toku_format");
            if (savedFmt != null && !savedFmt.isEmpty()) {
                selectedTokuFormat = savedFmt;
            }
            String savedStatus = savedInstanceState.getString("saved_toku_status");
            if (savedStatus != null && !savedStatus.isEmpty()) {
                selectedTokuStatus = savedStatus;
            }
            currentPage = savedInstanceState.getInt("saved_page", 1);
        }
        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            focusGridOnNextLoad = true;
        }
        updateModeUI();
        if (isTokusatsuMode) {
            refreshTokuCategoriesAsync();
            selectTokuTab(targetTokuTab);
        } else {
            selectTab(targetTab);
        }

        // Logger performa DEBUG-ONLY: reportFullyDrawn resmi + log cold start sekali
        getWindow().getDecorView().post(() -> {
            id.shisen.app.util.PerfLogger.onFullyDrawn();
            try { reportFullyDrawn(); } catch (Throwable ignored) {}
        });

        // Silent background update check on app launch
        mainHandler.postDelayed(() -> AppUpdateManager.getInstance().checkUpdate(this, false), 2500);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("saved_toku_mode", isTokusatsuMode);
        if (currentTab != null) {
            outState.putString("saved_tab", currentTab.name());
        }
        if (currentTokuTab != null) {
            outState.putString("saved_toku_tab", currentTokuTab.name());
        }
        outState.putString("saved_toku_cat", selectedTokuCategory);
        outState.putString("saved_toku_format", selectedTokuFormat);
        outState.putString("saved_toku_status", selectedTokuStatus);
        outState.putInt("saved_page", currentPage);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (lastAppliedThemeVersion != AnimeThemeManager.getThemeVersion()) {
            applyCurrentTheme();
        }
        if (isTokusatsuMode
                ? (currentTokuTab == TokuTab.RIWAYAT || currentTokuTab == TokuTab.FAVORIT)
                : (currentTab == MainTab.RIWAYAT || currentTab == MainTab.FAVORIT)) {
            loadCurrentFeed();
        }
        if (id.shisen.app.ui.player.PlayerKeys.isTv() && getCurrentFocus() == null && rvGrid != null) {
            rvGrid.post(() -> {
                if (getCurrentFocus() == null && !focusFirstGridItem() && menuItemMusim != null) {
                    menuItemMusim.requestFocus();
                }
            });
        }
    }

    /* package */ void applyCurrentTheme() {
        lastAppliedThemeVersion = AnimeThemeManager.getThemeVersion();
        int accent = AnimeThemeManager.getPrimaryAccentColor(this);
        int surface = AnimeThemeManager.getSurfaceColor(this);
        boolean isTv = id.shisen.app.ui.player.PlayerKeys.isTv();
        boolean isTensura = !isTv && AnimeThemeManager.isTensuraTheme(this);
        boolean isLiquidGlassTheme = AnimeThemeManager.isLiquidGlassTheme(this);
        boolean isLiquidGlass = !isTv && isLiquidGlassTheme;
        boolean isClassic = !isTv && AnimeThemeManager.isClassicTheme(this);
        boolean isAero = !isTv && AnimeThemeManager.isAeroTheme(this);
        boolean isModernSkin = !isTv && (AnimeThemeManager.isCatppuccinTheme(this)
                || AnimeThemeManager.isYorhaTheme(this) || AnimeThemeManager.isMangaInkTheme(this)
                || AnimeThemeManager.isSakuraTheme(this));

        if (layoutMainRoot != null) {
            layoutMainRoot.setBackground(AnimeThemeManager.createRootCanvasDrawable(this));
        }
        SystemUiHelper.applySystemBarsTheme(this);

        if (ivHeaderEmblem != null && !isTv) {
            float d = getResources().getDisplayMetrics().density;
            android.view.ViewGroup.LayoutParams lp = ivHeaderEmblem.getLayoutParams();
            if (isTensura) {
                if (lp != null) {
                    int sz = Math.round(28f * d);
                    if (lp.width != sz) {
                        lp.width = sz;
                        lp.height = sz;
                        ivHeaderEmblem.setLayoutParams(lp);
                    }
                }
                ivHeaderEmblem.setImageResource(R.drawable.ic_tensura_slime_emblem);
                ivHeaderEmblem.setImageTintList(null);
                ivHeaderEmblem.setPadding(0, 0, 0, 0);
                ivHeaderEmblem.setBackground(null);
            } else if (isLiquidGlass || isClassic || isAero || isModernSkin) {
                if (lp != null) {
                    int sz = Math.round(((isLiquidGlass || isAero) ? 28f : 26f) * d);
                    if (lp.width != sz) {
                        lp.width = sz;
                        lp.height = sz;
                        ivHeaderEmblem.setLayoutParams(lp);
                    }
                }
                int pad = Math.round(5f * d);
                ivHeaderEmblem.setImageResource(R.drawable.ic_sword_cross);
                ivHeaderEmblem.setImageTintList(
                        android.content.res.ColorStateList.valueOf((isLiquidGlass || isAero) ? 0xFFEAF6FF : accent));
                ivHeaderEmblem.setPadding(pad, pad, pad, pad);
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        ivHeaderEmblem,
                        (isLiquidGlass || isAero)
                                ? AnimeThemeManager.createFrostedIconButtonDrawable(this)
                                : AnimeThemeManager.createSearchCapsuleDrawable(this));
            } else {
                if (lp != null) {
                    int sz = Math.round(24f * d);
                    if (lp.width != sz) {
                        lp.width = sz;
                        lp.height = sz;
                        ivHeaderEmblem.setLayoutParams(lp);
                    }
                }
                int pad = Math.round(4f * d);
                ivHeaderEmblem.setImageResource(R.drawable.ic_sword_cross);
                ivHeaderEmblem.setImageTintList(android.content.res.ColorStateList.valueOf(accent));
                ivHeaderEmblem.setPadding(pad, pad, pad, pad);
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        ivHeaderEmblem,
                        AnimeThemeManager.createSaoChamferedDrawable(
                                this,
                                AnimeThemeManager.getSaoSurfaceColor(),
                                AnimeThemeManager.withAlpha(accent, 0x99),
                                Color.TRANSPARENT,
                                4f,
                                1f,
                                true));
            }
        }
        int headerIconTint = (isTensura || isLiquidGlassTheme || isAero) ? 0xFFE8F4FF : accent;
        for (int btnId : new int[]{R.id.btn_downloads_trigger, R.id.btn_surprise_trigger}) {
            View headerBtn = findViewById(btnId);
            if (headerBtn instanceof ImageView) {
                ((ImageView) headerBtn).setImageTintList(android.content.res.ColorStateList.valueOf(headerIconTint));
                if (!isTv) {
                    AnimeThemeManager.applyBackgroundPreservingPadding(
                            headerBtn, AnimeThemeManager.createFrostedIconButtonDrawable(this));
                } else {
                    AnimeThemeManager.applyBackgroundPreservingPadding(
                            headerBtn, AnimeThemeManager.createTvFocusDrawable(this, false));
                }
            }
        }
        if (tvAppLogo != null) {
            tvAppLogo.setTextColor(0xFFF3F4F6);
        }
        if (tvAppLogoKanji != null) {
            tvAppLogoKanji.setTextColor(accent);
        }
        if (tvCurrentMenuBadge != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    tvCurrentMenuBadge,
                    !isTv ? AnimeThemeManager.createSaoHeaderBadgeDrawable(this)
                          : AnimeThemeManager.createSearchCapsuleDrawable(this));
            if (!isTv) {
                tvCurrentMenuBadge.setTextColor((isTensura || isLiquidGlass || isAero) ? 0xFFE8F4FF : accent);
            }
        }
        if (pbLoading != null) {
            pbLoading.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(accent));
        }
        if (btnSearchTrigger != null) {
            int searchIconTint = isLiquidGlassTheme ? headerIconTint : accent;
            for (int i = 0; i < btnSearchTrigger.getChildCount(); i++) {
                View child = btnSearchTrigger.getChildAt(i);
                if (child instanceof ImageView) {
                    ((ImageView) child).setImageTintList(android.content.res.ColorStateList.valueOf(searchIconTint));
                }
            }
            if (!isTv) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnSearchTrigger, AnimeThemeManager.createSaoHeaderSearchDrawable(this, false));
            } else {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnSearchTrigger, AnimeThemeManager.createTvFocusDrawable(this, false));
            }
        }
        if (btnCollapseSearch != null) {
            btnCollapseSearch.setImageTintList(android.content.res.ColorStateList.valueOf(isLiquidGlassTheme ? headerIconTint : accent));
            if (isTv) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnCollapseSearch, AnimeThemeManager.createTvFocusDrawable(this, false));
            }
        }
        if (layoutTopSearchFluid != null) {
            layoutTopSearchFluid.setBackground(null);
            if (isTv) {
                View searchInputBox = findViewById(R.id.layout_search_input_box);
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        searchInputBox != null ? searchInputBox : layoutTopSearchFluid,
                        AnimeThemeManager.createSearchCapsuleDrawable(this));
            } else if (layoutTopSearchFluid instanceof ViewGroup && ((ViewGroup) layoutTopSearchFluid).getChildCount() > 1) {
                View searchInputBox = ((ViewGroup) layoutTopSearchFluid).getChildAt(1);
                if (searchInputBox != null) {
                    AnimeThemeManager.applyBackgroundPreservingPadding(
                            searchInputBox, AnimeThemeManager.createSaoHeaderSearchDrawable(this, true));
                }
            }
        }
        if (!isTv && layoutAuroraTop != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    layoutAuroraTop, AnimeThemeManager.createAuroraHeaderDrawable(this, currentHeaderTopInset));
        }
        View topbarDivider = findViewById(R.id.view_topbar_divider);
        if (topbarDivider != null) {
            int dividerCenter = isLiquidGlassTheme
                    ? 0x59FFFFFF
                    : AnimeThemeManager.withAlpha(accent, isTv ? 0x4D : 0x66);
            topbarDivider.setBackground(new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0x00000000, dividerCenter, 0x00000000}));
        }
        if (!isTv && layoutContextualBar != null) {
            if (findViewById(R.id.layout_tv_side_rail) != null) {
                layoutContextualBar.setBackgroundColor(Color.TRANSPARENT);
            } else {
                int voidC = AnimeThemeManager.getVoidColor(this);
                int ctxTop = AnimeThemeManager.withAlpha(voidC, isLiquidGlass ? 0x73 : (isAero ? 0x99 : (isClassic ? 0x80 : 0xB3)));
                int ctxBot = AnimeThemeManager.withAlpha(voidC, 0x00);
                android.graphics.drawable.GradientDrawable ctxBg = new android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{ctxTop, ctxBot});
                AnimeThemeManager.applyBackgroundPreservingPadding(layoutContextualBar, ctxBg);
            }
        }
        if (btnClearHistoryAll != null) {
            if (!isTv) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnClearHistoryAll, AnimeThemeManager.createFrostedGlassButtonDrawable(this, false));
            }
            updateContextualActionButtonColor();
        }
        if (btnTokuFilter != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnTokuFilter,
                    isTv ? AnimeThemeManager.createTvFocusDrawable(this, false)
                            : AnimeThemeManager.createFrostedGlassButtonDrawable(this, false));
            btnTokuFilter.setTextColor(accent);
        }
        if (tvPageIndicator != null) {
            tvPageIndicator.setTextColor(accent);
        }
        if (isTv) {
            if (btnPrevPage != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnPrevPage, AnimeThemeManager.createTvFocusDrawable(this, false));
            }
            if (btnNextPage != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnNextPage, AnimeThemeManager.createTvFocusDrawable(this, false));
            }
            if (tvPageIndicator != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        tvPageIndicator, AnimeThemeManager.createBadgeFrostDrawable(this));
            }
        } else {
            if (layoutPagination != null) {
                float d = getResources().getDisplayMetrics().density;
                layoutPagination.setElevation((isTensura || isLiquidGlass) ? 0f : 18f * d);
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        layoutPagination, AnimeThemeManager.createPaginationBarDrawable(this));
            }
            if (btnPrevPage != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnPrevPage, AnimeThemeManager.createPageButtonDrawable(this));
            }
            if (btnNextPage != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnNextPage, AnimeThemeManager.createPageButtonDrawable(this));
            }
            if (tvPageIndicator != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        tvPageIndicator, AnimeThemeManager.createPageIndicatorDrawable(this));
            }
            float splitElev = (isTensura || isLiquidGlass) ? 0f : 10f * getResources().getDisplayMetrics().density;
            int splitBtnColor = (isTensura || isLiquidGlass || isAero) ? 0xFFE8F4FF : 0xFFF1F5F9;
            if (btnSplitPrevPage != null) {
                btnSplitPrevPage.setElevation(splitElev);
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnSplitPrevPage, AnimeThemeManager.createPerfectRatioPageDrawable(this, false));
                btnSplitPrevPage.setTextColor(splitBtnColor);
            }
            if (tvSplitPageIndicator != null) {
                tvSplitPageIndicator.setElevation(splitElev);
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        tvSplitPageIndicator, AnimeThemeManager.createPerfectRatioPageDrawable(this, true));
                tvSplitPageIndicator.setTextColor(accent);
            }
            if (btnSplitNextPage != null) {
                btnSplitNextPage.setElevation(splitElev);
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnSplitNextPage, AnimeThemeManager.createPerfectRatioPageDrawable(this, false));
                btnSplitNextPage.setTextColor(splitBtnColor);
            }
        }
        if (swipeRefresh != null) {
            swipeRefresh.setColorSchemeColors(accent);
            swipeRefresh.setProgressBackgroundColorSchemeColor(
                    isLiquidGlassTheme ? AnimeThemeManager.withAlpha(surface, 0xFF) : surface);
        }
        if (deviceNav != null) {
            deviceNav.applyTheme();
            deviceNav.onTabChanged(currentTab);
        }
        if (scrollSubFilters != null && scrollSubFilters.getVisibility() == View.VISIBLE) {
            updateSubFilterUI();
        }
        if (rvGrid != null) {
            rvGrid.getRecycledViewPool().clear();
        }
        if (gridAdapter != null && gridAdapter.getItemCount() > 0) {
            gridAdapter.notifyDataSetChanged();
        }
        if (settingsViewController != null) {
            settingsViewController.applyTheme();
        }
        applyLayoutModeChrome();
    }

    /** Menyesuaikan tipografi header, jarak, & tombol split sesuai 4 mode tata letak Mobile. */
    private void applyLayoutModeChrome() {
        if (id.shisen.app.ui.player.PlayerKeys.isTv()) return;
        String mode = AppSettings.getUiLayoutMode(this);
        boolean isEditorial = AppSettings.LAYOUT_EDITORIAL.equals(mode);
        boolean isCompact = AppSettings.LAYOUT_COMPACT.equals(mode);
        boolean isShelf = AppSettings.LAYOUT_SHELF.equals(mode);
        boolean hasSidebar = findViewById(R.id.layout_tv_side_rail) != null;
        float d = getResources().getDisplayMetrics().density;

        if (tvAppLogo != null && !hasSidebar) {
            tvAppLogo.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP,
                    isEditorial ? 19f : (isCompact ? 15.5f : (isShelf ? 17.5f : 18f)));
            tvAppLogo.setLetterSpacing(isEditorial ? 0.16f : (isCompact ? 0.06f : (isShelf ? 0.09f : 0.10f)));
        }
        if (tvAppLogoKanji != null && !hasSidebar) {
            boolean hasKanji = !TextUtils.isEmpty(getString(R.string.app_logo_kanji));
            int screenWidthDp = Math.round(getResources().getDisplayMetrics().widthPixels / d);
            tvAppLogoKanji.setVisibility((!isCompact && hasKanji && screenWidthDp >= 350) ? View.VISIBLE : View.GONE);
        }
        if (!hasSidebar) {
            int screenWidthDp = Math.round(getResources().getDisplayMetrics().widthPixels / d);
            updatePortraitHeaderCompactness(screenWidthDp, d);
        }
        if (tvCurrentMenuBadge != null) {
            tvCurrentMenuBadge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP,
                    isEditorial ? 10f : (isCompact ? 9f : 9.5f));
            tvCurrentMenuBadge.setLetterSpacing(isEditorial ? 0.09f : (isCompact ? 0.04f : 0.06f));
        }
        if (scrollSubFilters != null) {
            int padH = Math.round(12f * d);
            int padV = Math.round((isCompact ? 2f : (isEditorial || isShelf ? 6f : 5f)) * d);
            scrollSubFilters.setPadding(padH, padV, padH, padV);
        }
        int splitSize = Math.round(44f * d);
        for (TextView btn : new TextView[]{btnSplitPrevPage, tvSplitPageIndicator, btnSplitNextPage}) {
            if (btn != null && btn.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams) {
                android.view.ViewGroup.MarginLayoutParams lp = (android.view.ViewGroup.MarginLayoutParams) btn.getLayoutParams();
                if (lp.width != splitSize || lp.height != splitSize) {
                    lp.width = splitSize;
                    lp.height = splitSize;
                    btn.setLayoutParams(lp);
                }
            }
        }
    }

    /** Mencegah overflow header portrait pada layar sempit (320-399dp) dengan tombol cari ikon ringkas. */
    private void updatePortraitHeaderCompactness(int availWidthDp, float density) {
        if (btnSearchTrigger == null || id.shisen.app.ui.player.PlayerKeys.isTv()) return;
        boolean showSearchLabel = availWidthDp >= 400;
        for (int i = 0; i < btnSearchTrigger.getChildCount(); i++) {
            View child = btnSearchTrigger.getChildAt(i);
            if (child instanceof TextView) {
                child.setVisibility(showSearchLabel ? View.VISIBLE : View.GONE);
            }
        }
        int padH = Math.round((showSearchLabel ? 10f : 0f) * density);
        int padV = Math.round(8f * density);
        if (btnSearchTrigger.getPaddingLeft() != padH || btnSearchTrigger.getPaddingTop() != padV) {
            btnSearchTrigger.setPadding(padH, padV, padH, padV);
        }
    }

    /* package */ void applyUiLayoutMode() {
        if (id.shisen.app.ui.player.PlayerKeys.isTv()) return;
        syncAdapterLayoutMode(true);
        if ((currentTab == MainTab.AIRING || currentTab == MainTab.KATALOG)
                && gridAdapter != null && gridAdapter.getItemCount() > 0) {
            List<Anime> snapshot = gridAdapter.getItemsSnapshot();
            if (shouldShowHero() && !snapshot.isEmpty()) {
                Anime hero = snapshot.get(0);
                List<Anime> rest = snapshot.size() > 1 ? snapshot.subList(1, snapshot.size()) : new ArrayList<>();
                gridAdapter.updateFeed(hero, rest);
            } else {
                gridAdapter.updateFeed(null, snapshot);
            }
        }
        applyLayoutModeChrome();
        if (deviceNav != null) {
            deviceNav.updateNavigationChrome();
        }
        if (lastPaginationVisible && currentTab != MainTab.PENGATURAN && currentTab != MainTab.JADWAL) {
            updatePaginationUI(lastPaginationCount, lastPaginationPageSize, lastPaginationHasNext);
        } else {
            hideAllPaginationChrome();
        }
        if (layoutMainRoot != null) {
            layoutMainRoot.requestApplyInsets();
        }
    }

    private boolean shouldAllowSwimlanesForCurrentFeed() {
        // Mode LAYOUT_SHELF kini memakai Etalase Sorotan (Hero + grid 2 kolom), bukan swimlane horizontal.
        return false;
    }

    private void syncAdapterLayoutMode(boolean clearPool) {
        if (id.shisen.app.ui.player.PlayerKeys.isTv() || gridAdapter == null) return;
        if (clearPool && rvGrid != null) {
            rvGrid.getRecycledViewPool().clear();
        }
        if (rvGrid != null && rvGrid.getLayoutManager() instanceof GridLayoutManager) {
            GridLayoutManager glm = (GridLayoutManager) rvGrid.getLayoutManager();
            int nextSpan = calculateGridSpan();
            if (glm.getSpanCount() != nextSpan) {
                glm.setSpanCount(nextSpan);
            }
        }
        gridAdapter.setLayoutMode(AppSettings.getUiLayoutMode(this), shouldAllowSwimlanesForCurrentFeed());
    }

    private void initViews() {
        layoutMainRoot = findViewById(R.id.layout_main_root);
        layoutAuroraTop = findViewById(R.id.layout_aurora_top);
        layoutTopNormal = findViewById(R.id.layout_top_normal);
        ivHeaderEmblem = findViewById(R.id.iv_header_emblem);
        tvAppLogo = findViewById(R.id.tv_app_logo);
        tvAppLogoKanji = findViewById(R.id.tv_app_logo_kanji);
        String kanji = getString(R.string.app_logo_kanji);
        if (tvAppLogoKanji != null) {
            if (TextUtils.isEmpty(kanji)) {
                tvAppLogoKanji.setVisibility(View.GONE);
            } else {
                tvAppLogoKanji.setText(kanji);
                tvAppLogoKanji.setVisibility(View.VISIBLE);
            }
        }
        tvCurrentMenuBadge = findViewById(R.id.tv_current_menu_badge);
        pbLoading = findViewById(R.id.pb_header_loading);
        btnSearchTrigger = findViewById(R.id.btn_search_trigger);
        id.shisen.app.util.MotionHelper.attachLiquidGlassTouch(btnSearchTrigger);
        View btnSurpriseTrigger = findViewById(R.id.btn_surprise_trigger);
        if (btnSurpriseTrigger != null) {
            id.shisen.app.util.MotionHelper.attachLiquidGlassTouch(btnSurpriseTrigger);
            btnSurpriseTrigger.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                List<Anime> pool = gridAdapter != null ? gridAdapter.getItemsSnapshot() : null;
                new SurpriseCardDialog(this, pool).show();
            });
        }
        View btnDownloadsTrigger = findViewById(R.id.btn_downloads_trigger);
        if (btnDownloadsTrigger != null) {
            id.shisen.app.util.MotionHelper.attachLiquidGlassTouch(btnDownloadsTrigger);
            btnDownloadsTrigger.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                id.shisen.app.ui.dialog.DownloadsDialog.show(this);
            });
        }

        layoutTopSearchFluid = findViewById(R.id.layout_top_search_fluid);
        btnCollapseSearch = findViewById(R.id.btn_collapse_search);
        etSearch = findViewById(R.id.et_search);
        btnClearSearch = findViewById(R.id.btn_clear_search);

        layoutContextualBar = findViewById(R.id.layout_contextual_bar);
        tvContextualTitle = findViewById(R.id.tv_contextual_title);
        btnClearHistoryAll = findViewById(R.id.btn_clear_history_all);
        btnTokuFilter = findViewById(R.id.btn_toku_filter);

        scrollSubFilters = findViewById(R.id.scroll_sub_filters);
        layoutSubChips = findViewById(R.id.layout_sub_chips);

        swipeRefresh = findViewById(R.id.swipe_refresh);
        rvGrid = findViewById(R.id.rv_anime_grid);
        layoutEmpty = findViewById(R.id.layout_empty);
        tvEmptyTitle = findViewById(R.id.tv_empty_title);
        tvEmptyDesc = findViewById(R.id.tv_empty_desc);

        menuItemMusim = findViewById(R.id.menu_item_musim);
        menuItemAiring = findViewById(R.id.menu_item_airing);
        menuItemJadwal = findViewById(R.id.menu_item_jadwal);
        menuItemRiwayat = findViewById(R.id.menu_item_riwayat);
        menuItemFavorit = findViewById(R.id.menu_item_favorit);
        menuItemKatalog = findViewById(R.id.menu_item_katalog);
        menuItemGenre = findViewById(R.id.menu_item_genre);
        menuItemSettings = findViewById(R.id.menu_item_settings);

        tvMenuMusim = findViewById(R.id.tv_menu_musim);
        tvMenuAiring = findViewById(R.id.tv_menu_airing);
        tvMenuJadwal = findViewById(R.id.tv_menu_jadwal);
        tvMenuRiwayat = findViewById(R.id.tv_menu_riwayat);
        tvMenuFavorit = findViewById(R.id.tv_menu_favorit);
        tvMenuKatalog = findViewById(R.id.tv_menu_katalog);
        tvMenuGenre = findViewById(R.id.tv_menu_genre);
        tvMenuSettings = findViewById(R.id.tv_menu_settings);

        stubSettingsView = findViewById(R.id.stub_settings_view);
        scrollSettingsView = findViewById(R.id.scroll_settings_view);
        if (scrollSettingsView != null && settingsViewController == null) {
            settingsViewController = new SettingsViewController(this, scrollSettingsView);
        }

        layoutPagination = findViewById(R.id.layout_pagination);
        btnPrevPage = findViewById(R.id.btn_prev_page);
        tvPageIndicator = findViewById(R.id.tv_page_indicator);
        btnNextPage = findViewById(R.id.btn_next_page);
        btnSplitPrevPage = findViewById(R.id.btn_split_prev_page);
        tvSplitPageIndicator = findViewById(R.id.tv_split_page_indicator);
        btnSplitNextPage = findViewById(R.id.btn_split_next_page);

        applyCurrentTheme();
    }

    private void setupWindowInsets() {
        if (layoutMainRoot == null) return;
        ViewCompat.setOnApplyWindowInsetsListener(layoutMainRoot, (v, windowInsets) -> {
            androidx.core.graphics.Insets statusBars = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars());
            androidx.core.graphics.Insets displayCutout = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout());
            androidx.core.graphics.Insets navBars = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars());

            int topInset = Math.max(statusBars.top, displayCutout.top);
            int bottomInset = navBars.bottom;
            int leftInset = Math.max(navBars.left, displayCutout.left);
            int rightInset = Math.max(navBars.right, displayCutout.right);
            float density = getResources().getDisplayMetrics().density;

            boolean hasSidebar = !id.shisen.app.ui.player.PlayerKeys.isTv()
                    && findViewById(R.id.layout_tv_side_rail) != null;
            String layoutMode = id.shisen.app.ui.player.PlayerKeys.isTv()
                    ? AppSettings.LAYOUT_ORIGINAL : AppSettings.getUiLayoutMode(this);
            boolean isEditorial = AppSettings.LAYOUT_EDITORIAL.equals(layoutMode);
            boolean isCompact = AppSettings.LAYOUT_COMPACT.equals(layoutMode);
            boolean isShelf = AppSettings.LAYOUT_SHELF.equals(layoutMode);

            if (layoutAuroraTop != null) {
                currentHeaderTopInset = topInset;
                int baseDp = hasSidebar
                        ? (isEditorial ? 52 : 48)
                        : (isCompact ? 52 : (isEditorial ? 58 : 56));
                int baseHeight = Math.round(baseDp * density);
                ViewGroup.LayoutParams lp = layoutAuroraTop.getLayoutParams();
                if (lp != null && lp.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    layoutAuroraTop.setLayoutParams(lp);
                }
                layoutAuroraTop.setMinimumHeight(baseHeight + topInset);
                layoutAuroraTop.setPadding(hasSidebar ? 0 : leftInset, topInset, rightInset, 0);
                if (!id.shisen.app.ui.player.PlayerKeys.isTv()) {
                    AnimeThemeManager.applyBackgroundPreservingPadding(
                            layoutAuroraTop, AnimeThemeManager.createAuroraHeaderDrawable(this, currentHeaderTopInset));
                }
            }
            if (!hasSidebar && !id.shisen.app.ui.player.PlayerKeys.isTv()) {
                int availWidthDp = Math.round((getResources().getDisplayMetrics().widthPixels - leftInset - rightInset) / density);
                updatePortraitHeaderCompactness(availWidthDp, density);
                if (tvAppLogoKanji != null) {
                    boolean hasKanji = !TextUtils.isEmpty(getString(R.string.app_logo_kanji));
                    tvAppLogoKanji.setVisibility((!isCompact && hasKanji && availWidthDp >= 350) ? View.VISIBLE : View.GONE);
                }
            }

            if (deviceNav != null) {
                deviceNav.applyInsets(topInset, bottomInset, leftInset, rightInset, density);
            }

            boolean usesDedicatedBottomNav = !hasSidebar && AppSettings.usesBottomDockNavigation(this);
            if (rvGrid != null) {
                int bottomDp = hasSidebar ? 18 : (usesDedicatedBottomNav ? (isCompact ? 96 : (isEditorial ? 88 : 90)) : 80);
                int basePaddingBottom = (int) (bottomDp * density);
                int finalBottom = basePaddingBottom + (hasSidebar ? 0 : bottomInset);
                int basePaddingH = (int) ((isCompact ? 4 : (isEditorial ? 12 : (isShelf ? 6 : 8))) * density);
                int basePaddingTop = (int) ((isCompact ? 4 : (isEditorial ? 10 : (isShelf ? 8 : 6))) * density);
                rvGrid.setPadding((hasSidebar ? 0 : leftInset) + basePaddingH, basePaddingTop, rightInset + basePaddingH, finalBottom);
            }
            if (!id.shisen.app.ui.player.PlayerKeys.isTv()) {
                int splitBottomDp = usesDedicatedBottomNav ? (isCompact ? 76 : (isShelf ? 73 : 71)) : 14;
                int splitBottom = Math.round(splitBottomDp * density) + (hasSidebar ? 0 : bottomInset);
                for (TextView btn : new TextView[]{btnSplitPrevPage, tvSplitPageIndicator, btnSplitNextPage}) {
                    if (btn != null && btn.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) btn.getLayoutParams();
                        if (lp.bottomMargin != splitBottom) {
                            lp.bottomMargin = splitBottom;
                            btn.setLayoutParams(lp);
                        }
                    }
                }
            }
            if (scrollSettingsView != null && !id.shisen.app.ui.player.PlayerKeys.isTv()) {
                int settingsBottom = usesDedicatedBottomNav
                        ? ((int) ((isCompact ? 92 : 84) * density) + bottomInset)
                        : ((int) ((hasSidebar ? 24 : 84) * density) + bottomInset);
                scrollSettingsView.setPadding(
                        scrollSettingsView.getPaddingLeft(),
                        scrollSettingsView.getPaddingTop(),
                        scrollSettingsView.getPaddingRight(),
                        settingsBottom);
            }

            return windowInsets;
        });
    }

    private void setupRecyclerView() {
        if (gridAdapter == null) {
            gridAdapter = new AnimeAdapter(this);
        }
        gridAdapter.setOnSwimlaneMoreClickListener(tag -> {
            if ("schedule".equals(tag)) {
                selectMenuItem(MainTab.JADWAL);
            } else if ("airing".equals(tag)) {
                selectMenuItem(MainTab.AIRING);
            } else {
                selectMenuItem(MainTab.KATALOG);
            }
        });
        gridAdapter.setLayoutMode(AppSettings.getUiLayoutMode(this), shouldAllowSwimlanesForCurrentFeed());
        int gridSpan = calculateGridSpan();
        GridLayoutManager glm = new GridLayoutManager(this, gridSpan);
        glm.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                int type = gridAdapter.getItemViewType(position);
                if (type == AnimeAdapter.VIEW_TYPE_HERO
                        || type == AnimeAdapter.VIEW_TYPE_HEADER
                        || type == AnimeAdapter.VIEW_TYPE_SWIMLANE) {
                    return glm.getSpanCount(); // Spans full columns for Hero, Headers, & Swimlanes
                }
                return 1;
            }
        });
        rvGrid.setLayoutManager(glm);
        rvGrid.setItemViewCacheSize(12);
        rvGrid.setAdapter(gridAdapter);
        applyMotionPreference();

        // Auto-Fold floating pagination (bar Original & tombol 1:1 Split Bottom-Dock) saat scroll
        rvGrid.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                if (!isFloatingPaginationVisible()) return;

                if (newState == RecyclerView.SCROLL_STATE_DRAGGING || newState == RecyclerView.SCROLL_STATE_SETTLING) {
                    mainHandler.removeCallbacks(expandPaginationRunnable);
                    setPaginationFolded(true);
                } else if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    mainHandler.removeCallbacks(expandPaginationRunnable);
                    mainHandler.postDelayed(expandPaginationRunnable, 300);
                }
            }

            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                if (!isFloatingPaginationVisible()) return;

                if (Math.abs(dy) > 6 && !isPaginationFolded) {
                    mainHandler.removeCallbacks(expandPaginationRunnable);
                    setPaginationFolded(true);
                }
            }
        });
    }

    private int calculateGridSpan() {
        float density = getResources().getDisplayMetrics().density;
        int widthDp = (int) (getResources().getDisplayMetrics().widthPixels / density);
        if (deviceNav != null) {
            return deviceNav.getGridSpan(widthDp);
        }
        if (widthDp >= 920) return 5;
        if (widthDp >= 640) return 4;
        if (widthDp >= 480) return 3;
        return 2;
    }

    @Override
    public void onConfigurationChanged(@NonNull android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (!id.shisen.app.ui.player.PlayerKeys.isTv() && newConfig.orientation != lastBoundOrientation) {
            rebindOrientationLayout(newConfig.orientation);
            return;
        }
        if (rvGrid != null && rvGrid.getLayoutManager() instanceof GridLayoutManager) {
            ((GridLayoutManager) rvGrid.getLayoutManager()).setSpanCount(calculateGridSpan());
            if (gridAdapter != null) {
                gridAdapter.notifyDataSetChanged();
            }
        }
        if (layoutMainRoot != null) {
            layoutMainRoot.requestApplyInsets();
        }
    }

    private void rebindOrientationLayout(int newOrientation) {
        String savedSearch = etSearch != null ? etSearch.getText().toString() : "";
        boolean wasSearchExpanded = isSearchExpanded;
        boolean wasEmpty = layoutEmpty != null && layoutEmpty.getVisibility() == View.VISIBLE;

        lastBoundOrientation = newOrientation;
        // Putus referensi DeviceNav & lazy SettingsView sebelum setContentView() orientasi baru
        deviceNav = null;
        settingsViewController = null;
        scrollSettingsView = null;
        stubSettingsView = null;
        lastAppliedThemeVersion = -1;
        setContentView(R.layout.activity_main);
        SystemUiHelper.applySystemBarsTheme(this);

        initViews();
        deviceNav = new id.shisen.app.ui.DeviceNav(this);
        deviceNav.init(getWindow().getDecorView());
        setupWindowInsets();
        setupRecyclerView();

        // Pulihkan query sebelum setupListeners() agar TextWatcher tidak memicu fetch ulang
        if (etSearch != null && !savedSearch.isEmpty()) {
            etSearch.setText(savedSearch);
            etSearch.setSelection(savedSearch.length());
        }
        if (btnClearSearch != null) {
            btnClearSearch.setVisibility(savedSearch.trim().isEmpty() ? View.GONE : View.VISIBLE);
        }

        setupListeners();

        if (wasSearchExpanded) {
            isSearchExpanded = true;
            if (layoutTopNormal != null) layoutTopNormal.setVisibility(View.GONE);
            if (layoutTopSearchFluid != null) {
                layoutTopSearchFluid.setVisibility(View.VISIBLE);
                layoutTopSearchFluid.setAlpha(1.0f);
            }
        }

        updateTabsUI();
        updateSubFilterUI();

        if (currentTab == MainTab.PENGATURAN) {
            if (swipeRefresh != null) swipeRefresh.setVisibility(View.GONE);
            hideAllPaginationChrome();
            if (scrollSubFilters != null) scrollSubFilters.setVisibility(View.GONE);
            if (layoutContextualBar != null) layoutContextualBar.setVisibility(View.GONE);
            ensureSettingsViewInflated();
            if (scrollSettingsView != null) scrollSettingsView.setVisibility(View.VISIBLE);
            if (settingsViewController != null) settingsViewController.refreshUI();
        } else {
            if (scrollSettingsView != null) scrollSettingsView.setVisibility(View.GONE);
            if (swipeRefresh != null) swipeRefresh.setVisibility(View.VISIBLE);
            if (wasEmpty) {
                if (layoutEmpty != null) layoutEmpty.setVisibility(View.VISIBLE);
                if (tvEmptyTitle != null) tvEmptyTitle.setText(R.string.empty_no_data_title);
                if (tvEmptyDesc != null) tvEmptyDesc.setText(R.string.empty_no_data_desc);
                hideAllPaginationChrome();
            } else if (lastPaginationVisible) {
                updatePaginationUI(lastPaginationCount, lastPaginationPageSize, lastPaginationHasNext);
            }
        }

        if (layoutMainRoot != null) {
            layoutMainRoot.requestApplyInsets();
        }
    }

    private void setupListeners() {
        swipeRefresh.setOnChildScrollUpCallback((parent, child) ->
                rvGrid != null && rvGrid.canScrollVertically(-1));
        swipeRefresh.setOnRefreshListener(() -> {
            currentPage = 1;
            loadCurrentFeed();
        });

        // Pagination buttons (shared Original bar + 1:1 Split buttons)
        View.OnClickListener prevPageListener = v -> {
            if (currentPage > 1) {
                HapticHelper.performClick(v);
                if (id.shisen.app.ui.player.PlayerKeys.isTv()) focusGridOnNextLoad = true;
                pendingGridLayoutAnim = true;
                currentPage--;
                loadCurrentFeed();
                rvGrid.scrollToPosition(0);
            }
        };
        View.OnClickListener nextPageListener = v -> {
            if (!lastPaginationHasNext) return;
            HapticHelper.performClick(v);
            if (id.shisen.app.ui.player.PlayerKeys.isTv()) focusGridOnNextLoad = true;
            pendingGridLayoutAnim = true;
            currentPage++;
            loadCurrentFeed();
            rvGrid.scrollToPosition(0);
        };
        View.OnClickListener expandFoldedListener = v -> {
            if (isPaginationFolded) {
                HapticHelper.performClick(v);
                mainHandler.removeCallbacks(expandPaginationRunnable);
                setPaginationFolded(false);
            }
        };

        if (btnPrevPage != null) btnPrevPage.setOnClickListener(prevPageListener);
        if (btnSplitPrevPage != null) btnSplitPrevPage.setOnClickListener(prevPageListener);
        if (btnNextPage != null) btnNextPage.setOnClickListener(nextPageListener);
        if (btnSplitNextPage != null) btnSplitNextPage.setOnClickListener(nextPageListener);
        if (layoutPagination != null) layoutPagination.setOnClickListener(expandFoldedListener);
        if (tvSplitPageIndicator != null) tvSplitPageIndicator.setOnClickListener(expandFoldedListener);

        // 1. Folded Floating Menu Triggers (Bottom-Right FAB + Scrim)
        // 7 Menu Items
        if (menuItemMusim != null) menuItemMusim.setOnClickListener(v -> selectMenuItem(MainTab.MUSIM));
        if (menuItemAiring != null) menuItemAiring.setOnClickListener(v -> selectMenuItem(MainTab.AIRING));
        if (menuItemJadwal != null) menuItemJadwal.setOnClickListener(v -> selectMenuItem(MainTab.JADWAL));
        if (menuItemRiwayat != null) menuItemRiwayat.setOnClickListener(v -> selectMenuItem(MainTab.RIWAYAT));
        if (menuItemFavorit != null) menuItemFavorit.setOnClickListener(v -> selectMenuItem(MainTab.FAVORIT));
        if (menuItemKatalog != null) menuItemKatalog.setOnClickListener(v -> selectMenuItem(MainTab.KATALOG));
        if (menuItemGenre != null) menuItemGenre.setOnClickListener(v -> selectMenuItem(MainTab.GENRE));

        if (menuItemSettings != null) {
            menuItemSettings.setOnClickListener(v -> selectMenuItem(MainTab.PENGATURAN));
        }

        View.OnClickListener checkUpdateClick = v -> {
            HapticHelper.performClick(v);
            AppUpdateManager.getInstance().checkUpdate(this, true);
        };
        if (tvAppLogo != null) {
            tvAppLogo.setOnClickListener(checkUpdateClick);
        }
        if (ivHeaderEmblem != null) {
            ivHeaderEmblem.setOnClickListener(checkUpdateClick);
        }

        // 2. Dynamic Fluid Searchbar Transitions
        btnSearchTrigger.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            expandFluidSearch();
        });

        btnCollapseSearch.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            collapseFluidSearch();
        });

        // Search text watcher & debouncing
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s.toString().trim();
                btnClearSearch.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);

                if (searchDebounceRunnable != null) {
                    mainHandler.removeCallbacks(searchDebounceRunnable);
                }
                if (suppressSearchWatch) return;
                if (!q.isEmpty() && q.length() >= 3) {
                    searchDebounceRunnable = () -> performSearch(q);
                    mainHandler.postDelayed(searchDebounceRunnable, 500);
                } else if (before > 0 && q.isEmpty()) {
                    loadCurrentFeed();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        btnClearSearch.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            if (etSearch != null) etSearch.requestFocus();
            etSearch.setText("");
            loadCurrentFeed();
        });

        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                String q = etSearch.getText().toString().trim();
                if (!q.isEmpty()) {
                    hideKeyboard();
                    focusGridOnNextLoad = true;
                    performSearch(q);
                }
                return true;
            }
            return false;
        });

        etSearch.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    hideKeyboard();
                    if (focusFirstGridItem()) {
                        return true;
                    }
                    if (rvGrid != null) {
                        return rvGrid.requestFocus();
                    }
                } else if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    return true;
                } else if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                    int sel = etSearch.getSelectionStart();
                    if (sel <= 0 && btnCollapseSearch != null) {
                        btnCollapseSearch.requestFocus();
                        return true;
                    }
                } else if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                    String q = etSearch.getText().toString().trim();
                    if (!q.isEmpty()) {
                        hideKeyboard();
                        focusGridOnNextLoad = true;
                        performSearch(q);
                        return true;
                    }
                }
            }
            return false;
        });

        if (btnCollapseSearch != null) {
            btnCollapseSearch.setOnKeyListener((v, keyCode, event) -> {
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                        etSearch.requestFocus();
                        return true;
                    } else if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                        hideKeyboard();
                        if (focusFirstGridItem()) {
                            return true;
                        }
                    } else if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                        return true;
                    } else if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                        if (deviceNav != null) {
                            View railSearch = findViewById(R.id.btn_search_trigger);
                            if (railSearch != null) {
                                railSearch.requestFocus();
                                return true;
                            }
                        }
                    }
                }
                return false;
            });
        }

        // 3. Contextual Action Button (Riwayat: Hapus Semua, Katalog: Reset Filter, Genre: Pilih Genre)
        btnClearHistoryAll.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            if (isTokusatsuMode ? (currentTokuTab == TokuTab.RIWAYAT) : (currentTab == MainTab.RIWAYAT)) {
                AlertDialog dialog = new AlertDialog.Builder(this)
                        .setTitle(R.string.dialog_clear_history_title)
                        .setMessage(R.string.dialog_clear_history_msg)
                        .setPositiveButton(R.string.action_clear_all, (d, which) -> {
                            new Thread(() -> {
                                MenatapDatabase.getInstance(this).clearAllHistory();
                                mainHandler.post(() -> {
                                    Toast.makeText(this, R.string.toast_history_cleared, Toast.LENGTH_SHORT).show();
                                    loadCurrentFeed();
                                });
                            }).start();
                        })
                        .setNegativeButton(R.string.dialog_cancel, null)
                        .create();
                id.shisen.app.util.SystemUiHelper.setupDialogBounds(dialog, this);
                dialog.show();
            } else if (isTokusatsuMode && currentTokuTab == TokuTab.KATALOG) {
                resetTokuFilterState();
                updateTabsUI();
                updateSubFilterUI();
                loadCurrentFeed();
            } else if (currentTab == MainTab.KATALOG) {
                if (isCatalogFilterActive()) {
                    resetCatalogFilterState();
                    updateTabsUI();
                    updateSubFilterUI();
                    loadCurrentFeed();
                } else {
                    showCatalogFilterDialog();
                }
            } else if (currentTab == MainTab.GENRE) {
                showGenreSelectorDialog();
            }
        });

        if (btnTokuFilter != null) {
            btnTokuFilter.setOnClickListener(v -> {
                if (isTokusatsuMode && currentTokuTab == TokuTab.KATALOG) {
                    HapticHelper.performClick(v);
                    showTokuCatalogFilterDialog(null);
                }
            });
        }

        if (tvContextualTitle != null) {
            tvContextualTitle.setOnClickListener(v -> {
                if (isTokusatsuMode && currentTokuTab == TokuTab.KATALOG) {
                    HapticHelper.performClick(v);
                    showTokuCatalogFilterDialog(null);
                } else if (currentTab == MainTab.KATALOG) {
                    HapticHelper.performClick(v);
                    showCatalogFilterDialog();
                } else if (currentTab == MainTab.GENRE) {
                    HapticHelper.performClick(v);
                    showGenreSelectorDialog();
                }
            });
        }
    }

    private void setupBackHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isSearchExpanded) {
                    collapseFluidSearch();
                    if (deviceNav != null) {
                        deviceNav.handleBackPressed();
                    }
                    return;
                }
                if (deviceNav != null && deviceNav.handleBackPressed()) {
                    return;
                }
                if (currentTab != MainTab.MUSIM) {
                    selectTab(MainTab.MUSIM);
                    if (menuItemMusim != null && id.shisen.app.ui.player.PlayerKeys.isTv()) {
                        menuItemMusim.requestFocus();
                    }
                    return;
                }
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
                setEnabled(true);
            }
        });
    }

    public void toggleTokusatsuMode() {
        setTokusatsuMode(!isTokusatsuMode);
    }

    public void setTokusatsuMode(boolean enabled) {
        if (isTokusatsuMode == enabled) return;
        isTokusatsuMode = enabled;
        AppSettings.setTokusatsuMode(this, enabled);
        currentPage = 1;
        if (isSearchExpanded || (etSearch != null && etSearch.getText().length() > 0)) {
            collapseSearchInternal(false);
        }
        if (enabled) {
            currentTokuTab = TokuTab.KATALOG;
            selectedTokuCategory = "Semua";
            selectedTokuFormat = "ALL";
            selectedTokuStatus = "ALL";
            refreshTokuCategoriesAsync();
            updateModeUI();
            selectTokuTab(TokuTab.KATALOG);
        } else {
            currentTab = MainTab.MUSIM;
            updateModeUI();
            selectTab(MainTab.MUSIM);
        }
        id.shisen.app.util.MotionHelper.animateBadgePulse(tvCurrentMenuBadge);
    }

    private void refreshTokuCategoriesAsync() {
        TokuplayClient.getCategories(this, new TokuplayClient.Callback<List<String>>() {
            @Override
            public void onSuccess(List<String> result) {
                if (result == null || result.isEmpty()) return;
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    tokuCategories.clear();
                    tokuCategories.addAll(result);
                    if (isTokusatsuMode && currentTokuTab == TokuTab.KATALOG) {
                        updateSubFilterUI();
                    }
                });
            }

            @Override
            public void onError(Throwable t) {}
        });
    }

    private void updateModeUI() {
        if (etSearch != null) {
            etSearch.setHint(isTokusatsuMode ? R.string.toku_search_hint : R.string.menu_search);
        }
        if (tvMenuKatalog != null) {
            tvMenuKatalog.setText(isTokusatsuMode ? R.string.toku_menu_catalog : R.string.menu_catalog);
        }
        View btnSurprise = findViewById(R.id.btn_surprise_trigger);
        if (btnSurprise != null) {
            btnSurprise.setVisibility(isTokusatsuMode ? View.GONE : View.VISIBLE);
        }
        if (deviceNav != null) {
            deviceNav.updateNavigationChrome();
            deviceNav.onTabChanged(currentTab);
        }
    }

    public void selectTokuTab(TokuTab tab) {
        if (tab == null) tab = TokuTab.KATALOG;
        currentTokuTab = tab;
        currentPage = 1;
        pendingGridLayoutAnim = (tab != TokuTab.PENGATURAN);
        if (isSearchExpanded || (etSearch != null && etSearch.getText().length() > 0)) {
            collapseSearchInternal(false);
        }
        updateTabsUI();
        updateSubFilterUI();
        loadCurrentFeed();
        if (tab == TokuTab.PENGATURAN) {
            id.shisen.app.util.MotionHelper.animateContentSwitch(scrollSettingsView);
        } else if (id.shisen.app.ui.player.PlayerKeys.isTv() || rvGrid == null || rvGrid.getLayoutAnimation() == null) {
            id.shisen.app.util.MotionHelper.animateContentSwitch(rvGrid);
        }
    }

    public void selectMenuItem(MainTab tab) {
        if (isTokusatsuMode) {
            switch (tab) {
                case RIWAYAT:
                    selectTokuTab(TokuTab.RIWAYAT);
                    break;
                case FAVORIT:
                    selectTokuTab(TokuTab.FAVORIT);
                    break;
                case PENGATURAN:
                    selectTokuTab(TokuTab.PENGATURAN);
                    break;
                case KATALOG:
                    if (currentTokuTab == TokuTab.KATALOG) {
                        if (deviceNav != null) {
                            deviceNav.onTabChanged(tab);
                        }
                        showTokuCatalogFilterDialog(null);
                    } else {
                        selectTokuTab(TokuTab.KATALOG);
                    }
                    break;
                default:
                    break;
            }
            return;
        }
        if (tab == MainTab.GENRE) {
            if (deviceNav != null) {
                deviceNav.handleBackPressed();
            }
            showGenreSelectorDialog();
            return;
        }
        if (tab == MainTab.KATALOG && currentTab == MainTab.KATALOG) {
            if (deviceNav != null) {
                deviceNav.onTabChanged(tab);
            }
            showCatalogFilterDialog();
            return;
        }
        selectTab(tab);
    }

    private void ensureSettingsViewInflated() {
        if (scrollSettingsView == null && stubSettingsView != null) {
            scrollSettingsView = stubSettingsView.inflate();
            stubSettingsView = null;
        }
        if (scrollSettingsView != null && settingsViewController == null) {
            settingsViewController = new SettingsViewController(this, scrollSettingsView);
        }
        if (layoutMainRoot != null && scrollSettingsView != null) {
            layoutMainRoot.requestApplyInsets();
        }
    }

    private void selectTab(MainTab tab) {
        currentTab = tab;
        currentPage = 1;
        pendingGridLayoutAnim = (tab != MainTab.PENGATURAN);
        if (isSearchExpanded || (etSearch != null && etSearch.getText().length() > 0)) {
            collapseSearchInternal(false);
        }
        updateTabsUI();
        updateSubFilterUI();
        loadCurrentFeed();
        if (tab == MainTab.PENGATURAN) {
            id.shisen.app.util.MotionHelper.animateContentSwitch(scrollSettingsView);
        } else if (id.shisen.app.ui.player.PlayerKeys.isTv() || rvGrid == null || rvGrid.getLayoutAnimation() == null) {
            id.shisen.app.util.MotionHelper.animateContentSwitch(rvGrid);
        }
    }

    private void updateTabsUI() {
        if (deviceNav != null) {
            deviceNav.onTabChanged(currentTab);
        }
        if (tvCurrentMenuBadge != null) {
            String badge = "";
            if (isTokusatsuMode) {
                switch (currentTokuTab) {
                    case RIWAYAT: badge = getString(R.string.badge_history); break;
                    case FAVORIT: badge = getString(R.string.badge_favorites); break;
                    case PENGATURAN: badge = getString(R.string.menu_settings); break;
                    case KATALOG:
                    default:
                        badge = getString(R.string.toku_badge_catalog);
                        break;
                }
            } else {
                switch (currentTab) {
                    case MUSIM: badge = getString(R.string.badge_this_season); break;
                    case AIRING: badge = getString(R.string.badge_airing); break;
                    case JADWAL: badge = getString(R.string.badge_schedule); break;
                    case RIWAYAT: badge = getString(R.string.badge_history); break;
                    case FAVORIT: badge = getString(R.string.badge_favorites); break;
                    case KATALOG: badge = getString(R.string.badge_catalog); break;
                    case GENRE: badge = getString(R.string.badge_genre); break;
                    case PENGATURAN: badge = getString(R.string.menu_settings); break;
                }
            }
            tvCurrentMenuBadge.setText(badge);
        }
    }

    // --- DYNAMIC FLUID SEARCHBOX LOGIC ---

    private void expandFluidSearch() {
        if (isSearchExpanded) return;
        isSearchExpanded = true;
        if (deviceNav != null) deviceNav.onTabChanged(currentTab);

        layoutTopNormal.animate().cancel();
        layoutTopNormal.animate()
                .alpha(0f)
                .setDuration(150)
                .withEndAction(() -> layoutTopNormal.setVisibility(View.GONE))
                .start();

        layoutTopSearchFluid.animate().cancel();
        layoutTopSearchFluid.setVisibility(View.VISIBLE);
        layoutTopSearchFluid.setAlpha(0f);
        if (id.shisen.app.util.MotionHelper.isLiquidGlassMotionActive(this)) {
            layoutTopSearchFluid.setScaleX(0.94f);
            layoutTopSearchFluid.animate()
                    .alpha(1.0f)
                    .scaleX(1.0f)
                    .setDuration(420L)
                    .setInterpolator(id.shisen.app.util.MotionHelper.LIQUID_SPRING)
                    .withLayer()
                    .start();
            View searchBox = id.shisen.app.ui.player.PlayerKeys.isTv()
                    ? findViewById(R.id.layout_search_input_box)
                    : ((layoutTopSearchFluid instanceof ViewGroup && ((ViewGroup) layoutTopSearchFluid).getChildCount() > 1)
                            ? ((ViewGroup) layoutTopSearchFluid).getChildAt(1)
                            : layoutTopSearchFluid);
            View sheenTarget = searchBox != null ? searchBox : layoutTopSearchFluid;
            sheenTarget.post(() -> id.shisen.app.util.MotionHelper.playGlassSheen(sheenTarget, true));
        } else {
            layoutTopSearchFluid.setScaleX(1.0f);
            layoutTopSearchFluid.animate().alpha(1.0f).setDuration(200).start();
        }

        etSearch.requestFocus();
        mainHandler.postDelayed(this::showKeyboard, 100);
    }

    public void collapseFluidSearch() {
        collapseSearchInternal(true);
    }

    private void collapseSearchInternal(boolean reloadIfCleared) {
        if (searchDebounceRunnable != null) {
            mainHandler.removeCallbacks(searchDebounceRunnable);
        }
        boolean wasExpanded = isSearchExpanded;
        isSearchExpanded = false;
        hideKeyboard();

        String prevQuery = etSearch != null ? etSearch.getText().toString().trim() : "";
        if (etSearch != null && etSearch.getText().length() > 0) {
            suppressSearchWatch = true;
            etSearch.setText("");
            suppressSearchWatch = false;
        }

        if (wasExpanded && layoutTopSearchFluid != null && layoutTopNormal != null) {
            layoutTopSearchFluid.animate().cancel();
            layoutTopSearchFluid.animate()
                    .alpha(0f)
                    .setDuration(150)
                    .withEndAction(() -> {
                        layoutTopSearchFluid.setVisibility(View.GONE);
                        layoutTopSearchFluid.setScaleX(1.0f);
                    })
                    .start();

            layoutTopNormal.animate().cancel();
            layoutTopNormal.setVisibility(View.VISIBLE);
            layoutTopNormal.setAlpha(0f);
            layoutTopNormal.animate().alpha(1.0f).setDuration(200).start();
        }

        if (reloadIfCleared && !prevQuery.isEmpty()) {
            loadCurrentFeed();
        }
    }

    private void showKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && getCurrentFocus() != null) {
            imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        }
    }

    // --- CONTEXTUAL SUB-FILTER BAR (Tatap Parity) ---

    private void updateSubFilterUI() {
        updateSubFilterUI(null);
    }

    private void updateSubFilterUI(Object focusChipTag) {
        layoutSubChips.removeAllViews();

        if (isTokusatsuMode) {
            if (currentTokuTab == TokuTab.KATALOG) {
                layoutContextualBar.setVisibility(View.VISIBLE);
                tvContextualTitle.setText(getTokuFilterSummary());
                if (btnTokuFilter != null) {
                    btnTokuFilter.setVisibility(View.VISIBLE);
                }
                btnClearHistoryAll.setText(getString(R.string.action_reset));
                btnClearHistoryAll.setVisibility(isTokuFilterActive() ? View.VISIBLE : View.GONE);
                updateContextualActionButtonColor();
            } else {
                if (btnTokuFilter != null) {
                    btnTokuFilter.setVisibility(View.GONE);
                }
            }
            scrollSubFilters.setVisibility(View.GONE);
            return;
        }
        if (btnTokuFilter != null) {
            btnTokuFilter.setVisibility(View.GONE);
        }

        if (currentTab == MainTab.AIRING) {
            layoutContextualBar.setVisibility(View.GONE);
            scrollSubFilters.setVisibility(View.VISIBLE);

            String[] lanes = {"ALL", "CUR", "PREV", "LONG"};
            String[] laneLabels = {
                    getString(R.string.lane_all),
                    getString(R.string.lane_cur),
                    getString(R.string.lane_prev),
                    getString(R.string.lane_long)
            };
            for (int i = 0; i < lanes.length; i++) {
                final String l = lanes[i];
                boolean isSelected = l.equalsIgnoreCase(selectedAiringLane);

                TextView chip = createSubFilterChip(laneLabels[i], isSelected);
                chip.setTag(l);
                chip.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    selectedAiringLane = l;
                    currentPage = 1;
                    updateSubFilterUI(l);
                    loadCurrentFeed();
                });
                layoutSubChips.addView(chip);
            }
        } else if (currentTab == MainTab.JADWAL) {
            layoutContextualBar.setVisibility(View.GONE);
            scrollSubFilters.setVisibility(View.VISIBLE);

            Calendar wibNow = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"));
            int todayWib = wibNow.get(Calendar.DAY_OF_WEEK);
            String[] dayNames = getDayNames();

            for (int i = 0; i < dayNames.length; i++) {
                final int calDay = DAYS_CALENDAR[i];
                boolean isSelected = (calDay == selectedDayOfWeek);
                String label = dayNames[i] + (calDay == todayWib ? getString(R.string.day_today_suffix) : "");

                TextView chip = createSubFilterChip(label, isSelected);
                chip.setTag(calDay);
                chip.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    selectedDayOfWeek = calDay;
                    currentPage = 1;
                    updateSubFilterUI(calDay);
                    loadCurrentFeed();
                });
                layoutSubChips.addView(chip);
            }
        } else if (currentTab == MainTab.KATALOG) {
            layoutContextualBar.setVisibility(View.VISIBLE);
            tvContextualTitle.setText(getCatalogFilterSummary());
            btnClearHistoryAll.setText(isCatalogFilterActive() ? getString(R.string.action_reset) : getString(R.string.action_filter));
            btnClearHistoryAll.setVisibility(View.VISIBLE);
            updateContextualActionButtonColor();
            scrollSubFilters.setVisibility(View.VISIBLE);

            // 1. Primary Action Chip: Open Full Cross-Filter Dialog
            TextView btnFilterDialog = createSubFilterChip("⚙ " + getString(R.string.action_filter), isCatalogFilterActive());
            btnFilterDialog.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                showCatalogFilterDialog();
            });
            layoutSubChips.addView(btnFilterDialog);

            // Separator
            View div = new View(this);
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                    (int) (1.5 * getResources().getDisplayMetrics().density),
                    (int) (18 * getResources().getDisplayMetrics().density)
            );
            dLp.setMargins((int) (4 * getResources().getDisplayMetrics().density), 0, (int) (8 * getResources().getDisplayMetrics().density), 0);
            div.setLayoutParams(dLp);
            div.setBackgroundColor(AnimeThemeManager.getBorderColor(this));
            layoutSubChips.addView(div);

            // Quick Sort Chips
            String[] sorts = {"popularity", "score", "latest", "trending", "az", "most_favorite"};
            String[] sortLabels = {
                    getString(R.string.sort_popular),
                    getString(R.string.sort_score),
                    getString(R.string.sort_recent),
                    getString(R.string.sort_trending),
                    getString(R.string.sort_alpha),
                    getString(R.string.sort_favorites)
            };
            for (int i = 0; i < sorts.length; i++) {
                final String s = sorts[i];
                boolean isSelected = s.equalsIgnoreCase(filterCatalogSort);

                TextView chip = createSubFilterChip(sortLabels[i], isSelected);
                chip.setTag(s);
                chip.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    filterCatalogSort = s;
                    currentPage = 1;
                    updateSubFilterUI(s);
                    loadCurrentFeed();
                });
                layoutSubChips.addView(chip);
            }
        } else if (currentTab == MainTab.GENRE) {
            layoutContextualBar.setVisibility(View.VISIBLE);
            tvContextualTitle.setText(getString(R.string.label_genre_title, selectedGenre.toUpperCase(Locale.US)));
            btnClearHistoryAll.setText(getString(R.string.action_select_genre));
            btnClearHistoryAll.setVisibility(View.VISIBLE);
            updateContextualActionButtonColor();
            scrollSubFilters.setVisibility(View.VISIBLE);

            // 1. Primary Action Chip: Open Genre Selector Dialog
            TextView btnPickGenre = createSubFilterChip("🔍 " + getString(R.string.action_select_genre), true);
            btnPickGenre.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                showGenreSelectorDialog();
            });
            layoutSubChips.addView(btnPickGenre);

            // Separator
            View div = new View(this);
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                    (int) (1.5 * getResources().getDisplayMetrics().density),
                    (int) (18 * getResources().getDisplayMetrics().density)
            );
            dLp.setMargins((int) (4 * getResources().getDisplayMetrics().density), 0, (int) (8 * getResources().getDisplayMetrics().density), 0);
            div.setLayoutParams(dLp);
            div.setBackgroundColor(AnimeThemeManager.getBorderColor(this));
            layoutSubChips.addView(div);

            // Top Quick Genres for Instant Access
            String[] quickGenres = {
                    "Action", "Adventure", "Comedy", "Drama", "Fantasy", "Isekai",
                    "Magic", "Mecha", "Romance", "Sci-Fi", "Slice of Life", "Sports",
                    "Supernatural", "Thriller", "Psychological", "Horror", "Mystery"
            };
            for (String genre : quickGenres) {
                boolean isSelected = genre.equalsIgnoreCase(selectedGenre);

                TextView chip = createSubFilterChip(genre, isSelected);
                chip.setTag(genre);
                chip.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    selectedGenre = genre;
                    currentPage = 1;
                    updateSubFilterUI(genre);
                    loadCurrentFeed();
                });
                layoutSubChips.addView(chip);
            }
        } else {
            scrollSubFilters.setVisibility(View.GONE);
        }

        if (focusChipTag != null && id.shisen.app.ui.player.PlayerKeys.isTv()) {
            for (int i = 0; i < layoutSubChips.getChildCount(); i++) {
                View child = layoutSubChips.getChildAt(i);
                if (child != null && focusChipTag.equals(child.getTag())) {
                    child.requestFocus();
                    break;
                }
            }
        }
    }

    private boolean isCatalogFilterActive() {
        return !"popularity".equals(filterCatalogSort) ||
                !filterCatalogYear.isEmpty() ||
                !filterCatalogSeason.isEmpty() ||
                !filterCatalogMonth.isEmpty() ||
                !filterCatalogType.isEmpty() ||
                !filterCatalogStatus.isEmpty();
    }

    private String getCatalogFilterSummary() {
        List<String> parts = new ArrayList<>();
        if ("score".equals(filterCatalogSort)) parts.add(getString(R.string.sort_score).toUpperCase(Locale.US));
        else if ("latest".equals(filterCatalogSort)) parts.add(getString(R.string.sort_recent).toUpperCase(Locale.US));
        else if ("trending".equals(filterCatalogSort)) parts.add(getString(R.string.sort_trending).toUpperCase(Locale.US));
        else if ("az".equals(filterCatalogSort)) parts.add(getString(R.string.sort_alpha).toUpperCase(Locale.US));
        else if ("most_favorite".equals(filterCatalogSort)) parts.add(getString(R.string.sort_favorites).toUpperCase(Locale.US));
        else parts.add(getString(R.string.sort_popular).toUpperCase(Locale.US));

        if (!filterCatalogYear.isEmpty()) parts.add(filterCatalogYear.toUpperCase(Locale.US));
        if (!filterCatalogSeason.isEmpty()) {
            if ("spring".equals(filterCatalogSeason)) parts.add(getString(R.string.season_spring).toUpperCase(Locale.US));
            else if ("summer".equals(filterCatalogSeason)) parts.add(getString(R.string.season_summer).toUpperCase(Locale.US));
            else if ("fall".equals(filterCatalogSeason)) parts.add(getString(R.string.season_fall).toUpperCase(Locale.US));
            else if ("winter".equals(filterCatalogSeason)) parts.add(getString(R.string.season_winter).toUpperCase(Locale.US));
            else parts.add(filterCatalogSeason.toUpperCase(Locale.US));
        }
        if (!filterCatalogMonth.isEmpty()) {
            int[] monthRes = {
                    0,
                    R.string.month_1, R.string.month_2, R.string.month_3, R.string.month_4,
                    R.string.month_5, R.string.month_6, R.string.month_7, R.string.month_8,
                    R.string.month_9, R.string.month_10, R.string.month_11, R.string.month_12
            };
            try {
                int mi = Integer.parseInt(filterCatalogMonth);
                if (mi >= 1 && mi <= 12) {
                    String raw = getString(monthRes[mi]);
                    int parenIdx = raw.indexOf(" (");
                    parts.add((parenIdx > 0 ? raw.substring(0, parenIdx) : raw).toUpperCase(Locale.US));
                }
            } catch (Exception ignored) {}
        }
        if (!filterCatalogType.isEmpty()) parts.add(filterCatalogType.toUpperCase(Locale.US));
        if (!filterCatalogStatus.isEmpty()) {
            parts.add("releasing".equals(filterCatalogStatus) ? getString(R.string.status_airing).toUpperCase(Locale.US) : getString(R.string.status_finished).toUpperCase(Locale.US));
        }
        return getString(R.string.badge_catalog).toUpperCase(Locale.US) + ": " + TextUtils.join(" · ", parts);
    }

    private boolean isTokuFilterActive() {
        return !"Semua".equalsIgnoreCase(selectedTokuCategory) ||
                !"ALL".equalsIgnoreCase(selectedTokuFormat) ||
                !"ALL".equalsIgnoreCase(selectedTokuStatus);
    }

    private String getTokuFormatLabel(String format) {
        if ("TV".equalsIgnoreCase(format)) return getString(R.string.toku_format_series);
        if ("MOVIE".equalsIgnoreCase(format)) return getString(R.string.toku_format_movie);
        if ("SPECIAL".equalsIgnoreCase(format)) return getString(R.string.toku_format_special);
        return getString(R.string.toku_format_all);
    }

    private String getTokuStatusLabel(String status) {
        if ("ONGOING".equalsIgnoreCase(status)) return getString(R.string.toku_status_ongoing);
        if ("FINISHED".equalsIgnoreCase(status)) return getString(R.string.status_finished);
        return getString(R.string.toku_format_all);
    }

    private String getTokuFilterSummary() {
        List<String> parts = new ArrayList<>();
        if (!"Semua".equalsIgnoreCase(selectedTokuCategory)) {
            parts.add(selectedTokuCategory.toUpperCase(Locale.US));
        }
        if (!"ALL".equalsIgnoreCase(selectedTokuFormat)) {
            parts.add(getTokuFormatLabel(selectedTokuFormat).toUpperCase(Locale.US));
        }
        if (!"ALL".equalsIgnoreCase(selectedTokuStatus)) {
            parts.add(getTokuStatusLabel(selectedTokuStatus).toUpperCase(Locale.US));
        }
        if (parts.isEmpty()) {
            parts.add(getString(R.string.toku_format_all).toUpperCase(Locale.US));
        }
        return getString(R.string.toku_badge_catalog).toUpperCase(Locale.US) + ": " + TextUtils.join(" · ", parts);
    }

    private void resetTokuFilterState() {
        selectedTokuCategory = "Semua";
        selectedTokuFormat = "ALL";
        selectedTokuStatus = "ALL";
        currentPage = 1;
    }

    private void showTokuCatalogFilterDialog(String initialSection) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_toku_filter);
        setupDialogWindowBounds(dialog);

        final String[] tempCat = new String[]{selectedTokuCategory};
        final String[] tempFmt = new String[]{selectedTokuFormat};
        final String[] tempStatus = new String[]{selectedTokuStatus};

        interface TokuChipAction {
            void onSelect(String val);
        }

        float d = getResources().getDisplayMetrics().density;
        int marginEndPx = (int) (6 * d);
        int onAccent = AnimeThemeManager.getOnAccentTextColor(this);
        int subtleText = ContextCompat.getColor(this, R.color.text_frost_subtle);

        class TokuGroupHelper {
            View bind(LinearLayout container, String[] values, String[] labels, String current, TokuChipAction action) {
                if (container == null) return null;
                container.removeAllViews();
                View firstView = null;
                for (int i = 0; i < values.length; i++) {
                    final int idx = i;
                    boolean selected = values[i].equalsIgnoreCase(current);
                    TextView chip = createSubFilterChip(labels[i], selected);
                    chip.setSelected(selected);
                    chip.setFocusable(true);
                    chip.setClickable(true);
                    id.shisen.app.util.TvFocusHelper.attachFocusScale(chip, 1.05f);
                    LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) chip.getLayoutParams();
                    lp.setMargins(0, 0, marginEndPx, 0);
                    chip.setLayoutParams(lp);
                    chip.setOnClickListener(v -> {
                        HapticHelper.performClick(v);
                        for (int j = 0; j < container.getChildCount(); j++) {
                            View child = container.getChildAt(j);
                            if (child instanceof TextView) {
                                TextView tv = (TextView) child;
                                boolean nowSel = (j == idx);
                                tv.setSelected(nowSel);
                                AnimeThemeManager.applyBackgroundPreservingPadding(tv, AnimeThemeManager.createChipDrawable(MainActivity.this, nowSel));
                                tv.setTextColor(nowSel ? onAccent : subtleText);
                            }
                        }
                        action.onSelect(values[idx]);
                    });
                    container.addView(chip);
                    if (i == 0) firstView = chip;
                }
                return firstView;
            }
        }
        TokuGroupHelper helper = new TokuGroupHelper();

        List<String> catList = tokuCategories.isEmpty() ? TokuplayClient.DEFAULT_CATEGORIES : tokuCategories;
        boolean catFound = false;
        for (String c : catList) {
            if (c != null && c.equalsIgnoreCase(tempCat[0])) {
                tempCat[0] = c;
                catFound = true;
                break;
            }
        }
        if (!catFound) {
            tempCat[0] = "Semua";
        }
        String[] catVals = catList.toArray(new String[0]);
        String[] catLabels = new String[catVals.length];
        for (int i = 0; i < catVals.length; i++) {
            catLabels[i] = "Semua".equalsIgnoreCase(catVals[i]) ? getString(R.string.toku_format_all) : catVals[i];
        }
        View firstFranchise = helper.bind(dialog.findViewById(R.id.group_toku_franchise), catVals, catLabels, tempCat[0], val -> tempCat[0] = val);

        String[] fmtVals = {"ALL", "TV", "MOVIE", "SPECIAL"};
        String[] fmtLabels = {
                getString(R.string.toku_format_all),
                getString(R.string.toku_format_series),
                getString(R.string.toku_format_movie),
                getString(R.string.toku_format_special)
        };
        View firstFormat = helper.bind(dialog.findViewById(R.id.group_toku_format), fmtVals, fmtLabels, tempFmt[0], val -> tempFmt[0] = val);

        String[] statusVals = {"ALL", "ONGOING", "FINISHED"};
        String[] statusLabels = {
                getString(R.string.toku_format_all),
                getString(R.string.toku_status_ongoing),
                getString(R.string.status_finished)
        };
        View firstStatus = helper.bind(dialog.findViewById(R.id.group_toku_status), statusVals, statusLabels, tempStatus[0], val -> tempStatus[0] = val);

        View btnClose = dialog.findViewById(R.id.btn_close_toku_dialog);
        View btnReset = dialog.findViewById(R.id.btn_reset_toku_filter);
        View btnApply = dialog.findViewById(R.id.btn_apply_toku_filter);

        if (btnClose != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnClose,
                    id.shisen.app.ui.player.PlayerKeys.isTv()
                            ? AnimeThemeManager.createTvFocusDrawable(this, false)
                            : AnimeThemeManager.createFrostedIconButtonDrawable(this));
            btnClose.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                dialog.dismiss();
            });
        }

        if (btnReset != null) {
            btnReset.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                dialog.dismiss();
                resetTokuFilterState();
                currentTokuTab = TokuTab.KATALOG;
                if (id.shisen.app.ui.player.PlayerKeys.isTv()) focusGridOnNextLoad = true;
                updateTabsUI();
                updateSubFilterUI();
                loadCurrentFeed();
            });
        }

        if (btnApply != null) {
            btnApply.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                dialog.dismiss();
                selectedTokuCategory = tempCat[0];
                selectedTokuFormat = tempFmt[0];
                selectedTokuStatus = tempStatus[0];
                currentTokuTab = TokuTab.KATALOG;
                currentPage = 1;
                if (id.shisen.app.ui.player.PlayerKeys.isTv()) focusGridOnNextLoad = true;
                updateTabsUI();
                updateSubFilterUI();
                loadCurrentFeed();
            });
        }

        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            if (btnClose != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnClose, 1.05f);
            if (btnReset != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnReset, 1.05f);
            if (btnApply != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnApply, 1.05f);
            View targetFocus = "format".equals(initialSection) ? firstFormat
                    : ("status".equals(initialSection) ? firstStatus : firstFranchise);
            if (targetFocus != null) {
                targetFocus.post(targetFocus::requestFocus);
            }
        }

        dialog.show();
    }

    private void resetCatalogFilterState() {
        filterCatalogSort = "popularity";
        filterCatalogYear = "";
        filterCatalogSeason = "";
        filterCatalogMonth = "";
        filterCatalogType = "";
        filterCatalogStatus = "";
        currentPage = 1;
    }

    private void setupDialogWindowBounds(Dialog dialog) {
        SystemUiHelper.setupCustomDialogBounds(dialog, this);
    }

    private void showCatalogFilterDialog() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_catalog_filter);
        setupDialogWindowBounds(dialog);

        final String[] tempSort = new String[]{filterCatalogSort};
        final String[] tempYear = new String[]{filterCatalogYear};
        final String[] tempSeason = new String[]{filterCatalogSeason};
        final String[] tempMonth = new String[]{filterCatalogMonth};
        final String[] tempType = new String[]{filterCatalogType};
        final String[] tempStatus = new String[]{filterCatalogStatus};

        interface ChipSelectAction {
            void onSelect(String val);
        }

        class ChipGroupHelper {
            void bind(int[] ids, String[] values, String current, ChipSelectAction action) {
                for (int i = 0; i < ids.length; i++) {
                    final int idx = i;
                    TextView chip = dialog.findViewById(ids[i]);
                    if (chip == null) continue;
                    chip.setFocusable(true);
                    chip.setClickable(true);
                    id.shisen.app.util.TvFocusHelper.attachFocusScale(chip, 1.05f);
                    boolean selected = values[i].equals(current);
                    int onAccent = AnimeThemeManager.getOnAccentTextColor(MainActivity.this);
                    int subtleText = ContextCompat.getColor(MainActivity.this, R.color.text_frost_subtle);
                    chip.setSelected(selected);
                    AnimeThemeManager.applyBackgroundPreservingPadding(chip, AnimeThemeManager.createChipDrawable(MainActivity.this, selected));
                    chip.setTextColor(selected ? onAccent : subtleText);
                    if (chip.getCompoundDrawables()[0] != null) {
                        chip.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(selected ? onAccent : subtleText));
                    }
                    chip.setOnClickListener(v -> {
                        HapticHelper.performClick(v);
                        int onAccentClick = AnimeThemeManager.getOnAccentTextColor(MainActivity.this);
                        for (int j = 0; j < ids.length; j++) {
                            TextView c = dialog.findViewById(ids[j]);
                            if (c != null) {
                                boolean nowSel = (j == idx);
                                c.setSelected(nowSel);
                                AnimeThemeManager.applyBackgroundPreservingPadding(c, AnimeThemeManager.createChipDrawable(MainActivity.this, nowSel));
                                c.setTextColor(nowSel ? onAccentClick : subtleText);
                                if (c.getCompoundDrawables()[0] != null) {
                                    c.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(nowSel ? onAccentClick : subtleText));
                                }
                            }
                        }
                        action.onSelect(values[idx]);
                    });
                }
            }
        }
        ChipGroupHelper helper = new ChipGroupHelper();

        // 1. Sort
        int[] sortIds = new int[]{
                R.id.chip_sort_pop, R.id.chip_sort_score, R.id.chip_sort_latest,
                R.id.chip_sort_trending, R.id.chip_sort_az, R.id.chip_sort_fav
        };
        String[] sortVals = new String[]{"popularity", "score", "latest", "trending", "az", "most_favorite"};
        helper.bind(sortIds, sortVals, tempSort[0], val -> tempSort[0] = val);

        // 2. Year
        int[] yearIds = new int[]{
                R.id.chip_year_all, R.id.chip_year_2026, R.id.chip_year_2025, R.id.chip_year_2024,
                R.id.chip_year_2023, R.id.chip_year_2022, R.id.chip_year_2021, R.id.chip_year_2020,
                R.id.chip_year_2015_2019, R.id.chip_year_2010_2014, R.id.chip_year_2000_2009, R.id.chip_year_classic
        };
        String[] yearVals = new String[]{
                "", "2026", "2025", "2024", "2023", "2022", "2021", "2020",
                "2015-2019", "2010-2014", "2000-2009", "<2000"
        };
        helper.bind(yearIds, yearVals, tempYear[0], val -> tempYear[0] = val);

        // 3. Season
        int[] seasonIds = new int[]{
                R.id.chip_season_all, R.id.chip_season_spring, R.id.chip_season_summer,
                R.id.chip_season_fall, R.id.chip_season_winter
        };
        String[] seasonVals = new String[]{"", "spring", "summer", "fall", "winter"};
        helper.bind(seasonIds, seasonVals, tempSeason[0], val -> tempSeason[0] = val);

        // 4. Month
        int[] monthIds = new int[]{
                R.id.chip_month_all, R.id.chip_month_1, R.id.chip_month_2, R.id.chip_month_3,
                R.id.chip_month_4, R.id.chip_month_5, R.id.chip_month_6, R.id.chip_month_7,
                R.id.chip_month_8, R.id.chip_month_9, R.id.chip_month_10, R.id.chip_month_11, R.id.chip_month_12
        };
        String[] monthVals = new String[]{"", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"};
        helper.bind(monthIds, monthVals, tempMonth[0], val -> tempMonth[0] = val);

        // 5. Type
        int[] typeIds = new int[]{
                R.id.chip_type_all, R.id.chip_type_tv, R.id.chip_type_movie,
                R.id.chip_type_ova, R.id.chip_type_ona, R.id.chip_type_special
        };
        String[] typeVals = new String[]{"", "tv", "movie", "ova", "ona", "special"};
        helper.bind(typeIds, typeVals, tempType[0], val -> tempType[0] = val);

        // 6. Status
        int[] statusIds = new int[]{
                R.id.chip_status_all, R.id.chip_status_airing, R.id.chip_status_completed
        };
        String[] statusVals = new String[]{"", "releasing", "completed"};
        helper.bind(statusIds, statusVals, tempStatus[0], val -> tempStatus[0] = val);

        // Action Buttons
        View btnClose = dialog.findViewById(R.id.btn_close_catalog_dialog);
        View btnReset = dialog.findViewById(R.id.btn_reset_catalog_filter);
        View btnApply = dialog.findViewById(R.id.btn_apply_catalog_filter);

        if (btnClose != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnClose,
                    id.shisen.app.ui.player.PlayerKeys.isTv()
                            ? AnimeThemeManager.createTvFocusDrawable(this, false)
                            : AnimeThemeManager.createFrostedIconButtonDrawable(this));
            btnClose.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                dialog.dismiss();
            });
        }

        if (btnReset != null) {
            btnReset.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                dialog.dismiss();
                resetCatalogFilterState();
                currentTab = MainTab.KATALOG;
                currentPage = 1;
                if (id.shisen.app.ui.player.PlayerKeys.isTv()) focusGridOnNextLoad = true;
                updateTabsUI();
                updateSubFilterUI();
                loadCurrentFeed();
            });
        }

        if (btnApply != null) {
            btnApply.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                dialog.dismiss();
                filterCatalogSort = tempSort[0];
                filterCatalogYear = tempYear[0];
                filterCatalogSeason = tempSeason[0];
                filterCatalogMonth = tempMonth[0];
                filterCatalogType = tempType[0];
                filterCatalogStatus = tempStatus[0];
                currentTab = MainTab.KATALOG;
                currentPage = 1;
                if (id.shisen.app.ui.player.PlayerKeys.isTv()) focusGridOnNextLoad = true;
                updateTabsUI();
                updateSubFilterUI();
                loadCurrentFeed();
            });
        }

        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            if (btnClose != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnClose, 1.05f);
            if (btnReset != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnReset, 1.05f);
            if (btnApply != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnApply, 1.05f);
            View firstChip = dialog.findViewById(R.id.chip_sort_pop);
            if (firstChip != null) {
                firstChip.post(firstChip::requestFocus);
            }
        }

        dialog.show();
    }

    private void showGenreSelectorDialog() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_genre_selector);
        setupDialogWindowBounds(dialog);

        EditText etFilter = dialog.findViewById(R.id.et_filter_genre);
        RecyclerView rvGenres = dialog.findViewById(R.id.rv_genres);
        Button btnClose = dialog.findViewById(R.id.btn_close_genre_dialog);
        Button btnDismiss = dialog.findViewById(R.id.btn_dismiss_genre);
        Button btnReset = dialog.findViewById(R.id.btn_reset_genre_filter);

        rvGenres.setLayoutManager(new GridLayoutManager(this, 2));
        GenreChipAdapter genreAdapter = new GenreChipAdapter((slug, title) -> {
            dialog.dismiss();
            setGenreFilter(title);
        });
        rvGenres.setAdapter(genreAdapter);
        boolean safeMode = AppSettings.isSafeMode(this);
        List<GenreItem> visibleGenres = new ArrayList<>();
        for (GenreItem item : TATAP_GENRES) {
            if (!safeMode || !"ecchi".equalsIgnoreCase(item.slug)) {
                visibleGenres.add(item);
            }
        }
        genreAdapter.setData(visibleGenres);

        if (btnClose != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnClose,
                    id.shisen.app.ui.player.PlayerKeys.isTv()
                            ? AnimeThemeManager.createTvFocusDrawable(this, false)
                            : AnimeThemeManager.createFrostedIconButtonDrawable(this));
            btnClose.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                dialog.dismiss();
            });
        }
        if (btnDismiss != null) {
            btnDismiss.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                dialog.dismiss();
            });
        }
        if (btnReset != null) {
            btnReset.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                dialog.dismiss();
                selectedGenre = "Action";
                currentTab = MainTab.GENRE;
                currentPage = 1;
                updateTabsUI();
                updateSubFilterUI();
                loadCurrentFeed();
            });
        }

        if (etFilter != null) {
            etFilter.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    genreAdapter.filter(s != null ? s.toString() : "");
                }
                @Override
                public void afterTextChanged(Editable s) {}
            });
        }

        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            if (btnClose != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnClose, 1.05f);
            if (btnDismiss != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnDismiss, 1.05f);
            if (btnReset != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnReset, 1.05f);
            rvGenres.post(() -> {
                RecyclerView.ViewHolder firstVh = rvGenres.findViewHolderForAdapterPosition(0);
                if (firstVh != null && firstVh.itemView.requestFocus()) {
                    return;
                }
                rvGenres.requestFocus();
            });
        }

        dialog.setOnDismissListener(d -> {
            if (deviceNav != null) {
                deviceNav.onTabChanged(currentTab);
            }
        });
        dialog.show();
    }

    private void setGenreFilter(String title) {
        selectedGenre = title;
        currentTab = MainTab.GENRE;
        currentPage = 1;
        if (id.shisen.app.ui.player.PlayerKeys.isTv()) focusGridOnNextLoad = true;
        updateTabsUI();
        updateSubFilterUI();
        loadCurrentFeed();
    }

    public static class GenreChipAdapter extends RecyclerView.Adapter<GenreChipAdapter.ViewHolder> {
        private final List<GenreItem> allGenres = new ArrayList<>();
        private final List<GenreItem> filteredList = new ArrayList<>();
        private final OnGenreClickListener listener;

        public interface OnGenreClickListener {
            void onGenreClick(String slug, String title);
        }

        public GenreChipAdapter(OnGenreClickListener listener) {
            this.listener = listener;
        }

        public void setData(List<GenreItem> data) {
            allGenres.clear();
            filteredList.clear();
            if (data != null) {
                allGenres.addAll(data);
                filteredList.addAll(data);
            }
            notifyDataSetChanged();
        }

        public void filter(String query) {
            filteredList.clear();
            if (query == null || query.trim().isEmpty()) {
                filteredList.addAll(allGenres);
            } else {
                String q = query.toLowerCase(Locale.US).trim();
                for (GenreItem item : allGenres) {
                    if (item.title.toLowerCase(Locale.US).contains(q) || item.slug.toLowerCase(Locale.US).contains(q)) {
                        filteredList.add(item);
                    }
                }
            }
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_genre_chip, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            GenreItem item = filteredList.get(position);
            holder.tvName.setText(item.title);
            holder.tvName.setBackgroundColor(Color.TRANSPARENT);
            holder.tvName.setTextColor(0xFFF1F5F9);
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    holder.itemView,
                    AnimeThemeManager.createChipDrawable(holder.itemView.getContext(), false));
            holder.itemView.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                if (listener != null) listener.onGenreClick(item.slug, item.title);
            });
        }

        @Override
        public int getItemCount() {
            return filteredList.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName;
            ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tv_genre_name);
                id.shisen.app.util.TvFocusHelper.attachFocusScale(itemView, 1.05f);
            }
        }
    }

    private TextView createSubFilterChip(String text, boolean isSelected) {
        float density = getResources().getDisplayMetrics().density;
        TextView chip = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.setMarginEnd(Math.round(8f * density));
        chip.setLayoutParams(lp);
        chip.setMinHeight(Math.round(40f * density));
        chip.setMaxLines(1);
        chip.setEllipsize(TextUtils.TruncateAt.END);
        chip.setText(text);
        chip.setTextSize(11.5f);
        chip.setGravity(android.view.Gravity.CENTER);
        chip.setFocusable(true);
        chip.setClickable(true);
        id.shisen.app.util.TvFocusHelper.attachFocusScale(chip, 1.06f);

        chip.setSelected(isSelected);
        if (isSelected) {
            chip.setBackground(AnimeThemeManager.createChipDrawable(this, true));
            chip.setTextColor(AnimeThemeManager.getOnAccentTextColor(this));
            chip.setTypeface(null, android.graphics.Typeface.BOLD);
        } else {
            chip.setBackground(AnimeThemeManager.createChipDrawable(this, false));
            chip.setTextColor(AnimeThemeManager.isLiquidGlassTheme(this)
                    ? 0xFFDCEEFB
                    : ContextCompat.getColor(this, R.color.text_frost_subtle));
            chip.setTypeface(null, android.graphics.Typeface.NORMAL);
        }
        int padH = Math.round(12f * density);
        int padV = Math.round(8f * density);
        chip.setPadding(padH, padV, padH, padV);
        return chip;
    }

    private void updateContextualActionButtonColor() {
        if (btnClearHistoryAll == null) return;
        boolean isHistoryDanger = isTokusatsuMode
                ? (currentTokuTab == TokuTab.RIWAYAT)
                : (currentTab == MainTab.RIWAYAT);
        btnClearHistoryAll.setTextColor(isHistoryDanger ? 0xFFF87171 : AnimeThemeManager.getPrimaryAccentColor(this));
    }

    private void setLoading(boolean loading) {
        pbLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (!loading) {
            swipeRefresh.setRefreshing(false);
        }
    }

    private boolean usesSplitPagination() {
        return !id.shisen.app.ui.player.PlayerKeys.isTv()
                && deviceNav != null
                && deviceNav.isUsingBottomDock()
                && tvSplitPageIndicator != null;
    }

    private boolean isFloatingPaginationVisible() {
        return usesSplitPagination()
                ? (tvSplitPageIndicator != null && tvSplitPageIndicator.getVisibility() == View.VISIBLE)
                : (layoutPagination != null && layoutPagination.getVisibility() == View.VISIBLE);
    }

    private void hideAllPaginationChrome() {
        mainHandler.removeCallbacks(expandPaginationRunnable);
        isPaginationFolded = false;
        if (layoutPagination != null) {
            layoutPagination.animate().cancel();
            layoutPagination.setVisibility(View.GONE);
        }
        setSplitButtonsVisibility(View.GONE);
        if (deviceNav != null) deviceNav.syncFabPaginationOffset();
    }

    private void setSplitButtonsVisibility(int visibility) {
        TextView[] buttons = {btnSplitPrevPage, tvSplitPageIndicator, btnSplitNextPage};
        for (TextView btn : buttons) {
            if (btn != null) {
                btn.animate().cancel();
                btn.setVisibility(visibility);
                if (visibility == View.VISIBLE) {
                    btn.setScaleX(1.0f);
                    btn.setScaleY(1.0f);
                    btn.setTranslationY(0f);
                }
            }
        }
    }

    private void animateSplitSideButton(TextView btn, boolean folded, float expandedAlpha) {
        if (btn == null) return;
        btn.animate().cancel();
        if (folded) {
            btn.animate()
                    .alpha(0f)
                    .scaleX(0.72f)
                    .scaleY(0.72f)
                    .translationY(12f)
                    .setDuration(180)
                    .setInterpolator(new DecelerateInterpolator(1.6f))
                    .withEndAction(() -> {
                        if (isPaginationFolded) {
                            btn.setVisibility(View.INVISIBLE);
                        }
                    })
                    .start();
        } else {
            btn.setVisibility(View.VISIBLE);
            btn.animate()
                    .alpha(expandedAlpha)
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .translationY(0f)
                    .setDuration(220)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private void setPaginationFolded(boolean folded) {
        if (id.shisen.app.ui.player.PlayerKeys.isTv() || findViewById(R.id.layout_tv_side_rail) != null) {
            return;
        }
        if (usesSplitPagination()) {
            if (isPaginationFolded == folded || tvSplitPageIndicator == null || tvSplitPageIndicator.getVisibility() != View.VISIBLE) {
                return;
            }
            isPaginationFolded = folded;
            animateSplitSideButton(btnSplitPrevPage, folded, currentPage > 1 ? 1.0f : 0.35f);
            animateSplitSideButton(btnSplitNextPage, folded, lastPaginationHasNext ? 1.0f : 0.35f);
            tvSplitPageIndicator.animate().cancel();
            tvSplitPageIndicator.animate()
                    .alpha(folded ? 0.70f : 1.0f)
                    .scaleX(folded ? 0.90f : 1.0f)
                    .scaleY(folded ? 0.90f : 1.0f)
                    .setDuration(folded ? 180 : 220)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
            return;
        }
        if (isPaginationFolded == folded || layoutPagination == null || layoutPagination.getVisibility() != View.VISIBLE) {
            return;
        }
        isPaginationFolded = folded;

        Transition transition = new AutoTransition()
                .setDuration(200)
                .setInterpolator(new DecelerateInterpolator(1.6f));
        TransitionManager.beginDelayedTransition(layoutPagination, transition);

        if (folded) {
            if (btnPrevPage != null) btnPrevPage.setVisibility(View.GONE);
            if (btnNextPage != null) btnNextPage.setVisibility(View.GONE);
            layoutPagination.animate()
                    .alpha(0.72f)
                    .scaleX(0.96f)
                    .scaleY(0.96f)
                    .setDuration(200)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        } else {
            if (btnPrevPage != null) {
                btnPrevPage.setVisibility(View.VISIBLE);
                boolean canPrev = currentPage > 1;
                btnPrevPage.setEnabled(canPrev);
                btnPrevPage.setAlpha(canPrev ? 1.0f : 0.4f);
            }
            if (btnNextPage != null) {
                btnNextPage.setVisibility(View.VISIBLE);
            }
            layoutPagination.animate()
                    .alpha(1.0f)
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .setDuration(220)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private void updatePaginationUI(int currentCount, int pageSize) {
        updatePaginationUI(currentCount, pageSize, currentCount >= pageSize);
    }

    private void updatePaginationUI(int currentCount, int pageSize, boolean hasNextPage) {
        lastPaginationCount = currentCount;
        lastPaginationPageSize = pageSize;
        lastPaginationHasNext = hasNextPage;
        lastPaginationVisible = true;
        mainHandler.removeCallbacks(expandPaginationRunnable);
        isPaginationFolded = false;

        if (usesSplitPagination()) {
            if (layoutPagination != null) layoutPagination.setVisibility(View.GONE);
            if (deviceNav != null) deviceNav.syncFabPaginationOffset();
            setSplitButtonsVisibility(View.VISIBLE);
            if (btnSplitPrevPage != null) {
                boolean canPrev = currentPage > 1;
                btnSplitPrevPage.setEnabled(canPrev);
                btnSplitPrevPage.setAlpha(canPrev ? 1.0f : 0.35f);
            }
            if (tvSplitPageIndicator != null) {
                tvSplitPageIndicator.setText(String.valueOf(currentPage));
                tvSplitPageIndicator.setAlpha(1.0f);
            }
            if (btnSplitNextPage != null) {
                boolean canNext = hasNextPage;
                btnSplitNextPage.setEnabled(canNext);
                btnSplitNextPage.setAlpha(canNext ? 1.0f : 0.35f);
            }
            return;
        }

        setSplitButtonsVisibility(View.GONE);
        if (layoutPagination == null) return;
        layoutPagination.setVisibility(View.VISIBLE);
        layoutPagination.setAlpha(1.0f);
        if (deviceNav != null) deviceNav.syncFabPaginationOffset();
        if (tvPageIndicator != null) {
            tvPageIndicator.setText(getString(R.string.page_indicator_format, currentPage));
        }
        boolean prevLostFocus = false;
        boolean nextLostFocus = false;
        if (btnPrevPage != null) {
            btnPrevPage.setText(getString(R.string.page_prev));
            btnPrevPage.setVisibility(View.VISIBLE);
            boolean canPrev = currentPage > 1;
            prevLostFocus = !canPrev && btnPrevPage.hasFocus();
            btnPrevPage.setEnabled(canPrev);
            btnPrevPage.setFocusable(canPrev);
            btnPrevPage.setAlpha(canPrev ? 1.0f : 0.4f);
        }
        if (btnNextPage != null) {
            btnNextPage.setText(getString(R.string.page_next));
            btnNextPage.setVisibility(View.VISIBLE);
            boolean canNext = hasNextPage;
            nextLostFocus = !canNext && btnNextPage.hasFocus();
            btnNextPage.setEnabled(canNext);
            btnNextPage.setFocusable(canNext);
            btnNextPage.setAlpha(canNext ? 1.0f : 0.4f);
        }
        if (id.shisen.app.ui.player.PlayerKeys.isTv() && (prevLostFocus || nextLostFocus)) {
            if (!focusFirstGridItem()) {
                if (prevLostFocus && btnNextPage != null && btnNextPage.isFocusable()) {
                    btnNextPage.requestFocus();
                } else if (nextLostFocus && btnPrevPage != null && btnPrevPage.isFocusable()) {
                    btnPrevPage.requestFocus();
                }
            }
        }
    }

    private String getCurrentCacheKey() {
        return getCacheKeyForPage(currentPage);
    }

    private String getCacheKeyForPage(int page) {
        if (isTokusatsuMode) {
            // TokuplayClient mengelola cache memory + FeedCache sendiri
            return null;
        }
        String safeSuffix = "_safe" + (AppSettings.isSafeMode(this) ? 1 : 0);
        String searchQuery = etSearch.getText().toString().trim();
        if (!searchQuery.isEmpty()) {
            return "feed_search_" + searchQuery.toLowerCase(Locale.US).trim() + "_p" + page + safeSuffix;
        }
        if (currentTab == MainTab.MUSIM) {
            return "feed_musim_p" + page + safeSuffix;
        } else if (currentTab == MainTab.AIRING) {
            return "feed_airing_" + selectedAiringLane + "_p" + page + safeSuffix;
        } else if (currentTab == MainTab.JADWAL) {
            return "feed_jadwal_" + selectedDayOfWeek + safeSuffix;
        } else if (currentTab == MainTab.KATALOG) {
            return "feed_katalog_" + filterCatalogSort + "_" + filterCatalogYear + "_" + filterCatalogSeason +
                    "_" + filterCatalogMonth + "_" + filterCatalogType + "_" + filterCatalogStatus + "_p" + page + safeSuffix;
        } else if (currentTab == MainTab.GENRE) {
            return "feed_genre_" + selectedGenre + "_p" + page + safeSuffix;
        }
        return null;
    }

    private void renderFeedList(List<Anime> rawList, boolean hasNextPage, int pageSize) {
        final List<Anime> result = AppSettings.filterSafe(this, rawList);
        syncAdapterLayoutMode(false);
        if (result != null && !result.isEmpty()) {
            layoutEmpty.setVisibility(View.GONE);
            rvGrid.setVisibility(View.VISIBLE);

            if (shouldShowHero()) {
                Anime hero = result.get(0);
                List<Anime> gridList = (result.size() > 1) ? result.subList(1, result.size()) : new ArrayList<>();
                gridAdapter.updateFeed(hero, gridList);
            } else {
                gridAdapter.updateFeed(null, result);
            }
            if (pendingGridLayoutAnim) {
                pendingGridLayoutAnim = false;
                if (rvGrid != null && !id.shisen.app.ui.player.PlayerKeys.isTv()
                        && !id.shisen.app.util.MotionHelper.isReducedMotion(this)
                        && rvGrid.getLayoutAnimation() != null) {
                    rvGrid.animate().cancel();
                    rvGrid.setAlpha(1f);
                    rvGrid.setTranslationY(0f);
                    rvGrid.scheduleLayoutAnimation();
                }
            }

            if (currentTab != MainTab.JADWAL) {
                updatePaginationUI(result.size(), pageSize, hasNextPage);
            } else {
                lastPaginationVisible = false;
                hideAllPaginationChrome();
            }
            applyPendingTvFocus(true);
        } else {
            pendingGridLayoutAnim = false;
            lastPaginationVisible = false;
            gridAdapter.updateFeed(null, new ArrayList<>());
            layoutEmpty.setVisibility(View.VISIBLE);
            tvEmptyTitle.setText(R.string.empty_no_data_title);
            tvEmptyDesc.setText(R.string.empty_no_data_desc);
            hideAllPaginationChrome();
            applyPendingTvFocus(false);
        }
    }

    private void loadCurrentFeed() {
        final int reqSeq = ++feedLoadSeq;
        boolean isSettings = isTokusatsuMode ? (currentTokuTab == TokuTab.PENGATURAN) : (currentTab == MainTab.PENGATURAN);
        if (isSettings) {
            setLoading(false);
            if (swipeRefresh != null) swipeRefresh.setVisibility(View.GONE);
            hideAllPaginationChrome();
            if (scrollSubFilters != null) scrollSubFilters.setVisibility(View.GONE);
            if (layoutContextualBar != null) layoutContextualBar.setVisibility(View.GONE);
            ensureSettingsViewInflated();
            if (scrollSettingsView != null) scrollSettingsView.setVisibility(View.VISIBLE);
            if (settingsViewController != null) settingsViewController.refreshUI();
            return;
        }

        if (scrollSettingsView != null) scrollSettingsView.setVisibility(View.GONE);
        if (swipeRefresh != null) swipeRefresh.setVisibility(View.VISIBLE);

        String searchQuery = etSearch.getText().toString().trim();
        if (!searchQuery.isEmpty()) {
            performSearch(searchQuery, currentPage);
            return;
        }

        final String cacheKey = getCurrentCacheKey();
        if (cacheKey != null) {
            FeedCache.CachePayload cached = FeedCache.getInstance(this).getMemoryImmediate(cacheKey);
            if (cached != null && !cached.items.isEmpty()) {
                renderFeedList(cached.items, cached.hasNextPage, currentTab == MainTab.MUSIM ? 35 : 40);
                boolean needsRevalidate = swipeRefresh.isRefreshing() || FeedCache.isRevalidationNeeded(cached);
                if (!needsRevalidate) {
                    swipeRefresh.setRefreshing(false);
                    return;
                }
                dispatchCurrentTabFeed(reqSeq, cacheKey, true);
                return;
            }
            setLoading(true);
            final boolean isRefresh = swipeRefresh.isRefreshing();
            FeedCache.getInstance(this).getDiskAsync(cacheKey, diskPayload -> mainHandler.post(() -> {
                if (reqSeq != feedLoadSeq || isFinishing() || isDestroyed()) return;
                if (diskPayload != null && !diskPayload.items.isEmpty()) {
                    renderFeedList(diskPayload.items, diskPayload.hasNextPage, currentTab == MainTab.MUSIM ? 35 : 40);
                    boolean needsRevalidate = isRefresh || FeedCache.isRevalidationNeeded(diskPayload);
                    if (!needsRevalidate) {
                        setLoading(false);
                        return;
                    }
                    dispatchCurrentTabFeed(reqSeq, cacheKey, true);
                } else {
                    dispatchCurrentTabFeed(reqSeq, cacheKey, false);
                }
            }));
            return;
        }

        setLoading(true);
        dispatchCurrentTabFeed(reqSeq, null, false);
    }

    private void dispatchCurrentTabFeed(int reqSeq, String cacheKey, boolean hasStaleData) {
        if (reqSeq != feedLoadSeq) return;
        if (isTokusatsuMode) {
            if (currentTokuTab == TokuTab.RIWAYAT) {
                loadHistoryFeed(reqSeq);
                return;
            }
            if (currentTokuTab == TokuTab.FAVORIT) {
                loadFavoritesFeed(reqSeq);
                return;
            }
            TokuplayClient.getCatalogFiltered(this, selectedTokuCategory, selectedTokuFormat, selectedTokuStatus, currentPage, new TokuplayClient.Callback<List<Anime>>() {
                @Override
                public void onSuccess(List<Anime> items) {
                    boolean hasNext = items != null && items.size() >= 150;
                    mainHandler.post(() -> {
                        if (reqSeq != feedLoadSeq || !isTokusatsuMode || currentTokuTab != TokuTab.KATALOG) return;
                        setLoading(false);
                        if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                        renderFeedList(items != null ? items : new ArrayList<>(), hasNext, 150);
                    });
                }

                @Override
                public void onError(Throwable t) {
                    mainHandler.post(() -> {
                        if (reqSeq != feedLoadSeq || !isTokusatsuMode || currentTokuTab != TokuTab.KATALOG) return;
                        setLoading(false);
                        if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                        Toast.makeText(MainActivity.this, R.string.error_load_tokusatsu, Toast.LENGTH_SHORT).show();
                        renderFeedList(new ArrayList<>(), false, 150);
                    });
                }
            });
            return;
        }
        if (currentTab == MainTab.MUSIM) {
            layoutContextualBar.setVisibility(View.GONE);
            if (currentPage == 1) {
                loadMergedPageOne(getString(R.string.error_load_season, ""), true, 35, cacheKey, hasStaleData, reqSeq,
                        cb -> AniListClient.getCurrentSeasonAiring(1, 35, cb),
                        cb -> MiruroClient.browseAnime(35, new MiruroClient.Callback<List<Anime>>() {
                            @Override public void onSuccess(List<Anime> r) { cb.onSuccess(r); }
                            @Override public void onError(Throwable t) { cb.onError(t); }
                        }));
            } else {
                AniListClient.getCurrentSeasonAiring(currentPage, 35,
                        createPagedCallback(getString(R.string.error_load_season, ""), true, 35, cacheKey, hasStaleData, reqSeq));
            }
            return;
        }

        switch (currentTab) {
            case AIRING:
                layoutContextualBar.setVisibility(View.GONE);
                if (currentPage == 1) {
                    loadMergedPageOne(getString(R.string.error_load_airing), false, 35, cacheKey, hasStaleData, reqSeq,
                            cb -> AniListClient.getMasihTayangDualLane(1, 35, selectedAiringLane, cb),
                            cb -> MiruroClient.browseAnime(35, new MiruroClient.Callback<List<Anime>>() {
                                @Override public void onSuccess(List<Anime> r) { cb.onSuccess(r); }
                                @Override public void onError(Throwable t) { cb.onError(t); }
                            }));
                } else {
                    AniListClient.getMasihTayangDualLane(currentPage, 35, selectedAiringLane,
                            createPagedCallback(getString(R.string.error_load_airing), false, 35, cacheKey, hasStaleData, reqSeq));
                }
                break;
            case JADWAL:
                layoutContextualBar.setVisibility(View.GONE);
                hideAllPaginationChrome();
                AniListClient.getSchedule(selectedDayOfWeek, createCallback(getString(R.string.error_load_schedule), 100, cacheKey, hasStaleData, reqSeq));
                break;
            case RIWAYAT:
                new Thread(() -> {
                    List<Anime> history = MenatapDatabase.getInstance(this).getHistoryList();
                    FeedCache.getInstance(this).hydrateAnimeList(history);
                    int total = history.size();
                    int pageSize = 40;
                    int fromIndex = (currentPage - 1) * pageSize;
                    List<Anime> pagedList = new ArrayList<>();
                    if (fromIndex < total) {
                        int toIndex = Math.min(fromIndex + pageSize, total);
                        pagedList = history.subList(fromIndex, toIndex);
                    }
                    final List<Anime> finalPagedList = pagedList;
                    mainHandler.post(() -> {
                        if (reqSeq != feedLoadSeq || currentTab != MainTab.RIWAYAT) return;
                        layoutContextualBar.setVisibility(View.VISIBLE);
                        tvContextualTitle.setText(getString(R.string.label_history_title, total));
                        btnClearHistoryAll.setVisibility(history.isEmpty() ? View.GONE : View.VISIBLE);
                        updateContextualActionButtonColor();
                    });
                    boolean hasNextPage = (fromIndex + pageSize) < total;
                    displayResults(reqSeq, finalPagedList, getString(R.string.label_empty_history_title), getString(R.string.label_empty_history_desc), pageSize, hasNextPage, false);
                }).start();
                break;
            case FAVORIT:
                new Thread(() -> {
                    List<Anime> bookmarks = MenatapDatabase.getInstance(this).getBookmarkList();
                    FeedCache.getInstance(this).hydrateAnimeList(bookmarks);
                    int total = bookmarks.size();
                    int pageSize = 40;
                    int fromIndex = (currentPage - 1) * pageSize;
                    List<Anime> pagedList = new ArrayList<>();
                    if (fromIndex < total) {
                        int toIndex = Math.min(fromIndex + pageSize, total);
                        pagedList = bookmarks.subList(fromIndex, toIndex);
                    }
                    final List<Anime> finalPagedList = pagedList;
                    mainHandler.post(() -> {
                        if (reqSeq != feedLoadSeq || currentTab != MainTab.FAVORIT) return;
                        layoutContextualBar.setVisibility(View.VISIBLE);
                        tvContextualTitle.setText(getString(R.string.label_favorites_title, total));
                        btnClearHistoryAll.setVisibility(View.GONE);
        if (btnTokuFilter != null) btnTokuFilter.setVisibility(View.GONE);
                    });
                    boolean hasNextPage = (fromIndex + pageSize) < total;
                    displayResults(reqSeq, finalPagedList, getString(R.string.label_empty_favorites_title), getString(R.string.label_empty_favorites_desc), pageSize, hasNextPage, false);
                }).start();
                break;
            case KATALOG:
                layoutContextualBar.setVisibility(View.VISIBLE);
                tvContextualTitle.setText(getCatalogFilterSummary());
                btnClearHistoryAll.setText(isCatalogFilterActive() ? getString(R.string.action_reset) : getString(R.string.action_filter));
                btnClearHistoryAll.setVisibility(View.VISIBLE);
                updateContextualActionButtonColor();
                if (currentPage == 1 && !isCatalogFilterActive()) {
                    loadMergedPageOne(getString(R.string.error_load_catalog), false, 40, cacheKey, hasStaleData, reqSeq,
                            cb -> AniListClient.getCatalogCrossFiltered(
                                    filterCatalogSort, filterCatalogYear, filterCatalogSeason, filterCatalogMonth,
                                    filterCatalogType, filterCatalogStatus, 1, 40, cb),
                            cb -> MiruroClient.browseAnime(40, new MiruroClient.Callback<List<Anime>>() {
                                @Override public void onSuccess(List<Anime> r) { cb.onSuccess(r); }
                                @Override public void onError(Throwable t) { cb.onError(t); }
                            }));
                } else {
                    AniListClient.getCatalogCrossFiltered(
                            filterCatalogSort, filterCatalogYear, filterCatalogSeason, filterCatalogMonth,
                            filterCatalogType, filterCatalogStatus, currentPage, 40,
                            createPagedCallback(getString(R.string.error_load_catalog), false, 40, cacheKey, hasStaleData, reqSeq)
                    );
                }
                break;
            case GENRE:
                layoutContextualBar.setVisibility(View.VISIBLE);
                tvContextualTitle.setText(getString(R.string.label_genre_title, selectedGenre.toUpperCase(Locale.US)));
                btnClearHistoryAll.setText(R.string.action_select_genre);
                btnClearHistoryAll.setVisibility(View.VISIBLE);
                updateContextualActionButtonColor();
                if (!AppSettings.isSafeQuery(this, selectedGenre)) {
                    setLoading(false);
                    displayResults(reqSeq, new ArrayList<>(), getString(R.string.empty_safemode_title), getString(R.string.empty_safemode_desc), 40, false, false);
                    break;
                }
                if (currentPage == 1) {
                    loadMergedPageOne(getString(R.string.error_load_genre, selectedGenre), false, 40, cacheKey, hasStaleData, reqSeq,
                            cb -> AniListClient.getByGenre(selectedGenre, 1, 40, cb),
                            cb -> HiAnimeClient.browseByGenre(getGenreSlug(selectedGenre), 1, new HiAnimeClient.Callback<List<Anime>>() {
                                @Override public void onSuccess(List<Anime> r) { cb.onSuccess(r); }
                                @Override public void onError(Throwable t) { cb.onError(t); }
                            }));
                } else {
                    AniListClient.getByGenre(selectedGenre, currentPage, 40, new AniListClient.PagedCallback<List<Anime>>() {
                        @Override
                        public void onSuccess(List<Anime> result, boolean hasNextPage, int total) {
                            if (result != null && !result.isEmpty()) {
                                if (cacheKey != null) {
                                    FeedCache.getInstance(MainActivity.this).put(cacheKey, result, hasNextPage, total);
                                }
                                displayResults(reqSeq, result, getString(R.string.empty_no_data_title), getString(R.string.empty_no_data_desc), 40, hasNextPage, hasStaleData);
                            } else {
                                browseGenreHiAnime(selectedGenre, currentPage, cacheKey, hasStaleData, reqSeq);
                            }
                        }

                        @Override
                        public void onError(Throwable t) {
                            browseGenreHiAnime(selectedGenre, currentPage, cacheKey, hasStaleData, reqSeq);
                        }
                    });
                }
                break;
            default:
                break;
        }
    }

    private void browseGenreHiAnime(String genre, int page, String cacheKey, boolean hasStaleData, int reqSeq) {
        AniListClient.Callback<List<Anime>> cb = createCallback(getString(R.string.error_load_genre, genre), 40, cacheKey, hasStaleData, reqSeq);
        HiAnimeClient.browseByGenre(getGenreSlug(genre), page, new HiAnimeClient.Callback<List<Anime>>() {
            @Override
            public void onSuccess(List<Anime> result) {
                cb.onSuccess(result);
            }

            @Override
            public void onError(Throwable t) {
                cb.onError(t);
            }
        });
    }

    private String getGenreSlug(String genreTitle) {
        if (genreTitle == null) return "";
        for (GenreItem item : TATAP_GENRES) {
            if (item.title.equalsIgnoreCase(genreTitle)) {
                return item.slug;
            }
        }
        return genreTitle.toLowerCase(Locale.US).trim().replace(" ", "-");
    }

    private void performSearch(String query) {
        currentPage = 1;
        performSearch(query, currentPage);
    }

    private void performSearch(String query, int page) {
        final int reqSeq = ++feedLoadSeq;
        if (scrollSettingsView != null) scrollSettingsView.setVisibility(View.GONE);
        if (swipeRefresh != null) swipeRefresh.setVisibility(View.VISIBLE);

        tvCurrentMenuBadge.setText(getString(R.string.badge_search));
        layoutContextualBar.setVisibility(View.VISIBLE);
        String pageSuffix = page > 1 ? " (" + getString(R.string.page_indicator_format, page) + ")" : "";
        tvContextualTitle.setText(getString(R.string.label_search_results_title, query, pageSuffix));
        btnClearHistoryAll.setVisibility(View.GONE);
        if (btnTokuFilter != null) btnTokuFilter.setVisibility(View.GONE);

        if (!AppSettings.isSafeQuery(this, query)) {
            setLoading(false);
            if (query.toLowerCase().contains("hentai")) {
                displayResults(reqSeq, new ArrayList<>(), getString(R.string.empty_blocked_title), getString(R.string.empty_blocked_desc), 40, false, false);
            } else {
                displayResults(reqSeq, new ArrayList<>(), getString(R.string.empty_safemode_title), getString(R.string.empty_safemode_desc), 40, false, false);
            }
            return;
        }

        if (isTokusatsuMode) {
            setLoading(true);
            TokuplayClient.search(this, query, new TokuplayClient.Callback<List<Anime>>() {
                @Override
                public void onSuccess(List<Anime> items) {
                    mainHandler.post(() -> {
                        if (reqSeq != feedLoadSeq || !isTokusatsuMode) return;
                        setLoading(false);
                        if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                        renderFeedList(items != null ? items : new ArrayList<>(), false, 150);
                    });
                }

                @Override
                public void onError(Throwable t) {
                    mainHandler.post(() -> {
                        if (reqSeq != feedLoadSeq || !isTokusatsuMode) return;
                        setLoading(false);
                        if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                        Toast.makeText(MainActivity.this, R.string.error_search_failed, Toast.LENGTH_SHORT).show();
                        renderFeedList(new ArrayList<>(), false, 150);
                    });
                }
            });
            return;
        }

        final String cacheKey = "feed_search_" + query.toLowerCase(Locale.US).trim() + "_p" + page
                + "_safe" + (AppSettings.isSafeMode(this) ? 1 : 0);
        FeedCache.CachePayload cached = FeedCache.getInstance(this).getMemoryImmediate(cacheKey);
        if (cached != null && !cached.items.isEmpty()) {
            renderFeedList(cached.items, cached.hasNextPage, 40);
            if (!swipeRefresh.isRefreshing() && !FeedCache.isRevalidationNeeded(cached)) {
                swipeRefresh.setRefreshing(false);
                return;
            }
            dispatchSearchNetwork(query, page, cacheKey, true, reqSeq);
            return;
        }

        setLoading(true);
        final boolean isRefresh = swipeRefresh.isRefreshing();
        FeedCache.getInstance(this).getDiskAsync(cacheKey, diskPayload -> mainHandler.post(() -> {
            if (reqSeq != feedLoadSeq || isFinishing() || isDestroyed()) return;
            if (diskPayload != null && !diskPayload.items.isEmpty()) {
                renderFeedList(diskPayload.items, diskPayload.hasNextPage, 40);
                if (!isRefresh && !FeedCache.isRevalidationNeeded(diskPayload)) {
                    setLoading(false);
                    return;
                }
                dispatchSearchNetwork(query, page, cacheKey, true, reqSeq);
            } else {
                dispatchSearchNetwork(query, page, cacheKey, false, reqSeq);
            }
        }));
    }

    private void dispatchSearchNetwork(String query, int page, String cacheKey, boolean hasStaleData, int reqSeq) {
        if (reqSeq != feedLoadSeq) return;
        if (page == 1) {
            searchDualSource(query, cacheKey, hasStaleData, reqSeq);
        } else {
            AniListClient.search(query, page, 40,
                    createPagedCallback(getString(R.string.error_search_failed), false, 40, cacheKey, hasStaleData, reqSeq));
        }
    }

    private void searchDualSource(String query, String cacheKey, boolean hasStaleData, int reqSeq) {
        final Object lock = new Object();
        final int[] pending = {3};
        @SuppressWarnings("unchecked")
        final List<Anime>[] anilistRaw = new List[1];
        @SuppressWarnings("unchecked")
        final List<Anime>[] miruroRaw = new List[1];
        @SuppressWarnings("unchecked")
        final List<Anime>[] hiRaw = new List[1];
        final boolean[] hasNext = {false};
        final Throwable[] anilistErr = new Throwable[1];

        Runnable finish = () -> {
            List<Anime> merged = mergeAnimeLists(anilistRaw[0], miruroRaw[0], hiRaw[0]);
            if (merged.isEmpty() && anilistErr[0] != null) {
                mainHandler.post(() -> {
                    if (reqSeq != feedLoadSeq) return;
                    setLoading(false);
                    if (!hasStaleData) {
                        Toast.makeText(MainActivity.this, getString(R.string.error_search_failed) + ": " + anilistErr[0].getMessage(), Toast.LENGTH_SHORT).show();
                        applyPendingTvFocus(false);
                    }
                });
                return;
            }
            if (cacheKey != null && !merged.isEmpty()) {
                FeedCache.getInstance(MainActivity.this).put(cacheKey, merged, hasNext[0], merged.size());
            }
            displayResults(reqSeq, merged, getString(R.string.empty_no_data_title), getString(R.string.empty_no_data_desc), 40, hasNext[0], hasStaleData);
        };

        AniListClient.search(query, 1, 40, new AniListClient.PagedCallback<List<Anime>>() {
            @Override
            public void onSuccess(List<Anime> result, boolean next, int total) {
                boolean done;
                synchronized (lock) {
                    anilistRaw[0] = result;
                    hasNext[0] = next;
                    pending[0]--;
                    done = (pending[0] == 0);
                }
                if (done) finish.run();
            }

            @Override
            public void onError(Throwable t) {
                boolean done;
                synchronized (lock) {
                    anilistErr[0] = t;
                    pending[0]--;
                    done = (pending[0] == 0);
                }
                if (done) finish.run();
            }
        });

        MiruroClient.searchAnime(query, new MiruroClient.Callback<List<Anime>>() {
            @Override
            public void onSuccess(List<Anime> result) {
                boolean done;
                synchronized (lock) {
                    miruroRaw[0] = result;
                    pending[0]--;
                    done = (pending[0] == 0);
                }
                if (done) finish.run();
            }

            @Override
            public void onError(Throwable t) {
                boolean done;
                synchronized (lock) {
                    pending[0]--;
                    done = (pending[0] == 0);
                }
                if (done) finish.run();
            }
        });

        HiAnimeClient.searchAnime(query, new HiAnimeClient.Callback<List<Anime>>() {
            @Override
            public void onSuccess(List<Anime> result) {
                boolean done;
                synchronized (lock) {
                    hiRaw[0] = result;
                    pending[0]--;
                    done = (pending[0] == 0);
                }
                if (done) finish.run();
            }

            @Override
            public void onError(Throwable t) {
                boolean done;
                synchronized (lock) {
                    pending[0]--;
                    done = (pending[0] == 0);
                }
                if (done) finish.run();
            }
        });
    }

    private interface PrimaryPagedStarter {
        void start(AniListClient.PagedCallback<List<Anime>> callback);
    }

    private interface ExtraFeedStarter {
        void start(AniListClient.Callback<List<Anime>> callback);
    }

    private void loadMergedPageOne(
            String errorPrefix, boolean isSeasonFormat, int pageSize,
            String cacheKey, boolean hasStaleData, int reqSeq,
            PrimaryPagedStarter primaryStarter, ExtraFeedStarter extraStarter) {
        final Object lock = new Object();
        final int[] pending = {2};
        @SuppressWarnings("unchecked")
        final List<Anime>[] primaryRaw = new List[1];
        @SuppressWarnings("unchecked")
        final List<Anime>[] extraRaw = new List[1];
        final boolean[] hasNext = {false};
        final Throwable[] primaryErr = new Throwable[1];

        Runnable finish = () -> {
            List<Anime> merged = mergeAnimeLists(primaryRaw[0], extraRaw[0]);
            if (merged.isEmpty() && primaryErr[0] != null) {
                mainHandler.post(() -> {
                    if (reqSeq != feedLoadSeq) return;
                    setLoading(false);
                    if (!hasStaleData) {
                        String msg = isSeasonFormat
                                ? getString(R.string.error_load_season, primaryErr[0].getMessage())
                                : (errorPrefix + ": " + primaryErr[0].getMessage());
                        Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
                        applyPendingTvFocus(false);
                    }
                });
                return;
            }
            if (cacheKey != null && !merged.isEmpty()) {
                FeedCache.getInstance(MainActivity.this).put(cacheKey, merged, hasNext[0], merged.size());
            }
            displayResults(reqSeq, merged, getString(R.string.empty_no_data_title), getString(R.string.empty_no_data_desc), pageSize, hasNext[0], hasStaleData);
        };

        primaryStarter.start(new AniListClient.PagedCallback<List<Anime>>() {
            @Override
            public void onSuccess(List<Anime> result, boolean next, int total) {
                boolean done;
                synchronized (lock) {
                    primaryRaw[0] = result;
                    hasNext[0] = next;
                    pending[0]--;
                    done = (pending[0] == 0);
                }
                if (done) finish.run();
            }

            @Override
            public void onError(Throwable t) {
                boolean done;
                synchronized (lock) {
                    primaryErr[0] = t;
                    pending[0]--;
                    done = (pending[0] == 0);
                }
                if (done) finish.run();
            }
        });

        extraStarter.start(new AniListClient.Callback<List<Anime>>() {
            @Override
            public void onSuccess(List<Anime> result) {
                boolean done;
                synchronized (lock) {
                    extraRaw[0] = result;
                    pending[0]--;
                    done = (pending[0] == 0);
                }
                if (done) finish.run();
            }

            @Override
            public void onError(Throwable t) {
                boolean done;
                synchronized (lock) {
                    pending[0]--;
                    done = (pending[0] == 0);
                }
                if (done) finish.run();
            }
        });
    }

    @SafeVarargs
    private final List<Anime> mergeAnimeLists(List<Anime>... sources) {
        List<Anime> merged = new ArrayList<>();
        Map<String, Anime> byKey = new HashMap<>();
        Map<Integer, Anime> byAnilistId = new HashMap<>();
        if (sources == null) return merged;
        for (List<Anime> list : sources) {
            if (list == null) continue;
            for (Anime a : list) {
                if (a == null) continue;
                int alId = a.anilistId > 0 ? a.anilistId : a.id;
                String k = normalizeAnimeKey(a);
                Anime existing = alId > 0 ? byAnilistId.get(alId) : null;
                if (existing == null && !k.isEmpty()) {
                    existing = byKey.get(k);
                }
                if (existing != null) {
                    existing.mergeMetadataFrom(a);
                    continue;
                }
                merged.add(a);
                if (alId > 0) byAnilistId.put(alId, a);
                if (!k.isEmpty()) byKey.put(k, a);
            }
        }
        return merged;
    }

    private String normalizeAnimeKey(Anime a) {
        String raw = a.getDisplayTitle("");
        if (raw.isEmpty() && a.slug != null) raw = a.slug;
        return raw.toLowerCase(Locale.US).replaceAll("[^a-z0-9]", "");
    }

    private AniListClient.PagedCallback<List<Anime>> createPagedCallback(
            String errorPrefix, boolean isSeasonFormat, int pageSize, String cacheKey, boolean hasStaleData, int reqSeq) {
        return new AniListClient.PagedCallback<List<Anime>>() {
            @Override
            public void onSuccess(List<Anime> result, boolean hasNextPage, int total) {
                if (cacheKey != null && result != null && !result.isEmpty()) {
                    FeedCache.getInstance(MainActivity.this).put(cacheKey, result, hasNextPage, total);
                }
                displayResults(reqSeq, result, getString(R.string.empty_no_data_title), getString(R.string.empty_no_data_desc), pageSize, hasNextPage, hasStaleData);
            }

            @Override
            public void onError(Throwable t) {
                mainHandler.post(() -> {
                    if (reqSeq != feedLoadSeq) return;
                    setLoading(false);
                    if (!hasStaleData) {
                        String msg = isSeasonFormat
                                ? getString(R.string.error_load_season, t.getMessage())
                                : (errorPrefix + ": " + t.getMessage());
                        Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
                        applyPendingTvFocus(false);
                    }
                });
            }
        };
    }

    private AniListClient.Callback<List<Anime>> createCallback(String errorPrefix, int pageSize, String cacheKey, boolean hasStaleData, int reqSeq) {
        return new AniListClient.Callback<List<Anime>>() {
            @Override
            public void onSuccess(List<Anime> result) {
                boolean hasNext = result != null && result.size() >= pageSize;
                if (cacheKey != null && result != null && !result.isEmpty()) {
                    FeedCache.getInstance(MainActivity.this).put(cacheKey, result, hasNext, result.size());
                }
                displayResults(reqSeq, result, getString(R.string.empty_no_data_title), getString(R.string.empty_no_data_desc), pageSize, hasNext, hasStaleData);
            }

            @Override
            public void onError(Throwable t) {
                mainHandler.post(() -> {
                    if (reqSeq != feedLoadSeq) return;
                    setLoading(false);
                    if (!hasStaleData) {
                        Toast.makeText(MainActivity.this, errorPrefix + ": " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        applyPendingTvFocus(false);
                    }
                });
            }
        };
    }

    private void loadHistoryFeed(int reqSeq) {
        new Thread(() -> {
            List<Anime> history = MenatapDatabase.getInstance(this).getHistoryList();
            FeedCache.getInstance(this).hydrateAnimeList(history);
            int total = history.size();
            int pageSize = 40;
            int fromIndex = (currentPage - 1) * pageSize;
            List<Anime> pagedList = new ArrayList<>();
            if (fromIndex < total) {
                int toIndex = Math.min(fromIndex + pageSize, total);
                pagedList = history.subList(fromIndex, toIndex);
            }
            final List<Anime> finalPagedList = pagedList;
            mainHandler.post(() -> {
                if (reqSeq != feedLoadSeq) return;
                if (isTokusatsuMode ? (currentTokuTab != TokuTab.RIWAYAT) : (currentTab != MainTab.RIWAYAT)) return;
                layoutContextualBar.setVisibility(View.VISIBLE);
                tvContextualTitle.setText(getString(R.string.label_history_title, total));
                btnClearHistoryAll.setVisibility(history.isEmpty() ? View.GONE : View.VISIBLE);
                updateContextualActionButtonColor();
            });
            boolean hasNextPage = (fromIndex + pageSize) < total;
            displayResults(reqSeq, finalPagedList, getString(R.string.label_empty_history_title), getString(R.string.label_empty_history_desc), pageSize, hasNextPage, false);
        }).start();
    }

    private void loadFavoritesFeed(int reqSeq) {
        new Thread(() -> {
            List<Anime> bookmarks = MenatapDatabase.getInstance(this).getBookmarkList();
            FeedCache.getInstance(this).hydrateAnimeList(bookmarks);
            int total = bookmarks.size();
            int pageSize = 40;
            int fromIndex = (currentPage - 1) * pageSize;
            List<Anime> pagedList = new ArrayList<>();
            if (fromIndex < total) {
                int toIndex = Math.min(fromIndex + pageSize, total);
                pagedList = bookmarks.subList(fromIndex, toIndex);
            }
            final List<Anime> finalPagedList = pagedList;
            mainHandler.post(() -> {
                if (reqSeq != feedLoadSeq) return;
                if (isTokusatsuMode ? (currentTokuTab != TokuTab.FAVORIT) : (currentTab != MainTab.FAVORIT)) return;
                layoutContextualBar.setVisibility(View.VISIBLE);
                tvContextualTitle.setText(getString(R.string.label_favorites_title, total));
                btnClearHistoryAll.setVisibility(View.GONE);
        if (btnTokuFilter != null) btnTokuFilter.setVisibility(View.GONE);
            });
            boolean hasNextPage = (fromIndex + pageSize) < total;
            displayResults(reqSeq, finalPagedList, getString(R.string.label_empty_favorites_title), getString(R.string.label_empty_favorites_desc), pageSize, hasNextPage, false);
        }).start();
    }

    private boolean shouldShowHero() {
        if (isTokusatsuMode) return false;
        boolean isShowcase = !id.shisen.app.ui.player.PlayerKeys.isTv()
                && AppSettings.LAYOUT_SHELF.equals(AppSettings.getUiLayoutMode(this));
        boolean tabAllowed = currentTab == MainTab.MUSIM
                || (isShowcase && (currentTab == MainTab.AIRING || currentTab == MainTab.KATALOG));
        return tabAllowed && currentPage == 1
                && (etSearch == null || etSearch.getText().toString().trim().isEmpty());
    }

    private View getActiveNavView() {
        if (isTokusatsuMode) {
            switch (currentTokuTab) {
                case RIWAYAT: return menuItemRiwayat;
                case FAVORIT: return menuItemFavorit;
                case PENGATURAN: return menuItemSettings;
                case KATALOG:
                default:
                    return menuItemKatalog;
            }
        }
        switch (currentTab) {
            case AIRING: return menuItemAiring;
            case KATALOG: return menuItemKatalog;
            case GENRE: return menuItemGenre;
            case JADWAL: return menuItemJadwal;
            case FAVORIT: return menuItemFavorit;
            case RIWAYAT: return menuItemRiwayat;
            default: return menuItemMusim;
        }
    }

    private void applyPendingTvFocus(boolean hasItems) {
        if (!focusGridOnNextLoad) return;
        focusGridOnNextLoad = false;
        if (!id.shisen.app.ui.player.PlayerKeys.isTv()) return;
        final View fallbackNav = getActiveNavView();
        if (hasItems && rvGrid != null) {
            rvGrid.postDelayed(() -> {
                if (!focusFirstGridItem() && fallbackNav != null) {
                    fallbackNav.requestFocus();
                }
            }, 150);
        } else if (fallbackNav != null) {
            fallbackNav.post(fallbackNav::requestFocus);
        }
    }

    private void displayResults(int expectedSeq, List<Anime> rawList, String emptyTitle, String emptyDesc, int pageSize, boolean hasNextPage, boolean hasStaleData) {
        if (expectedSeq != feedLoadSeq) return;
        final List<Anime> list = AppSettings.filterSafe(this, rawList);
        mainHandler.post(() -> {
            boolean isSettings = isTokusatsuMode ? (currentTokuTab == TokuTab.PENGATURAN) : (currentTab == MainTab.PENGATURAN);
            if (expectedSeq != feedLoadSeq || isSettings) return;
            displayResultsPreFiltered(list, emptyTitle, emptyDesc, pageSize, hasNextPage, hasStaleData);
        });
    }

    private void displayResultsPreFiltered(List<Anime> list, String emptyTitle, String emptyDesc, int pageSize, boolean hasNextPage, boolean hasStaleData) {
        setLoading(false);
        syncAdapterLayoutMode(false);
        if (list == null || list.isEmpty()) {
            if (currentPage > 1) {
                currentPage--;
                Toast.makeText(MainActivity.this, R.string.toast_last_page, Toast.LENGTH_SHORT).show();
                updatePaginationUI(0, pageSize, false);
            } else if (!hasStaleData) {
                gridAdapter.updateFeed(null, new ArrayList<>());
                layoutEmpty.setVisibility(View.VISIBLE);
                tvEmptyTitle.setText(emptyTitle);
                tvEmptyDesc.setText(emptyDesc);
                hideAllPaginationChrome();
                applyPendingTvFocus(false);
            }
        } else {
            layoutEmpty.setVisibility(View.GONE);
            rvGrid.setVisibility(View.VISIBLE);
            if (shouldShowHero()) {
                Anime hero = list.get(0);
                List<Anime> gridList = (list.size() > 1) ? list.subList(1, list.size()) : new ArrayList<>();
                gridAdapter.updateFeed(hero, gridList);
            } else {
                gridAdapter.updateFeed(null, list);
            }
            if (!hasStaleData) {
                rvGrid.scrollToPosition(0);
            }
            applyPendingTvFocus(true);
            if (currentTab != MainTab.JADWAL
                    && !((currentTab == MainTab.RIWAYAT || currentTab == MainTab.FAVORIT) && currentPage == 1 && !hasNextPage)) {
                updatePaginationUI(list.size(), pageSize, hasNextPage);
            } else {
                lastPaginationVisible = false;
                hideAllPaginationChrome();
            }
        }
    }

    private boolean isFocusInTopGridRow(View focus) {
        if (focus == null || rvGrid == null) return false;
        View parentCard = focus;
        while (parentCard != null && parentCard.getParent() != rvGrid) {
            if (parentCard.getParent() instanceof View) {
                parentCard = (View) parentCard.getParent();
            } else {
                return false;
            }
        }
        if (parentCard == null || parentCard.getParent() != rvGrid) return false;
        int pos = rvGrid.getChildAdapterPosition(parentCard);
        if (pos < 0) return false;
        if (gridAdapter != null && gridAdapter.getItemViewType(0) == AnimeAdapter.VIEW_TYPE_HERO) {
            return pos == 0;
        }
        return pos < calculateGridSpan();
    }

    private boolean focusTopBarControl() {
        View[] candidates = {btnNextPage, btnPrevPage, btnTokuFilter, btnClearHistoryAll};
        for (View v : candidates) {
            if (v != null && v.isShown() && v.isFocusable() && v.requestFocus()) {
                return true;
            }
        }
        return false;
    }

    private boolean isViewInside(View child, View container) {
        for (View cur = child; cur != null; cur = (cur.getParent() instanceof View) ? (View) cur.getParent() : null) {
            if (cur == container) return true;
        }
        return false;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int keyCode = event.getKeyCode();
            View focus = getCurrentFocus();

            if (isSearchExpanded) {
                // Dari search box atau collapse button, D-Pad Down langsung beralih ke konten anime
                if (focus == etSearch || focus == btnCollapseSearch || focus == btnClearSearch) {
                    if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                        hideKeyboard();
                        if (focusFirstGridItem()) {
                            return true;
                        }
                        if (rvGrid != null) {
                            return rvGrid.requestFocus();
                        }
                    } else if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                        // Di atas search box tidak ada elemen lain; tahan fokus agar tidak crash/terlempar
                        return true;
                    }
                }
                // Dari item baris paling atas di anime grid, D-Pad Up kembali ke search box
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP && isFocusInTopGridRow(focus)) {
                    if (etSearch != null && etSearch.requestFocus()) {
                        return true;
                    }
                }
            } else if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
                // Pastikan Hero/grid baris atas mudah naik ke pagination/topbar & turun kembali ke konten
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    boolean subVisible = scrollSubFilters != null && scrollSubFilters.getVisibility() == View.VISIBLE
                            && layoutSubChips != null && layoutSubChips.getChildCount() > 0;
                    if (isFocusInTopGridRow(focus)) {
                        if (!subVisible && focusTopBarControl()) {
                            return true;
                        }
                    } else if (subVisible && isViewInside(focus, layoutSubChips)) {
                        if (focusTopBarControl()) {
                            return true;
                        }
                    }
                } else if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (focus == btnPrevPage || focus == btnNextPage || focus == btnTokuFilter || focus == btnClearHistoryAll) {
                        if (scrollSubFilters != null && scrollSubFilters.getVisibility() == View.VISIBLE
                                && layoutSubChips != null && layoutSubChips.getChildCount() > 0) {
                            for (int i = 0; i < layoutSubChips.getChildCount(); i++) {
                                View chip = layoutSubChips.getChildAt(i);
                                if (chip != null && chip.isFocusable() && chip.requestFocus()) {
                                    return true;
                                }
                            }
                        }
                        if (focusFirstGridItem()) {
                            return true;
                        }
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    public void onSafeModeChanged(boolean isSafeMode) {
        AniListClient.setSafeModeEnabled(isSafeMode);
        swipeRefresh.setRefreshing(true);
        loadCurrentFeed();
    }

    /* package */ void applyMotionPreference() {
        if (rvGrid == null || id.shisen.app.ui.player.PlayerKeys.isTv()) return;
        if (id.shisen.app.util.MotionHelper.isReducedMotion(this)) {
            rvGrid.setLayoutAnimation(null);
        } else if (rvGrid.getLayoutAnimation() == null) {
            rvGrid.setLayoutAnimation(android.view.animation.AnimationUtils.loadLayoutAnimation(
                    this, R.anim.layout_anim_grid_stagger));
        }
    }

    /* package */ void openSettingsDialog(boolean focusTheme) {
        selectMenuItem(MainTab.PENGATURAN);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == AppUpdateManager.REQUEST_CODE_INSTALL_PERMISSION) {
            AppUpdateManager.getInstance().onInstallPermissionResult(this);
        }
    }
}
