package id.shisen.app.ui;

import android.animation.ValueAnimator;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import id.shisen.app.R;
import id.shisen.app.ui.home.MainActivity;
import id.shisen.app.util.TvFocusHelper;

/**
 * Pengontrol navigasi khusus varian Android TV:
 * Mengatur Left-Side Navigation Rail yang dapat otomatis expand (184dp) saat fokus
 * dan collapse (64dp ikon saja) saat fokus berpindah ke konten utama.
 */
public final class DeviceNav {

    private static final int RAIL_COLLAPSED_DP = 64;
    private static final int RAIL_EXPANDED_DP = 212;

    private final MainActivity host;
    private View layoutTvSideRail;
    private View[] railLabels;
    private View railDividerSettings;
    private View btnModeSwitcher;
    private TextView tvMenuModeSwitch;
    private boolean isRailExpanded = false;
    private ValueAnimator railWidthAnimator;

    public DeviceNav(MainActivity host) {
        this.host = host;
    }

    public void init(View root) {
        if (root == null || host == null) return;

        layoutTvSideRail = root.findViewById(R.id.layout_tv_side_rail);
        railDividerSettings = root.findViewById(R.id.rail_divider_settings);
        btnModeSwitcher = root.findViewById(R.id.btn_mode_switcher);
        tvMenuModeSwitch = root.findViewById(R.id.tv_menu_mode_switch);
        if (btnModeSwitcher != null) {
            btnModeSwitcher.setOnClickListener(v -> host.toggleTokusatsuMode());
        }

        railLabels = new View[]{
                root.findViewById(R.id.tv_app_logo),
                root.findViewById(R.id.tv_app_logo_kanji),
                root.findViewById(R.id.tv_menu_surprise),
                root.findViewById(R.id.tv_menu_downloads),
                root.findViewById(R.id.tv_menu_search),
                tvMenuModeSwitch,
                host.tvMenuMusim,
                host.tvMenuAiring,
                host.tvMenuJadwal,
                host.tvMenuRiwayat,
                host.tvMenuFavorit,
                host.tvMenuKatalog,
                host.tvMenuGenre,
                root.findViewById(R.id.tv_menu_settings)
        };

        View[] railItems = {
                host.findViewById(R.id.btn_surprise_trigger),
                host.findViewById(R.id.btn_downloads_trigger),
                host.findViewById(R.id.btn_search_trigger),
                btnModeSwitcher,
                host.menuItemMusim,
                host.menuItemAiring,
                host.menuItemJadwal,
                host.menuItemRiwayat,
                host.menuItemFavorit,
                host.menuItemKatalog,
                host.menuItemGenre,
                host.menuItemSettings
        };

        View.OnKeyListener railKeyListener = (v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                if (focusMainContentArea()) {
                    return true;
                }
            }
            return false;
        };

        for (View item : railItems) {
            if (item != null) {
                item.setFocusable(true);
                item.setClickable(true);
                TvFocusHelper.attachFocusScale(item, 1.04f);
                item.setOnKeyListener(railKeyListener);
            }
        }

        // Pasang focus scale pada kontrol topbar TV (Pagination, Clear History, Search Collapse)
        int[] topFocusableIds = {
                R.id.btn_prev_page,
                R.id.btn_next_page,
                R.id.btn_clear_history_all,
                R.id.btn_toku_filter,
                R.id.btn_collapse_search,
                R.id.btn_clear_search
        };
        for (int id : topFocusableIds) {
            View btn = root.findViewById(id);
            if (btn != null) {
                btn.setFocusable(true);
                TvFocusHelper.attachFocusScale(btn, 1.06f);
            }
        }

        // Pantau perubahan fokus global untuk otomatis expand/collapse sidebar
        root.getViewTreeObserver().addOnGlobalFocusChangeListener((oldFocus, newFocus) -> {
            if (newFocus == null || layoutTvSideRail == null) return;
            boolean focusInRail = isViewDescendantOf(newFocus, layoutTvSideRail);
            setRailExpanded(focusInRail);
        });

        applyTheme();
    }

    private void setRailExpanded(boolean expanded) {
        if (layoutTvSideRail == null || isRailExpanded == expanded) return;
        isRailExpanded = expanded;

        float density = host.getResources().getDisplayMetrics().density;
        int startWidth = layoutTvSideRail.getWidth();
        if (startWidth <= 0) {
            startWidth = (int) ((expanded ? RAIL_COLLAPSED_DP : RAIL_EXPANDED_DP) * density);
        }
        int targetWidth = (int) ((expanded ? RAIL_EXPANDED_DP : RAIL_COLLAPSED_DP) * density);

        if (railWidthAnimator != null && railWidthAnimator.isRunning()) {
            railWidthAnimator.cancel();
        }

        if (expanded) {
            setLabelsVisible(true, 0f);
        }

        final int sWidth = startWidth;
        final int tWidth = targetWidth;

        boolean lgMotion = id.shisen.app.util.MotionHelper.isLiquidGlassMotionActive(host);
        railWidthAnimator = ValueAnimator.ofFloat(0f, 1f);
        railWidthAnimator.setDuration(lgMotion ? 320L : 160L);
        railWidthAnimator.setInterpolator(lgMotion
                ? id.shisen.app.util.MotionHelper.LIQUID_SETTLE
                : new DecelerateInterpolator());
        railWidthAnimator.addUpdateListener(anim -> {
            float frac = anim.getAnimatedFraction();
            int curWidth = (int) (sWidth + (tWidth - sWidth) * frac);
            ViewGroup.LayoutParams lp = layoutTvSideRail.getLayoutParams();
            if (lp != null) {
                lp.width = curWidth;
                layoutTvSideRail.setLayoutParams(lp);
            }
            setLabelsAlpha(expanded ? frac : (1f - frac));
        });
        railWidthAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (!expanded) {
                    setLabelsVisible(false, 0f);
                } else {
                    setLabelsAlpha(1f);
                }
            }
        });
        railWidthAnimator.start();
        if (expanded && lgMotion) {
            id.shisen.app.util.MotionHelper.playGlassSheen(layoutTvSideRail, true);
        }
    }

    private void setLabelsVisible(boolean visible, float initialAlpha) {
        if (railLabels != null) {
            for (View label : railLabels) {
                if (label != null) {
                    label.setVisibility(visible ? View.VISIBLE : View.GONE);
                    label.setAlpha(initialAlpha);
                }
            }
        }
        if (railDividerSettings != null) {
            railDividerSettings.setVisibility(visible ? View.VISIBLE : View.GONE);
            railDividerSettings.setAlpha(initialAlpha);
        }
    }

    private void setLabelsAlpha(float alpha) {
        if (railLabels != null) {
            for (View label : railLabels) {
                if (label != null && label.getVisibility() == View.VISIBLE) {
                    label.setAlpha(alpha);
                }
            }
        }
        if (railDividerSettings != null && railDividerSettings.getVisibility() == View.VISIBLE) {
            railDividerSettings.setAlpha(alpha);
        }
    }

    private boolean focusMainContentArea() {
        if (host == null) return false;

        // 0. Jika mode pencarian sedang aktif, prioritaskan search input
        if (host.isSearchExpanded()) {
            View et = host.findViewById(R.id.et_search);
            if (et != null && et.isFocusable() && et.requestFocus()) {
                return true;
            }
        }

        // 1. Prioritaskan item pertama di RecyclerView katalog anime (Hero button atau kartu anime)
        if (host.focusFirstGridItem()) {
            return true;
        }

        // 2. Jika tab Pengaturan aktif, arahkan fokus ke panel Pengaturan
        View settingsView = host.findViewById(R.id.scroll_settings_view);
        if (settingsView != null && settingsView.getVisibility() == View.VISIBLE && settingsView.requestFocus()) {
            return true;
        }

        // 3. Fallback ke chip sub-filter jika sedang tampil
        View scrollSub = host.findViewById(R.id.scroll_sub_filters);
        ViewGroup layoutChips = host.findViewById(R.id.layout_sub_chips);
        if (scrollSub != null && scrollSub.getVisibility() == View.VISIBLE
                && layoutChips != null && layoutChips.getChildCount() > 0) {
            for (int i = 0; i < layoutChips.getChildCount(); i++) {
                View chip = layoutChips.getChildAt(i);
                if (chip != null && chip.isFocusable() && chip.requestFocus()) {
                    return true;
                }
            }
        }
        return false;
    }

    public void applyInsets(int topInset, int bottomInset, float density) {
        // Pada Android TV / Landscape, insets system bars tidak menggeser layout rail
    }

    public void applyInsets(int topInset, int bottomInset, int leftInset, int rightInset, float density) {
        applyInsets(topInset, bottomInset, density);
    }

    public void syncFabPaginationOffset() {
    }

    public void onTabChanged(MainActivity.MainTab tab) {
        updateTvRailHighlight(tab);
    }

    public void applyTheme() {
        if (host == null) return;
        int accent = id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(host);
        if (layoutTvSideRail != null) {
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    layoutTvSideRail,
                    id.shisen.app.util.AnimeThemeManager.createSaoSideRailDrawable(host));
        }
        if (railDividerSettings != null) {
            railDividerSettings.setBackgroundColor(
                    id.shisen.app.util.AnimeThemeManager.getBottomDockDividerColor(host));
        }
        int[] actionIds = {R.id.btn_surprise_trigger, R.id.btn_downloads_trigger, R.id.btn_search_trigger, R.id.btn_mode_switcher};
        for (int btnId : actionIds) {
            View actionBtn = host.findViewById(btnId);
            if (actionBtn != null) {
                id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                        actionBtn,
                        id.shisen.app.util.AnimeThemeManager.createTvFocusDrawable(host, true));
                tintRailIcon(actionBtn, accent);
            }
        }
        if (host.menuItemSettings != null) {
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    host.menuItemSettings,
                    id.shisen.app.util.AnimeThemeManager.createTvFocusDrawable(host, true));
            tintRailIcon(host.menuItemSettings, accent);
        }
        int[] topBtnIds = {R.id.btn_clear_history_all, R.id.btn_clear_search};
        for (int btnId : topBtnIds) {
            View topBtn = host.findViewById(btnId);
            if (topBtn != null) {
                id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                        topBtn,
                        id.shisen.app.util.AnimeThemeManager.createTvFocusDrawable(host, false));
            }
        }
        updateTvRailHighlight(host.getCurrentTab());
        updateNavigationChrome();
    }

    private void tintRailIcon(View item, int color) {
        if (!(item instanceof android.view.ViewGroup)) return;
        android.view.ViewGroup vg = (android.view.ViewGroup) item;
        for (int i = 0; i < vg.getChildCount(); i++) {
            View child = vg.getChildAt(i);
            if (child instanceof android.widget.ImageView) {
                ((android.widget.ImageView) child).setImageTintList(android.content.res.ColorStateList.valueOf(color));
                break;
            }
        }
    }

    private void updateTvRailHighlight(MainActivity.MainTab currentTab) {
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

        boolean isLiquidGlass = id.shisen.app.util.AnimeThemeManager.isLiquidGlassTheme(host);
        int activeColor = isLiquidGlass
                ? 0xFFF0FAFF
                : id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(host);
        int inactiveTextColor = isLiquidGlass
                ? 0xFFCFE6F7
                : ContextCompat.getColor(host, R.color.text_frost_bright);
        int inactiveIconColor = isLiquidGlass
                ? 0xFFCFE6F7
                : ContextCompat.getColor(host, R.color.text_frost_subtle);

        boolean isToku = host.isTokusatsuMode();
        MainActivity.TokuTab tokuTab = host.getCurrentTokuTab();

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
            id.shisen.app.util.AnimeThemeManager.applyBackgroundPreservingPadding(
                    items[i],
                    id.shisen.app.util.AnimeThemeManager.createTvFocusDrawable(host, true));
            items[i].setSelected(isActive);
            tintRailIcon(items[i], isActive ? activeColor : inactiveIconColor);
            titles[i].setTextColor(isActive ? activeColor : inactiveTextColor);
            titles[i].setTypeface(null, isActive ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
    }

    public boolean handleBackPressed() {
        if (host == null) return false;

        // Jika pencarian sedang aktif, tutup pencarian dan kembalikan fokus ke sidebar
        if (host.isSearchExpanded()) {
            host.collapseFluidSearch();
            View activeMenuItem = getActiveRailItem();
            if (activeMenuItem != null) {
                activeMenuItem.requestFocus();
            }
            return true;
        }

        View currentFocus = host.getCurrentFocus();
        if (layoutTvSideRail != null) {
            boolean isInRail = currentFocus != null && isViewDescendantOf(currentFocus, layoutTvSideRail);
            if (!isInRail) {
                View activeMenuItem = getActiveRailItem();
                if (activeMenuItem != null && activeMenuItem.requestFocus()) {
                    return true;
                }
            }
        }
        return false;
    }

    public View getActiveRailItem() {
        if (host == null) return null;
        if (host.isTokusatsuMode()) {
            switch (host.getCurrentTokuTab()) {
                case RIWAYAT: return host.menuItemRiwayat;
                case FAVORIT: return host.menuItemFavorit;
                case PENGATURAN: return host.menuItemSettings;
                case KATALOG:
                default:
                    return host.menuItemKatalog;
            }
        }
        MainActivity.MainTab tab = host.getCurrentTab();
        if (tab == null) return host.menuItemMusim;

        switch (tab) {
            case AIRING: return host.menuItemAiring;
            case JADWAL: return host.menuItemJadwal;
            case RIWAYAT: return host.menuItemRiwayat;
            case FAVORIT: return host.menuItemFavorit;
            case KATALOG: return host.menuItemKatalog;
            case GENRE: return host.menuItemGenre;
            case PENGATURAN: return host.menuItemSettings;
            case MUSIM:
            default:
                return host.menuItemMusim;
        }
    }

    private boolean isViewDescendantOf(View child, View parent) {
        if (child == null || parent == null) return false;
        if (child == parent) return true;
        Object p = child.getParent();
        return (p instanceof View) && isViewDescendantOf((View) p, parent);
    }

    /** Android TV selalu memakai Original Rail/Grid tanpa variasi layout Mobile. */
    public void updateNavigationChrome() {
        if (host == null) return;
        boolean isToku = host.isTokusatsuMode();
        int animeOnlyVis = isToku ? View.GONE : View.VISIBLE;
        if (host.menuItemMusim != null) host.menuItemMusim.setVisibility(animeOnlyVis);
        if (host.menuItemAiring != null) host.menuItemAiring.setVisibility(animeOnlyVis);
        if (host.menuItemJadwal != null) host.menuItemJadwal.setVisibility(animeOnlyVis);
        if (host.menuItemGenre != null) host.menuItemGenre.setVisibility(animeOnlyVis);
        boolean isLiquidGlass = id.shisen.app.util.AnimeThemeManager.isLiquidGlassTheme(host);
        int activeColor = isLiquidGlass
                ? 0xFFF0FAFF
                : id.shisen.app.util.AnimeThemeManager.getPrimaryAccentColor(host);
        int inactiveIcon = isLiquidGlass
                ? 0xFFCFE6F7
                : ContextCompat.getColor(host, R.color.text_frost_subtle);
        int inactiveText = isLiquidGlass
                ? 0xFFCFE6F7
                : ContextCompat.getColor(host, R.color.text_frost_bright);
        if (btnModeSwitcher != null) {
            btnModeSwitcher.setSelected(isToku);
            tintRailIcon(btnModeSwitcher, isToku ? activeColor : inactiveIcon);
        }
        if (tvMenuModeSwitch != null) {
            tvMenuModeSwitch.setText(isToku ? R.string.mode_tokusatsu : R.string.mode_anime);
            tvMenuModeSwitch.setTextColor(isToku ? activeColor : inactiveText);
            tvMenuModeSwitch.setTypeface(null, isToku ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
    }

    public boolean isUsingBottomDock() {
        return false;
    }

    public int getGridSpan(int widthDp) {
        // Layar Android TV landscape 1080p/4K optimal pada 6 kolom; 720p pada 5 kolom
        if (widthDp >= 840) return 6;
        return 5;
    }
}
