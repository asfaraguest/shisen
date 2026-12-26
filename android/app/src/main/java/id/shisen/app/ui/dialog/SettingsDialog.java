package id.shisen.app.ui.dialog;

import android.app.Activity;
import androidx.appcompat.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.List;

import id.shisen.app.BuildConfig;
import id.shisen.app.R;
import id.shisen.app.data.cache.FeedCache;
import id.shisen.app.data.subtitle.AiSubtitleService;
import id.shisen.app.util.AnimeThemeManager;
import id.shisen.app.util.AppSettings;
import id.shisen.app.util.AppUpdateManager;
import id.shisen.app.util.HapticHelper;
import id.shisen.app.util.LocaleHelper;
import id.shisen.app.util.SystemUiHelper;

public class SettingsDialog {

    public interface OnSettingsChangeListener {
        void onThemeChanged();
        void onSafeModeChanged(boolean isSafeMode);
        default void onLanguageChanged() {}
    }

    public static void show(Activity activity, OnSettingsChangeListener listener) {
        show(activity, false, listener);
    }

    public static void show(Activity activity, boolean focusThemeSection, OnSettingsChangeListener listener) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        View dialogView = LayoutInflater.from(activity).inflate(R.layout.dialog_settings, null);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        ImageButton btnClose = dialogView.findViewById(R.id.btn_close_settings);
        btnClose.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            dialog.dismiss();
        });

        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            id.shisen.app.util.TvFocusHelper.attachFocusScale(btnClose, 1.1f);
        }

        // Khusus Shisen TV: sembunyikan Tema dan Safety, sediakan toggle untuk BYOK AI
        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            View sectionTheme = dialogView.findViewById(R.id.container_section_theme);
            View sectionSafety = dialogView.findViewById(R.id.container_section_safety);
            View sectionAi = dialogView.findViewById(R.id.container_section_ai);
            View btnToggleByok = dialogView.findViewById(R.id.btn_toggle_byok_ai);
            TextView tvToggleIcon = dialogView.findViewById(R.id.tv_toggle_byok_icon);

            if (sectionTheme != null) sectionTheme.setVisibility(View.GONE);
            if (sectionSafety != null) sectionSafety.setVisibility(View.GONE);
            if (sectionAi != null) sectionAi.setVisibility(View.GONE);

            final boolean[] aiSetupDone = new boolean[]{false};

            if (btnToggleByok != null) {
                btnToggleByok.setVisibility(View.VISIBLE);
                id.shisen.app.util.TvFocusHelper.attachFocusScale(btnToggleByok, 1.04f);
                btnToggleByok.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    if (sectionAi != null) {
                        boolean isVisible = sectionAi.getVisibility() == View.VISIBLE;
                        if (!isVisible && !aiSetupDone[0]) {
                            aiSetupDone[0] = true;
                            setupAiSubtitleSection(dialogView, activity, dialog);
                        }
                        sectionAi.setVisibility(isVisible ? View.GONE : View.VISIBLE);
                        if (tvToggleIcon != null) {
                            tvToggleIcon.setText(isVisible ? "▼" : "▲");
                        }
                        if (!isVisible) {
                            View firstAiInput = dialogView.findViewById(R.id.et_settings_ai_key);
                            if (firstAiInput != null) {
                                firstAiInput.post(firstAiInput::requestFocus);
                            }
                        }
                    }
                });
            }
        } else {
            // 1. Theme Selection
            setupThemeSection(dialogView, activity, listener);

            // 3. Safe Mode & Haptic
            setupSystemSection(dialogView, activity, listener);

            // 4. AI Subtitle & Model Selector
            setupAiSubtitleSection(dialogView, activity, dialog);
        }

        // Motion Transitions (Mobile + TV)
        setupMotionTransitionsSection(dialogView, activity);

        // 2. Language Selection (ID / EN / JA / ES)
        setupLanguageSection(dialogView, activity, listener, dialog);

        // 5. About & Update
        setupAboutSection(dialogView, activity);

        applyDialogTheme(dialogView, activity);

        SystemUiHelper.setupCustomDialogBounds(dialog, activity);
        dialog.show();

        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            View btnLangId = dialogView.findViewById(R.id.btn_lang_id);
            if (btnLangId != null) {
                btnLangId.post(btnLangId::requestFocus);
            }
        }
    }

    private static void setupThemeSection(View root, Activity activity, OnSettingsChangeListener listener) {
        int[] cardIds = {
                R.id.card_theme_neon_blue,
                R.id.card_theme_aincrad,
                R.id.card_theme_classic,
                R.id.card_theme_tensura,
                R.id.card_theme_liquid_glass,
                R.id.card_theme_aero,
                R.id.card_theme_catppuccin,
                R.id.card_theme_yorha,
                R.id.card_theme_manga_ink,
                R.id.card_theme_sakura
        };
        int[] radioIds = {
                R.id.rb_theme_neon_blue,
                R.id.rb_theme_aincrad,
                R.id.rb_theme_classic,
                R.id.rb_theme_tensura,
                R.id.rb_theme_liquid_glass,
                R.id.rb_theme_aero,
                R.id.rb_theme_catppuccin,
                R.id.rb_theme_yorha,
                R.id.rb_theme_manga_ink,
                R.id.rb_theme_sakura
        };
        String[] themeKeys = {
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

        Runnable updateRadios = () -> {
            String current = AnimeThemeManager.getTheme(activity);
            for (int i = 0; i < radioIds.length; i++) {
                RadioButton rb = root.findViewById(radioIds[i]);
                if (rb != null) rb.setChecked(themeKeys[i].equals(current));
            }
        };
        updateRadios.run();

        for (int i = 0; i < cardIds.length; i++) {
            View card = root.findViewById(cardIds[i]);
            if (card == null) continue;
            final String targetTheme = themeKeys[i];
            card.setOnClickListener(v -> {
                HapticHelper.performSelection(v);
                AnimeThemeManager.setTheme(activity, targetTheme);
                SystemUiHelper.applySystemBarsTheme(activity, targetTheme);
                updateRadios.run();
                applyDialogTheme(root, activity);
                if (listener != null) listener.onThemeChanged();
            });
        }
    }

    private static void updateLanguageChips(View root, Activity activity) {
        TextView btnLangId = root.findViewById(R.id.btn_lang_id);
        TextView btnLangEn = root.findViewById(R.id.btn_lang_en);
        TextView btnLangJa = root.findViewById(R.id.btn_lang_ja);
        TextView btnLangEs = root.findViewById(R.id.btn_lang_es);
        if (btnLangId == null || btnLangEn == null || btnLangJa == null || btnLangEs == null) return;

        String active = LocaleHelper.getLanguage(activity);
        boolean isId = LocaleHelper.LANG_ID.equalsIgnoreCase(active);
        boolean isEn = LocaleHelper.LANG_EN.equalsIgnoreCase(active);
        boolean isJa = LocaleHelper.LANG_JA.equalsIgnoreCase(active);
        boolean isEs = LocaleHelper.LANG_ES.equalsIgnoreCase(active);

        int selectedColor = AnimeThemeManager.getOnAccentTextColor(activity);
        int normalColor = ContextCompat.getColor(activity, R.color.text_frost_bright);

        TextView[] chips = {btnLangId, btnLangEn, btnLangJa, btnLangEs};
        boolean[] states = {isId, isEn, isJa, isEs};
        for (int i = 0; i < chips.length; i++) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    chips[i], AnimeThemeManager.createChipDrawable(activity, states[i]));
            chips[i].setTextColor(states[i] ? selectedColor : normalColor);
        }
    }

    private static void applyDialogTheme(View root, Activity activity) {
        AnimeThemeManager.applyCustomDialogTheme(root, activity);
        int accent = AnimeThemeManager.getPrimaryAccentColor(activity);
        int border = AnimeThemeManager.getBorderColor(activity);
        android.content.res.ColorStateList accentTint = android.content.res.ColorStateList.valueOf(accent);
        android.content.res.ColorStateList borderTint = android.content.res.ColorStateList.valueOf(border);

        // Perbarui latar card pilihan tema sesuai tema aktif
        boolean sao = AnimeThemeManager.isMobileSaoEnabled();
        String current = AnimeThemeManager.getTheme(activity);
        int[] cardIds = {
                R.id.card_theme_neon_blue,
                R.id.card_theme_aincrad,
                R.id.card_theme_classic,
                R.id.card_theme_tensura,
                R.id.card_theme_liquid_glass,
                R.id.card_theme_aero,
                R.id.card_theme_catppuccin,
                R.id.card_theme_yorha,
                R.id.card_theme_manga_ink,
                R.id.card_theme_sakura
        };
        int[] swatchIds = {
                R.id.swatch_theme_neon_blue,
                R.id.swatch_theme_aincrad,
                R.id.swatch_theme_classic,
                R.id.swatch_theme_tensura,
                R.id.swatch_theme_liquid_glass,
                R.id.swatch_theme_aero,
                R.id.swatch_theme_catppuccin,
                R.id.swatch_theme_yorha,
                R.id.swatch_theme_manga_ink,
                R.id.swatch_theme_sakura
        };
        int[] swatchColors = {
                0xFF00F0FF, 0xFFF59E0B, 0xFF38BDF8, 0xFF4DC3FF, 0xFF67E8F9,
                0xFF22D3EE, 0xFFCBA6F7, 0xFFE2D5B5, 0xFFFF4757, 0xFFFF8FAB
        };
        String[] themeKeys = {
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
        float cardRadius = AnimeThemeManager.getThemeCornerRadiusDp(activity, 12f);
        boolean isLiquidGlass = AnimeThemeManager.isLiquidGlassTheme(activity);
        String layoutMode = AppSettings.getUiLayoutMode(activity);
        for (int i = 0; i < cardIds.length; i++) {
            View card = root.findViewById(cardIds[i]);
            if (card != null) {
                boolean active = themeKeys[i].equals(current);
                if (isLiquidGlass) {
                    AnimeThemeManager.applyBackgroundPreservingPadding(
                            card,
                            AnimeThemeManager.createModalItemSurfaceDrawable(activity, active, layoutMode));
                } else {
                    int fill = sao
                            ? (active ? AnimeThemeManager.getSaoElevatedColor() : AnimeThemeManager.getSaoSurfaceColor())
                            : AnimeThemeManager.getSurfaceColor(activity);
                    int stroke = active ? accent : (sao ? AnimeThemeManager.withAlpha(border, 0x80) : border);
                    AnimeThemeManager.applyBackgroundPreservingPadding(
                            card,
                            AnimeThemeManager.createPillDrawable(
                                    activity,
                                    fill,
                                    stroke,
                                    active ? 1.5f : 1f,
                                    cardRadius));
                }
            }
            View swatch = root.findViewById(swatchIds[i]);
            if (swatch != null) {
                swatch.setBackground(AnimeThemeManager.createPillDrawable(
                        activity,
                        swatchColors[i],
                        AnimeThemeManager.withAlpha(swatchColors[i], 0xCC),
                        1f,
                        AnimeThemeManager.getThemeCornerRadiusDp(activity, 4f)));
            }
        }

        if (sao) {
            int boxStroke = AnimeThemeManager.withAlpha(border, 0x80);
            int[] settingsBoxes = {
                    R.id.card_settings_motion_transitions,
                    R.id.card_settings_safemode,
                    R.id.card_settings_haptic,
                    R.id.card_settings_system,
                    R.id.btn_toggle_byok_ai
            };
            for (int boxId : settingsBoxes) {
                View box = root.findViewById(boxId);
                if (box != null) {
                    int fill = boxId == R.id.btn_toggle_byok_ai
                            ? AnimeThemeManager.getSaoSurfaceColor()
                            : AnimeThemeManager.getSaoElevatedColor();
                    AnimeThemeManager.applyBackgroundPreservingPadding(
                            box,
                            AnimeThemeManager.createPillDrawable(activity, fill, boxStroke, 1f, 0f));
                }
            }
        }

        updateLanguageChips(root, activity);

        SwitchMaterial switchMotion = root.findViewById(R.id.switch_motion_transitions);
        if (switchMotion != null) switchMotion.setThumbTintList(accentTint);

        SwitchMaterial switchSafeMode = root.findViewById(R.id.switch_safe_mode);
        if (switchSafeMode != null) switchSafeMode.setThumbTintList(accentTint);

        SwitchMaterial switchHaptic = root.findViewById(R.id.switch_haptic);
        if (switchHaptic != null) switchHaptic.setThumbTintList(accentTint);

        TextView tvToggleIcon = root.findViewById(R.id.tv_toggle_byok_icon);
        if (tvToggleIcon != null) tvToggleIcon.setTextColor(accent);

        EditText etModel = root.findViewById(R.id.et_settings_ai_model);
        if (etModel != null) etModel.setTextColor(accent);

        TextView btnResetPrompt = root.findViewById(R.id.btn_settings_reset_prompt);
        if (btnResetPrompt != null) btnResetPrompt.setTextColor(accent);

        if (!sao) {
            Button btnSave = root.findViewById(R.id.btn_settings_save_ai);
            if (btnSave != null) {
                btnSave.setTextColor(AnimeThemeManager.getPrimaryButtonTextColor(activity));
            }

            Button btnClear = root.findViewById(R.id.btn_settings_clear_ai);
            if (btnClear instanceof com.google.android.material.button.MaterialButton) {
                ((com.google.android.material.button.MaterialButton) btnClear).setStrokeColor(borderTint);
            }
            Button btnCheckUpdate = root.findViewById(R.id.btn_settings_check_update);
            if (btnCheckUpdate instanceof com.google.android.material.button.MaterialButton) {
                ((com.google.android.material.button.MaterialButton) btnCheckUpdate).setStrokeColor(borderTint);
            }
            Button btnClearCache = root.findViewById(R.id.btn_settings_clear_cache);
            if (btnClearCache instanceof com.google.android.material.button.MaterialButton) {
                ((com.google.android.material.button.MaterialButton) btnClearCache).setStrokeColor(borderTint);
            }
        }

        LinearLayout layoutChips = root.findViewById(R.id.layout_model_chips);
        if (layoutChips != null) {
            String currentModel = etModel != null ? etModel.getText().toString().trim() : "";
            for (int i = 0; i < layoutChips.getChildCount(); i++) {
                View child = layoutChips.getChildAt(i);
                if (child instanceof TextView) {
                    boolean sel = ((TextView) child).getText().toString().equalsIgnoreCase(currentModel);
                    applyChipStyle((TextView) child, activity, sel);
                }
            }
        }
    }

    private static void setupMotionTransitionsSection(View root, Activity activity) {
        SwitchMaterial switchMotion = root.findViewById(R.id.switch_motion_transitions);
        if (switchMotion == null) return;
        switchMotion.setChecked(AppSettings.isMotionTransitionsEnabled(activity));
        switchMotion.setOnCheckedChangeListener((buttonView, isChecked) -> {
            HapticHelper.performClick(buttonView);
            AppSettings.setMotionTransitionsEnabled(activity, isChecked);
            Toast.makeText(activity, activity.getString(isChecked
                    ? R.string.settings_toast_motion_on
                    : R.string.settings_toast_motion_off), Toast.LENGTH_SHORT).show();
        });
        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            id.shisen.app.util.TvFocusHelper.attachFocusScale(switchMotion, 1.05f);
        }
    }

    private static void setupLanguageSection(View root, Activity activity, OnSettingsChangeListener listener, AlertDialog dialog) {
        TextView btnLangId = root.findViewById(R.id.btn_lang_id);
        TextView btnLangEn = root.findViewById(R.id.btn_lang_en);
        TextView btnLangJa = root.findViewById(R.id.btn_lang_ja);
        TextView btnLangEs = root.findViewById(R.id.btn_lang_es);

        if (btnLangId == null || btnLangEn == null || btnLangJa == null || btnLangEs == null) return;

        Runnable updateChips = () -> updateLanguageChips(root, activity);
        updateChips.run();

        View.OnClickListener langClickListener = v -> {
            HapticHelper.performSelection(v);
            String selectedLang = LocaleHelper.LANG_ID;
            if (v.getId() == R.id.btn_lang_en) {
                selectedLang = LocaleHelper.LANG_EN;
            } else if (v.getId() == R.id.btn_lang_ja) {
                selectedLang = LocaleHelper.LANG_JA;
            } else if (v.getId() == R.id.btn_lang_es) {
                selectedLang = LocaleHelper.LANG_ES;
            }

            if (!selectedLang.equalsIgnoreCase(LocaleHelper.getLanguage(activity))) {
                LocaleHelper.setLocale(activity, selectedLang);
                updateChips.run();
                if (dialog != null && dialog.isShowing()) {
                    dialog.dismiss();
                }
                if (listener != null) {
                    listener.onLanguageChanged();
                } else {
                    activity.recreate();
                }
            }
        };

        btnLangId.setOnClickListener(langClickListener);
        btnLangEn.setOnClickListener(langClickListener);
        btnLangJa.setOnClickListener(langClickListener);
        btnLangEs.setOnClickListener(langClickListener);

        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            id.shisen.app.util.TvFocusHelper.attachFocusScale(btnLangId, 1.05f);
            id.shisen.app.util.TvFocusHelper.attachFocusScale(btnLangEn, 1.05f);
            id.shisen.app.util.TvFocusHelper.attachFocusScale(btnLangJa, 1.05f);
            id.shisen.app.util.TvFocusHelper.attachFocusScale(btnLangEs, 1.05f);
        }
    }

    private static void setupSystemSection(View root, Activity activity, OnSettingsChangeListener listener) {
        SwitchMaterial switchSafeMode = root.findViewById(R.id.switch_safe_mode);
        SwitchMaterial switchHaptic = root.findViewById(R.id.switch_haptic);

        switchSafeMode.setChecked(AppSettings.isSafeMode(activity));
        switchSafeMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            HapticHelper.performClick(buttonView);
            AppSettings.setSafeMode(activity, isChecked);
            if (listener != null) listener.onSafeModeChanged(isChecked);
            Toast.makeText(activity, activity.getString(isChecked
                    ? R.string.settings_toast_safe_mode_on
                    : R.string.settings_toast_safe_mode_off), Toast.LENGTH_SHORT).show();
        });

        switchHaptic.setChecked(AppSettings.isHapticEnabled(activity));
        switchHaptic.setOnCheckedChangeListener((buttonView, isChecked) -> {
            AppSettings.setHapticEnabled(activity, isChecked);
            if (isChecked) {
                HapticHelper.performHeavy(activity);
                Toast.makeText(activity, activity.getString(R.string.settings_toast_haptic_on), Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(activity, activity.getString(R.string.settings_toast_haptic_off), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private static void setupAiSubtitleSection(View root, Activity activity, AlertDialog dialog) {
        TextView tvBadge = root.findViewById(R.id.tv_settings_ai_badge);
        EditText etKey = root.findViewById(R.id.et_settings_ai_key);
        LinearLayout layoutChips = root.findViewById(R.id.layout_model_chips);
        EditText etModel = root.findViewById(R.id.et_settings_ai_model);
        TextView btnResetPrompt = root.findViewById(R.id.btn_settings_reset_prompt);
        EditText etPrompt = root.findViewById(R.id.et_settings_ai_prompt);
        Button btnClear = root.findViewById(R.id.btn_settings_clear_ai);
        Button btnSave = root.findViewById(R.id.btn_settings_save_ai);

        String currentKey = AiSubtitleService.getKey(activity);
        if (currentKey != null && !currentKey.isEmpty()) {
            etKey.setText(currentKey);
            AiSubtitleService.Provider p = AiSubtitleService.Provider.detect(currentKey);
            tvBadge.setText(activity.getString(R.string.settings_ai_badge_active, p.displayName));
        }

        String savedModel = AiSubtitleService.getModel(activity);
        AiSubtitleService.Provider activeProv = AiSubtitleService.getActiveProvider(activity);
        etModel.setText(AiSubtitleService.getEffectiveModel(activeProv, savedModel));

        etPrompt.setText(AiSubtitleService.getCustomPrompt(activity));

        populateModelChips(layoutChips, activity, AiSubtitleService.getActiveProvider(activity), etModel);

        etKey.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                String input = s != null ? s.toString().trim() : "";
                AiSubtitleService.Provider p = AiSubtitleService.Provider.detect(input);
                if (!input.isEmpty()) {
                    tvBadge.setText(activity.getString(R.string.settings_ai_badge_detected, p.displayName));
                } else {
                    tvBadge.setText(activity.getString(R.string.settings_ai_badge_none));
                }
                populateModelChips(layoutChips, activity, p, etModel);
                if (etModel.getText().toString().trim().isEmpty()) {
                    etModel.setText(AiSubtitleService.getDefaultModel(p));
                }
            }
        });

        btnResetPrompt.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            etPrompt.setText("");
            AiSubtitleService.clearCustomPrompt(activity);
            Toast.makeText(activity, activity.getString(R.string.settings_toast_prompt_reset), Toast.LENGTH_SHORT).show();
        });

        final Runnable autoSaveTask = () -> {
            String inputKey = etKey.getText().toString().trim();
            String inputPrompt = etPrompt.getText().toString().trim();
            String inputModel = etModel.getText().toString().trim();

            if (!inputKey.isEmpty()) {
                boolean saved = AiSubtitleService.saveKey(activity, inputKey);
                if (!saved && activity != null) {
                    android.widget.Toast.makeText(activity, R.string.secure_store_failed, android.widget.Toast.LENGTH_LONG).show();
                }
            }
            if (!inputModel.isEmpty()) {
                AiSubtitleService.saveModel(activity, inputModel);
            }
            AiSubtitleService.saveCustomPrompt(activity, inputPrompt);
        };

        if (dialog != null) {
            dialog.setOnDismissListener(d -> autoSaveTask.run());
        }

        btnSave.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            autoSaveTask.run();

            String inputKey = etKey.getText().toString().trim();
            if (!inputKey.isEmpty()) {
                AiSubtitleService.Provider p = AiSubtitleService.Provider.detect(inputKey);
                Toast.makeText(activity, activity.getString(R.string.settings_toast_ai_saved, p.displayName), Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(activity, "Pengaturan AI subtitle tersimpan", Toast.LENGTH_SHORT).show();
            }
            if (dialog != null) {
                dialog.dismiss();
            }
        });

        btnClear.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            AiSubtitleService.clearKey(activity);
            AiSubtitleService.clearCustomPrompt(activity);
            AiSubtitleService.clearModel(activity);

            etKey.setText("");
            etModel.setText(AiSubtitleService.getDefaultModel(AiSubtitleService.Provider.GEMINI));
            etPrompt.setText("");
            tvBadge.setText(activity.getString(R.string.settings_ai_badge_none));
            populateModelChips(layoutChips, activity, AiSubtitleService.Provider.GEMINI, etModel);

            Toast.makeText(activity, activity.getString(R.string.settings_toast_ai_cleared), Toast.LENGTH_SHORT).show();
        });
    }

    public static void populateModelChips(LinearLayout layout, Context context, AiSubtitleService.Provider provider, EditText etModel) {
        if (layout == null || context == null) return;
        layout.removeAllViews();

        List<String> models = AiSubtitleService.getAvailableModels(provider);
        String currentModel = etModel != null ? etModel.getText().toString().trim() : "";
        if (currentModel.isEmpty()) {
            currentModel = AiSubtitleService.getDefaultModel(provider);
        }

        float d = context.getResources().getDisplayMetrics().density;
        int padH = Math.round(12f * d);
        int padV = Math.round(8f * d);
        int minH = Math.round(40f * d);
        int marginEnd = Math.round(8f * d);
        for (String m : models) {
            TextView chip = new TextView(context);
            chip.setText(m);
            chip.setTextSize(11.5f);
            chip.setPadding(padH, padV, padH, padV);
            chip.setMinHeight(minH);
            chip.setGravity(android.view.Gravity.CENTER);
            chip.setMaxLines(1);
            chip.setEllipsize(android.text.TextUtils.TruncateAt.END);
            chip.setTypeface(chip.getTypeface(), android.graphics.Typeface.BOLD);
            chip.setFocusable(true);
            chip.setClickable(true);
            if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
                id.shisen.app.util.TvFocusHelper.attachFocusScale(chip, 1.05f);
            }

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            lp.setMargins(0, 0, marginEnd, 0);
            chip.setLayoutParams(lp);

            boolean isSelected = m.equalsIgnoreCase(currentModel);
            applyChipStyle(chip, context, isSelected);

            chip.setOnClickListener(v -> {
                HapticHelper.performSelection(v);
                if (etModel != null) {
                    etModel.setText(m);
                }
                AiSubtitleService.saveModel(context, m);
                for (int i = 0; i < layout.getChildCount(); i++) {
                    View child = layout.getChildAt(i);
                    if (child instanceof TextView) {
                        applyChipStyle((TextView) child, context, child == chip);
                    }
                }
            });

            layout.addView(chip);
        }
    }

    private static void applyChipStyle(TextView chip, Context context, boolean isSelected) {
        chip.setSelected(isSelected);
        AnimeThemeManager.applyBackgroundPreservingPadding(
                chip, AnimeThemeManager.createChipDrawable(context, isSelected));
        if (isSelected) {
            chip.setTextColor(AnimeThemeManager.getOnAccentTextColor(context));
        } else {
            chip.setTextColor(ContextCompat.getColor(context, R.color.text_frost_bright));
        }
    }

    private static void setupAboutSection(View root, Activity activity) {
        TextView tvVersion = root.findViewById(R.id.tv_settings_app_version);
        if (tvVersion != null) {
            tvVersion.setText("Shisen v" + BuildConfig.VERSION_NAME);
        }

        Button btnStorageLoc = root.findViewById(R.id.btn_settings_storage_location);
        if (btnStorageLoc != null) {
            Runnable refreshBtnStorage = () -> {
                btnStorageLoc.setText(formatActiveStorageSummaryQuick(activity));
                loadActiveStorageSummaryAsync(activity, summary -> {
                    if (!activity.isFinishing() && !activity.isDestroyed() && btnStorageLoc.isAttachedToWindow()) {
                        btnStorageLoc.setText(summary);
                    }
                });
            };
            refreshBtnStorage.run();
            btnStorageLoc.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                showStorageLocationDialog(activity, refreshBtnStorage);
            });
        }

        Button btnManageDownloads = root.findViewById(R.id.btn_settings_manage_downloads);
        if (btnManageDownloads != null) {
            btnManageDownloads.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                DownloadsDialog.show(activity);
            });
        }

        Button btnCheckUpdate = root.findViewById(R.id.btn_settings_check_update);
        if (btnCheckUpdate != null) {
            btnCheckUpdate.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                AppUpdateManager.getInstance().checkUpdate(activity, true);
            });
        }

        Button btnClearCache = root.findViewById(R.id.btn_settings_clear_cache);
        if (btnClearCache != null) {
            btnClearCache.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                FeedCache.getInstance(activity).clearAllCache();
                Toast.makeText(activity, R.string.settings_cache_cleared, Toast.LENGTH_SHORT).show();
            });
        }

        Button btnTrakteer = root.findViewById(R.id.btn_settings_trakteer);
        if (btnTrakteer != null) {
            btnTrakteer.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://trakteer.id/bagus_azizul"));
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    activity.startActivity(intent);
                } catch (Exception e) {
                    Toast.makeText(activity, "Gagal membuka browser", Toast.LENGTH_SHORT).show();
                }
            });
        }

        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            if (btnStorageLoc != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnStorageLoc, 1.04f);
            if (btnManageDownloads != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnManageDownloads, 1.04f);
            if (btnCheckUpdate != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnCheckUpdate, 1.04f);
            if (btnClearCache != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnClearCache, 1.04f);
            if (btnTrakteer != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnTrakteer, 1.04f);
        }
    }

    public interface StorageSummaryCallback {
        void onSummaryReady(String summary);
    }

    public static String formatStorageSummary(Context ctx, String storageType, long freeBytes, long usedBytes) {
        String label = AppSettings.STORAGE_SDCARD.equals(storageType)
                ? ctx.getString(R.string.storage_sdcard)
                : ctx.getString(R.string.storage_internal);
        String free = id.shisen.app.util.DownloadStorageHelper.formatBytes(freeBytes);
        String used = id.shisen.app.util.DownloadStorageHelper.formatBytes(usedBytes);
        return label + " · " + ctx.getString(R.string.storage_free_format, free, used);
    }

    /** Mengembalikan ringkasan storage dari cache RAM tanpa I/O atau traversal disk di UI thread. */
    public static String formatActiveStorageSummaryQuick(Context ctx) {
        String cachedType = id.shisen.app.util.DownloadStorageHelper.getCachedActiveTypeIfReady();
        long cachedFree = id.shisen.app.util.DownloadStorageHelper.getCachedFreeBytes();
        long cachedUsed = id.shisen.app.util.DownloadStorageHelper.getCachedUsedBytes();
        if (cachedType != null && cachedFree >= 0L && cachedUsed >= 0L) {
            return formatStorageSummary(ctx, cachedType, cachedFree, cachedUsed);
        }
        String prefType = AppSettings.getDownloadStorageType(ctx);
        String label = AppSettings.STORAGE_SDCARD.equals(prefType)
                ? ctx.getString(R.string.storage_sdcard)
                : ctx.getString(R.string.storage_internal);
        return label + " · …";
    }

    public static void loadActiveStorageSummaryAsync(Context ctx, StorageSummaryCallback callback) {
        if (ctx == null || callback == null) return;
        id.shisen.app.util.DownloadStorageHelper.loadStorageStatsAsync(ctx, (storageType, freeBytes, usedBytes) ->
                callback.onSummaryReady(formatStorageSummary(ctx, storageType, freeBytes, usedBytes)));
    }

    public static String formatActiveStorageSummary(Context ctx) {
        String activeType = id.shisen.app.util.DownloadStorageHelper.getEffectiveStorageType(ctx);
        long free = id.shisen.app.util.DownloadStorageHelper.getAvailableFreeBytes(ctx);
        long used = id.shisen.app.util.DownloadStorageHelper.getUsedDownloadBytes(ctx);
        return formatStorageSummary(ctx, activeType, free, used);
    }

    public static void showStorageLocationDialog(Activity activity, Runnable onUpdated) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        id.shisen.app.util.DownloadStorageHelper.runOnStorageIo(() -> {
            java.util.List<id.shisen.app.util.DownloadStorageHelper.StorageOption> options =
                    id.shisen.app.util.DownloadStorageHelper.getAvailableStorages(activity);
            String currentType = id.shisen.app.util.DownloadStorageHelper.getEffectiveStorageType(activity);

            String[] labels = new String[options.size()];
            for (int i = 0; i < options.size(); i++) {
                id.shisen.app.util.DownloadStorageHelper.StorageOption opt = options.get(i);
                String baseLabel;
                if (AppSettings.STORAGE_SDCARD.equals(opt.type)) {
                    baseLabel = opt.available
                            ? activity.getString(R.string.storage_sdcard)
                            : activity.getString(R.string.storage_sdcard_unavailable);
                } else {
                    baseLabel = activity.getString(R.string.storage_internal);
                }
                if (opt.available) {
                    baseLabel += " (" + id.shisen.app.util.DownloadStorageHelper.formatBytes(opt.availableBytes) + " free)";
                }
                if (opt.type.equals(currentType)) {
                    baseLabel = "✓ " + baseLabel;
                }
                labels[i] = baseLabel;
            }

            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                AlertDialog storageDialog = new AlertDialog.Builder(activity)
                        .setTitle(R.string.storage_title)
                        .setItems(labels, (d, which) -> {
                            id.shisen.app.util.DownloadStorageHelper.StorageOption picked = options.get(which);
                            if (!picked.available) {
                                Toast.makeText(activity, R.string.storage_sdcard_unavailable, Toast.LENGTH_SHORT).show();
                                return;
                            }
                            if (picked.type.equals(currentType)) return;

                            String targetLabel = AppSettings.STORAGE_SDCARD.equals(picked.type)
                                    ? activity.getString(R.string.storage_sdcard)
                                    : activity.getString(R.string.storage_internal);

                            id.shisen.app.util.DownloadStorageHelper.runOnStorageIo(() -> {
                                long usedBytes = id.shisen.app.util.DownloadStorageHelper.getUsedDownloadBytes(activity);
                                if (usedBytes <= 0L) {
                                    id.shisen.app.data.download.EpisodeDownloadManager edm =
                                            id.shisen.app.data.download.EpisodeDownloadManager.getInstance(activity);
                                    edm.releaseForMigration();
                                    AppSettings.setDownloadStorageType(activity, picked.type);
                                    edm.reinitAfterMigration(picked.type);
                                    activity.runOnUiThread(() -> {
                                        if (activity.isFinishing() || activity.isDestroyed()) return;
                                        Toast.makeText(activity, activity.getString(R.string.storage_migrate_success, targetLabel), Toast.LENGTH_SHORT).show();
                                        if (onUpdated != null) onUpdated.run();
                                    });
                                    return;
                                }
                                activity.runOnUiThread(() -> {
                                    if (activity.isFinishing() || activity.isDestroyed()) return;
                                    AlertDialog migrateDialog = new AlertDialog.Builder(activity)
                                            .setTitle(R.string.storage_migrate_title)
                                            .setMessage(activity.getString(R.string.storage_migrate_message,
                                                    id.shisen.app.util.DownloadStorageHelper.formatBytes(usedBytes), targetLabel))
                                            .setPositiveButton(R.string.storage_migrate_now, (md, mw) ->
                                                    executeStorageMigration(activity, currentType, picked.type, targetLabel, onUpdated))
                                            .setNegativeButton(R.string.dialog_cancel, null)
                                            .create();
                                    SystemUiHelper.setupDialogBounds(migrateDialog, activity);
                                    migrateDialog.show();
                                });
                            });
                        })
                        .setNegativeButton(R.string.dialog_close, null)
                        .create();
                SystemUiHelper.setupDialogBounds(storageDialog, activity);
                storageDialog.show();
            });
        });
    }

    private static void executeStorageMigration(Activity activity, String fromType, String toType,
                                                String targetLabel, Runnable onUpdated) {
        AlertDialog progressDialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.storage_title)
                .setMessage(activity.getString(R.string.storage_migrate_progress, 0))
                .setCancelable(false)
                .create();
        SystemUiHelper.setupDialogBounds(progressDialog, activity);
        progressDialog.show();

        new Thread(() -> {
            id.shisen.app.data.download.EpisodeDownloadManager edm =
                    id.shisen.app.data.download.EpisodeDownloadManager.getInstance(activity);
            edm.releaseForMigration();
            boolean ok = id.shisen.app.util.DownloadStorageHelper.migrateDownloads(
                    activity, fromType, toType,
                    new id.shisen.app.util.DownloadStorageHelper.MigrationCallback() {
                        @Override
                        public void onProgress(int percent, String currentItem) {
                            activity.runOnUiThread(() -> {
                                if (progressDialog.isShowing()) {
                                    progressDialog.setMessage(activity.getString(R.string.storage_migrate_progress, percent));
                                }
                            });
                        }

                        @Override
                        public void onComplete(boolean success, String errorMessage) {
                            edm.reinitAfterMigration(success ? toType : fromType);
                            activity.runOnUiThread(() -> {
                                if (progressDialog.isShowing()) progressDialog.dismiss();
                                if (success) {
                                    Toast.makeText(activity,
                                            activity.getString(R.string.storage_migrate_success, targetLabel),
                                            Toast.LENGTH_SHORT).show();
                                    if (onUpdated != null) onUpdated.run();
                                } else {
                                    Toast.makeText(activity,
                                            activity.getString(R.string.storage_migrate_failed,
                                                    errorMessage != null ? errorMessage : "Error"),
                                            Toast.LENGTH_LONG).show();
                                }
                            });
                        }
                    });
            if (!ok && progressDialog.isShowing()) {
                activity.runOnUiThread(progressDialog::dismiss);
            }
        }).start();
    }
}
