package id.shisen.app.ui.dialog;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import id.shisen.app.R;
import id.shisen.app.data.db.MenatapDatabase;
import id.shisen.app.data.db.MenatapDatabase.DownloadRecord;
import id.shisen.app.data.download.EpisodeDownloadManager;
import id.shisen.app.data.model.Anime;
import id.shisen.app.data.model.Episode;
import id.shisen.app.ui.player.PlayerKeys;
import id.shisen.app.util.AnimeThemeManager;
import id.shisen.app.util.AppSettings;
import id.shisen.app.util.HapticHelper;
import id.shisen.app.util.SystemUiHelper;
import id.shisen.app.util.TvFocusHelper;

/**
 * Dialog terpadu pemilih resolusi untuk unduhan offline tunggal maupun batch episode bertingkat.
 */
public class DownloadSelectionDialog {

    /** Selalu tampilkan pemilih resolusi sebelum memulai unduhan episode tunggal. */
    public static void showSingleQualityPicker(Activity activity, Anime anime, Episode episode) {
        if (activity == null || anime == null || episode == null
                || activity.isFinishing() || activity.isDestroyed()) return;

        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_batch_download, null);
        AlertDialog dialog = createFrostedDialog(activity, view);

        TextView tvTitle = view.findViewById(R.id.tv_batch_dialog_title);
        TextView tvSubtitle = view.findViewById(R.id.tv_batch_anime_title);
        View scopeSection = view.findViewById(R.id.layout_batch_scope_section);
        MaterialButton btnConfirm = view.findViewById(R.id.btn_batch_confirm);

        tvTitle.setText(activity.getString(R.string.download_quality_single_title, episode.number));
        tvSubtitle.setText(anime.getDisplayTitle());
        scopeSection.setVisibility(View.GONE);
        btnConfirm.setText(R.string.download_batch_button);

        RadioGroup rgQuality = setupQualityGroupAndTheme(activity, view, dialog);

        btnConfirm.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            String chosenQuality = getSelectedQuality(rgQuality);
            AppSettings.setPreferredDownloadQuality(activity, chosenQuality);
            dialog.dismiss();

            Toast.makeText(activity,
                    activity.getString(R.string.download_toast_started, episode.number),
                    Toast.LENGTH_SHORT).show();
            EpisodeDownloadManager.getInstance(activity).enqueueDownload(anime, episode, chosenQuality, (started, msg) -> {
                if (!started && msg != null && !activity.isFinishing()) {
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
                }
            });
        });

        dialog.show();
    }

    /** Tampilkan dialog Batch Download dengan pilihan cakupan bertingkat dan pemilih resolusi. */
    public static void showBatchDialog(Activity activity,
                                       Anime anime,
                                       List<Episode> allEpisodes,
                                       List<Episode> activeRangeEpisodes,
                                       String activeRangeLabel) {
        if (activity == null || anime == null || allEpisodes == null || allEpisodes.isEmpty()
                || activity.isFinishing() || activity.isDestroyed()) return;

        Set<Integer> busyOrDone = collectAlreadyBusyOrDone(activity, anime.slug);
        List<Episode> allRemaining = filterRemaining(allEpisodes, busyOrDone);
        List<Episode> next5 = takeFirstN(allRemaining, 5);
        List<Episode> next10 = takeFirstN(allRemaining, 10);
        List<Episode> rangeRemaining = filterRemaining(
                activeRangeEpisodes != null ? activeRangeEpisodes : allEpisodes, busyOrDone);

        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_batch_download, null);
        AlertDialog dialog = createFrostedDialog(activity, view);

        TextView tvSubtitle = view.findViewById(R.id.tv_batch_anime_title);
        tvSubtitle.setText(anime.getDisplayTitle());

        RadioGroup rgScope = view.findViewById(R.id.rg_batch_scope);
        RadioButton rbNext5 = view.findViewById(R.id.rb_scope_next5);
        RadioButton rbNext10 = view.findViewById(R.id.rb_scope_next10);
        RadioButton rbRange = view.findViewById(R.id.rb_scope_active_range);
        RadioButton rbAll = view.findViewById(R.id.rb_scope_all);
        RadioButton rbCustom = view.findViewById(R.id.rb_scope_custom);
        LinearLayout customRow = view.findViewById(R.id.layout_batch_custom_range);
        EditText etFrom = view.findViewById(R.id.et_batch_from);
        EditText etTo = view.findViewById(R.id.et_batch_to);
        MaterialButton btnConfirm = view.findViewById(R.id.btn_batch_confirm);

        rbNext5.setText(activity.getString(R.string.download_batch_scope_next5, next5.size()));
        rbNext10.setText(activity.getString(R.string.download_batch_scope_next10, next10.size()));
        rbAll.setText(activity.getString(R.string.download_batch_scope_all, allRemaining.size()));

        rbNext5.setVisibility(allRemaining.size() > 5 ? View.VISIBLE : View.GONE);
        rbNext10.setVisibility(allRemaining.size() > 10 ? View.VISIBLE : View.GONE);

        boolean hasRangeTabs = allEpisodes.size() > 50 && activeRangeLabel != null && !activeRangeLabel.isEmpty();
        if (hasRangeTabs) {
            rbRange.setVisibility(View.VISIBLE);
            rbRange.setText(activity.getString(R.string.download_batch_scope_range, activeRangeLabel, rangeRemaining.size()));
        } else {
            rbRange.setVisibility(View.GONE);
        }

        int firstEp = allEpisodes.get(0).number;
        int lastEp = allEpisodes.get(allEpisodes.size() - 1).number;
        int minEp = Math.min(firstEp, lastEp);
        int maxEp = Math.max(firstEp, lastEp);
        etFrom.setText(String.valueOf(minEp));
        etTo.setText(String.valueOf(Math.min(maxEp, minEp + 9)));

        // Default cakupan aman untuk seri panjang (>50 ep): 10 episode berikutnya
        if (allEpisodes.size() > 50 && !next10.isEmpty()) {
            rbNext10.setChecked(true);
        } else if (!allRemaining.isEmpty()) {
            rbAll.setChecked(true);
        } else {
            rbCustom.setChecked(true);
        }

        Runnable updateConfirmState = () -> {
            List<Episode> chosen = resolveChosenEpisodes(
                    rgScope.getCheckedRadioButtonId(),
                    allEpisodes, allRemaining, next5, next10, rangeRemaining,
                    busyOrDone, etFrom, etTo);
            int count = chosen.size();
            btnConfirm.setText(activity.getString(R.string.download_batch_confirm_format, count));
            btnConfirm.setEnabled(count > 0);
            btnConfirm.setAlpha(count > 0 ? 1.0f : 0.45f);
        };

        rgScope.setOnCheckedChangeListener((group, checkedId) -> {
            customRow.setVisibility(checkedId == R.id.rb_scope_custom ? View.VISIBLE : View.GONE);
            updateConfirmState.run();
        });
        customRow.setVisibility(rgScope.getCheckedRadioButtonId() == R.id.rb_scope_custom ? View.VISIBLE : View.GONE);

        TextWatcher rangeWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { updateConfirmState.run(); }
            @Override public void afterTextChanged(Editable s) {}
        };
        etFrom.addTextChangedListener(rangeWatcher);
        etTo.addTextChangedListener(rangeWatcher);

        RadioGroup rgQuality = setupQualityGroupAndTheme(activity, view, dialog);
        updateConfirmState.run();

        btnConfirm.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            List<Episode> chosen = resolveChosenEpisodes(
                    rgScope.getCheckedRadioButtonId(),
                    allEpisodes, allRemaining, next5, next10, rangeRemaining,
                    busyOrDone, etFrom, etTo);
            if (chosen.isEmpty()) {
                Toast.makeText(activity, R.string.download_batch_empty_notice, Toast.LENGTH_SHORT).show();
                return;
            }
            String chosenQuality = getSelectedQuality(rgQuality);
            AppSettings.setPreferredDownloadQuality(activity, chosenQuality);
            dialog.dismiss();

            String qDisplay = "auto".equals(chosenQuality) ? "Auto/Max" : (chosenQuality + "p");
            EpisodeDownloadManager.getInstance(activity).enqueueBatchDownloads(anime, chosen, chosenQuality, (queued, skipped) -> {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (queued > 0) {
                    Toast.makeText(activity,
                            activity.getString(R.string.download_batch_toast_started, queued, qDisplay),
                            Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(activity, R.string.download_batch_empty_notice, Toast.LENGTH_SHORT).show();
                }
            });
        });

        dialog.show();
    }

    private static AlertDialog createFrostedDialog(Activity activity, View view) {
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(view)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
        SystemUiHelper.setupDialogBounds(dialog, activity);
        return dialog;
    }

    private static RadioGroup setupQualityGroupAndTheme(Activity activity, View view, AlertDialog dialog) {
        AnimeThemeManager.applyCustomDialogTheme(view, activity);
        int accent = AnimeThemeManager.getPrimaryAccentColor(activity);
        int confirmFg = AnimeThemeManager.getPrimaryButtonTextColor(activity);

        TextView scopeHeader = view.findViewById(R.id.tv_batch_scope_header);
        TextView qualityHeader = view.findViewById(R.id.tv_batch_quality_header);
        if (scopeHeader != null) scopeHeader.setTextColor(accent);
        if (qualityHeader != null) qualityHeader.setTextColor(accent);

        RadioGroup rgScope = view.findViewById(R.id.rg_batch_scope);
        RadioGroup rgQuality = view.findViewById(R.id.rg_batch_quality);
        ColorStateList radioTint = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{accent, 0xFF8AA2C4}
        );
        for (RadioGroup rg : new RadioGroup[]{rgScope, rgQuality}) {
            if (rg == null) continue;
            for (int i = 0; i < rg.getChildCount(); i++) {
                View child = rg.getChildAt(i);
                if (child instanceof RadioButton) {
                    ((RadioButton) child).setButtonTintList(radioTint);
                    if (PlayerKeys.isTv()) {
                        TvFocusHelper.attachFocusScale(child, 1.03f);
                    }
                }
            }
        }

        String savedQuality = AppSettings.getPreferredDownloadQuality(activity);
        int checkedQualityId = R.id.rb_quality_auto;
        if ("1080".equals(savedQuality)) checkedQualityId = R.id.rb_quality_1080;
        else if ("720".equals(savedQuality)) checkedQualityId = R.id.rb_quality_720;
        else if ("480".equals(savedQuality)) checkedQualityId = R.id.rb_quality_480;
        else if ("360".equals(savedQuality)) checkedQualityId = R.id.rb_quality_360;
        rgQuality.check(checkedQualityId);

        ImageButton btnClose = view.findViewById(R.id.btn_batch_close);
        MaterialButton btnCancel = view.findViewById(R.id.btn_batch_cancel);
        MaterialButton btnConfirm = view.findViewById(R.id.btn_batch_confirm);

        btnClose.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            dialog.dismiss();
        });
        btnCancel.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            dialog.dismiss();
        });
        int btnRadiusPx = Math.round(AnimeThemeManager.getThemeCornerRadiusDp(activity, 20f)
                * activity.getResources().getDisplayMetrics().density);
        for (MaterialButton mb : new MaterialButton[]{btnCancel, btnConfirm}) {
            if (mb == null) continue;
            mb.setBackgroundTintList(null);
            mb.setStateListAnimator(null);
            mb.setStrokeWidth(0);
            mb.setCornerRadius(btnRadiusPx);
        }
        AnimeThemeManager.applyBackgroundPreservingPadding(
                btnCancel, AnimeThemeManager.createFrostedGlassButtonDrawable(activity, false, true));
        btnCancel.setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.text_frost_bright));
        AnimeThemeManager.applyBackgroundPreservingPadding(
                btnConfirm, AnimeThemeManager.createFrostedGlassButtonDrawable(activity, true, true));
        btnConfirm.setTextColor(confirmFg);

        if (PlayerKeys.isTv()) {
            TvFocusHelper.attachFocusScale(btnClose, 1.1f);
            TvFocusHelper.attachFocusScale(btnCancel, 1.05f);
            TvFocusHelper.attachFocusScale(btnConfirm, 1.05f);
        }
        return rgQuality;
    }

    private static String getSelectedQuality(RadioGroup rgQuality) {
        int id = rgQuality.getCheckedRadioButtonId();
        if (id == R.id.rb_quality_1080) return "1080";
        if (id == R.id.rb_quality_720) return "720";
        if (id == R.id.rb_quality_480) return "480";
        if (id == R.id.rb_quality_360) return "360";
        return AppSettings.DOWNLOAD_QUALITY_AUTO;
    }

    private static Set<Integer> collectAlreadyBusyOrDone(Activity activity, String slug) {
        Set<Integer> set = new HashSet<>();
        if (slug == null) return set;
        for (DownloadRecord rec : MenatapDatabase.getInstance(activity).getDownloadsByAnime(slug)) {
            if (rec.status == DownloadRecord.STATUS_COMPLETED
                    || rec.status == DownloadRecord.STATUS_DOWNLOADING
                    || rec.status == DownloadRecord.STATUS_QUEUED) {
                set.add(rec.epNumber);
            }
        }
        return set;
    }

    private static List<Episode> filterRemaining(List<Episode> source, Set<Integer> busyOrDone) {
        List<Episode> out = new ArrayList<>();
        for (Episode ep : source) {
            if (ep != null && !busyOrDone.contains(ep.number)) {
                out.add(ep);
            }
        }
        return out;
    }

    private static List<Episode> takeFirstN(List<Episode> source, int n) {
        if (source.size() <= n) return new ArrayList<>(source);
        return new ArrayList<>(source.subList(0, n));
    }

    private static List<Episode> resolveChosenEpisodes(int checkedScopeId,
                                                       List<Episode> allEpisodes,
                                                       List<Episode> allRemaining,
                                                       List<Episode> next5,
                                                       List<Episode> next10,
                                                       List<Episode> rangeRemaining,
                                                       Set<Integer> busyOrDone,
                                                       EditText etFrom,
                                                       EditText etTo) {
        if (checkedScopeId == R.id.rb_scope_next5) return next5;
        if (checkedScopeId == R.id.rb_scope_next10) return next10;
        if (checkedScopeId == R.id.rb_scope_active_range) return rangeRemaining;
        if (checkedScopeId == R.id.rb_scope_all) return allRemaining;

        int from = parsePositiveInt(etFrom.getText().toString(), 1);
        int to = parsePositiveInt(etTo.getText().toString(), from);
        if (from > to) {
            int tmp = from;
            from = to;
            to = tmp;
        }
        List<Episode> custom = new ArrayList<>();
        for (Episode ep : allEpisodes) {
            if (ep != null && ep.number >= from && ep.number <= to && !busyOrDone.contains(ep.number)) {
                custom.add(ep);
            }
        }
        return custom;
    }

    private static int parsePositiveInt(String raw, int fallback) {
        try {
            int v = Integer.parseInt(raw.trim());
            return v > 0 ? v : fallback;
        } catch (Exception ignored) {
            return fallback;
        }
    }
}
