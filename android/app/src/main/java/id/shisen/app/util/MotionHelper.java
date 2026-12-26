package id.shisen.app.util;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.provider.Settings;
import android.transition.ChangeBounds;
import android.transition.ChangeImageTransform;
import android.transition.ChangeTransform;
import android.transition.Fade;
import android.transition.TransitionSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityOptionsCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.animation.PathInterpolatorCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import id.shisen.app.R;
import id.shisen.app.ui.player.PlayerKeys;

/**
 * Fondasi terpusat untuk transisi & micro-interaction UI (Mobile + Android TV).
 * Menghormati pengaturan Reduced Motion sistem dan aman untuk navigasi D-pad TV.
 */
public final class MotionHelper {

    public static final String TRANSITION_POSTER = "shisen_poster";

    public static final Interpolator FLUID_OUT =
            PathInterpolatorCompat.create(0.12f, 0.85f, 0.25f, 1f);
    public static final Interpolator FLUID_IN =
            PathInterpolatorCompat.create(0.4f, 0f, 1f, 1f);
    public static final Interpolator SPRING_RELEASE =
            new OvershootInterpolator(1.1f);

    // Kurva pegas kental khas Liquid Glass (hanya dipakai saat tema LiquidGlass aktif)
    public static final Interpolator LIQUID_SPRING = createSpringInterpolator(5.2f, 4.9f);
    public static final Interpolator LIQUID_DROPLET = createSpringInterpolator(5.1f, 6.2f);
    public static final Interpolator LIQUID_PRESS_OUT =
            PathInterpolatorCompat.create(0.28f, 0.88f, 0.36f, 1.0f);
    public static final Interpolator LIQUID_SETTLE =
            PathInterpolatorCompat.create(0.28f, 0.84f, 0.32f, 1.0f);
    private static final Interpolator LIQUID_SHEEN =
            PathInterpolatorCompat.create(0.25f, 0.10f, 0.25f, 1.0f);

    private MotionHelper() {}

    /** Pegas teredam dari diam (v0=0) bergaya SwiftUI spring agar awal gerak tidak menyentak. */
    private static Interpolator createSpringInterpolator(float damping, float omega) {
        final double ratio = damping / omega;
        final double end = 1.0 - Math.exp(-damping) * (Math.cos(omega) + ratio * Math.sin(omega));
        return t -> {
            if (t <= 0f) return 0f;
            if (t >= 1f) return 1f;
            double wt = omega * t;
            double raw = 1.0 - Math.exp(-damping * t) * (Math.cos(wt) + ratio * Math.sin(wt));
            return (float) (raw / end);
        };
    }

    /** Gerbang tunggal motion Apple Liquid Glass — tema lain wajib tetap identik v1.5.6. */
    public static boolean isLiquidGlassMotionActive(Context context) {
        return context != null
                && AnimeThemeManager.isLiquidGlassTheme(context)
                && !isReducedMotion(context);
    }

    public static boolean isReducedMotion(Context context) {
        if (context != null && !AppSettings.isMotionTransitionsEnabled(context)) {
            return true;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ValueAnimator.areAnimatorsEnabled()) {
            return true;
        }
        if (context == null) return false;
        try {
            float scale = Settings.Global.getFloat(
                    context.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
            );
            return scale == 0f;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void configureDetailWindowTransitions(AppCompatActivity activity) {
        if (activity == null) return;
        Window window = activity.getWindow();
        if (window == null) return;
        if (isReducedMotion(activity)) {
            window.setSharedElementEnterTransition(null);
            window.setSharedElementReturnTransition(null);
            window.setEnterTransition(null);
            window.setReturnTransition(null);
            return;
        }
        boolean lgMotion = isLiquidGlassMotionActive(activity);
        TransitionSet shared = new TransitionSet();
        shared.setOrdering(TransitionSet.ORDERING_TOGETHER);
        shared.addTransition(new ChangeBounds());
        shared.addTransition(new ChangeTransform());
        shared.addTransition(new ChangeImageTransform());
        shared.setDuration(lgMotion ? 540L : 380L);
        shared.setInterpolator(lgMotion ? LIQUID_SETTLE : FLUID_OUT);
        window.setSharedElementEnterTransition(shared);
        window.setSharedElementReturnTransition(shared.clone());

        Fade fade = new Fade();
        fade.setDuration(lgMotion ? 420L : 300L);
        fade.setInterpolator(lgMotion ? LIQUID_SETTLE : FLUID_OUT);
        fade.excludeTarget(android.R.id.statusBarBackground, true);
        fade.excludeTarget(android.R.id.navigationBarBackground, true);
        window.setEnterTransition(fade);
        window.setReturnTransition(fade.clone());
    }

    public static void openDetail(Context context, Intent intent, View posterView) {
        if (context == null || intent == null) return;
        if (context instanceof Activity && !isReducedMotion(context) && posterView != null) {
            Activity activity = (Activity) context;
            if (!activity.isFinishing() && !activity.isDestroyed()) {
                ViewCompat.setTransitionName(posterView, TRANSITION_POSTER);
                ActivityOptionsCompat options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                        activity,
                        posterView,
                        TRANSITION_POSTER
                );
                activity.startActivity(intent, options.toBundle());
                return;
            }
        }
        context.startActivity(intent);
    }

    public static void animateContentSwitch(View target) {
        if (target == null) return;
        target.animate().cancel();
        if (isReducedMotion(target.getContext())) {
            target.setAlpha(1f);
            target.setTranslationY(0f);
            target.setScaleX(1f);
            target.setScaleY(1f);
            return;
        }
        float density = target.getResources().getDisplayMetrics().density;
        if (isLiquidGlassMotionActive(target.getContext())) {
            float shiftPx = 16f * density;
            target.setAlpha(0f);
            target.setTranslationY(shiftPx);
            target.setScaleX(0.982f);
            target.setScaleY(0.976f);
            target.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(460L)
                    .setInterpolator(LIQUID_SPRING)
                    .withLayer()
                    .start();
            return;
        }
        if (target.getScaleX() != 1f) target.setScaleX(1f);
        if (target.getScaleY() != 1f) target.setScaleY(1f);
        float shiftPx = 11f * density;
        target.setAlpha(0f);
        target.setTranslationY(shiftPx);
        target.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(260L)
                .setInterpolator(FLUID_OUT)
                .withLayer()
                .start();
    }

    public static void animateBadgePulse(View badge) {
        if (badge == null) return;
        badge.animate().cancel();
        if (isReducedMotion(badge.getContext())) {
            badge.setScaleX(1f);
            badge.setScaleY(1f);
            return;
        }
        if (isLiquidGlassMotionActive(badge.getContext())) {
            badge.setScaleX(1.10f);
            badge.setScaleY(0.90f);
            badge.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(480L)
                    .setInterpolator(LIQUID_DROPLET)
                    .withLayer()
                    .start();
            playGlassSheen(badge, true);
            return;
        }
        badge.setScaleX(0.94f);
        badge.setScaleY(0.94f);
        badge.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(230L)
                .setInterpolator(SPRING_RELEASE)
                .withLayer()
                .start();
    }

    /** Sapuan kilau spekular ringan pada ViewOverlay; selalu membatalkan animasi lama tanpa leak. */
    public static void playGlassSheen(View target, boolean subtle) {
        if (target == null || !target.isAttachedToWindow()
                || target.getWidth() <= 0 || target.getHeight() <= 0
                || !isLiquidGlassMotionActive(target.getContext())) {
            return;
        }
        clearGlassSheen(target);

        float d = Math.max(1f, target.getResources().getDisplayMetrics().density);
        float radiusPx = resolveSheenCornerRadius(target, d);
        GlassSheenDrawable sheen = new GlassSheenDrawable(d, radiusPx, subtle);
        sheen.setBounds(0, 0, target.getWidth(), target.getHeight());
        target.getOverlay().add(sheen);

        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(subtle ? 580L : 680L);
        anim.setInterpolator(LIQUID_SHEEN);
        anim.addUpdateListener(va -> {
            if (!target.isAttachedToWindow()) {
                va.cancel();
                return;
            }
            sheen.setProgress((Float) va.getAnimatedValue());
        });
        AnimatorListenerAdapter cleanup = new AnimatorListenerAdapter() {
            private boolean cleaned = false;

            private void detach() {
                if (cleaned) return;
                cleaned = true;
                target.getOverlay().remove(sheen);
                if (target.getTag(R.id.tag_lg_sheen_drawable) == sheen) {
                    target.setTag(R.id.tag_lg_sheen_drawable, null);
                }
                if (target.getTag(R.id.tag_lg_sheen_animator) == anim) {
                    target.setTag(R.id.tag_lg_sheen_animator, null);
                }
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                detach();
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                detach();
            }
        };
        anim.addListener(cleanup);
        target.setTag(R.id.tag_lg_sheen_drawable, sheen);
        target.setTag(R.id.tag_lg_sheen_animator, anim);
        anim.start();
    }

    private static void clearGlassSheen(View target) {
        if (target == null) return;
        Object oldAnim = target.getTag(R.id.tag_lg_sheen_animator);
        target.setTag(R.id.tag_lg_sheen_animator, null);
        if (oldAnim instanceof ValueAnimator) {
            ((ValueAnimator) oldAnim).cancel();
        }
        Object oldDrawable = target.getTag(R.id.tag_lg_sheen_drawable);
        target.setTag(R.id.tag_lg_sheen_drawable, null);
        if (oldDrawable instanceof Drawable) {
            target.getOverlay().remove((Drawable) oldDrawable);
        }
    }

    private static float resolveSheenCornerRadius(View target, float density) {
        float maxR = Math.min(target.getWidth(), target.getHeight()) * 0.5f;
        if (target instanceof MaterialCardView) {
            return Math.min(maxR, ((MaterialCardView) target).getRadius());
        }
        if (target instanceof MaterialButton) {
            int cr = ((MaterialButton) target).getCornerRadius();
            if (cr > 0) return Math.min(maxR, cr);
        }
        return Math.min(maxR, 16f * density);
    }

    /** Morph tetesan cair pada kapsul aktif Bottom Dock & Mode Switcher khusus LiquidGlass. */
    public static void animateLiquidDropletMorph(View pill, int direction) {
        if (pill == null || !isLiquidGlassMotionActive(pill.getContext())) return;
        pill.animate().cancel();
        float d = pill.getResources().getDisplayMetrics().density;
        float dir = direction == 0 ? 0f : (direction > 0 ? 1f : -1f);
        pill.setScaleX(1.16f);
        pill.setScaleY(0.84f);
        pill.setTranslationX(-dir * 8f * d);
        pill.setAlpha(0.88f);
        pill.animate()
                .scaleX(1f)
                .scaleY(1f)
                .translationX(0f)
                .alpha(1f)
                .setDuration(520L)
                .setInterpolator(LIQUID_DROPLET)
                .withLayer()
                .start();
        playGlassSheen(pill, false);
    }

    /** Kemunculan kaca elastis untuk panel Dialog khusus LiquidGlass. */
    public static void animateLiquidDialogEnter(View panel) {
        if (panel == null || !isLiquidGlassMotionActive(panel.getContext())) return;
        panel.animate().cancel();
        final float shiftPx = 18f * panel.getResources().getDisplayMetrics().density;
        Runnable start = () -> {
            if (!panel.isAttachedToWindow() || !isLiquidGlassMotionActive(panel.getContext())) {
                panel.setAlpha(1f);
                panel.setScaleX(1f);
                panel.setScaleY(1f);
                panel.setTranslationY(0f);
                return;
            }
            panel.setPivotX(panel.getWidth() * 0.5f);
            panel.setPivotY(panel.getHeight() * 0.5f);
            panel.setAlpha(0f);
            panel.setScaleX(0.91f);
            panel.setScaleY(0.88f);
            panel.setTranslationY(shiftPx);
            panel.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .translationY(0f)
                    .setDuration(500L)
                    .setInterpolator(LIQUID_SPRING)
                    .withLayer()
                    .start();
            playGlassSheen(panel, true);
        };
        if (panel.getWidth() > 0 && panel.getHeight() > 0) {
            start.run();
        } else {
            panel.setAlpha(0f);
            panel.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
                @Override
                public boolean onPreDraw() {
                    if (panel.getViewTreeObserver().isAlive()) {
                        panel.getViewTreeObserver().removeOnPreDrawListener(this);
                    }
                    start.run();
                    return true;
                }
            });
        }
    }

    private static void handleLiquidGlassTouchEvent(View view, int action) {
        if (action == MotionEvent.ACTION_DOWN) {
            view.animate().cancel();
            view.animate()
                    .scaleX(0.975f)
                    .scaleY(0.955f)
                    .setDuration(170L)
                    .setInterpolator(LIQUID_PRESS_OUT)
                    .withLayer()
                    .start();
            playGlassSheen(view, true);
        } else if (action == MotionEvent.ACTION_UP) {
            view.animate().cancel();
            view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(500L)
                    .setInterpolator(LIQUID_SPRING)
                    .withLayer()
                    .start();
            playGlassSheen(view, false);
        } else if (action == MotionEvent.ACTION_CANCEL) {
            view.animate().cancel();
            view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(420L)
                    .setInterpolator(LIQUID_SPRING)
                    .withLayer()
                    .start();
        }
    }

    /** Pasang efek tekan lensa kaca yang aktif dinamis hanya ketika LiquidGlass + motion menyala. */
    @SuppressLint("ClickableViewAccessibility")
    public static void attachLiquidGlassTouch(View v) {
        if (v == null || PlayerKeys.isTv()) return;
        v.setOnTouchListener((view, event) -> {
            if (!isLiquidGlassMotionActive(view.getContext())) {
                if (view.getScaleX() != 1f || view.getScaleY() != 1f) {
                    view.animate().cancel();
                    view.setScaleX(1f);
                    view.setScaleY(1f);
                }
                return false;
            }
            handleLiquidGlassTouchEvent(view, event.getActionMasked());
            return false;
        });
    }

    @SuppressLint("ClickableViewAccessibility")
    public static void attachPressScale(View v) {
        if (v == null || PlayerKeys.isTv()) return;
        v.setOnTouchListener((view, event) -> {
            if (isReducedMotion(view.getContext())) {
                if (view.getScaleX() != 1f || view.getScaleY() != 1f) {
                    view.animate().cancel();
                    view.setScaleX(1f);
                    view.setScaleY(1f);
                }
                return false;
            }
            int action = event.getActionMasked();
            if (isLiquidGlassMotionActive(view.getContext())) {
                handleLiquidGlassTouchEvent(view, action);
                return false;
            }
            if (action == MotionEvent.ACTION_DOWN) {
                view.animate().cancel();
                view.animate()
                        .scaleX(0.96f)
                        .scaleY(0.96f)
                        .setDuration(100L)
                        .setInterpolator(FLUID_OUT)
                        .withLayer()
                        .start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                view.animate().cancel();
                view.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(230L)
                        .setInterpolator(SPRING_RELEASE)
                        .withLayer()
                        .start();
            }
            return false;
        });
    }

    private static void resetRevealState(View view) {
        view.setAlpha(1f);
        view.setTranslationY(0f);
        view.setScaleX(1f);
        view.setScaleY(1f);
    }

    public static void runStaggeredReveal(Context context, View... views) {
        if (views == null || views.length == 0) return;
        boolean reduced = isReducedMotion(context);
        boolean lgMotion = !reduced && isLiquidGlassMotionActive(context);
        float density = context != null ? context.getResources().getDisplayMetrics().density : 1f;
        float shiftPx = (lgMotion ? 10f : 8f) * density;
        int index = 0;
        boolean sheenedPrimaryButton = false;
        for (View view : views) {
            if (view == null || view.getVisibility() != View.VISIBLE) continue;
            view.animate().setListener(null).cancel();
            if (reduced) {
                resetRevealState(view);
                continue;
            }
            final int itemIndex = index++;
            final boolean playSheen = lgMotion && !sheenedPrimaryButton && view instanceof Button;
            if (playSheen) {
                sheenedPrimaryButton = true;
            }
            Runnable startReveal = () -> {
                // Pastikan view sudah terpasang dan terlihat agar tidak pernah macet di alpha/offset parsial
                if (!view.isAttachedToWindow() || view.getVisibility() != View.VISIBLE) {
                    resetRevealState(view);
                    return;
                }
                view.animate().setListener(null).cancel();
                Runnable finishReset = () -> resetRevealState(view);
                AnimatorListenerAdapter guardListener = new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationCancel(Animator animation) {
                        view.animate().setListener(null);
                        finishReset.run();
                    }

                    @Override
                    public void onAnimationEnd(Animator animation) {
                        view.animate().setListener(null);
                        finishReset.run();
                    }
                };
                if (lgMotion) {
                    view.setAlpha(0f);
                    view.setTranslationY(shiftPx);
                    view.setScaleX(0.96f);
                    view.setScaleY(0.94f);
                    long delayMs = itemIndex * 45L;
                    view.animate()
                            .alpha(1f)
                            .translationY(0f)
                            .scaleX(1f)
                            .scaleY(1f)
                            .setStartDelay(delayMs)
                            .setDuration(480L)
                            .setInterpolator(LIQUID_SPRING)
                            .setListener(guardListener)
                            .withEndAction(finishReset)
                            .start();
                    if (playSheen) {
                        view.postDelayed(() -> playGlassSheen(view, true), delayMs + 220L);
                    }
                } else {
                    view.setAlpha(0f);
                    view.setTranslationY(shiftPx);
                    view.animate()
                            .alpha(1f)
                            .translationY(0f)
                            .setStartDelay(itemIndex * 30L)
                            .setDuration(280L)
                            .setInterpolator(FLUID_OUT)
                            .setListener(guardListener)
                            .withEndAction(finishReset)
                            .start();
                }
            };
            if (view.isLaidOut() && view.isAttachedToWindow()) {
                startReveal.run();
            } else {
                view.post(startReveal);
            }
        }
    }

    public static void applyPlayerEnter(Activity activity) {
        if (activity == null) return;
        boolean reduced = isReducedMotion(activity);
        int enterAnim = reduced ? 0 : R.anim.player_enter;
        int exitAnim = reduced ? 0 : R.anim.player_hold_exit;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, enterAnim, exitAnim);
        } else {
            applyPendingTransitionLegacy(activity, enterAnim, exitAnim);
        }
    }

    public static void applyPlayerExit(Activity activity) {
        if (activity == null) return;
        boolean reduced = isReducedMotion(activity);
        int enterAnim = reduced ? 0 : R.anim.player_return_enter;
        int exitAnim = reduced ? 0 : R.anim.player_exit;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, enterAnim, exitAnim);
        } else {
            applyPendingTransitionLegacy(activity, enterAnim, exitAnim);
        }
    }

    @SuppressWarnings("deprecation")
    private static void applyPendingTransitionLegacy(Activity activity, int enterAnim, int exitAnim) {
        activity.overridePendingTransition(enterAnim, exitAnim);
    }

    /** Drawable sapuan cahaya spekular tanpa bitmap & bebas alokasi per-frame. */
    private static final class GlassSheenDrawable extends Drawable {
        private final float density;
        private final float radiusPx;
        private final boolean subtle;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF boundsF = new RectF();
        private final Matrix shaderMatrix = new Matrix();
        private LinearGradient gradient;
        private float bandWidth;
        private float progress = 0f;

        GlassSheenDrawable(float density, float radiusPx, boolean subtle) {
            this.density = density;
            this.radiusPx = radiusPx;
            this.subtle = subtle;
            paint.setStyle(Paint.Style.FILL);
        }

        void setProgress(float progress) {
            this.progress = Math.max(0f, Math.min(1f, progress));
            invalidateSelf();
        }

        @Override
        protected void onBoundsChange(Rect b) {
            super.onBoundsChange(b);
            boundsF.set(b);
            if (b.isEmpty()) {
                gradient = null;
                paint.setShader(null);
                return;
            }
            bandWidth = Math.max(b.width() * 0.52f, 44f * density);
            int peakCenter = subtle ? 0x33FFFFFF : 0x52FFFFFF;
            int peakEdge = subtle ? 0x14E0F7FF : 0x26E0F7FF;
            gradient = new LinearGradient(
                    0f, 0f, bandWidth, bandWidth * 0.34f,
                    new int[]{0x00FFFFFF, peakEdge, peakCenter, peakEdge, 0x00FFFFFF},
                    new float[]{0f, 0.28f, 0.5f, 0.72f, 1f},
                    Shader.TileMode.CLAMP
            );
            paint.setShader(gradient);
        }

        @Override
        public void draw(Canvas canvas) {
            if (gradient == null || boundsF.isEmpty()) return;
            float w = boundsF.width();
            float xShift = -bandWidth + (w + bandWidth * 1.85f) * progress;
            float envelope = (float) Math.sin(Math.PI * progress);
            paint.setAlpha(Math.round(255f * envelope));
            shaderMatrix.setTranslate(boundsF.left + xShift, boundsF.top);
            gradient.setLocalMatrix(shaderMatrix);
            canvas.drawRoundRect(boundsF, radiusPx, radiusPx, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
        }

        @Override
        @SuppressWarnings("deprecation")
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
