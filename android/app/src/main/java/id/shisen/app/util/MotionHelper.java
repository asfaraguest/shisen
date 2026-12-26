package id.shisen.app.util;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.transition.ChangeBounds;
import android.transition.ChangeImageTransform;
import android.transition.ChangeTransform;
import android.transition.Fade;
import android.transition.TransitionSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityOptionsCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.animation.PathInterpolatorCompat;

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

    private MotionHelper() {}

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
        TransitionSet shared = new TransitionSet();
        shared.setOrdering(TransitionSet.ORDERING_TOGETHER);
        shared.addTransition(new ChangeBounds());
        shared.addTransition(new ChangeTransform());
        shared.addTransition(new ChangeImageTransform());
        shared.setDuration(380L);
        shared.setInterpolator(FLUID_OUT);
        window.setSharedElementEnterTransition(shared);
        window.setSharedElementReturnTransition(shared.clone());

        Fade fade = new Fade();
        fade.setDuration(300L);
        fade.setInterpolator(FLUID_OUT);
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
            return;
        }
        float shiftPx = 11f * target.getResources().getDisplayMetrics().density;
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

    public static void runStaggeredReveal(Context context, View... views) {
        if (views == null || views.length == 0) return;
        boolean reduced = isReducedMotion(context);
        float density = context != null ? context.getResources().getDisplayMetrics().density : 1f;
        float shiftPx = 13f * density;
        int index = 0;
        for (View view : views) {
            if (view == null || view.getVisibility() != View.VISIBLE) continue;
            view.animate().cancel();
            if (reduced) {
                view.setAlpha(1f);
                view.setTranslationY(0f);
                continue;
            }
            view.setAlpha(0f);
            view.setTranslationY(shiftPx);
            view.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(index * 30L)
                    .setDuration(280L)
                    .setInterpolator(FLUID_OUT)
                    .withLayer()
                    .start();
            index++;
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
}
