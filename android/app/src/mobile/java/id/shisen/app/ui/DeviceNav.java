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
    private LinearLayout layoutBottomNavRow;
    private LinearLayout layoutTokuBottomNavRow;
    private View viewBottomNavDivider;
    private View navBottomMusim, navBottomJadwal, navBottomKatalog, navBottomFavorit, navBottomMore;
    private ImageView ivBottomMusim, ivBottomJadwal, ivBottomKatalog, ivBottomFavorit, ivBottomMore;
    private TextView tvBottomMusim, tvBottomJadwal, tvBottomKatalog, tvBottomFavorit, tvBottomMore;
    private View tokuBottomRider, tokuBottomSentai, tokuBottomUltra, tokuBottomFavorit, tokuBottomMore;
    private ImageView ivTokuBottomRider, ivTokuBottomSentai, ivTokuBottomUltra, ivTokuBottomFavorit, ivTokuBottomMore;
    private TextView tvTokuBottomRider, tvTokuBottomSentai, tvTokuBottomUltra, tvTokuBottomFavorit, tvTokuBottomMore;

    private int lastTopInset = 0, lastBottomInset = 0, lastLeftInset = 0, lastRightInset = 0;
    private float lastDensity = 0f;

    private View layoutSideRail;
    private View railDividerSettings;
    private VerticalPagerScrollView scrollSidebarMenu;
    private VerticalPagerScrollView scrollTokuSidebarMenu;
    private int lastSidebarViewportHeight = -1;
    private int lastTokuSidebarViewportHeight = -1;
    private int lastFeedPageIndex = 0;
    private int lastTokuFeedPageIndex = 0;
    private LinearLayout layoutPagination;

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
        View rawTokuScrollSidebar = root.findViewById(R.id.scroll_toku_sidebar_menu);
        scrollTokuSidebarMenu = (rawTokuScrollSidebar instanceof VerticalPagerScrollView)
                ? (VerticalPagerScrollView) rawTokuScrollSidebar : null;
        lastSidebarViewportHeight = -1;
        lastTokuSidebarViewportHeight = -1;
        if (layoutSideRail != null) {
            View tvLogo = root.findViewById(R.id.tv_app_logo);
            View tvKanji = root.findViewById(R.id.tv_app_logo_kanji);
            if (tvLogo != null) tvLogo.setVisibility(View.GONE);
            if (tvKanji != null) tvKanji.setVisibility(View.GONE);
        }
        if (scrollSidebarMenu != null) {
            scrollSidebarMenu.setPageCount(7);
            scrollSidebarMenu.setOnPageSnapListener(pageIndex -> {
                MainActivity.MainTab[] tabs = {
                        MainActivity.MainTab.MUSIM, MainActivity.MainTab.AIRING, MainActivity.MainTab.JADWAL,
                        MainActivity.MainTab.RIWAYAT, MainActivity.MainTab.FAVORIT, MainActivity.MainTab.KATALOG,
                        MainActivity.MainTab.GENRE
                };
                if (host != null && pageIndex >= 0 && pageIndex < tabs.length) {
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
        if (scrollTokuSidebarMenu != null) {
            scrollTokuSidebarMenu.setPageCount(8);
            scrollTokuSidebarMenu.setOnPageSnapListener(pageIndex -> {
                MainActivity.TokusatsuTab[] tabs = {
                        MainActivity.TokusatsuTab.KAMEN_RIDER, MainActivity.TokusatsuTab.SUPER_SENTAI,
                        MainActivity.TokusatsuTab.ULTRAMAN, MainActivity.TokusatsuTab.GARO,
                        MainActivity.TokusatsuTab.MOVIE, MainActivity.TokusatsuTab.OTHER,
                        MainActivity.TokusatsuTab.RIWAYAT, MainActivity.TokusatsuTab.FAVORIT
                };
                if (host != null && pageIndex >= 0 && pageIndex < tabs.length) {
                    MainActivity.TokusatsuTab targetTab = tabs[pageIndex];
                    if (targetTab != host.getCurrentTokuTab()) {
                        HapticHelper.performTick();
                        host.selectTokusatsuMenuItem(targetTab);
                    }
                }
            });
            scrollTokuSidebarMenu.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                int h = bottom - top;
                if (h > 0 && h != lastTokuSidebarViewportHeight && host != null) {
                    lastTokuSidebarViewportHeight = h;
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
        layoutTokuBottomNavRow = root.findViewById(R.id.layout_toku_bottom_nav_row);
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
        tokuBottomRider = root.findViewById(R.id.toku_bottom_kamen_rider);
        tokuBottomSentai = root.findViewById(R.id.toku_bottom_super_sentai);
        tokuBottomUltra = root.findViewById(R.id.toku_bottom_ultraman);
        tokuBottomFavorit = root.findViewById(R.id.toku_bottom_favorit);
        tokuBottomMore = root.findViewById(R.id.toku_bottom_more);
        ivTokuBottomRider = root.findViewById(R.id.iv_toku_bottom_rider);
        ivTokuBottomSentai = root.findViewById(R.id.iv_toku_bottom_sentai);
        ivTokuBottomUltra = root.findViewById(R.id.iv_toku_bottom_ultra);
        ivTokuBottomFavorit = root.findViewById(R.id.iv_toku_bottom_favorit);
        ivTokuBottomMore = root.findViewById(R.id.iv_toku_bottom_more);
        tvTokuBottomRider = root.findViewById(R.id.tv_toku_bottom_rider);
        tvTokuBottomSentai = root.findViewById(R.id.tv_toku_bottom_sentai);
        tvTokuBottomUltra = root.findViewById(R.id.tv_toku_bottom_ultra);
        tvTokuBottomFavorit = root.findViewById(R.id.tv_toku_bottom_favorit);
        tvTokuBottomMore = root.findViewById(R.id.tv_toku_bottom_more);
        layoutPagination = root.findViewById(R.id.layout_pagination);
        isFoldedMenuOpen = false;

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
        if (tokuBottomRider != null) {
            tokuBottomRider.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                if (host != null) host.selectTokusatsuMenuItem(MainActivity.TokusatsuTab.KAMEN_RIDER);
            });
        }
        if (tokuBottomSentai != null) {
            tokuBottomSentai.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                if (host != null) host.selectTokusatsuMenuItem(MainActivity.TokusatsuTab.SUPER_SENTAI);
            });
        }
        if (tokuBottomUltra != null) {
            tokuBottomUltra.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                if (host != null) host.selectTokusatsuMenuItem(MainActivity.TokusatsuTab.ULTRAMAN);
            });
        }
        if (tokuBottomFavorit != null) {
            tokuBottomFavorit.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                if (host != null) host.selectTokusatsuMenuItem(MainActivity.TokusatsuTab.FAVORIT);
            });
        }
        if (tokuBottomMore != null) {
            tokuBottomMore.setOnClickListener(v -> {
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
        if (scrollSidebarMenu != null) {
            scrollSidebarMenu.setVisibility(isToku ? View.GONE : View.VISIBLE);
        }
        if (scrollTokuSidebarMenu != null) {
            scrollTokuSidebarMenu.setVisibility(isToku ? View.VISIBLE : View.GONE);
        }
        if (host.layoutAnimeMenuGroup != null) {
            host.layoutAnimeMenuGroup.setVisibility(isToku ? View.GONE : View.VISIBLE);
        }
        if (host.layoutTokuMenuGroup != null) {
            host.layoutTokuMenuGroup.setVisibility(isToku ? View.VISIBLE : View.GONE);
        }
        if (!isToku) {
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
                    boolean visible = isTabShownInFoldedMenu(useBottomDock, tabs[i]);
                    menuViews[i].setVisibility(visible ? View.VISIBLE : View.GONE);
                }
            }
        } else {
            View[] tokuViews = {
                    host.tokuMenuKamenRider, host.tokuMenuSuperSentai, host.tokuMenuUltraman,
                    host.tokuMenuGaro, host.tokuMenuMovie, host.tokuMenuOther,
                    host.tokuMenuRiwayat, host.tokuMenuFavorit
            };
            boolean[] hiddenInDock = {true, true, true, false, false, false, false, true};
            for (int i = 0; i < tokuViews.length; i++) {
                if (tokuViews[i] != null) {
                    boolean visible = !useBottomDock || !hiddenInDock[i];
                    tokuViews[i].setVisibility(visible ? View.VISIBLE : View.GONE);
                }
            }
            if (host.menuItemSettings != null) {
                host.menuItemSettings.setVisibility(View.VISIBLE);
            }
        }
    }

    public void updateNavigationChrome() {
        if (host == null) return;
        boolean useBottomDock = isUsingBottomDock();
        boolean isToku = host.isTokusatsuMode();
        if (scrollSidebarMenu != null) {
            scrollSidebarMenu.setVisibility(isToku ? View.GONE : View.VISIBLE);
        }
        if (scrollTokuSidebarMenu != null) {
            scrollTokuSidebarMenu.setVisibility(isToku ? View.VISIBLE : View.GONE);
        }
        if (layoutBottomNav != null) {
            layoutBottomNav.setVisibility(useBottomDock ? View.VISIBLE : View.GONE);
        }
        if (layoutBottomNavRow != null) {
            layoutBottomNavRow.setVisibility(!isToku ? View.VISIBLE : View.GONE);
        }
        if (layoutTokuBottomNavRow != null) {
            layoutTokuBottomNavRow.setVisibility(isToku ? View.VISIBLE : View.GONE);
        }
        if (fabMenuTrigger != null) {
            fabMenuTrigger.setVisibility((!useBottomDock && layoutSideRail == null) ? View.VISIBLE : View.GONE);
        }
        syncFoldedMenuItemsVisibility();
        if (useBottomDock) {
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
                lp.bottomMargin = baseBottomMargin;
                lp.setMarginEnd(baseEndMargin);
                fabMenuTrigger.setLayoutParams(lp);
            }
        }
        if (layoutPagination != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) layoutPagination.getLayoutParams();
            if (lp != null) {
                lp.bottomMargin = baseBottomMargin;
                layoutPagination.setLayoutParams(lp);
            }
        }

        int menuBottomMargin = useBottomDock
                ? ((int) ((isCompactDock ? 78 : 70) * density) + bottomInset)
                : (baseBottomMargin + (int) (48 * density) + (int) (10 * density));

        boolean isLand = host != null && host.getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;

        if (scrollFoldedMenu != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) scrollFoldedMenu.getLayoutParams();
            if (lp != null) {
                lp.bottomMargin = menuBottomMargin;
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
                lp.bottomMargin = menuBottomMargin;
                lp.setMarginEnd(baseEndMargin);
                layoutFoldedMenu.setLayoutParams(lp);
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

        layoutBottomNav.setClipChildren(false);
        layoutBottomNav.setClipToPadding(false);
        android.graphics.drawable.Drawable dockBg =
                id.shisen.app.util.AnimeThemeManager.createBottomDockDrawable(host, layoutMode);
        LinearLayout activeRow = (host != null && host.isTokusatsuMode() && layoutTokuBottomNavRow != null)
                ? layoutTokuBottomNavRow : layoutBottomNavRow;
        LinearLayout inactiveRow = (activeRow == layoutTokuBottomNavRow) ? layoutBottomNavRow : layoutTokuBottomNavRow;
        if (inactiveRow != null) {
            inactiveRow.setVisibility(View.GONE);
        }
        if (activeRow != null) {
            activeRow.setVisibility(View.VISIBLE);
        }
        if (isCompact && activeRow != null) {
            layoutBottomNav.setClickable(false);
            layoutBottomNav.setFocusable(false);
            layoutBottomNav.setElevation(0f);
            layoutBottomNav.setBackground(null);
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(activeRow, dockBg);
            activeRow.setPadding(Math.round(8f * d), Math.round(4f * d), Math.round(8f * d), Math.round(4f * d));
            activeRow.setElevation(10f * d);
        } else {
            layoutBottomNav.setClickable(true);
            layoutBottomNav.setFocusable(true);
            layoutBottomNav.setElevation(8f * d);
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(layoutBottomNav, dockBg);
            if (activeRow != null) {
                activeRow.setBackground(null);
                activeRow.setPadding(Math.round(6f * d), Math.round(4f * d), Math.round(6f * d), Math.round(4f * d));
                activeRow.setElevation(0f);
            }
        }
        if (activeRow != null) {
            ViewGroup.LayoutParams rowLp = activeRow.getLayoutParams();
            int targetH = Math.round((isCompact ? 56f : (isShelf ? 60f : 58f)) * d);
            if (rowLp != null && rowLp.height != targetH) {
                rowLp.height = targetH;
                activeRow.setLayoutParams(rowLp);
            }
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
        MainActivity.TokusatsuTab tokuTab = host.getCurrentTokuTab();
        boolean moreTabActive;
        View[] containers;
        ImageView[] icons;
        TextView[] labels;
        boolean[] active;
        if (isToku) {
            moreTabActive = isFoldedMenuOpen
                    || tokuTab == MainActivity.TokusatsuTab.GARO
                    || tokuTab == MainActivity.TokusatsuTab.MOVIE
                    || tokuTab == MainActivity.TokusatsuTab.OTHER
                    || tokuTab == MainActivity.TokusatsuTab.RIWAYAT
                    || tokuTab == MainActivity.TokusatsuTab.PENGATURAN;
            containers = new View[]{tokuBottomRider, tokuBottomSentai, tokuBottomUltra, tokuBottomFavorit, tokuBottomMore};
            icons = new ImageView[]{ivTokuBottomRider, ivTokuBottomSentai, ivTokuBottomUltra, ivTokuBottomFavorit, ivTokuBottomMore};
            labels = new TextView[]{tvTokuBottomRider, tvTokuBottomSentai, tvTokuBottomUltra, tvTokuBottomFavorit, tvTokuBottomMore};
            active = new boolean[]{
                    tokuTab == MainActivity.TokusatsuTab.KAMEN_RIDER && !isFoldedMenuOpen,
                    tokuTab == MainActivity.TokusatsuTab.SUPER_SENTAI && !isFoldedMenuOpen,
                    tokuTab == MainActivity.TokusatsuTab.ULTRAMAN && !isFoldedMenuOpen,
                    tokuTab == MainActivity.TokusatsuTab.FAVORIT && !isFoldedMenuOpen,
                    moreTabActive
            };
        } else {
            moreTabActive = isFoldedMenuOpen
                    || currentTab == MainActivity.MainTab.AIRING
                    || currentTab == MainActivity.MainTab.RIWAYAT
                    || currentTab == MainActivity.MainTab.GENRE
                    || currentTab == MainActivity.MainTab.PENGATURAN;
            containers = new View[]{navBottomMusim, navBottomJadwal, navBottomKatalog, navBottomFavorit, navBottomMore};
            icons = new ImageView[]{ivBottomMusim, ivBottomJadwal, ivBottomKatalog, ivBottomFavorit, ivBottomMore};
            labels = new TextView[]{tvBottomMusim, tvBottomJadwal, tvBottomKatalog, tvBottomFavorit, tvBottomMore};
            active = new boolean[]{
                    currentTab == MainActivity.MainTab.MUSIM && !isFoldedMenuOpen,
                    currentTab == MainActivity.MainTab.JADWAL && !isFoldedMenuOpen,
                    currentTab == MainActivity.MainTab.KATALOG && !isFoldedMenuOpen,
                    currentTab == MainActivity.MainTab.FAVORIT && !isFoldedMenuOpen,
                    moreTabActive
            };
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
                        ? ((isShelf && (isAero || isLiquidGlass)) ? 0xFFF0FAFF : accent)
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
                labels[i].setTextColor(isActive ? accent : inactiveColor);
                labels[i].setTypeface(null, isActive ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
                labels[i].setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 10f);
                labels[i].setLetterSpacing(isEditorial ? 0.06f : (isShelf ? 0.02f : 0f));
            }
        }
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
                || id.shisen.app.util.AnimeThemeManager.isMangaInkTheme(host);
        int iconTint = (liquidGlass || aero)
                ? (isActive ? accentColor : 0xFFEAF6FF)
                : ((sao && !isActive) ? 0xFFCBD5E1 : accentColor);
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
        boolean isToku = host.isTokusatsuMode();
        if (isToku) {
            updateTokuMenuHighlight(host.getCurrentTokuTab(), forceAlign);
            return;
        }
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
        int activeTextColor = id.shisen.app.util.AnimeThemeManager.isAeroTheme(host) ? 0xFFF0FAFF : activeColor;
        int inactiveColor = ContextCompat.getColor(host, R.color.text_frost_bright);

        boolean collapsedSidebar = (layoutSideRail != null && scrollSidebarMenu != null);
        float d = host.getResources().getDisplayMetrics().density;
        int scrollH = scrollSidebarMenu != null ? scrollSidebarMenu.getHeight() : 0;
        int pageH = scrollH > 0 ? scrollH : Math.round(180f * d);
        int padH = Math.round(4f * d);
        int padV = Math.round(8f * d);
        int activePageIndex = -1;

        for (int i = 0; i < items.length; i++) {
            if (items[i] == null || titles[i] == null) continue;
            boolean isActive = (tabEnums[i] == currentTab);

            if (collapsedSidebar) {
                boolean isScrollItem = (items[i] != host.menuItemSettings);
                if (isScrollItem) {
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
                        activePageIndex = i;
                        lastFeedPageIndex = i;
                    }
                } else {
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

    private void updateTokuMenuHighlight(MainActivity.TokusatsuTab currentTokuTab, boolean forceAlign) {
        if (host == null) return;
        View[] items = {
                host.tokuMenuKamenRider, host.tokuMenuSuperSentai, host.tokuMenuUltraman,
                host.tokuMenuGaro, host.tokuMenuMovie, host.tokuMenuOther,
                host.tokuMenuRiwayat, host.tokuMenuFavorit, host.menuItemSettings
        };
        TextView[] titles = {
                host.tvTokuMenuKamenRider, host.tvTokuMenuSuperSentai, host.tvTokuMenuUltraman,
                host.tvTokuMenuGaro, host.tvTokuMenuMovie, host.tvTokuMenuOther,
                host.tvTokuMenuRiwayat, host.tvTokuMenuFavorit, host.tvMenuSettings
        };
        MainActivity.TokusatsuTab[] tabEnums = {
                MainActivity.TokusatsuTab.KAMEN_RIDER, MainActivity.TokusatsuTab.SUPER_SENTAI,
                MainActivity.TokusatsuTab.ULTRAMAN, MainActivity.TokusatsuTab.GARO,
                MainActivity.TokusatsuTab.MOVIE, MainActivity.TokusatsuTab.OTHER,
                MainActivity.TokusatsuTab.RIWAYAT, MainActivity.TokusatsuTab.FAVORIT,
                MainActivity.TokusatsuTab.PENGATURAN
        };

        int activeColor = id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(host);
        int activeTextColor = id.shisen.app.util.AnimeThemeManager.isAeroTheme(host) ? 0xFFF0FAFF : activeColor;
        int inactiveColor = ContextCompat.getColor(host, R.color.text_frost_bright);

        boolean collapsedSidebar = (layoutSideRail != null && scrollTokuSidebarMenu != null);
        float d = host.getResources().getDisplayMetrics().density;
        int scrollH = scrollTokuSidebarMenu != null ? scrollTokuSidebarMenu.getHeight() : 0;
        int pageH = scrollH > 0 ? scrollH : Math.round(180f * d);
        int padH = Math.round(4f * d);
        int padV = Math.round(8f * d);
        int activePageIndex = -1;

        for (int i = 0; i < items.length; i++) {
            if (items[i] == null || titles[i] == null) continue;
            boolean isActive = (tabEnums[i] == currentTokuTab);

            if (collapsedSidebar) {
                boolean isScrollItem = (items[i] != host.menuItemSettings);
                if (isScrollItem) {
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
                        activePageIndex = i;
                        lastTokuFeedPageIndex = i;
                    }
                } else {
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

        if (collapsedSidebar && scrollTokuSidebarMenu != null && scrollH > 0) {
            final int targetPage = activePageIndex >= 0 ? activePageIndex : lastTokuFeedPageIndex;
            if (forceAlign || scrollTokuSidebarMenu.getCurrentPage() != targetPage) {
                scrollTokuSidebarMenu.post(() -> scrollTokuSidebarMenu.snapToPage(targetPage, !forceAlign, false));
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

        if (scrimFoldedMenu != null) {
            if (open) {
                scrimFoldedMenu.setVisibility(View.VISIBLE);
                scrimFoldedMenu.setAlpha(0f);
                scrimFoldedMenu.animate()
                        .alpha(1.0f)
                        .setDuration(240)
                        .setInterpolator(FLUID_ENTER)
                        .start();
            } else {
                scrimFoldedMenu.animate()
                        .alpha(0f)
                        .setDuration(190)
                        .setInterpolator(FLUID_EXIT)
                        .withEndAction(() -> scrimFoldedMenu.setVisibility(View.GONE))
                        .start();
            }
        }

        View targetMenu = scrollFoldedMenu != null ? scrollFoldedMenu : layoutFoldedMenu;
        if (targetMenu != null) {
            targetMenu.animate().cancel();
            if (open) {
                targetMenu.setAlpha(0f);
                targetMenu.setVisibility(View.VISIBLE);
                Runnable startEnterAnim = () -> {
                    if (!isFoldedMenuOpen) return;
                    targetMenu.setPivotX(targetMenu.getWidth());
                    targetMenu.setPivotY(targetMenu.getHeight());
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
            if (open) {
                ivFabIcon.animate()
                        .rotation(135f)
                        .scaleX(1.08f)
                        .scaleY(1.08f)
                        .setDuration(280)
                        .setInterpolator(FLUID_ENTER)
                        .start();
                ivFabIcon.setImageResource(R.drawable.ic_close);
            } else {
                ivFabIcon.animate()
                        .rotation(0f)
                        .scaleX(1.0f)
                        .scaleY(1.0f)
                        .setDuration(220)
                        .setInterpolator(FLUID_EXIT)
                        .start();
                ivFabIcon.setImageResource(R.drawable.ic_menu);
            }
        }
    }
}
