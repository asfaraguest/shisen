package id.shisen.app.ui.home;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.google.android.material.switchmaterial.SwitchMaterial;

import id.shisen.app.BuildConfig;
import id.shisen.app.R;
import id.shisen.app.data.cache.FeedCache;
import id.shisen.app.data.subtitle.AiSubtitleService;
import id.shisen.app.ui.dialog.SettingsDialog;
import id.shisen.app.ui.player.PlayerKeys;
import id.shisen.app.util.AnimeThemeManager;
import id.shisen.app.util.AppSettings;
import id.shisen.app.util.AppUpdateManager;
import id.shisen.app.util.HapticHelper;
import id.shisen.app.util.LocaleHelper;
import id.shisen.app.util.SystemUiHelper;
import id.shisen.app.util.TvFocusHelper;

/**
 * Controller untuk Dedicated Settings View di MainActivity.
 * Menghandle pemilihan tema via Option Picker, default subtitle language,
 * bahasa antarmuka, safe mode, haptic, AI subtitle BYOK, dan dukungan Trakteer.
 */
public class SettingsViewController {

    private final MainActivity host;
    private final View root;
    private int lastAppliedThemeVersion = -1;
    private int storageSummarySeq = 0;

    // Section 1: Tema Tampilan & Tata Letak UI
    private View cardSettingTheme;
    private View swatchCurrentTheme;
    private TextView tvCurrentThemeName;
    private View containerSectionLayout;
    private View cardSettingLayout;
    private android.widget.ImageView ivLayoutIcon;
    private TextView tvCurrentLayoutName;
    private SwitchMaterial switchMotionTransitions;

    // Section 2: Bahasa & Subtitle
    private TextView btnLangId;
    private TextView btnLangEn;
    private TextView btnLangJa;
    private TextView btnLangEs;
    private View cardSettingDefaultSub;
    private TextView tvCurrentDefaultSubName;
    private View cardSettingSubStyle;
    private TextView tvCurrentSubStyleSummary;
    private SwitchMaterial switchAutoSkip;
    private SwitchMaterial switchAutoNext;
    private boolean isRefreshingUi = false;

    // Section 3: Keamanan & Haptic
    private SwitchMaterial switchSafeMode;
    private View containerHaptic;
    private SwitchMaterial switchHaptic;

    // Section 4: AI Subtitle (BYOK)
    private View rowAiToggle;
    private TextView tvToggleAiIcon;
    private View containerSectionAi;
    private TextView tvAiStatus;
    private LinearLayout layoutAiChips;
    private EditText etAiKey;
    private EditText etAiModel;
    private View btnTogglePromptBox;
    private TextView tvTogglePromptIcon;
    private View containerPromptFoldable;
    private EditText etAiPrompt;
    private TextView btnResetPrompt;
    private TextView btnAiClear;
    private TextView btnAiSave;

    // Section 5: Sistem & Pembaruan
    private View cardSettingStorage;
    private TextView tvCurrentStorageName;
    private TextView btnManageDownloads;
    private View btnTrakteer;
    private TextView btnCheckUpdate;
    private TextView btnClearCache;
    private View rowSystemToggle;
    private TextView tvToggleSystemIcon;
    private TextView tvSystemInfo;
    private TextView tvAppVersion;

    public SettingsViewController(MainActivity host, View settingsRoot) {
        this.host = host;
        this.root = settingsRoot;
        initViews();
    }

    private void initViews() {
        if (root == null || host == null) return;

        // Theme & UI Layout (Mobile-only)
        cardSettingTheme = root.findViewById(R.id.card_setting_theme);
        swatchCurrentTheme = root.findViewById(R.id.swatch_current_theme);
        tvCurrentThemeName = root.findViewById(R.id.tv_current_theme_name);
        containerSectionLayout = root.findViewById(R.id.container_section_layout);
        cardSettingLayout = root.findViewById(R.id.card_setting_layout);
        ivLayoutIcon = root.findViewById(R.id.iv_layout_icon);
        tvCurrentLayoutName = root.findViewById(R.id.tv_current_layout_name);
        switchMotionTransitions = root.findViewById(R.id.switch_motion_transitions);

        // Language & Subtitle
        btnLangId = root.findViewById(R.id.btn_lang_id);
        btnLangEn = root.findViewById(R.id.btn_lang_en);
        btnLangJa = root.findViewById(R.id.btn_lang_ja);
        btnLangEs = root.findViewById(R.id.btn_lang_es);
        cardSettingDefaultSub = root.findViewById(R.id.card_setting_default_sub);
        tvCurrentDefaultSubName = root.findViewById(R.id.tv_current_default_sub_name);
        cardSettingSubStyle = root.findViewById(R.id.card_setting_sub_style);
        tvCurrentSubStyleSummary = root.findViewById(R.id.tv_current_sub_style_summary);
        switchAutoSkip = root.findViewById(R.id.switch_auto_skip);
        switchAutoNext = root.findViewById(R.id.switch_auto_next);

        // Safety & Haptic
        switchSafeMode = root.findViewById(R.id.switch_safe_mode);
        containerHaptic = root.findViewById(R.id.container_setting_haptic);
        switchHaptic = root.findViewById(R.id.switch_haptic);

        // AI
        rowAiToggle = root.findViewById(R.id.row_settings_ai_toggle);
        tvToggleAiIcon = root.findViewById(R.id.tv_toggle_ai_icon);
        containerSectionAi = root.findViewById(R.id.container_section_ai);
        tvAiStatus = root.findViewById(R.id.tv_settings_ai_status);
        layoutAiChips = root.findViewById(R.id.layout_settings_ai_chips);
        etAiKey = root.findViewById(R.id.et_settings_ai_key);
        etAiModel = root.findViewById(R.id.et_settings_ai_model);
        btnTogglePromptBox = root.findViewById(R.id.btn_toggle_prompt_box);
        tvTogglePromptIcon = root.findViewById(R.id.tv_toggle_prompt_icon);
        containerPromptFoldable = root.findViewById(R.id.container_prompt_foldable);
        etAiPrompt = root.findViewById(R.id.et_settings_ai_prompt);
        btnResetPrompt = root.findViewById(R.id.btn_settings_ai_reset_prompt);
        btnAiClear = root.findViewById(R.id.btn_settings_ai_clear);
        btnAiSave = root.findViewById(R.id.btn_settings_ai_save);

        // Support & Update
        cardSettingStorage = root.findViewById(R.id.card_setting_storage);
        tvCurrentStorageName = root.findViewById(R.id.tv_current_storage_name);
        btnManageDownloads = root.findViewById(R.id.btn_settings_manage_downloads);
        btnTrakteer = root.findViewById(R.id.btn_settings_trakteer);
        btnCheckUpdate = root.findViewById(R.id.btn_settings_check_update);
        btnClearCache = root.findViewById(R.id.btn_settings_clear_cache);
        rowSystemToggle = root.findViewById(R.id.row_settings_system_toggle);
        tvToggleSystemIcon = root.findViewById(R.id.tv_toggle_system_icon);
        tvSystemInfo = root.findViewById(R.id.tv_settings_system_info);
        tvAppVersion = root.findViewById(R.id.tv_settings_app_version);

        setupThemeOption();
        setupLayoutOption();
        setupMotionTransitionsOption();
        setupLanguageChips();
        setupDefaultSubtitleOption();
        setupPlayerGlobalOptions();
        setupSafetyAndHaptic();
        setupAiSubtitle();
        setupSupportAndUpdates();
        setupTvNavigation();

        refreshUI();
    }

    // ==========================================
    // 1. TEMA TAMPILAN (OPTION PICKER, NO RADIO)
    // ==========================================
    private interface OptionPickCallback {
        void onPick(String targetKey);
    }

    private void setupThemeOption() {
        if (cardSettingTheme != null) {
            cardSettingTheme.setOnClickListener(v -> {
                HapticHelper.performSelection(v);
                showThemePickerDialog();
            });
        }
    }

    private void setupLayoutOption() {
        if (containerSectionLayout != null) {
            containerSectionLayout.setVisibility(PlayerKeys.isTv() ? View.GONE : View.VISIBLE);
        }
        if (cardSettingLayout != null && !PlayerKeys.isTv()) {
            cardSettingLayout.setOnClickListener(v -> {
                HapticHelper.performSelection(v);
                showLayoutPickerDialog();
            });
        }
    }

    private void setupMotionTransitionsOption() {
        if (switchMotionTransitions != null) {
            switchMotionTransitions.setChecked(AppSettings.isMotionTransitionsEnabled(host));
            switchMotionTransitions.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isRefreshingUi) return;
                HapticHelper.performClick(buttonView);
                AppSettings.setMotionTransitionsEnabled(host, isChecked);
                host.applyMotionPreference();
                Toast.makeText(host, host.getString(isChecked
                        ? R.string.settings_toast_motion_on
                        : R.string.settings_toast_motion_off), Toast.LENGTH_SHORT).show();
            });
        }
    }

    private void showThemePickerDialog() {
        final String[] themeKeys = {
                AnimeThemeManager.THEME_NEON_BLUE,
                AnimeThemeManager.THEME_AINCRAD,
                AnimeThemeManager.THEME_CLASSIC,
                AnimeThemeManager.THEME_TENSURA,
                AnimeThemeManager.THEME_LIQUID_GLASS,
                AnimeThemeManager.THEME_AERO,
                AnimeThemeManager.THEME_CATPPUCCIN,
                AnimeThemeManager.THEME_YORHA,
                AnimeThemeManager.THEME_MANGA_INK,
                AnimeThemeManager.THEME_SAKURA
        };
        final int[] themeTitles = {
                R.string.settings_theme_neon_blue_title,
                R.string.settings_theme_aincrad_title,
                R.string.settings_theme_classic_title,
                R.string.settings_theme_tensura_title,
                R.string.settings_theme_liquid_glass_title,
                R.string.settings_theme_aero_title,
                R.string.settings_theme_catppuccin_title,
                R.string.settings_theme_yorha_title,
                R.string.settings_theme_manga_ink_title,
                R.string.settings_theme_sakura_title
        };
        final int[] themeDescs = {
                R.string.settings_theme_neon_blue_desc,
                R.string.settings_theme_aincrad_desc,
                R.string.settings_theme_classic_desc,
                R.string.settings_theme_tensura_desc,
                R.string.settings_theme_liquid_glass_desc,
                R.string.settings_theme_aero_desc,
                R.string.settings_theme_catppuccin_desc,
                R.string.settings_theme_yorha_desc,
                R.string.settings_theme_manga_ink_desc,
                R.string.settings_theme_sakura_desc
        };
        final int[] themeColors = {
                0xFF00F0FF, 0xFFF59E0B, 0xFF38BDF8, 0xFF4DC3FF, 0xFF67E8F9,
                0xFF22D3EE, 0xFFCBA6F7, 0xFFE2D5B5, 0xFFFF4757, 0xFFFF8FAB
        };

        showOptionPickerDialog(
                R.string.settings_theme_picker_title,
                themeKeys,
                themeTitles,
                themeDescs,
                themeColors,
                AnimeThemeManager.getTheme(host),
                targetKey -> {
                    AnimeThemeManager.setTheme(host, targetKey);
                    SystemUiHelper.applySystemBarsTheme(host, targetKey);
                    host.applyCurrentTheme();
                    refreshUI();
                });
    }

    private void showLayoutPickerDialog() {
        if (PlayerKeys.isTv()) return;
        int accent = AnimeThemeManager.getPrimaryAccentColor(host);
        int secondary = AnimeThemeManager.getSecondaryAccentColor(host);
        final String[] layoutKeys = {
                AppSettings.LAYOUT_ORIGINAL,
                AppSettings.LAYOUT_EDITORIAL,
                AppSettings.LAYOUT_COMPACT,
                AppSettings.LAYOUT_SHELF
        };
        final int[] layoutTitles = {
                R.string.settings_layout_original_title,
                R.string.settings_layout_editorial_title,
                R.string.settings_layout_compact_title,
                R.string.settings_layout_shelf_title
        };
        final int[] layoutDescs = {
                R.string.settings_layout_original_desc,
                R.string.settings_layout_editorial_desc,
                R.string.settings_layout_compact_desc,
                R.string.settings_layout_shelf_desc
        };
        final int[] layoutColors = {accent, secondary, accent, secondary};

        showOptionPickerDialog(
                R.string.settings_layout_picker_title,
                layoutKeys,
                layoutTitles,
                layoutDescs,
                layoutColors,
                AppSettings.getUiLayoutMode(host),
                targetKey -> {
                    AppSettings.setUiLayoutMode(host, targetKey);
                    host.applyUiLayoutMode();
                    refreshUI();
                });
    }

    private void showOptionPickerDialog(
            int pickerTitleRes,
            String[] keys,
            int[] titleResIds,
            int[] descResIds,
            int[] swatchColors,
            String currentKey,
            OptionPickCallback callback) {
        if (host == null || host.isFinishing() || host.isDestroyed()) return;

        View dialogView = LayoutInflater.from(host).inflate(R.layout.dialog_setting_option_picker, null);
        AnimeThemeManager.applyCustomDialogTheme(dialogView, host);
        AlertDialog dialog = new AlertDialog.Builder(host)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextView tvTitle = dialogView.findViewById(R.id.tv_option_picker_title);
        if (tvTitle != null) {
            tvTitle.setText(pickerTitleRes);
        }

        LinearLayout container = dialogView.findViewById(R.id.layout_option_items_container);
        if (container != null) {
            container.removeAllViews();

            for (int i = 0; i < keys.length; i++) {
                final String targetKey = keys[i];
                View row = LayoutInflater.from(host).inflate(R.layout.item_setting_option, container, false);

                View swatch = row.findViewById(R.id.view_option_swatch);
                TextView title = row.findViewById(R.id.tv_option_title);
                TextView desc = row.findViewById(R.id.tv_option_desc);
                TextView check = row.findViewById(R.id.tv_option_check);

                boolean isSelected = targetKey.equals(currentKey);
                bindOptionPickerRow(row, swatchColors[i], isSelected, check, swatch);
                if (title != null) title.setText(titleResIds[i]);
                if (desc != null) desc.setText(descResIds[i]);

                if (PlayerKeys.isTv()) {
                    TvFocusHelper.attachFocusScale(row, 1.04f);
                }

                row.setOnClickListener(v -> {
                    HapticHelper.performSelection(v);
                    callback.onPick(targetKey);
                    dialog.dismiss();
                });

                container.addView(row);
            }
        }

        View btnClose = dialogView.findViewById(R.id.btn_close_option_picker);
        if (btnClose != null) {
            if (PlayerKeys.isTv()) TvFocusHelper.attachFocusScale(btnClose, 1.08f);
            btnClose.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                dialog.dismiss();
            });
        }

        SystemUiHelper.setupCustomDialogBounds(dialog, host);
        dialog.show();

        if (PlayerKeys.isTv() && container != null && container.getChildCount() > 0) {
            View toFocus = null;
            for (int i = 0; i < container.getChildCount(); i++) {
                View child = container.getChildAt(i);
                View check = child.findViewById(R.id.tv_option_check);
                if (check != null && check.getVisibility() == View.VISIBLE) {
                    toFocus = child;
                    break;
                }
            }
            if (toFocus == null) toFocus = container.getChildAt(0);
            final View finalFocus = toFocus;
            if (finalFocus != null) finalFocus.post(finalFocus::requestFocus);
        }
    }

    // ==========================================
    // 2. BAHASA ANTARMUKA & DEFAULT SUBTITLE
    // ==========================================
    private void setupLanguageChips() {
        View.OnClickListener langListener = v -> {
            HapticHelper.performSelection(v);
            String selectedLang = LocaleHelper.LANG_ID;
            if (v.getId() == R.id.btn_lang_en) {
                selectedLang = LocaleHelper.LANG_EN;
            } else if (v.getId() == R.id.btn_lang_ja) {
                selectedLang = LocaleHelper.LANG_JA;
            } else if (v.getId() == R.id.btn_lang_es) {
                selectedLang = LocaleHelper.LANG_ES;
            }

            if (!selectedLang.equalsIgnoreCase(LocaleHelper.getLanguage(host))) {
                LocaleHelper.setLocale(host, selectedLang);
                host.recreate();
            }
        };

        if (btnLangId != null) btnLangId.setOnClickListener(langListener);
        if (btnLangEn != null) btnLangEn.setOnClickListener(langListener);
        if (btnLangJa != null) btnLangJa.setOnClickListener(langListener);
        if (btnLangEs != null) btnLangEs.setOnClickListener(langListener);
    }

    private void setupDefaultSubtitleOption() {
        if (cardSettingDefaultSub != null) {
            cardSettingDefaultSub.setOnClickListener(v -> {
                HapticHelper.performSelection(v);
                showDefaultSubtitlePickerDialog();
            });
        }
    }

    private void setupPlayerGlobalOptions() {
        if (cardSettingSubStyle != null) {
            cardSettingSubStyle.setOnClickListener(v -> {
                HapticHelper.performSelection(v);
                showSubtitleStyleMainPicker();
            });
        }
        if (switchAutoSkip != null) {
            switchAutoSkip.setChecked(AppSettings.isAutoSkipEnabled(host));
            switchAutoSkip.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isRefreshingUi) return;
                HapticHelper.performClick(buttonView);
                AppSettings.setAutoSkipEnabled(host, isChecked);
                Toast.makeText(host, host.getString(R.string.player_toast_auto_skip,
                        host.getString(isChecked ? R.string.label_enabled : R.string.label_disabled)), Toast.LENGTH_SHORT).show();
            });
        }
        if (switchAutoNext != null) {
            switchAutoNext.setChecked(AppSettings.isAutoNextEpisodeEnabled(host));
            switchAutoNext.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isRefreshingUi) return;
                HapticHelper.performClick(buttonView);
                AppSettings.setAutoNextEpisodeEnabled(host, isChecked);
                Toast.makeText(host, host.getString(R.string.player_toast_auto_next,
                        host.getString(isChecked ? R.string.label_enabled : R.string.label_disabled)), Toast.LENGTH_SHORT).show();
            });
        }
    }

    private String formatSubtitleStyleSummary() {
        boolean isTv = PlayerKeys.isTv();
        String pos = AppSettings.getSubtitlePos(host);
        String bg = AppSettings.getSubtitleBg(host);
        String size = AppSettings.getSubtitleSize(host, isTv);
        String posLabel = host.getString("high".equals(pos) ? R.string.player_sub_pos_high
                : ("mid".equals(pos) ? R.string.player_sub_pos_mid : R.string.player_sub_pos_low));
        String bgLabel = host.getString("dark".equals(bg) ? R.string.player_sub_bg_dark
                : ("medium".equals(bg) ? R.string.player_sub_bg_medium
                : ("transparent".equals(bg) ? R.string.player_sub_bg_transparent : R.string.player_sub_bg_subtle)));
        int sizeRes = R.string.player_sub_size_medium;
        if ("small".equals(size)) sizeRes = R.string.player_sub_size_small;
        else if ("large".equals(size)) sizeRes = R.string.player_sub_size_large;
        else if ("xlarge".equals(size)) sizeRes = R.string.player_sub_size_xlarge;
        return posLabel + " · " + bgLabel + " · " + host.getString(sizeRes);
    }

    private void showSubtitleStyleMainPicker() {
        if (host == null || host.isFinishing() || host.isDestroyed()) return;
        boolean isTv = PlayerKeys.isTv();
        String pos = AppSettings.getSubtitlePos(host);
        String bg = AppSettings.getSubtitleBg(host);
        String size = AppSettings.getSubtitleSize(host, isTv);

        String posLabel = host.getString("high".equals(pos) ? R.string.player_sub_pos_high
                : ("mid".equals(pos) ? R.string.player_sub_pos_mid : R.string.player_sub_pos_low));
        String bgLabel = host.getString("dark".equals(bg) ? R.string.player_sub_bg_dark
                : ("medium".equals(bg) ? R.string.player_sub_bg_medium
                : ("transparent".equals(bg) ? R.string.player_sub_bg_transparent : R.string.player_sub_bg_subtle)));
        int sizeRes = R.string.player_sub_size_medium;
        if ("small".equals(size)) sizeRes = R.string.player_sub_size_small;
        else if ("large".equals(size)) sizeRes = R.string.player_sub_size_large;
        else if ("xlarge".equals(size)) sizeRes = R.string.player_sub_size_xlarge;

        final String[] labels = {
                host.getString(R.string.player_dialog_sub_pos_title),
                host.getString(R.string.player_dialog_sub_bg_title),
                host.getString(R.string.player_dialog_sub_size_title),
                host.getString(R.string.player_sub_reset_default)
        };
        final String[] descs = {posLabel, bgLabel, host.getString(sizeRes), host.getString(R.string.settings_theme_neon_blue_desc)};
        descs[3] = posLabel + " → Default";
        final int[] colors = {0xFF38BDF8, 0xFF818CF8, 0xFF10B981, 0xFFEF4444};

        showOptionPickerDialog(R.string.player_dialog_sub_style_title, labels, descs, colors, -1, idx -> {
            if (idx == 0) {
                showOptionPickerDialog(R.string.player_dialog_sub_pos_title,
                        new String[]{host.getString(R.string.player_sub_pos_low), host.getString(R.string.player_sub_pos_mid), host.getString(R.string.player_sub_pos_high)},
                        null, new int[]{0xFF38BDF8, 0xFF38BDF8, 0xFF38BDF8},
                        "high".equals(pos) ? 2 : ("mid".equals(pos) ? 1 : 0),
                        sel -> {
                            AppSettings.setSubtitlePos(host, sel == 2 ? "high" : (sel == 1 ? "mid" : "low"));
                            refreshUI();
                        });
            } else if (idx == 1) {
                showOptionPickerDialog(R.string.player_dialog_sub_bg_title,
                        new String[]{host.getString(R.string.player_sub_bg_transparent), host.getString(R.string.player_sub_bg_subtle), host.getString(R.string.player_sub_bg_medium), host.getString(R.string.player_sub_bg_dark)},
                        null, new int[]{0xFF64748B, 0xFF38BDF8, 0xFF818CF8, 0xFF1E293B},
                        "dark".equals(bg) ? 3 : ("medium".equals(bg) ? 2 : ("transparent".equals(bg) ? 0 : 1)),
                        sel -> {
                            AppSettings.setSubtitleBg(host, sel == 3 ? "dark" : (sel == 2 ? "medium" : (sel == 0 ? "transparent" : "subtle")));
                            refreshUI();
                        });
            } else if (idx == 2) {
                final String[] sKeys = isTv ? new String[]{"small", "medium", "large", "xlarge"} : new String[]{"small", "medium", "large"};
                final String[] sTitles = isTv
                        ? new String[]{host.getString(R.string.player_sub_size_small), host.getString(R.string.player_sub_size_medium), host.getString(R.string.player_sub_size_large), host.getString(R.string.player_sub_size_xlarge)}
                        : new String[]{host.getString(R.string.player_sub_size_small), host.getString(R.string.player_sub_size_medium), host.getString(R.string.player_sub_size_large)};
                int checked = isTv ? 2 : 1;
                for (int i = 0; i < sKeys.length; i++) if (sKeys[i].equals(size)) checked = i;
                int acc = AnimeThemeManager.getPrimaryAccentColor(host);
                showOptionPickerDialog(R.string.player_dialog_sub_size_title,
                        sTitles, null, new int[]{acc, acc, acc, acc},
                        checked, sel -> {
                            AppSettings.setSubtitleSize(host, sKeys[sel]);
                            refreshUI();
                        });
            } else if (idx == 3) {
                AppSettings.resetSubtitleStyle(host, isTv);
                Toast.makeText(host, R.string.player_toast_sub_style_reset, Toast.LENGTH_SHORT).show();
                refreshUI();
            }
        });
    }

    private void showOptionPickerDialog(int titleRes, String[] titles, String[] descs, int[] colors,
                                        int selectedIdx, java.util.function.IntConsumer onPick) {
        View dialogView = LayoutInflater.from(host).inflate(R.layout.dialog_setting_option_picker, null);
        AnimeThemeManager.applyCustomDialogTheme(dialogView, host);
        AlertDialog dialog = new AlertDialog.Builder(host).setView(dialogView).create();
        if (dialog.getWindow() != null) dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        TextView tvTitle = dialogView.findViewById(R.id.tv_option_picker_title);
        if (tvTitle != null) tvTitle.setText(titleRes);
        LinearLayout container = dialogView.findViewById(R.id.layout_option_items_container);
        if (container != null) {
            container.removeAllViews();
            for (int i = 0; i < titles.length; i++) {
                final int index = i;
                View row = LayoutInflater.from(host).inflate(R.layout.item_setting_option, container, false);
                View swatch = row.findViewById(R.id.view_option_swatch);
                TextView tvT = row.findViewById(R.id.tv_option_title);
                TextView tvD = row.findViewById(R.id.tv_option_desc);
                TextView tvC = row.findViewById(R.id.tv_option_check);
                boolean isSelected = (i == selectedIdx);
                bindOptionPickerRow(row, colors[i % colors.length], isSelected, tvC, swatch);
                if (tvT != null) tvT.setText(titles[i]);
                if (tvD != null) {
                    if (descs != null && i < descs.length && descs[i] != null) {
                        tvD.setText(descs[i]);
                        tvD.setVisibility(View.VISIBLE);
                    } else {
                        tvD.setVisibility(View.GONE);
                    }
                }
                if (PlayerKeys.isTv()) TvFocusHelper.attachFocusScale(row, 1.04f);
                row.setOnClickListener(v -> {
                    HapticHelper.performSelection(v);
                    dialog.dismiss();
                    if (onPick != null) onPick.accept(index);
                });
                container.addView(row);
            }
        }
        View btnClose = dialogView.findViewById(R.id.btn_close_option_picker);
        if (btnClose != null) btnClose.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            dialog.dismiss();
        });
        SystemUiHelper.setupCustomDialogBounds(dialog, host);
        dialog.show();
    }

    private void bindOptionPickerRow(View row, int swatchColor, boolean selected, TextView checkView, View swatchView) {
        if (host == null || row == null) return;
        String layoutMode = AppSettings.getUiLayoutMode(host);
        int accent = AnimeThemeManager.getPrimaryAccentColor(host);
        float d = host.getResources().getDisplayMetrics().density;
        int padH = Math.round(12f * d);
        int padV = Math.round((AppSettings.LAYOUT_COMPACT.equals(layoutMode) ? 9f : 12f) * d);
        row.setMinimumHeight(Math.round(48f * d));
        row.setSelected(selected);
        row.setPadding(padH, padV, padH, padV);
        row.setBackground(AnimeThemeManager.createModalItemSurfaceDrawable(host, selected, layoutMode));
        if (swatchView != null) {
            swatchView.setBackground(AnimeThemeManager.createPillDrawable(
                    host, swatchColor, AnimeThemeManager.withAlpha(swatchColor, 0xCC), 1f,
                    AnimeThemeManager.getThemeCornerRadiusDp(host, 4f)));
        }
        if (checkView != null) {
            checkView.setTextColor(accent);
            checkView.setVisibility(selected ? View.VISIBLE : View.GONE);
        }
    }

    private void showDefaultSubtitlePickerDialog() {
        if (host == null || host.isFinishing() || host.isDestroyed()) return;

        final String[] subKeys = {
                AppSettings.SUB_LANG_ID,
                AppSettings.SUB_LANG_EN,
                AppSettings.SUB_LANG_OFF
        };
        final int[] subTitles = {
                R.string.settings_sub_lang_id,
                R.string.settings_sub_lang_en,
                R.string.settings_sub_lang_off
        };
        final String[] subDescs = {
                "Prioritas subtitle resmi atau otomatis terjemahan Smart Merge ID",
                "Memuat track teks bahasa Inggris resmi bawaan secara langsung",
                "Subtitle dalam kondisi nonaktif saat video pertama kali diputar"
        };
        final int[] subColors = {0xFF38BDF8, 0xFF10B981, 0xFFEF4444};

        View dialogView = LayoutInflater.from(host).inflate(R.layout.dialog_setting_option_picker, null);
        AnimeThemeManager.applyCustomDialogTheme(dialogView, host);
        AlertDialog dialog = new AlertDialog.Builder(host)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextView tvTitle = dialogView.findViewById(R.id.tv_option_picker_title);
        if (tvTitle != null) {
            tvTitle.setText(R.string.settings_default_sub_picker_title);
        }

        LinearLayout container = dialogView.findViewById(R.id.layout_option_items_container);
        if (container != null) {
            container.removeAllViews();
            String current = AppSettings.getDefaultSubtitleLang(host);

            for (int i = 0; i < subKeys.length; i++) {
                final String targetKey = subKeys[i];
                View row = LayoutInflater.from(host).inflate(R.layout.item_setting_option, container, false);

                View swatch = row.findViewById(R.id.view_option_swatch);
                TextView title = row.findViewById(R.id.tv_option_title);
                TextView desc = row.findViewById(R.id.tv_option_desc);
                TextView check = row.findViewById(R.id.tv_option_check);

                boolean isSelected = targetKey.equalsIgnoreCase(current);
                bindOptionPickerRow(row, subColors[i], isSelected, check, swatch);
                if (title != null) title.setText(subTitles[i]);
                if (desc != null) desc.setText(subDescs[i]);

                if (PlayerKeys.isTv()) {
                    TvFocusHelper.attachFocusScale(row, 1.04f);
                }

                row.setOnClickListener(v -> {
                    HapticHelper.performSelection(v);
                    AppSettings.setDefaultSubtitleLang(host, targetKey);
                    refreshUI();
                    dialog.dismiss();
                });

                container.addView(row);
            }
        }

        View btnClose = dialogView.findViewById(R.id.btn_close_option_picker);
        if (btnClose != null) {
            if (PlayerKeys.isTv()) TvFocusHelper.attachFocusScale(btnClose, 1.08f);
            btnClose.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                dialog.dismiss();
            });
        }

        SystemUiHelper.setupCustomDialogBounds(dialog, host);
        dialog.show();

        if (PlayerKeys.isTv() && container != null && container.getChildCount() > 0) {
            View toFocus = null;
            for (int i = 0; i < container.getChildCount(); i++) {
                View child = container.getChildAt(i);
                View check = child.findViewById(R.id.tv_option_check);
                if (check != null && check.getVisibility() == View.VISIBLE) {
                    toFocus = child;
                    break;
                }
            }
            if (toFocus == null) toFocus = container.getChildAt(0);
            final View finalFocus = toFocus;
            if (finalFocus != null) finalFocus.post(finalFocus::requestFocus);
        }
    }

    // ==========================================
    // 3. KEAMANAN & HAPTIC
    // ==========================================
    private void setupSafetyAndHaptic() {
        if (switchSafeMode != null) {
            switchSafeMode.setChecked(AppSettings.isSafeMode(host));
            switchSafeMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
                HapticHelper.performClick(buttonView);
                AppSettings.setSafeMode(host, isChecked);
                host.onSafeModeChanged(isChecked);
                Toast.makeText(host, host.getString(isChecked
                        ? R.string.settings_toast_safe_mode_on
                        : R.string.settings_toast_safe_mode_off), Toast.LENGTH_SHORT).show();
            });
        }

        if (containerHaptic != null) {
            View dividerHaptic = root.findViewById(R.id.divider_setting_haptic);
            if (PlayerKeys.isTv()) {
                containerHaptic.setVisibility(View.GONE);
                if (dividerHaptic != null) dividerHaptic.setVisibility(View.GONE);
            } else {
                containerHaptic.setVisibility(View.VISIBLE);
                if (dividerHaptic != null) dividerHaptic.setVisibility(View.VISIBLE);
                if (switchHaptic != null) {
                    switchHaptic.setChecked(AppSettings.isHapticEnabled(host));
                    switchHaptic.setOnCheckedChangeListener((buttonView, isChecked) -> {
                        AppSettings.setHapticEnabled(host, isChecked);
                        if (isChecked) {
                            HapticHelper.performHeavy(host);
                            Toast.makeText(host, host.getString(R.string.settings_toast_haptic_on), Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(host, host.getString(R.string.settings_toast_haptic_off), Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }
        }
    }

    // ==========================================
    // 4. AI SUBTITLE (BYOK)
    // ==========================================
    private void setupAiSubtitle() {
        bindExpandToggle(rowAiToggle, containerSectionAi, tvToggleAiIcon);
        if (etAiKey == null || etAiModel == null || etAiPrompt == null) return;

        String currentKey = AiSubtitleService.getKey(host);
        if (currentKey != null && !currentKey.isEmpty()) {
            etAiKey.setText(currentKey);
            AiSubtitleService.Provider p = AiSubtitleService.Provider.detect(currentKey);
            if (tvAiStatus != null) {
                tvAiStatus.setText(host.getString(R.string.settings_ai_badge_active, p.displayName));
            }
        }

        String savedModel = AiSubtitleService.getModel(host);
        AiSubtitleService.Provider activeProv = AiSubtitleService.getActiveProvider(host);
        etAiModel.setText(AiSubtitleService.getEffectiveModel(activeProv, savedModel));
        etAiPrompt.setText(AiSubtitleService.getCustomPrompt(host));

        SettingsDialog.populateModelChips(layoutAiChips, host, activeProv, etAiModel);

        etAiKey.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                String input = s != null ? s.toString().trim() : "";
                AiSubtitleService.Provider p = AiSubtitleService.Provider.detect(input);
                if (tvAiStatus != null) {
                    if (!input.isEmpty()) {
                        tvAiStatus.setText(host.getString(R.string.settings_ai_badge_detected, p.displayName));
                    } else {
                        tvAiStatus.setText(host.getString(R.string.settings_ai_badge_none));
                    }
                }
                SettingsDialog.populateModelChips(layoutAiChips, host, p, etAiModel);
                if (etAiModel.getText().toString().trim().isEmpty()) {
                    etAiModel.setText(AiSubtitleService.getDefaultModel(p));
                }
            }
        });

        if (btnTogglePromptBox != null) {
            btnTogglePromptBox.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                togglePromptBox();
            });
        }

        if (btnResetPrompt != null) {
            btnResetPrompt.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                etAiPrompt.setText("");
                AiSubtitleService.clearCustomPrompt(host);
                Toast.makeText(host, host.getString(R.string.settings_toast_prompt_reset), Toast.LENGTH_SHORT).show();
            });
        }

        if (btnAiSave != null) {
            btnAiSave.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                saveAiConfiguration();
            });
        }

        if (btnAiClear != null) {
            btnAiClear.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                AiSubtitleService.clearKey(host);
                AiSubtitleService.saveModel(host, "");
                AiSubtitleService.clearCustomPrompt(host);

                etAiKey.setText("");
                etAiModel.setText(AiSubtitleService.getDefaultModel(AiSubtitleService.Provider.GEMINI));
                etAiPrompt.setText("");
                if (tvAiStatus != null) tvAiStatus.setText(host.getString(R.string.settings_ai_badge_none));
                SettingsDialog.populateModelChips(layoutAiChips, host, AiSubtitleService.Provider.GEMINI, etAiModel);

                Toast.makeText(host, host.getString(R.string.settings_toast_ai_cleared), Toast.LENGTH_SHORT).show();
            });
        }
    }

    private void togglePromptBox() {
        if (containerPromptFoldable == null) return;
        boolean expand = containerPromptFoldable.getVisibility() != View.VISIBLE;
        if (expand) {
            containerPromptFoldable.setVisibility(View.VISIBLE);
            containerPromptFoldable.setAlpha(0f);
            containerPromptFoldable.animate().alpha(1f).setDuration(200).start();
            if (tvTogglePromptIcon != null) tvTogglePromptIcon.setText("▲");
            if (etAiPrompt != null) etAiPrompt.requestFocus();
        } else {
            containerPromptFoldable.animate().alpha(0f).setDuration(150).withEndAction(() -> {
                containerPromptFoldable.setVisibility(View.GONE);
            }).start();
            if (tvTogglePromptIcon != null) tvTogglePromptIcon.setText("▼");
        }
    }

    private void saveAiConfiguration() {
        if (etAiKey == null || etAiModel == null || etAiPrompt == null || host == null) return;
        String inputKey = etAiKey.getText().toString().trim();
        String inputPrompt = etAiPrompt.getText().toString().trim();
        String inputModel = etAiModel.getText().toString().trim();

        if (inputKey.isEmpty()) {
            Toast.makeText(host, host.getString(R.string.settings_toast_key_required), Toast.LENGTH_SHORT).show();
            return;
        }

        boolean saved = AiSubtitleService.saveKey(host, inputKey);
        if (!saved) {
            Toast.makeText(host, R.string.secure_store_failed, Toast.LENGTH_LONG).show();
        }
        if (!inputModel.isEmpty()) {
            AiSubtitleService.saveModel(host, inputModel);
        }
        AiSubtitleService.saveCustomPrompt(host, inputPrompt);

        AiSubtitleService.Provider p = AiSubtitleService.Provider.detect(inputKey);
        if (tvAiStatus != null) {
            tvAiStatus.setText(host.getString(R.string.settings_ai_badge_active, p.displayName));
        }
        Toast.makeText(host, host.getString(R.string.settings_toast_ai_saved, p.displayName), Toast.LENGTH_SHORT).show();
    }

    // ==========================================
    // 5. SISTEM & PEMBARUAN
    // ==========================================
    private void setupSupportAndUpdates() {
        if (btnTrakteer != null) {
            btnTrakteer.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://trakteer.id/bagus_azizul"));
                    host.startActivity(intent);
                } catch (Exception e) {
                    Toast.makeText(host, "Gagal membuka browser", Toast.LENGTH_SHORT).show();
                }
            });
        }

        if (cardSettingStorage != null) {
            cardSettingStorage.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                SettingsDialog.showStorageLocationDialog(host, this::refreshUI);
            });
        }

        if (btnManageDownloads != null) {
            btnManageDownloads.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                id.shisen.app.ui.dialog.DownloadsDialog.show(host);
            });
        }

        if (btnCheckUpdate != null) {
            btnCheckUpdate.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                AppUpdateManager.getInstance().checkUpdate(host, true);
            });
        }

        if (btnClearCache != null) {
            btnClearCache.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                FeedCache.getInstance(host).clearAllCache();
                Toast.makeText(host, host.getString(R.string.settings_cache_cleared), Toast.LENGTH_SHORT).show();
            });
        }

        if (tvAppVersion != null) {
            String ver = BuildConfig.APP_VERSION_NAME;
            tvAppVersion.setText(host.getString(R.string.settings_app_version) + " v" + ver + " (Pure Java Native)");
        }
        bindExpandToggle(rowSystemToggle, tvSystemInfo, tvToggleSystemIcon);
    }

    private void bindExpandToggle(View header, View target, TextView iconView) {
        if (header == null || target == null) return;
        header.setOnClickListener(v -> {
            HapticHelper.performSelection(v);
            boolean expand = target.getVisibility() != View.VISIBLE;
            target.setVisibility(expand ? View.VISIBLE : View.GONE);
            if (iconView != null) {
                iconView.setText(expand ? "▲" : "▼");
            }
        });
    }

    // ==========================================
    // 6. TV REMOTE D-PAD NAVIGATION
    // ==========================================
    private void setupTvNavigation() {
        if (!PlayerKeys.isTv()) return;

        View[] focusables = {
                btnTrakteer,
                cardSettingTheme,
                switchMotionTransitions,
                btnLangId, btnLangEn, btnLangJa, btnLangEs,
                switchAutoSkip, switchAutoNext,
                cardSettingDefaultSub,
                cardSettingSubStyle,
                rowAiToggle,
                etAiKey, etAiModel,
                btnTogglePromptBox, etAiPrompt, btnResetPrompt,
                btnAiClear, btnAiSave,
                cardSettingStorage, btnManageDownloads, btnClearCache,
                switchSafeMode,
                btnCheckUpdate,
                rowSystemToggle
        };

        for (View item : focusables) {
            if (item != null) {
                item.setFocusable(true);
                TvFocusHelper.attachFocusScale(item, 1.04f);
            }
        }

        View.OnKeyListener backToRailListener = (v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                if (v instanceof android.widget.EditText && ((android.widget.EditText) v).getSelectionStart() > 0) {
                    return false;
                }
                if (host != null && host.menuItemSettings != null) {
                    host.menuItemSettings.requestFocus();
                    return true;
                }
            }
            return false;
        };

        // Pasang listener kembali ke rail hanya pada view yang berada di sisi paling kiri
        View[] leftEdgeItems = {
                btnTrakteer,
                cardSettingTheme,
                switchMotionTransitions,
                btnLangId, btnLangJa,
                switchAutoSkip, switchAutoNext,
                cardSettingDefaultSub,
                cardSettingSubStyle,
                rowAiToggle,
                etAiKey, etAiModel,
                btnTogglePromptBox, etAiPrompt, btnResetPrompt,
                cardSettingStorage, btnManageDownloads, btnClearCache,
                switchSafeMode,
                btnCheckUpdate,
                rowSystemToggle
        };

        for (View item : leftEdgeItems) {
            if (item != null) {
                item.setOnKeyListener(backToRailListener);
            }
        }
    }

    // ==========================================
    // 7. DYNAMIC THEMING & UI REFRESH
    // ==========================================
    public void refreshUI() {
        if (host == null || root == null) return;

        // Current Theme Swatch & Label
        String currentTheme = AnimeThemeManager.getTheme(host);
        if (swatchCurrentTheme != null) {
            int swatchAccent = AnimeThemeManager.getPrimaryAccentColor(host);
            swatchCurrentTheme.setBackground(AnimeThemeManager.createPillDrawable(
                    host, swatchAccent, AnimeThemeManager.withAlpha(swatchAccent, 0xCC), 1f,
                    AnimeThemeManager.getThemeCornerRadiusDp(host, 4f)));
        }
        if (tvCurrentThemeName != null) {
            int titleRes = R.string.settings_theme_neon_blue_title;
            switch (currentTheme) {
                case AnimeThemeManager.THEME_AINCRAD: titleRes = R.string.settings_theme_aincrad_title; break;
                case AnimeThemeManager.THEME_CLASSIC: titleRes = R.string.settings_theme_classic_title; break;
                case AnimeThemeManager.THEME_TENSURA: titleRes = R.string.settings_theme_tensura_title; break;
                case AnimeThemeManager.THEME_LIQUID_GLASS: titleRes = R.string.settings_theme_liquid_glass_title; break;
                case AnimeThemeManager.THEME_AERO: titleRes = R.string.settings_theme_aero_title; break;
                case AnimeThemeManager.THEME_CATPPUCCIN: titleRes = R.string.settings_theme_catppuccin_title; break;
                case AnimeThemeManager.THEME_YORHA: titleRes = R.string.settings_theme_yorha_title; break;
                case AnimeThemeManager.THEME_MANGA_INK: titleRes = R.string.settings_theme_manga_ink_title; break;
                case AnimeThemeManager.THEME_SAKURA: titleRes = R.string.settings_theme_sakura_title; break;
            }
            tvCurrentThemeName.setText(titleRes);
        }

        // UI Layout (Khusus Shisen Mobile)
        if (containerSectionLayout != null) {
            containerSectionLayout.setVisibility(PlayerKeys.isTv() ? View.GONE : View.VISIBLE);
        }
        if (tvCurrentLayoutName != null && !PlayerKeys.isTv()) {
            String layoutMode = AppSettings.getUiLayoutMode(host);
            int layoutTitleRes = R.string.settings_layout_original_title;
            if (AppSettings.LAYOUT_EDITORIAL.equals(layoutMode)) {
                layoutTitleRes = R.string.settings_layout_editorial_title;
            } else if (AppSettings.LAYOUT_COMPACT.equals(layoutMode)) {
                layoutTitleRes = R.string.settings_layout_compact_title;
            } else if (AppSettings.LAYOUT_SHELF.equals(layoutMode)) {
                layoutTitleRes = R.string.settings_layout_shelf_title;
            }
            tvCurrentLayoutName.setText(layoutTitleRes);
        }

        // Current Language Chips
        String activeLang = LocaleHelper.getLanguage(host);
        boolean isId = LocaleHelper.LANG_ID.equalsIgnoreCase(activeLang);
        boolean isEn = LocaleHelper.LANG_EN.equalsIgnoreCase(activeLang);
        boolean isJa = LocaleHelper.LANG_JA.equalsIgnoreCase(activeLang);
        boolean isEs = LocaleHelper.LANG_ES.equalsIgnoreCase(activeLang);

        TextView[] chips = {btnLangId, btnLangEn, btnLangJa, btnLangEs};
        boolean[] states = {isId, isEn, isJa, isEs};
        int selectedColor = AnimeThemeManager.getOnAccentTextColor(host);
        int normalColor = ContextCompat.getColor(host, R.color.text_frost_bright);

        for (int i = 0; i < chips.length; i++) {
            if (chips[i] != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        chips[i], AnimeThemeManager.createChipDrawable(host, states[i]));
                chips[i].setTextColor(states[i] ? selectedColor : normalColor);
            }
        }

        // Current Default Subtitle
        String defaultSub = AppSettings.getDefaultSubtitleLang(host);
        if (tvCurrentDefaultSubName != null) {
            if (AppSettings.SUB_LANG_OFF.equalsIgnoreCase(defaultSub)) {
                tvCurrentDefaultSubName.setText(R.string.settings_sub_lang_off);
            } else if (AppSettings.SUB_LANG_EN.equalsIgnoreCase(defaultSub)) {
                tvCurrentDefaultSubName.setText(R.string.settings_sub_lang_en);
            } else {
                tvCurrentDefaultSubName.setText(R.string.settings_sub_lang_id);
            }
        }

        // Safe mode, Haptic, Auto-Skip & Auto-Next switches
        isRefreshingUi = true;
        try {
            if (switchMotionTransitions != null) {
                switchMotionTransitions.setChecked(AppSettings.isMotionTransitionsEnabled(host));
            }
            if (switchSafeMode != null) switchSafeMode.setChecked(AppSettings.isSafeMode(host));
            if (switchHaptic != null) switchHaptic.setChecked(AppSettings.isHapticEnabled(host));
            if (switchAutoSkip != null) switchAutoSkip.setChecked(AppSettings.isAutoSkipEnabled(host));
            if (switchAutoNext != null) switchAutoNext.setChecked(AppSettings.isAutoNextEpisodeEnabled(host));
        } finally {
            isRefreshingUi = false;
        }
        if (tvCurrentSubStyleSummary != null) {
            tvCurrentSubStyleSummary.setText(formatSubtitleStyleSummary());
        }

        if (tvCurrentStorageName != null) {
            final int seq = ++storageSummarySeq;
            tvCurrentStorageName.setText(SettingsDialog.formatActiveStorageSummaryQuick(host));
            SettingsDialog.loadActiveStorageSummaryAsync(host, summary -> {
                if (seq == storageSummarySeq && tvCurrentStorageName != null
                        && !host.isFinishing() && !host.isDestroyed()) {
                    tvCurrentStorageName.setText(summary);
                }
            });
        }

        applyTheme();
    }

    public void applyTheme() {
        if (host == null || root == null) return;
        int currentVersion = AnimeThemeManager.getThemeVersion();
        if (lastAppliedThemeVersion == currentVersion) {
            return;
        }
        lastAppliedThemeVersion = currentVersion;

        int accent = AnimeThemeManager.getPrimaryAccentColor(host);
        boolean isLiquidGlass = AnimeThemeManager.isLiquidGlassTheme(host);
        int dividerColor = isLiquidGlass
                ? 0x2EFFFFFF
                : AnimeThemeManager.withAlpha(AnimeThemeManager.getBorderColor(host), 0x70);
        android.content.res.ColorStateList accentTint = android.content.res.ColorStateList.valueOf(accent);

        int[] settingsGroupIds = {
                R.id.btn_settings_trakteer,
                R.id.card_group_appearance,
                R.id.card_group_playback_sub,
                R.id.card_group_storage,
                R.id.card_group_safety_app
        };
        for (int cardId : settingsGroupIds) {
            View card = root.findViewById(cardId);
            if (card != null) {
                AnimeThemeManager.applySettingsCardSurface(card, host);
            }
        }

        int[] groupBarIds = {
                R.id.view_group_appearance_bar,
                R.id.view_group_playback_sub_bar,
                R.id.view_group_storage_bar,
                R.id.view_group_safety_app_bar
        };
        for (int barId : groupBarIds) {
            View bar = root.findViewById(barId);
            if (bar != null) bar.setBackgroundColor(accent);
        }

        int[] groupLabelIds = {
                R.id.tv_settings_group_appearance,
                R.id.tv_settings_group_playback_sub,
                R.id.tv_settings_group_storage,
                R.id.tv_settings_group_safety_app
        };
        for (int labelId : groupLabelIds) {
            TextView tv = root.findViewById(labelId);
            if (tv != null) tv.setTextColor(accent);
        }

        applyDividerColorRecursive(root.findViewById(R.id.layout_settings_content), dividerColor);

        if (PlayerKeys.isTv()) {
            int[] tvRowIds = {
                    R.id.card_setting_theme,
                    R.id.card_setting_default_sub,
                    R.id.card_setting_sub_style,
                    R.id.row_settings_ai_toggle,
                    R.id.btn_toggle_prompt_box,
                    R.id.btn_settings_ai_reset_prompt,
                    R.id.card_setting_storage,
                    R.id.btn_settings_manage_downloads,
                    R.id.btn_settings_clear_cache,
                    R.id.btn_settings_check_update,
                    R.id.row_settings_system_toggle
            };
            for (int rowId : tvRowIds) {
                View row = root.findViewById(rowId);
                if (row != null) {
                    AnimeThemeManager.applyBackgroundPreservingPadding(
                            row, AnimeThemeManager.createTvSettingsRowFocusDrawable(host));
                }
            }
        }

        if (switchMotionTransitions != null) switchMotionTransitions.setThumbTintList(accentTint);
        if (switchSafeMode != null) switchSafeMode.setThumbTintList(accentTint);
        if (ivLayoutIcon != null) ivLayoutIcon.setImageTintList(accentTint);
        if (switchHaptic != null) switchHaptic.setThumbTintList(accentTint);
        if (switchAutoSkip != null) switchAutoSkip.setThumbTintList(accentTint);
        if (switchAutoNext != null) switchAutoNext.setThumbTintList(accentTint);
        if (etAiModel != null) etAiModel.setTextColor(accent);
        if (tvToggleAiIcon != null) tvToggleAiIcon.setTextColor(accent);
        if (tvTogglePromptIcon != null) tvTogglePromptIcon.setTextColor(accent);
        if (tvToggleSystemIcon != null) tvToggleSystemIcon.setTextColor(accent);
        if (btnResetPrompt != null) btnResetPrompt.setTextColor(accent);
        if (btnAiSave != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnAiSave, AnimeThemeManager.createFrostedGlassButtonDrawable(host, true, true));
            btnAiSave.setTextColor(AnimeThemeManager.getPrimaryButtonTextColor(host));
        }
        for (EditText et : new EditText[]{etAiKey, etAiModel, etAiPrompt}) {
            if (et != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        et, isLiquidGlass
                                ? AnimeThemeManager.createSearchCapsuleDrawable(host)
                                : ContextCompat.getDrawable(host, R.drawable.bg_input_field));
            }
        }
        if (btnAiClear != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnAiClear, isLiquidGlass
                            ? AnimeThemeManager.createFrostedGlassButtonDrawable(host, false, false)
                            : ContextCompat.getDrawable(host, R.drawable.bg_badge_danger));
        }
    }

    private void applyDividerColorRecursive(View view, int dividerColor) {
        if (view == null) return;
        if ("settings_divider".equals(view.getTag())) {
            view.setBackgroundColor(dividerColor);
            return;
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup vg = (android.view.ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                applyDividerColorRecursive(vg.getChildAt(i), dividerColor);
            }
        }
    }

    public void focusFirstItem() {
        if (btnTrakteer != null) {
            btnTrakteer.requestFocus();
        } else if (cardSettingTheme != null) {
            cardSettingTheme.requestFocus();
        }
    }
}
