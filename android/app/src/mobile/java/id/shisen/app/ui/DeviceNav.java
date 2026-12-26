package id.shisen.app.ui;

import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Interpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import androidx.core.view.animation.PathInterpolatorCompat;
import id.shisen.app.R;
import id.shisen.app.ui.home.MainActivity;
import id.shisen.app.util.HapticHelper;

/**
 * Pengontrol navigasi khusus varian Mobile:
 * Mengatur Floating Bottom Dock Bar, Floating Action Button (FAB),
 * folded pop-up menu, dan koordinasi animasi fluid yang bebas overlap.
 */
public final class DeviceNav {

    private static final Interpolator FLUID_ENTER = PathInterpolatorCompat.create(0.16f, 1.0f, 0.3f, 1.0f);
    private static final Interpolator FLUID_EXIT = PathInterpolatorCompat.create(0.4f, 0.0f, 0.2f, 1.0f);

    private final MainActivity host;

    private View scrimFoldedMenu;
    private ScrollView scrollFoldedMenu;
    private LinearLayout layoutFoldedMenu;
    private FrameLayout fabMenuTrigger;
    private ImageView ivFabIcon;
    private boolean isFoldedMenuOpen = false;

    private LinearLayout layoutBottomNav;
    private int lastActiveBottomDockIndex = -1;
    private LinearLayout layoutBottomNavRow;
    private View viewBottomNavDivider;
    private View navBottomMusim, navBottomJadwal, navBottomKatalog, navBottomFavorit, navBottomMore;
    private ImageView ivBottomMusim, ivBottomJadwal, ivBottomKatalog, ivBottomFavorit, ivBottomMore;
    private TextView tvBottomMusim, tvBottomJadwal, tvBottomKatalog, tvBottomFavorit, tvBottomMore;

    private int lastTopInset = 0, lastBottomInset = 0, lastLeftInset = 0, lastRightInset = 0;
    private float lastDensity = 0f;

    private View layoutSideRail;
    private View railDividerSettings;
    private VerticalPagerScrollView scrollSidebarMenu;
    private int lastSidebarViewportHeight = -1;
    private int lastFeedPageIndex = 0;
    private LinearLayout layoutPagination;
    private View layoutModeSwitcher, btnModeAnime, btnModeTokusatsu, btnModeSwitcher;
    private TextView tvModeBadge;
    private Boolean lastModeToku = null;

    public DeviceNav(MainActivity host) {
        this.host = host;
    }

    public boolean hasSidebar() {
        return layoutSideRail != null;
    }

    public void init(View root) {
        if (root == null) return;

        layoutSideRail = root.findViewById(R.id.layout_tv_side_rail);
        railDividerSettings = root.findViewById(R.id.rail_divider_settings);
        View rawScrollSidebar = root.findViewById(R.id.scroll_sidebar_menu);
        scrollSidebarMenu = (rawScrollSidebar instanceof VerticalPagerScrollView)
                ? (VerticalPagerScrollView) rawScrollSidebar : null;
        lastSidebarViewportHeight = -1;
        if (layoutSideRail != null) {
            View tvLogo = root.findViewById(R.id.tv_app_logo);
            View tvKanji = root.findViewById(R.id.tv_app_logo_kanji);
            if (tvLogo != null) tvLogo.setVisibility(View.GONE);
            if (tvKanji != null) tvKanji.setVisibility(View.GONE);
        }
        if (scrollSidebarMenu != null) {
            scrollSidebarMenu.setPageCount(host != null && host.isTokusatsuMode() ? 3 : 7);
            scrollSidebarMenu.setOnPageSnapListener(pageIndex -> {
                if (host == null) return;
                if (host.isTokusatsuMode()) {
                    MainActivity.TokuTab[] tokuTabs = {
                            MainActivity.TokuTab.RIWAYAT, MainActivity.TokuTab.FAVORIT, MainActivity.TokuTab.KATALOG
                    };
                    if (pageIndex >= 0 && pageIndex < tokuTabs.length) {
                        MainActivity.TokuTab target = tokuTabs[pageIndex];
                        if (target != host.getCurrentTokuTab()) {
                            HapticHelper.performTick();
                            host.selectTokuTab(target);
                        }
                    }
                    return;
                }
                MainActivity.MainTab[] tabs = {
                        MainActivity.MainTab.MUSIM, MainActivity.MainTab.AIRING, MainActivity.MainTab.JADWAL,
                        MainActivity.MainTab.RIWAYAT, MainActivity.MainTab.FAVORIT, MainActivity.MainTab.KATALOG,
                        MainActivity.MainTab.GENRE
                };
                if (pageIndex >= 0 && pageIndex < tabs.length) {
                    MainActivity.MainTab targetTab = tabs[pageIndex];
                    if (targetTab != host.getCurrentTab()) {
                        HapticHelper.performTick();
                        host.selectMenuItem(targetTab);
                    }
                }
            });
            scrollSidebarMenu.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                int h = bottom - top;
                if (h > 0 && h != lastSidebarViewportHeight && host != null) {
                    lastSidebarViewportHeight = h;
                    updateFoldedMenuHighlight(host.getCurrentTab(), true);
                }
            });
        }
        scrimFoldedMenu = root.findViewById(R.id.scrim_folded_menu);
        scrollFoldedMenu = root.findViewById(R.id.scroll_folded_menu);
        layoutFoldedMenu = root.findViewById(R.id.layout_folded_menu);
        fabMenuTrigger = root.findViewById(R.id.fab_menu_trigger);
        ivFabIcon = root.findViewById(R.id.iv_fab_icon);
        layoutBottomNav = root.findViewById(R.id.layout_bottom_nav);
        layoutBottomNavRow = root.findViewById(R.id.layout_bottom_nav_row);
        viewBottomNavDivider = root.findViewById(R.id.view_bottom_nav_divider);
        navBottomMusim = root.findViewById(R.id.nav_bottom_musim);
        navBottomJadwal = root.findViewById(R.id.nav_bottom_jadwal);
        navBottomKatalog = root.findViewById(R.id.nav_bottom_katalog);
        navBottomFavorit = root.findViewById(R.id.nav_bottom_favorit);
        navBottomMore = root.findViewById(R.id.nav_bottom_more);
        ivBottomMusim = root.findViewById(R.id.iv_bottom_musim);
        ivBottomJadwal = root.findViewById(R.id.iv_bottom_jadwal);
        ivBottomKatalog = root.findViewById(R.id.iv_bottom_katalog);
        ivBottomFavorit = root.findViewById(R.id.iv_bottom_favorit);
        ivBottomMore = root.findViewById(R.id.iv_bottom_more);
        tvBottomMusim = root.findViewById(R.id.tv_bottom_musim);
        tvBottomJadwal = root.findViewById(R.id.tv_bottom_jadwal);
        tvBottomKatalog = root.findViewById(R.id.tv_bottom_katalog);
        tvBottomFavorit = root.findViewById(R.id.tv_bottom_favorit);
        tvBottomMore = root.findViewById(R.id.tv_bottom_more);
        layoutPagination = root.findViewById(R.id.layout_pagination);
        layoutModeSwitcher = root.findViewById(R.id.layout_mode_switcher);
        btnModeAnime = root.findViewById(R.id.btn_mode_anime);
        btnModeTokusatsu = root.findViewById(R.id.btn_mode_tokusatsu);
        btnModeSwitcher = root.findViewById(R.id.btn_mode_switcher);
        tvModeBadge = root.findViewById(R.id.tv_mode_badge);
        isFoldedMenuOpen = false;

        if (btnModeAnime != null) {
            btnModeAnime.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                if (host != null) host.setTokusatsuMode(false);
                setFoldedMenuOpen(false);
            });
        }
        if (btnModeTokusatsu != null) {
            btnModeTokusatsu.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                if (host != null) host.setTokusatsuMode(true);
                setFoldedMenuOpen(false);
            });
        }
        if (btnModeSwitcher != null) {
            btnModeSwitcher.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                if (host != null) host.toggleTokusatsuMode();
            });
        }

        if (fabMenuTrigger != null) {
            fabMenuTrigger.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                toggleFoldedMenu();
            });
        }
        if (navBottomMusim != null) {
            navBottomMusim.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                if (host != null) host.selectMenuItem(MainActivity.MainTab.MUSIM);
            });
        }
        if (navBottomJadwal != null) {
            navBottomJadwal.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                if (host != null) host.selectMenuItem(MainActivity.MainTab.JADWAL);
            });
        }
        if (navBottomKatalog != null) {
            navBottomKatalog.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                if (host != null) host.selectMenuItem(MainActivity.MainTab.KATALOG);
            });
        }
        if (navBottomFavorit != null) {
            navBottomFavorit.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                if (host != null) host.selectMenuItem(MainActivity.MainTab.FAVORIT);
            });
        }
        if (navBottomMore != null) {
            navBottomMore.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                toggleFoldedMenu();
            });
        }

        if (scrimFoldedMenu != null) {
            scrimFoldedMenu.setOnClickListener(v -> {
                if (isFoldedMenuOpen) {
                    setFoldedMenuOpen(false);
                }
            });
        }

        for (View touchTarget : new View[]{
                fabMenuTrigger,
                navBottomMusim, navBottomJadwal, navBottomKatalog, navBottomFavorit, navBottomMore,
                btnModeAnime, btnModeTokusatsu, btnModeSwitcher
        }) {
            id.shisen.app.util.MotionHelper.attachLiquidGlassTouch(touchTarget);
        }

        applyTheme();
    }

    public boolean isUsingBottomDock() {
        return layoutBottomNav != null
                && layoutSideRail == null
                && host != null
                && id.shisen.app.util.AppSettings.usesBottomDockNavigation(host);
    }

    public static boolean isTabShownInFoldedMenu(boolean useBottomDock, MainActivity.MainTab tab) {
        return id.shisen.app.util.AppSettings.isTabShownInFoldedMenu(
                useBottomDock, tab != null ? tab.name() : null);
    }

    private void syncFoldedMenuItemsVisibility() {
        if (host == null || layoutSideRail != null) return;
        boolean useBottomDock = isUsingBottomDock();
        boolean isToku = host.isTokusatsuMode();
        View[] menuViews = {
                host.menuItemMusim, host.menuItemAiring, host.menuItemJadwal, host.menuItemRiwayat,
                host.menuItemFavorit, host.menuItemKatalog, host.menuItemGenre, host.menuItemSettings
        };
        MainActivity.MainTab[] tabs = {
                MainActivity.MainTab.MUSIM, MainActivity.MainTab.AIRING,
                MainActivity.MainTab.JADWAL, MainActivity.MainTab.RIWAYAT,
                MainActivity.MainTab.FAVORIT, MainActivity.MainTab.KATALOG,
                MainActivity.MainTab.GENRE, MainActivity.MainTab.PENGATURAN
        };
        for (int i = 0; i < menuViews.length; i++) {
            if (menuViews[i] != null) {
                boolean visible;
                if (isToku) {
                    visible = tabs[i] == MainActivity.MainTab.KATALOG
                            || tabs[i] == MainActivity.MainTab.RIWAYAT
                            || tabs[i] == MainActivity.MainTab.FAVORIT
                            || tabs[i] == MainActivity.MainTab.PENGATURAN;
                } else {
                    visible = isTabShownInFoldedMenu(useBottomDock, tabs[i]);
                }
                menuViews[i].setVisibility(visible ? View.VISIBLE : View.GONE);
            }
        }
    }

    public void updateNavigationChrome() {
        if (host == null) return;
        boolean isToku = host.isTokusatsuMode();
        boolean useBottomDock = isUsingBottomDock();
        if (layoutBottomNav != null) {
            layoutBottomNav.setVisibility(useBottomDock ? View.VISIBLE : View.GONE);
        }
        if (fabMenuTrigger != null) {
            fabMenuTrigger.setVisibility((!useBottomDock && layoutSideRail == null) ? View.VISIBLE : View.GONE);
        }
        if (layoutSideRail != null) {
            int animeOnlyVis = isToku ? View.GONE : View.VISIBLE;
            if (host.menuItemMusim != null) host.menuItemMusim.setVisibility(animeOnlyVis);
            if (host.menuItemAiring != null) host.menuItemAiring.setVisibility(animeOnlyVis);
            if (host.menuItemJadwal != null) host.menuItemJadwal.setVisibility(animeOnlyVis);
            if (host.menuItemGenre != null) host.menuItemGenre.setVisibility(animeOnlyVis);
            if (scrollSidebarMenu != null) {
                scrollSidebarMenu.setPageCount(isToku ? 3 : 7);
            }
        }
        syncFoldedMenuItemsVisibility();
        updateModeSwitcherUI();
        if (useBottomDock) {
            if (navBottomMusim != null) navBottomMusim.setVisibility(isToku ? View.GONE : View.VISIBLE);
            if (navBottomJadwal != null) navBottomJadwal.setVisibility(isToku ? View.GONE : View.VISIBLE);
            if (layoutPagination != null) {
                layoutPagination.setVisibility(View.GONE);
            }
            applyBottomDockTheme();
            updateBottomDockHighlight(host.getCurrentTab());
        }
        if (lastDensity > 0f) {
            applyInsets(lastTopInset, lastBottomInset, lastLeftInset, lastRightInset, lastDensity);
        }
    }

    private void updateModeSwitcherUI() {
        if (host == null) return;
        boolean isToku = host.isTokusatsuMode();
        int accent = id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(host);
        boolean isAero = id.shisen.app.util.AnimeThemeManager.isAeroTheme(host);
        boolean isLiquidGlass = id.shisen.app.util.AnimeThemeManager.isLiquidGlassTheme(host);
        int activeText = (isAero || isLiquidGlass) ? 0xFFF0FAFF : accent;
        int inactiveText = (isAero || isLiquidGlass)
                ? 0xFFCFE6F7
                : id.shisen.app.util.AnimeThemeManager.blendArgb(
                        ContextCompat.getColor(host, R.color.text_frost_subtle), accent, 0.15f);
        if (layoutModeSwitcher != null) {
            if (layoutModeSwitcher instanceof ViewGroup) {
                ((ViewGroup) layoutModeSwitcher).setClipChildren(false);
                ((ViewGroup) layoutModeSwitcher).setClipToPadding(false);
            }
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    layoutModeSwitcher,
                    id.shisen.app.util.AnimeThemeManager.createModeSwitcherTrackDrawable(host));
        }
        boolean modeFlipped = (lastModeToku != null && lastModeToku != isToku);
        lastModeToku = isToku;
        if (btnModeAnime instanceof TextView && btnModeTokusatsu instanceof TextView) {
            TextView tvAnime = (TextView) btnModeAnime;
            TextView tvToku = (TextView) btnModeTokusatsu;
            if (isToku) {
                tvAnime.setBackground(null);
                id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                        tvToku, id.shisen.app.util.AnimeThemeManager.createMenuPillDrawable(host, true));
            } else {
                id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                        tvAnime, id.shisen.app.util.AnimeThemeManager.createMenuPillDrawable(host, true));
                tvToku.setBackground(null);
            }
            tvAnime.setTextColor(isToku ? inactiveText : activeText);
            tvToku.setTextColor(isToku ? activeText : inactiveText);
            if (modeFlipped && id.shisen.app.util.MotionHelper.isLiquidGlassMotionActive(host)) {
                id.shisen.app.util.MotionHelper.animateLiquidDropletMorph(isToku ? tvToku : tvAnime, isToku ? 1 : -1);
            }
        }
        if (tvModeBadge != null) {
            tvModeBadge.setText(isToku ? "TK" : "AN");
            tvModeBadge.setTextColor(activeText);
        }
        if (btnModeSwitcher != null) {
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnModeSwitcher,
                    id.shisen.app.util.AnimeThemeManager.createMenuPillDrawable(host, isToku));
            if (modeFlipped && !(btnModeAnime instanceof TextView)
                    && id.shisen.app.util.MotionHelper.isLiquidGlassMotionActive(host)) {
                id.shisen.app.util.MotionHelper.animateLiquidDropletMorph(btnModeSwitcher, isToku ? 1 : -1);
            }
        }
    }

    public void applyInsets(int topInset, int bottomInset, float density) {
        applyInsets(topInset, bottomInset, 0, 0, density);
    }

    public void applyInsets(int topInset, int bottomInset, int leftInset, int rightInset, float density) {
        lastTopInset = topInset;
        lastBottomInset = bottomInset;
        lastLeftInset = leftInset;
        lastRightInset = rightInset;
        lastDensity = density;

        if (layoutSideRail != null) {
            int padH = Math.round(6 * density);
            int padTop = Math.round(10 * density) + topInset;
            int padBottom = Math.round(10 * density) + bottomInset;
            layoutSideRail.setPadding(padH + leftInset, padTop, padH, padBottom);
            ViewGroup.LayoutParams lp = layoutSideRail.getLayoutParams();
            if (lp != null) {
                int targetW = Math.round(60 * density) + leftInset;
                if (lp.width != targetW) {
                    lp.width = targetW;
                    layoutSideRail.setLayoutParams(lp);
                }
            }
            return;
        }

        boolean useBottomDock = isUsingBottomDock();
        boolean isCompactDock = useBottomDock && host != null
                && id.shisen.app.util.AppSettings.LAYOUT_COMPACT.equals(id.shisen.app.util.AppSettings.getUiLayoutMode(host));
        int baseBottomMargin = (int) (18 * density) + bottomInset;
        int baseEndMargin = (int) (16 * density) + rightInset;

        if (layoutBottomNav != null) {
            if (isCompactDock) {
                int hMargin = Math.round(16f * density);
                int topMargin = Math.round(6f * density);
                int bottomMargin = Math.round(10f * density);
                layoutBottomNav.setPadding(leftInset + hMargin, topMargin, rightInset + hMargin, bottomInset + bottomMargin);
            } else {
                layoutBottomNav.setPadding(leftInset, 0, rightInset, bottomInset);
            }
        }
        if (fabMenuTrigger != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) fabMenuTrigger.getLayoutParams();
            if (lp != null) {
                lp.setMarginEnd(baseEndMargin);
                fabMenuTrigger.setLayoutParams(lp);
            }
        }
        if (layoutPagination != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) layoutPagination.getLayoutParams();
            if (lp != null) {
                int hMargin = Math.round(16f * density);
                lp.bottomMargin = baseBottomMargin;
                lp.setMarginStart(hMargin + leftInset);
                lp.setMarginEnd(hMargin + rightInset);
                layoutPagination.setLayoutParams(lp);
            }
        }

        boolean isLand = host != null && host.getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;

        if (scrollFoldedMenu != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) scrollFoldedMenu.getLayoutParams();
            if (lp != null) {
                lp.setMarginEnd(baseEndMargin);
                if (isLand) {
                    lp.height = (int) (210 * density);
                } else {
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                }
                scrollFoldedMenu.setLayoutParams(lp);
            }
        } else if (layoutFoldedMenu != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) layoutFoldedMenu.getLayoutParams();
            if (lp != null) {
                lp.setMarginEnd(baseEndMargin);
                layoutFoldedMenu.setLayoutParams(lp);
            }
        }
        syncFabPaginationOffset();
    }

    /** Naikkan FAB dan menu lipat di atas pagination bar agar tidak bertumpukan. */
    public void syncFabPaginationOffset() {
        if (layoutSideRail != null || host == null) return;
        float density = lastDensity > 0f ? lastDensity : host.getResources().getDisplayMetrics().density;
        boolean useBottomDock = isUsingBottomDock();
        boolean isCompactDock = useBottomDock
                && id.shisen.app.util.AppSettings.LAYOUT_COMPACT.equals(id.shisen.app.util.AppSettings.getUiLayoutMode(host));
        int baseBottomMargin = (int) (18 * density) + lastBottomInset;
        boolean pagVisible = !useBottomDock && layoutPagination != null
                && layoutPagination.getVisibility() == View.VISIBLE;
        int fabBottomMargin = baseBottomMargin + (pagVisible ? Math.round(60f * density) : 0);

        if (fabMenuTrigger != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) fabMenuTrigger.getLayoutParams();
            if (lp != null && lp.bottomMargin != fabBottomMargin) {
                lp.bottomMargin = fabBottomMargin;
                fabMenuTrigger.setLayoutParams(lp);
            }
        }

        int menuBottomMargin = useBottomDock
                ? ((int) ((isCompactDock ? 78 : 70) * density) + lastBottomInset)
                : (fabBottomMargin + (int) (48 * density) + (int) (10 * density));
        View menuTarget = scrollFoldedMenu != null ? scrollFoldedMenu : layoutFoldedMenu;
        if (menuTarget != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) menuTarget.getLayoutParams();
            if (lp != null && lp.bottomMargin != menuBottomMargin) {
                lp.bottomMargin = menuBottomMargin;
                menuTarget.setLayoutParams(lp);
            }
        }
    }

    public void onTabChanged(MainActivity.MainTab tab) {
        if (layoutSideRail == null) {
            setFoldedMenuOpen(false);
        }
        updateFoldedMenuHighlight(tab);
        updateBottomDockHighlight(tab);
    }

    private void applyBottomDockTheme() {
        if (host == null || layoutBottomNav == null) return;
        String layoutMode = id.shisen.app.util.AppSettings.getUiLayoutMode(host);
        boolean isCompact = id.shisen.app.util.AppSettings.LAYOUT_COMPACT.equals(layoutMode);
        boolean isShelf = id.shisen.app.util.AppSettings.LAYOUT_SHELF.equals(layoutMode);
        float d = host.getResources().getDisplayMetrics().density;

        boolean isLiquidGlass = id.shisen.app.util.AnimeThemeManager.isLiquidGlassTheme(host);
        layoutBottomNav.setClipChildren(false);
        layoutBottomNav.setClipToPadding(false);
        if (layoutBottomNavRow != null) {
            layoutBottomNavRow.setClipChildren(false);
            layoutBottomNavRow.setClipToPadding(false);
        }
        android.graphics.drawable.Drawable dockBg =
                id.shisen.app.util.AnimeThemeManager.createBottomDockDrawable(host, layoutMode);
        if (isCompact && layoutBottomNavRow != null) {
            layoutBottomNav.setClickable(false);
            layoutBottomNav.setFocusable(false);
            layoutBottomNav.setElevation(0f);
            layoutBottomNav.setBackground(null);
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(layoutBottomNavRow, dockBg);
            layoutBottomNavRow.setPadding(Math.round(8f * d), Math.round(4f * d), Math.round(8f * d), Math.round(4f * d));
            layoutBottomNavRow.setElevation(isLiquidGlass ? 0f : 10f * d);
        } else {
            layoutBottomNav.setClickable(true);
            layoutBottomNav.setFocusable(true);
            layoutBottomNav.setElevation(isLiquidGlass ? 0f : 8f * d);
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(layoutBottomNav, dockBg);
            if (layoutBottomNavRow != null) {
                layoutBottomNavRow.setBackground(null);
                layoutBottomNavRow.setPadding(Math.round(6f * d), Math.round(4f * d), Math.round(6f * d), Math.round(4f * d));
                layoutBottomNavRow.setElevation(0f);
            }
        }
        if (layoutBottomNavRow != null) {
            ViewGroup.LayoutParams rowLp = layoutBottomNavRow.getLayoutParams();
            int targetH = Math.round((isCompact ? 56f : (isShelf ? 62f : 60f)) * d);
            if (rowLp != null && rowLp.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
                rowLp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                layoutBottomNavRow.setLayoutParams(rowLp);
            }
            layoutBottomNavRow.setMinimumHeight(targetH);
        }
        if (viewBottomNavDivider != null) {
            viewBottomNavDivider.setVisibility(isCompact ? View.GONE : View.VISIBLE);
            if (!isCompact) {
                viewBottomNavDivider.setBackgroundColor(
                        id.shisen.app.util.AnimeThemeManager.getBottomDockDividerColor(host));
            }
        }
    }

    private void updateBottomDockHighlight(MainActivity.MainTab currentTab) {
        if (host == null || layoutBottomNav == null || !isUsingBottomDock()) return;
        String layoutMode = id.shisen.app.util.AppSettings.getUiLayoutMode(host);
        boolean isEditorial = id.shisen.app.util.AppSettings.LAYOUT_EDITORIAL.equals(layoutMode);
        boolean isCompact = id.shisen.app.util.AppSettings.LAYOUT_COMPACT.equals(layoutMode);
        boolean isShelf = id.shisen.app.util.AppSettings.LAYOUT_SHELF.equals(layoutMode);

        float d = host.getResources().getDisplayMetrics().density;
        int accent = id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(host);
        boolean isAero = id.shisen.app.util.AnimeThemeManager.isAeroTheme(host);
        boolean isLiquidGlass = id.shisen.app.util.AnimeThemeManager.isLiquidGlassTheme(host);
        int inactiveColor = (isAero || isLiquidGlass)
                ? 0xFFCFE6F7
                : ContextCompat.getColor(host, R.color.text_frost_subtle);
        boolean isToku = host.isTokusatsuMode();
        MainActivity.TokuTab tokuTab = host.getCurrentTokuTab();
        boolean moreTabActive = isFoldedMenuOpen || (isToku
                ? (tokuTab == MainActivity.TokuTab.RIWAYAT || tokuTab == MainActivity.TokuTab.PENGATURAN)
                : (currentTab == MainActivity.MainTab.AIRING
                    || currentTab == MainActivity.MainTab.RIWAYAT
                    || currentTab == MainActivity.MainTab.GENRE
                    || currentTab == MainActivity.MainTab.PENGATURAN));

        View[] containers = {navBottomMusim, navBottomJadwal, navBottomKatalog, navBottomFavorit, navBottomMore};
        ImageView[] icons = {ivBottomMusim, ivBottomJadwal, ivBottomKatalog, ivBottomFavorit, ivBottomMore};
        TextView[] labels = {tvBottomMusim, tvBottomJadwal, tvBottomKatalog, tvBottomFavorit, tvBottomMore};
        boolean[] active = isToku ? new boolean[]{
                false,
                false,
                tokuTab == MainActivity.TokuTab.KATALOG && !isFoldedMenuOpen,
                tokuTab == MainActivity.TokuTab.FAVORIT && !isFoldedMenuOpen,
                moreTabActive
        } : new boolean[]{
                currentTab == MainActivity.MainTab.MUSIM && !isFoldedMenuOpen,
                currentTab == MainActivity.MainTab.JADWAL && !isFoldedMenuOpen,
                currentTab == MainActivity.MainTab.KATALOG && !isFoldedMenuOpen,
                currentTab == MainActivity.MainTab.FAVORIT && !isFoldedMenuOpen,
                moreTabActive
        };

        int activeIndex = -1;
        for (int i = 0; i < active.length; i++) {
            if (active[i]) {
                activeIndex = i;
                break;
            }
        }
        boolean tabSwitched = lastActiveBottomDockIndex != -1 && activeIndex != lastActiveBottomDockIndex;
        boolean reducedMotion = id.shisen.app.util.MotionHelper.isReducedMotion(host);
        boolean lgMotion = !reducedMotion && id.shisen.app.util.MotionHelper.isLiquidGlassMotionActive(host);
        if (tabSwitched && !reducedMotion) {
            android.transition.TransitionSet dockTransition = new android.transition.TransitionSet();
            dockTransition.setOrdering(android.transition.TransitionSet.ORDERING_TOGETHER);
            dockTransition.addTransition(new android.transition.ChangeBounds());
            dockTransition.addTransition(new android.transition.Fade());
            dockTransition.setDuration(lgMotion ? 420L : 260L);
            dockTransition.setInterpolator(lgMotion
                    ? id.shisen.app.util.MotionHelper.LIQUID_SETTLE
                    : id.shisen.app.util.MotionHelper.FLUID_OUT);
            android.transition.TransitionManager.beginDelayedTransition(layoutBottomNav, dockTransition);
        }

        for (int i = 0; i < containers.length; i++) {
            boolean isActive = active[i];
            if (containers[i] != null) {
                if (isActive && !isShelf) {
                    containers[i].setBackground(
                            id.shisen.app.util.AnimeThemeManager.createBottomDockItemIndicatorDrawable(host, layoutMode));
                } else {
                    containers[i].setBackground(null);
                }
            }
            if (icons[i] != null) {
                int iconTint = isActive
                        ? ((isLiquidGlass || (isShelf && isAero)) ? 0xFFF0FAFF : accent)
                        : inactiveColor;
                icons[i].setImageTintList(android.content.res.ColorStateList.valueOf(iconTint));
                ViewGroup.LayoutParams iconLp = icons[i].getLayoutParams();
                if (isShelf && isActive) {
                    int w = Math.round(46f * d);
                    int h = Math.round(26f * d);
                    if (iconLp != null && (iconLp.width != w || iconLp.height != h)) {
                        iconLp.width = w;
                        iconLp.height = h;
                        icons[i].setLayoutParams(iconLp);
                    }
                    icons[i].setPadding(Math.round(12f * d), Math.round(4f * d), Math.round(12f * d), Math.round(4f * d));
                    icons[i].setBackground(
                            id.shisen.app.util.AnimeThemeManager.createBottomDockItemIndicatorDrawable(host, layoutMode));
                } else {
                    int sz = Math.round((isCompact ? 17f : 18f) * d);
                    if (iconLp != null && (iconLp.width != sz || iconLp.height != sz)) {
                        iconLp.width = sz;
                        iconLp.height = sz;
                        icons[i].setLayoutParams(iconLp);
                    }
                    icons[i].setPadding(0, 0, 0, 0);
                    icons[i].setBackground(null);
                }
            }
            if (labels[i] != null) {
                labels[i].setTextColor(isActive ? (isLiquidGlass ? 0xFFF0FAFF : accent) : inactiveColor);
                labels[i].setTypeface(null, isActive ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
                labels[i].setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 10f);
                labels[i].setLetterSpacing(isEditorial ? 0.06f : (isShelf ? 0.02f : 0f));
            }
        }
        if (tabSwitched && !reducedMotion && activeIndex >= 0 && icons[activeIndex] != null) {
            ImageView activeIcon = icons[activeIndex];
            if (lgMotion) {
                View pill = isShelf ? activeIcon : containers[activeIndex];
                int direction = Integer.compare(activeIndex, lastActiveBottomDockIndex);
                id.shisen.app.util.MotionHelper.animateLiquidDropletMorph(pill, direction);
                if (!isShelf) {
                    activeIcon.animate().cancel();
                    activeIcon.setScaleX(0.84f);
                    activeIcon.setScaleY(0.84f);
                    activeIcon.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(480L)
                            .setInterpolator(id.shisen.app.util.MotionHelper.LIQUID_DROPLET)
                            .withLayer()
                            .start();
                }
            } else {
                activeIcon.animate().cancel();
                activeIcon.setScaleX(0.90f);
                activeIcon.setScaleY(0.90f);
                activeIcon.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(230L)
                        .setInterpolator(id.shisen.app.util.MotionHelper.SPRING_RELEASE)
                        .withLayer()
                        .start();
            }
        }
        lastActiveBottomDockIndex = activeIndex;
    }

    public void applyTheme() {
        if (host == null) return;
        int accent = id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(host);
        boolean isLiquidGlass = id.shisen.app.util.AnimeThemeManager.isLiquidGlassTheme(host);
        boolean isAero = id.shisen.app.util.AnimeThemeManager.isAeroTheme(host);
        float d = host.getResources().getDisplayMetrics().density;

        if (layoutSideRail != null) {
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    layoutSideRail,
                    id.shisen.app.util.AnimeThemeManager.createSaoSideRailDrawable(host));
            View tvLogo = host.findViewById(R.id.tv_app_logo);
            View tvKanji = host.findViewById(R.id.tv_app_logo_kanji);
            if (tvLogo != null) tvLogo.setVisibility(View.GONE);
            if (tvKanji != null) tvKanji.setVisibility(View.GONE);
        }
        if (railDividerSettings != null) {
            railDividerSettings.setBackgroundColor(
                    id.shisen.app.util.AnimeThemeManager.getBottomDockDividerColor(host));
        }
        if (layoutFoldedMenu != null) {
            android.graphics.drawable.Drawable panelBg =
                    id.shisen.app.util.AnimeThemeManager.createFoldedMenuPanelDrawable(host);
            if (panelBg != null) {
                int pad = Math.round(10f * d);
                layoutFoldedMenu.setPadding(pad, pad, pad, pad);
                layoutFoldedMenu.setBackground(panelBg);
            } else {
                layoutFoldedMenu.setPadding(0, 0, 0, 0);
                layoutFoldedMenu.setBackground(null);
            }
        }
        if (scrimFoldedMenu != null) {
            scrimFoldedMenu.setBackgroundColor(id.shisen.app.util.AnimeThemeManager.getFoldedMenuScrimColor(host));
        }
        applyLiquidGlassBackdropBlur(isFoldedMenuOpen && isLiquidGlass);
        if (fabMenuTrigger != null) {
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    fabMenuTrigger,
                    id.shisen.app.util.AnimeThemeManager.createFabTriggerDrawable(host));
        }
        if (ivFabIcon != null) {
            ivFabIcon.setImageTintList(android.content.res.ColorStateList.valueOf((isLiquidGlass || isAero) ? 0xFFF0FAFF : accent));
        }
        if (host.menuItemSettings != null) {
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    host.menuItemSettings,
                    id.shisen.app.util.AnimeThemeManager.createMenuPillDrawable(host, false));
            tintMenuIcon(host.menuItemSettings, accent, false);
        }
        updateFoldedMenuHighlight(host.getCurrentTab());
        updateNavigationChrome();
    }

    private void applyLiquidGlassBackdropBlur(boolean enable) {
        if (host == null || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) return;
        android.graphics.RenderEffect effect = enable
                ? android.graphics.RenderEffect.createBlurEffect(20f, 20f, android.graphics.Shader.TileMode.CLAMP)
                : null;
        View content = host.findViewById(R.id.swipe_refresh);
        View topBar = host.findViewById(R.id.layout_aurora_top);
        if (content != null) content.setRenderEffect(effect);
        if (topBar != null) topBar.setRenderEffect(effect);
    }

    private void tintMenuIcon(View item, int accentColor, boolean isActive) {
        if (!(item instanceof ViewGroup) || host == null) return;
        ViewGroup vg = (ViewGroup) item;
        boolean sao = id.shisen.app.util.AnimeThemeManager.isMobileSaoEnabled();
        boolean liquidGlass = id.shisen.app.util.AnimeThemeManager.isLiquidGlassTheme(host);
        boolean aero = id.shisen.app.util.AnimeThemeManager.isAeroTheme(host);
        boolean modernBox = id.shisen.app.util.AnimeThemeManager.isCatppuccinTheme(host)
                || id.shisen.app.util.AnimeThemeManager.isYorhaTheme(host)
                || id.shisen.app.util.AnimeThemeManager.isMangaInkTheme(host)
                || id.shisen.app.util.AnimeThemeManager.isSakuraTheme(host);
        int iconTint = (liquidGlass || aero)
                ? (isActive ? accentColor : 0xFFEAF6FF)
                : ((sao && !isActive) ? 0xFFD4D4D8 : accentColor);
        for (int i = 0; i < vg.getChildCount(); i++) {
            View child = vg.getChildAt(i);
            if (child instanceof ImageView) {
                ImageView iv = (ImageView) child;
                iv.setImageTintList(android.content.res.ColorStateList.valueOf(iconTint));
                float d = host.getResources().getDisplayMetrics().density;
                if (sao || liquidGlass || aero || modernBox) {
                    int badgeSize = Math.round(24f * d);
                    ViewGroup.LayoutParams lp = iv.getLayoutParams();
                    if (lp != null && lp.width != badgeSize) {
                        lp.width = badgeSize;
                        lp.height = badgeSize;
                        iv.setLayoutParams(lp);
                    }
                    int pad = Math.round(4f * d);
                    iv.setPadding(pad, pad, pad, pad);
                    if (liquidGlass || aero) {
                        int fill = isActive ? (aero ? 0x6622D3EE : 0x4D67E8F9) : (aero ? 0x33E0F7FF : 0x26FFFFFF);
                        int stroke = isActive ? 0xD9FFFFFF : (aero ? 0x80E0F7FF : 0x4DFFFFFF);
                        iv.setBackground(id.shisen.app.util.AnimeThemeManager.createPillDrawable(
                                host, fill, stroke, 1f, 12f));
                    } else if (modernBox) {
                        int fill = isActive
                                ? id.shisen.app.util.AnimeThemeManager.withAlpha(accentColor, 0x26)
                                : id.shisen.app.util.AnimeThemeManager.getSurfaceColor(host);
                        int stroke = isActive ? accentColor : id.shisen.app.util.AnimeThemeManager.getBottomDockDividerColor(host);
                        iv.setBackground(id.shisen.app.util.AnimeThemeManager.createPillDrawable(
                                host, fill, stroke, 1f,
                                id.shisen.app.util.AnimeThemeManager.getThemeCornerRadiusDp(host, 6f)));
                    } else {
                        int fill = isActive
                                ? id.shisen.app.util.AnimeThemeManager.withAlpha(accentColor, 0x24)
                                : id.shisen.app.util.AnimeThemeManager.getSaoElevatedColor();
                        int stroke = isActive
                                ? accentColor
                                : id.shisen.app.util.AnimeThemeManager.getSaoHairlineColor();
                        iv.setBackground(id.shisen.app.util.AnimeThemeManager.createSaoSquareBadgeDrawable(
                                host, fill, stroke, 1f));
                    }
                } else {
                    iv.setPadding(0, 0, 0, 0);
                    iv.setBackground(null);
                }
                break;
            }
        }
    }

    private void updateFoldedMenuHighlight(MainActivity.MainTab currentTab) {
        updateFoldedMenuHighlight(currentTab, false);
    }

    private void updateFoldedMenuHighlight(MainActivity.MainTab currentTab, boolean forceAlign) {
        if (host == null) return;
        View[] items = {
                host.menuItemMusim, host.menuItemAiring, host.menuItemJadwal,
                host.menuItemRiwayat, host.menuItemFavorit, host.menuItemKatalog, host.menuItemGenre,
                host.menuItemSettings
        };
        TextView[] titles = {
                host.tvMenuMusim, host.tvMenuAiring, host.tvMenuJadwal,
                host.tvMenuRiwayat, host.tvMenuFavorit, host.tvMenuKatalog, host.tvMenuGenre,
                host.tvMenuSettings
        };
        MainActivity.MainTab[] tabEnums = {
                MainActivity.MainTab.MUSIM, MainActivity.MainTab.AIRING, MainActivity.MainTab.JADWAL,
                MainActivity.MainTab.RIWAYAT, MainActivity.MainTab.FAVORIT, MainActivity.MainTab.KATALOG, MainActivity.MainTab.GENRE,
                MainActivity.MainTab.PENGATURAN
        };

        int activeColor = id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(host);
        int activeTextColor = (id.shisen.app.util.AnimeThemeManager.isAeroTheme(host)
                || id.shisen.app.util.AnimeThemeManager.isLiquidGlassTheme(host)) ? 0xFFF0FAFF : activeColor;
        int inactiveColor = ContextCompat.getColor(host, R.color.text_frost_bright);

        boolean collapsedSidebar = (layoutSideRail != null && scrollSidebarMenu != null);
        float d = host.getResources().getDisplayMetrics().density;
        int scrollH = scrollSidebarMenu != null ? scrollSidebarMenu.getHeight() : 0;
        int pageH = scrollH > 0 ? scrollH : Math.round(180f * d);
        int padH = Math.round(4f * d);
        int padV = Math.round(8f * d);
        int activePageIndex = -1;

        boolean isToku = host.isTokusatsuMode();
        MainActivity.TokuTab tokuTab = host.getCurrentTokuTab();
        int visiblePageIdx = 0;

        for (int i = 0; i < items.length; i++) {
            if (items[i] == null || titles[i] == null) continue;
            boolean isActive;
            if (isToku) {
                isActive = (tokuTab == MainActivity.TokuTab.RIWAYAT && tabEnums[i] == MainActivity.MainTab.RIWAYAT)
                        || (tokuTab == MainActivity.TokuTab.FAVORIT && tabEnums[i] == MainActivity.MainTab.FAVORIT)
                        || (tokuTab == MainActivity.TokuTab.KATALOG && tabEnums[i] == MainActivity.MainTab.KATALOG)
                        || (tokuTab == MainActivity.TokuTab.PENGATURAN && tabEnums[i] == MainActivity.MainTab.PENGATURAN);
            } else {
                isActive = (tabEnums[i] == currentTab);
            }

            if (collapsedSidebar) {
                boolean isScrollItem = (items[i] != host.menuItemSettings);
                if (isScrollItem && items[i].getVisibility() == View.VISIBLE) {
                    // Setiap halaman menu dalam pager vertikal berukuran 1 penuh tinggi viewport ScrollView
                    ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) items[i].getLayoutParams();
                    if (lp != null && (lp.height != pageH || lp.bottomMargin != 0)) {
                        lp.height = pageH;
                        lp.bottomMargin = 0;
                        items[i].setLayoutParams(lp);
                    }
                    items[i].setPadding(padH, padV, padH, padV);
                    titles[i].setVisibility(View.VISIBLE);
                    if (titles[i] instanceof VerticalTextView) {
                        ((VerticalTextView) titles[i]).setVerticalText(true);
                    }
                    titles[i].setMaxHeight(Math.max(Math.round(60f * d), pageH - Math.round(24f * d)));
                    if (isActive) {
                        activePageIndex = visiblePageIdx;
                        lastFeedPageIndex = visiblePageIdx;
                    }
                    visiblePageIdx++;
                } else if (!isScrollItem) {
                    titles[i].setVisibility(View.GONE);
                }
            }

            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    items[i],
                    id.shisen.app.util.AnimeThemeManager.createMenuPillDrawable(host, isActive));
            if (!collapsedSidebar || items[i] == host.menuItemSettings) {
                tintMenuIcon(items[i], activeColor, isActive);
            }
            titles[i].setTextColor(isActive ? activeTextColor : inactiveColor);
            titles[i].setTypeface(null, isActive ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }

        if (collapsedSidebar && scrollSidebarMenu != null && scrollH > 0) {
            final int targetPage = activePageIndex >= 0 ? activePageIndex : lastFeedPageIndex;
            if (forceAlign || scrollSidebarMenu.getCurrentPage() != targetPage) {
                scrollSidebarMenu.post(() -> scrollSidebarMenu.snapToPage(targetPage, !forceAlign, false));
            }
        }
    }

    public boolean handleBackPressed() {
        if (isFoldedMenuOpen) {
            setFoldedMenuOpen(false);
            return true;
        }
        return false;
    }

    public int getGridSpan(int widthDp) {
        String mode = host != null
                ? id.shisen.app.util.AppSettings.getUiLayoutMode(host)
                : id.shisen.app.util.AppSettings.LAYOUT_ORIGINAL;
        return id.shisen.app.util.AppSettings.getGridSpanForWidth(widthDp, layoutSideRail != null, mode);
    }

    public void toggleFoldedMenu() {
        setFoldedMenuOpen(!isFoldedMenuOpen);
    }

    public void setFoldedMenuOpen(boolean open) {
        if (isFoldedMenuOpen == open) return;
        isFoldedMenuOpen = open;
        if (open) {
            syncFoldedMenuItemsVisibility();
        }
        if (host != null) {
            updateBottomDockHighlight(host.getCurrentTab());
        }
        HapticHelper.performTick();
        applyLiquidGlassBackdropBlur(open && id.shisen.app.util.AnimeThemeManager.isLiquidGlassTheme(host));

        if (id.shisen.app.util.MotionHelper.isReducedMotion(host)) {
            if (scrimFoldedMenu != null) {
                scrimFoldedMenu.animate().cancel();
                scrimFoldedMenu.setAlpha(open ? 1.0f : 0f);
                scrimFoldedMenu.setVisibility(open ? View.VISIBLE : View.GONE);
            }
            View targetMenu = scrollFoldedMenu != null ? scrollFoldedMenu : layoutFoldedMenu;
            if (targetMenu != null) {
                targetMenu.animate().cancel();
                targetMenu.setAlpha(open ? 1.0f : 0f);
                targetMenu.setScaleX(1.0f);
                targetMenu.setScaleY(1.0f);
                targetMenu.setTranslationY(0f);
                targetMenu.setVisibility(open ? View.VISIBLE : View.GONE);
            }
            if (layoutPagination != null && layoutPagination.getVisibility() == View.VISIBLE) {
                layoutPagination.animate().cancel();
                layoutPagination.setAlpha(open ? 0f : 1.0f);
                layoutPagination.setTranslationY(open ? 24f : 0f);
            }
            if (ivFabIcon != null) {
                ivFabIcon.animate().cancel();
                ivFabIcon.setRotation(open ? 135f : 0f);
                ivFabIcon.setScaleX(1.0f);
                ivFabIcon.setScaleY(1.0f);
                ivFabIcon.setImageResource(open ? R.drawable.ic_close : R.drawable.ic_menu);
            }
            return;
        }

        boolean lgMotion = id.shisen.app.util.MotionHelper.isLiquidGlassMotionActive(host);
        float d = host != null ? host.getResources().getDisplayMetrics().density : 2f;

        if (scrimFoldedMenu != null) {
            scrimFoldedMenu.animate().cancel();
            if (open) {
                scrimFoldedMenu.setVisibility(View.VISIBLE);
                scrimFoldedMenu.setAlpha(0f);
                scrimFoldedMenu.animate()
                        .alpha(1.0f)
                        .setDuration(lgMotion ? 360L : 240L)
                        .setInterpolator(lgMotion
                                ? id.shisen.app.util.MotionHelper.LIQUID_SETTLE
                                : FLUID_ENTER)
                        .start();
            } else {
                scrimFoldedMenu.animate()
                        .alpha(0f)
                        .setDuration(lgMotion ? 260L : 190L)
                        .setInterpolator(FLUID_EXIT)
                        .withEndAction(() -> scrimFoldedMenu.setVisibility(View.GONE))
                        .start();
            }
        }

        View targetMenu = scrollFoldedMenu != null ? scrollFoldedMenu : layoutFoldedMenu;
        if (targetMenu != null) {
            targetMenu.animate().cancel();
            if (layoutFoldedMenu != null) {
                for (int i = 0; i < layoutFoldedMenu.getChildCount(); i++) {
                    View child = layoutFoldedMenu.getChildAt(i);
                    if (child != null) {
                        child.animate().cancel();
                        child.setAlpha(1f);
                        child.setTranslationY(0f);
                    }
                }
            }
            if (open) {
                targetMenu.setAlpha(0f);
                targetMenu.setVisibility(View.VISIBLE);
                Runnable startEnterAnim = () -> {
                    if (!isFoldedMenuOpen) return;
                    targetMenu.setPivotX(targetMenu.getWidth());
                    targetMenu.setPivotY(targetMenu.getHeight());
                    if (lgMotion) {
                        targetMenu.setScaleX(0.80f);
                        targetMenu.setScaleY(0.74f);
                        targetMenu.setTranslationY(28f * d);
                        targetMenu.animate()
                                .alpha(1.0f)
                                .scaleX(1.0f)
                                .scaleY(1.0f)
                                .translationY(0f)
                                .setDuration(520L)
                                .setInterpolator(id.shisen.app.util.MotionHelper.LIQUID_SPRING)
                                .withLayer()
                                .start();
                        View sheenPanel = layoutFoldedMenu != null ? layoutFoldedMenu : targetMenu;
                        sheenPanel.post(() -> id.shisen.app.util.MotionHelper.playGlassSheen(sheenPanel, false));
                        if (layoutFoldedMenu != null) {
                            int staggerIdx = 0;
                            float childShift = 10f * d;
                            for (int i = 0; i < layoutFoldedMenu.getChildCount(); i++) {
                                View child = layoutFoldedMenu.getChildAt(i);
                                if (child == null || child.getVisibility() != View.VISIBLE) continue;
                                child.animate().cancel();
                                child.setAlpha(0f);
                                child.setTranslationY(childShift);
                                child.animate()
                                        .alpha(1f)
                                        .translationY(0f)
                                        .setStartDelay(staggerIdx * 32L)
                                        .setDuration(380L)
                                        .setInterpolator(id.shisen.app.util.MotionHelper.LIQUID_SPRING)
                                        .withLayer()
                                        .start();
                                staggerIdx++;
                            }
                        }
                    } else {
                        targetMenu.setScaleX(0.85f);
                        targetMenu.setScaleY(0.85f);
                        targetMenu.setTranslationY(40f);
                        targetMenu.animate()
                                .alpha(1.0f)
                                .scaleX(1.0f)
                                .scaleY(1.0f)
                                .translationY(0f)
                                .setDuration(280)
                                .setInterpolator(FLUID_ENTER)
                                .start();
                    }
                };
                if (targetMenu.getWidth() > 0 && targetMenu.getHeight() > 0) {
                    startEnterAnim.run();
                } else {
                    targetMenu.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
                        @Override
                        public boolean onPreDraw() {
                            if (targetMenu.getViewTreeObserver().isAlive()) {
                                targetMenu.getViewTreeObserver().removeOnPreDrawListener(this);
                            }
                            startEnterAnim.run();
                            return true;
                        }
                    });
                }
            } else if (lgMotion) {
                targetMenu.animate()
                        .alpha(0f)
                        .scaleX(0.84f)
                        .scaleY(0.80f)
                        .translationY(20f * d)
                        .setDuration(300L)
                        .setInterpolator(FLUID_EXIT)
                        .withLayer()
                        .withEndAction(() -> targetMenu.setVisibility(View.GONE))
                        .start();
            } else {
                targetMenu.animate()
                        .alpha(0f)
                        .scaleX(0.88f)
                        .scaleY(0.88f)
                        .translationY(30f)
                        .setDuration(190)
                        .setInterpolator(FLUID_EXIT)
                        .withEndAction(() -> targetMenu.setVisibility(View.GONE))
                        .start();
            }
        }

        // Koordinasi Pagination Bar: Meluncur turun saat menu buka, meluncur naik saat menu tutup
        if (layoutPagination != null && layoutPagination.getVisibility() == View.VISIBLE) {
            if (open) {
                layoutPagination.animate()
                        .alpha(0f)
                        .translationY(24f)
                        .setDuration(180)
                        .setInterpolator(FLUID_EXIT)
                        .start();
            } else {
                layoutPagination.animate()
                        .alpha(1.0f)
                        .translationY(0f)
                        .setDuration(260)
                        .setInterpolator(FLUID_ENTER)
                        .start();
            }
        }

        // FAB Icon: Rotasi 135° dengan micro-bounce scale yang elastis
        if (ivFabIcon != null) {
            ivFabIcon.animate().cancel();
            if (open) {
                if (lgMotion) {
                    ivFabIcon.animate()
                            .rotation(135f)
                            .scaleX(1.10f)
                            .scaleY(1.10f)
                            .setDuration(460L)
                            .setInterpolator(id.shisen.app.util.MotionHelper.LIQUID_SPRING)
                            .withLayer()
                            .start();
                    if (fabMenuTrigger != null) {
                        id.shisen.app.util.MotionHelper.playGlassSheen(fabMenuTrigger, false);
                    }
                } else {
                    ivFabIcon.animate()
                            .rotation(135f)
                            .scaleX(1.08f)
                            .scaleY(1.08f)
                            .setDuration(280)
                            .setInterpolator(FLUID_ENTER)
                            .start();
                }
                ivFabIcon.setImageResource(R.drawable.ic_close);
            } else {
                if (lgMotion) {
                    ivFabIcon.animate()
                            .rotation(0f)
                            .scaleX(1.0f)
                            .scaleY(1.0f)
                            .setDuration(380L)
                            .setInterpolator(id.shisen.app.util.MotionHelper.LIQUID_SPRING)
                            .withLayer()
                            .start();
                } else {
                    ivFabIcon.animate()
                            .rotation(0f)
                            .scaleX(1.0f)
                            .scaleY(1.0f)
                            .setDuration(220)
                            .setInterpolator(FLUID_EXIT)
                            .start();
                }
                ivFabIcon.setImageResource(R.drawable.ic_menu);
            }
        }
    }
}
