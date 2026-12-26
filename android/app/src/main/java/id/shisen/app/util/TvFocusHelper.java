package id.shisen.app.util;

import android.content.res.ColorStateList;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import androidx.core.content.ContextCompat;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import id.shisen.app.R;

/**
 * Helper untuk visual focus feedback di Android TV (D-pad remote).
 * Memberikan animasi zoom halus (scale 1.05x), elevasi dinamis, dan border highlight.
 */
public final class TvFocusHelper {

    private static final DecelerateInterpolator INTERPOLATOR = new DecelerateInterpolator();

    private TvFocusHelper() {}

    /**
     * Terapkan animasi skala, elevasi, dan stroke highlight saat View menerima fokus D-Pad.
     */
    public static void attachFocusScale(View view, float focusedScale) {
        if (view == null) return;
        final int origStrokeWidth = (view instanceof MaterialButton) ? ((MaterialButton) view).getStrokeWidth() : 0;
        final ColorStateList origStrokeColor = (view instanceof MaterialButton) ? ((MaterialButton) view).getStrokeColor() : null;
        final int focusStrokePx = Math.max(4, (int) (2.5f * view.getResources().getDisplayMetrics().density));

        view.setOnFocusChangeListener((v, hasFocus) -> {
            if (MotionHelper.isLiquidGlassMotionActive(v.getContext())) {
                v.animate().cancel();
                if (hasFocus) {
                    v.animate()
                            .scaleX(focusedScale)
                            .scaleY(focusedScale)
                            .translationZ(16f)
                            .setDuration(380L)
                            .setInterpolator(MotionHelper.LIQUID_SPRING)
                            .withLayer()
                            .start();
                    MotionHelper.playGlassSheen(v, true);
                } else {
                    v.animate()
                            .scaleX(1.0f)
                            .scaleY(1.0f)
                            .translationZ(0f)
                            .setDuration(280L)
                            .setInterpolator(MotionHelper.LIQUID_SETTLE)
                            .withLayer()
                            .start();
                }
                if (v instanceof MaterialButton) {
                    MaterialButton mb = (MaterialButton) v;
                    if (hasFocus) {
                        mb.setStrokeColor(ColorStateList.valueOf(0xE6FFFFFF));
                        mb.setStrokeWidth(focusStrokePx);
                    } else {
                        mb.setStrokeColor(origStrokeColor);
                        mb.setStrokeWidth(origStrokeWidth);
                    }
                }
                return;
            }

            float targetScale = hasFocus ? focusedScale : 1.0f;
            float targetZ = hasFocus ? 14f : 0f;

            v.animate()
                    .scaleX(targetScale)
                    .scaleY(targetScale)
                    .translationZ(targetZ)
                    .setDuration(160)
                    .setInterpolator(INTERPOLATOR)
                    .start();

            if (v instanceof MaterialButton) {
                MaterialButton mb = (MaterialButton) v;
                if (hasFocus) {
                    int accent = AnimeThemeManager.getPrimaryAccentColor(v.getContext());
                    ColorStateList bgTint = mb.getBackgroundTintList();
                    int strokeColor = (bgTint != null && bgTint.getDefaultColor() == accent) ? 0xFFFFFFFF : accent;
                    mb.setStrokeColor(ColorStateList.valueOf(strokeColor));
                    mb.setStrokeWidth(focusStrokePx);
                } else {
                    mb.setStrokeColor(origStrokeColor);
                    mb.setStrokeWidth(origStrokeWidth);
                }
            }
        });
    }

    /**
     * Terapkan animasi skala + luminous stroke highlight untuk MaterialCardView.
     */
    public static void attachCardFocus(MaterialCardView card, float focusedScale) {
        if (card == null) return;
        final int focusStrokePx = Math.max(5, (int) (3.0f * card.getResources().getDisplayMetrics().density));

        card.setOnFocusChangeListener((v, hasFocus) -> {
            if (MotionHelper.isLiquidGlassMotionActive(card.getContext())) {
                card.animate().cancel();
                if (hasFocus) {
                    card.animate()
                            .scaleX(focusedScale)
                            .scaleY(focusedScale)
                            .translationZ(20f)
                            .setDuration(380L)
                            .setInterpolator(MotionHelper.LIQUID_SPRING)
                            .withLayer()
                            .start();
                    card.setStrokeColor(0xD9FFFFFF);
                    card.setStrokeWidth(focusStrokePx);
                    card.setCardBackgroundColor(0x8F182D4D);
                    MotionHelper.playGlassSheen(card, false);
                } else {
                    card.animate()
                            .scaleX(1.0f)
                            .scaleY(1.0f)
                            .translationZ(0f)
                            .setDuration(280L)
                            .setInterpolator(MotionHelper.LIQUID_SETTLE)
                            .withLayer()
                            .start();
                    AnimeThemeManager.applyThemedCardFrame(card, card.getContext(), false);
                }
                return;
            }

            float targetScale = hasFocus ? focusedScale : 1.0f;
            float targetZ = hasFocus ? 18f : 0f;

            card.animate()
                    .scaleX(targetScale)
                    .scaleY(targetScale)
                    .translationZ(targetZ)
                    .setDuration(160)
                    .setInterpolator(INTERPOLATOR)
                    .start();

            if (hasFocus) {
                int focusedStrokeColor = AnimeThemeManager.getPrimaryAccentColor(card.getContext());
                int surfaceColor = AnimeThemeManager.getSurfaceColor(card.getContext());
                ColorStateList focusedBgColor = ColorStateList.valueOf(
                        AnimeThemeManager.withAlpha(focusedStrokeColor, 0x26) == 0 ? surfaceColor :
                                blendOverlay(surfaceColor, focusedStrokeColor)
                );
                card.setStrokeColor(focusedStrokeColor);
                card.setStrokeWidth(focusStrokePx);
                card.setCardBackgroundColor(focusedBgColor);
            } else {
                AnimeThemeManager.applyThemedCardFrame(card, card.getContext(), false);
            }
        });
    }

    private static int blendOverlay(int baseColor, int accentColor) {
        int r = (int) (((baseColor >> 16) & 0xFF) * 0.85f + ((accentColor >> 16) & 0xFF) * 0.15f);
        int g = (int) (((baseColor >> 8) & 0xFF) * 0.85f + ((accentColor >> 8) & 0xFF) * 0.15f);
        int b = (int) ((baseColor & 0xFF) * 0.85f + (accentColor & 0xFF) * 0.15f);
        return (0xFF << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }
}
