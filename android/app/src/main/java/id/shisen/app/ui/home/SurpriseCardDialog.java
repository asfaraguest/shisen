package id.shisen.app.ui.home;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import id.shisen.app.R;
import id.shisen.app.data.model.Anime;
import id.shisen.app.ui.detail.DetailActivity;
import id.shisen.app.ui.player.PlayerKeys;
import id.shisen.app.util.AnimeThemeManager;
import id.shisen.app.util.HapticHelper;
import id.shisen.app.util.ImageLoader;
import id.shisen.app.util.SurpriseAnimePicker;
import id.shisen.app.util.TvFocusHelper;

/** Dialog interaktif Surprise Card dengan animasi cardistry 3D untuk rekomendasi anime acak. */
public class SurpriseCardDialog {

    private final Context context;
    private final List<Anime> fallbackPool;
    private final Set<String> recentKeys = new HashSet<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private Dialog dialog;
    private FrameLayout flHeroCard;
    private ImageView ivBackFace;
    private View cardFrontFace;
    private ImageView ivPoster;
    private View viewShimmer;
    private TextView tvMeta;
    private TextView tvTitle;
    private TextView tvGenres;
    private TextView tvStatus;
    private LinearLayout layoutActions;
    private Button btnDrawAgain;
    private Button btnDetail;
    private Button btnWatch;
    private final ImageView[] deckCards = new ImageView[4];

    private AnimatorSet activeAnimatorSet;
    private Anime currentAnime;
    private boolean isAnimating = false;
    private boolean isDismissed = false;
    private int drawSeq = 0;
    private float stageScale = 1.0f;

    public SurpriseCardDialog(Context context, @Nullable List<Anime> fallbackPool) {
        this.context = context;
        this.fallbackPool = fallbackPool != null ? new ArrayList<>(fallbackPool) : new ArrayList<>();
    }

    public void show() {
        View root = LayoutInflater.from(context).inflate(R.layout.dialog_surprise_card, null);
        dialog = new Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(root);
        dialog.setCancelable(true);

        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawableResource(android.R.color.transparent);
            win.setDimAmount(0.78f);
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }

        bindViews(root);
        dialog.setOnDismissListener(d -> {
            isDismissed = true;
            cancelAnimations();
            mainHandler.removeCallbacksAndMessages(null);
        });
        dialog.show();
        ViewCompat.requestApplyInsets(root);
        startDraw();
    }

    private void bindViews(View root) {
        ImageButton btnClose = root.findViewById(R.id.btn_surprise_close);
        flHeroCard = root.findViewById(R.id.fl_hero_card);
        ivBackFace = root.findViewById(R.id.iv_card_back_face);
        cardFrontFace = root.findViewById(R.id.card_front_face);
        ivPoster = root.findViewById(R.id.iv_surprise_poster);
        viewShimmer = root.findViewById(R.id.view_card_shimmer);
        tvMeta = root.findViewById(R.id.tv_surprise_meta);
        tvTitle = root.findViewById(R.id.tv_surprise_title);
        tvGenres = root.findViewById(R.id.tv_surprise_genres);
        tvStatus = root.findViewById(R.id.tv_surprise_status);
        layoutActions = root.findViewById(R.id.layout_surprise_actions);
        btnDrawAgain = root.findViewById(R.id.btn_surprise_draw_again);
        btnDetail = root.findViewById(R.id.btn_surprise_detail);
        btnWatch = root.findViewById(R.id.btn_surprise_watch);

        deckCards[0] = root.findViewById(R.id.iv_deck_card_1);
        deckCards[1] = root.findViewById(R.id.iv_deck_card_2);
        deckCards[2] = root.findViewById(R.id.iv_deck_card_3);
        deckCards[3] = root.findViewById(R.id.iv_deck_card_4);

        float density = context.getResources().getDisplayMetrics().density;
        android.util.DisplayMetrics dm = context.getResources().getDisplayMetrics();
        boolean isTv = PlayerKeys.isTv();
        int basePad = Math.round((isTv ? 24f : 16f) * density);
        root.setPadding(basePad, basePad, basePad, basePad);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, wi) -> {
            Insets safe = wi.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(basePad + safe.left, basePad + safe.top, basePad + safe.right, basePad + safe.bottom);
            return wi;
        });

        // Skalakan panggung kartu secara proporsional pada layar pendek (mis. ponsel landscape 360dp)
        float availHDp = dm.heightPixels / density;
        float availWDp = dm.widthPixels / density;
        float vScale = (availHDp - 156f) / 340f;
        float hScale = (availWDp - 40f) / 280f;
        stageScale = Math.max(0.50f, Math.min(1.0f, Math.min(vScale, hScale)));

        View flStage = root.findViewById(R.id.fl_surprise_stage);
        View viewGlowScale = root.findViewById(R.id.view_surprise_glow);
        View viewScrimScale = root.findViewById(R.id.view_surprise_scrim);
        if (stageScale < 0.99f) {
            int scaledStageH = Math.round(340f * stageScale * density);
            int scaledCardW = Math.round(220f * stageScale * density);
            int scaledCardH = Math.round(308f * stageScale * density);
            if (flStage != null && flStage.getLayoutParams() != null) {
                flStage.getLayoutParams().height = scaledStageH;
            }
            if (viewGlowScale != null && viewGlowScale.getLayoutParams() != null) {
                viewGlowScale.getLayoutParams().width = Math.round(280f * stageScale * density);
                viewGlowScale.getLayoutParams().height = scaledStageH;
            }
            if (flHeroCard != null && flHeroCard.getLayoutParams() != null) {
                flHeroCard.getLayoutParams().width = scaledCardW;
                flHeroCard.getLayoutParams().height = scaledCardH;
            }
            for (ImageView dc : deckCards) {
                if (dc != null && dc.getLayoutParams() != null) {
                    dc.getLayoutParams().width = scaledCardW;
                    dc.getLayoutParams().height = scaledCardH;
                }
            }
            if (viewScrimScale != null && viewScrimScale.getLayoutParams() != null) {
                viewScrimScale.getLayoutParams().height = Math.round(156f * stageScale * density);
            }
            if (stageScale < 0.72f) {
                if (tvTitle != null) tvTitle.setTextSize(13f);
                if (tvMeta != null) tvMeta.setTextSize(10f);
                if (tvGenres != null) tvGenres.setTextSize(9.5f);
            }
        }
        if (layoutActions != null && layoutActions.getLayoutParams() != null) {
            int maxActionW = Math.round(420f * density);
            int usableW = dm.widthPixels - (basePad * 2);
            if (usableW > maxActionW) {
                layoutActions.getLayoutParams().width = maxActionW;
            }
        }

        if (flHeroCard != null) {
            flHeroCard.setCameraDistance(8000f * density);
        }

        int accent = AnimeThemeManager.getPrimaryAccentColor(context);
        int secondary = AnimeThemeManager.getSecondaryAccentColor(context);
        int surface = AnimeThemeManager.getSurfaceColor(context);
        int border = AnimeThemeManager.getBorderColor(context);
        int voidColor = AnimeThemeManager.getVoidColor(context);
        boolean glossy = AnimeThemeManager.isAeroTheme(context) || AnimeThemeManager.isLiquidGlassTheme(context);

        if (btnClose != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnClose, AnimeThemeManager.createFrostedIconButtonDrawable(context));
            btnClose.setImageTintList(ColorStateList.valueOf(0xFFF1F5F9));
        }

        TextView tvHeader = root.findViewById(R.id.tv_surprise_header);
        if (tvHeader != null) tvHeader.setTextColor(accent);
        if (tvMeta != null) tvMeta.setTextColor(accent);
        if (tvStatus != null) {
            tvStatus.setTextColor(AnimeThemeManager.blendArgb(0xFFF1F5F9, accent, 0.25f));
        }

        View viewGlow = root.findViewById(R.id.view_surprise_glow);
        if (viewGlow != null) {
            GradientDrawable glow = new GradientDrawable();
            glow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
            glow.setGradientRadius(165f * density * stageScale);
            glow.setColors(new int[]{AnimeThemeManager.withAlpha(accent, 0x3A), 0x00000000});
            viewGlow.setBackground(glow);
        }

        View viewScrim = root.findViewById(R.id.view_surprise_scrim);
        if (viewScrim != null) {
            viewScrim.setBackground(new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x00000000, AnimeThemeManager.withAlpha(voidColor, 0x99), AnimeThemeManager.withAlpha(voidColor, 0xF2)}
            ));
        }

        if (viewShimmer != null) {
            int shimmerMid = AnimeThemeManager.withAlpha(AnimeThemeManager.blendArgb(0xFFFFFFFF, accent, 0.35f), 0x4C);
            viewShimmer.setBackground(new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{0x00FFFFFF, shimmerMid, 0x00FFFFFF}
            ));
        }

        float cardRadiusPx = AnimeThemeManager.getThemeCornerRadiusDp(context, 16f) * density;
        float backRadiusPx = AnimeThemeManager.getThemeCornerRadiusDp(context, 14f) * density;
        if (cardFrontFace instanceof androidx.cardview.widget.CardView) {
            androidx.cardview.widget.CardView cv = (androidx.cardview.widget.CardView) cardFrontFace;
            cv.setCardBackgroundColor(surface);
            cv.setRadius(cardRadiusPx);
        }

        ImageView ivFrontFrame = root.findViewById(R.id.iv_card_front_frame);
        if (ivFrontFrame != null) {
            ivFrontFrame.setImageDrawable(new ThemedCardDrawable(
                    false, density, cardRadiusPx, accent, secondary, surface, border, voidColor, glossy));
        }
        if (ivBackFace != null) {
            ivBackFace.setImageDrawable(new ThemedCardDrawable(
                    true, density, backRadiusPx, accent, secondary, surface, border, voidColor, glossy));
        }
        for (ImageView deckCard : deckCards) {
            if (deckCard != null) {
                deckCard.setImageDrawable(new ThemedCardDrawable(
                        true, density, backRadiusPx, accent, secondary, surface, border, voidColor, glossy));
            }
        }

        applyThemedButton(btnWatch, true, true, density);
        applyThemedButton(btnDetail, false, true, density);
        applyThemedButton(btnDrawAgain, false, false, density);

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                dialog.dismiss();
            });
        }
        if (btnDrawAgain != null) {
            btnDrawAgain.setOnClickListener(v -> {
                if (isAnimating) return;
                HapticHelper.performClick(v);
                startDraw();
            });
        }
        if (btnDetail != null) {
            btnDetail.setOnClickListener(v -> openSelectedAnime(false));
        }
        if (btnWatch != null) {
            btnWatch.setOnClickListener(v -> openSelectedAnime(true));
        }
        if (cardFrontFace != null) {
            cardFrontFace.setOnClickListener(v -> {
                if (!isAnimating && currentAnime != null) openSelectedAnime(false);
            });
        }
        if (PlayerKeys.isTv()) {
            TvFocusHelper.attachFocusScale(btnWatch, 1.08f);
            TvFocusHelper.attachFocusScale(btnDetail, 1.08f);
            TvFocusHelper.attachFocusScale(btnDrawAgain, 1.08f);
            TvFocusHelper.attachFocusScale(btnClose, 1.12f);
        }
    }

    private void openSelectedAnime(boolean autoPlay) {
        if (currentAnime == null || isDismissed) return;
        HapticHelper.performClick(btnWatch != null ? btnWatch : flHeroCard);
        Intent intent = new Intent(context, DetailActivity.class);
        intent.putExtra("anime", currentAnime);
        if (autoPlay) {
            intent.putExtra("autoPlay", true);
        }
        context.startActivity(intent);
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        }
    }

    private void startDraw() {
        cancelAnimations();
        isAnimating = true;
        final int seq = ++drawSeq;
        final Anime[] pendingResult = new Anime[1];
        final boolean[] ready = new boolean[]{false, false}; // [0]=fetchDone, [1]=shuffleDone

        resetCardToBackFace();
        if (tvStatus != null) {
            tvStatus.setText(R.string.surprise_card_shuffling);
            tvStatus.setVisibility(View.VISIBLE);
        }
        if (layoutActions != null) {
            layoutActions.setAlpha(0f);
            layoutActions.setVisibility(View.INVISIBLE);
        }

        SurpriseAnimePicker.fetchRandomAsync(context, fallbackPool, recentKeys, anime -> mainHandler.post(() -> {
            if (isDismissed || seq != drawSeq) return;
            pendingResult[0] = anime;
            ready[0] = true;
            if (ready[1]) {
                finishReveal(pendingResult[0]);
            }
        }));

        playCardistryShuffle(() -> {
            if (isDismissed || seq != drawSeq) return;
            ready[1] = true;
            if (ready[0]) {
                finishReveal(pendingResult[0]);
            }
        });
    }

    private void resetCardToBackFace() {
        if (flHeroCard != null) {
            flHeroCard.setRotationY(0f);
            flHeroCard.setScaleX(1f);
            flHeroCard.setScaleY(1f);
            flHeroCard.setTranslationY(0f);
            flHeroCard.setAlpha(1f);
        }
        if (ivBackFace != null) ivBackFace.setVisibility(View.VISIBLE);
        if (cardFrontFace != null) cardFrontFace.setVisibility(View.GONE);
        if (viewShimmer != null) viewShimmer.setVisibility(View.INVISIBLE);
    }

    /** Koreografi cardistry: deck entry -> arc fan spread -> center packet weave. */
    private void playCardistryShuffle(Runnable onShuffleComplete) {
        float dp = context.getResources().getDisplayMetrics().density * stageScale;
        float[] fanX = {-92f * dp, -40f * dp, 40f * dp, 92f * dp};
        float[] fanY = {16f * dp, 4f * dp, 4f * dp, 16f * dp};
        float[] fanRot = {-22f, -10f, 10f, 22f};

        setHardwareLayer(true);

        // Stage 1: Deck drop-in
        AnimatorSet dropSet = new AnimatorSet();
        if (flHeroCard != null) {
            flHeroCard.setTranslationY(-36f * dp);
            flHeroCard.setScaleX(0.86f);
            flHeroCard.setScaleY(0.86f);
            flHeroCard.setAlpha(0f);
            dropSet.playTogether(
                    ObjectAnimator.ofFloat(flHeroCard, View.TRANSLATION_Y, -36f * dp, 0f),
                    ObjectAnimator.ofFloat(flHeroCard, View.SCALE_X, 0.86f, 1f),
                    ObjectAnimator.ofFloat(flHeroCard, View.SCALE_Y, 0.86f, 1f),
                    ObjectAnimator.ofFloat(flHeroCard, View.ALPHA, 0f, 1f)
            );
            dropSet.setDuration(240);
            dropSet.setInterpolator(new DecelerateInterpolator());
        }

        // Stage 2: Fan spread
        AnimatorSet fanSet = new AnimatorSet();
        List<Animator> fanAnims = new ArrayList<>();
        for (int i = 0; i < deckCards.length; i++) {
            ImageView c = deckCards[i];
            if (c == null) continue;
            c.setVisibility(View.VISIBLE);
            c.setAlpha(0.95f);
            c.setTranslationX(0f);
            c.setTranslationY(0f);
            c.setRotation(0f);
            c.setScaleX(0.92f);
            c.setScaleY(0.92f);
            fanAnims.add(ObjectAnimator.ofFloat(c, View.TRANSLATION_X, 0f, fanX[i]));
            fanAnims.add(ObjectAnimator.ofFloat(c, View.TRANSLATION_Y, 0f, fanY[i]));
            fanAnims.add(ObjectAnimator.ofFloat(c, View.ROTATION, 0f, fanRot[i]));
        }
        fanSet.playTogether(fanAnims);
        fanSet.setDuration(300);
        fanSet.setInterpolator(new OvershootInterpolator(1.1f));

        // Stage 3: Center packet weave & converge
        AnimatorSet weaveSet = new AnimatorSet();
        List<Animator> weaveAnims = new ArrayList<>();
        for (int i = 0; i < deckCards.length; i++) {
            ImageView c = deckCards[i];
            if (c == null) continue;
            weaveAnims.add(ObjectAnimator.ofFloat(c, View.TRANSLATION_X, fanX[i], 0f));
            weaveAnims.add(ObjectAnimator.ofFloat(c, View.TRANSLATION_Y, fanY[i], 0f));
            weaveAnims.add(ObjectAnimator.ofFloat(c, View.ROTATION, fanRot[i], 0f));
            weaveAnims.add(ObjectAnimator.ofFloat(c, View.ALPHA, 0.95f, 0f));
        }
        if (flHeroCard != null) {
            weaveAnims.add(ObjectAnimator.ofFloat(flHeroCard, View.SCALE_X, 1f, 1.05f, 1f));
            weaveAnims.add(ObjectAnimator.ofFloat(flHeroCard, View.SCALE_Y, 1f, 1.05f, 1f));
        }
        weaveSet.playTogether(weaveAnims);
        weaveSet.setDuration(320);
        weaveSet.setInterpolator(new AccelerateInterpolator(1.1f));

        activeAnimatorSet = new AnimatorSet();
        activeAnimatorSet.playSequentially(dropSet, fanSet, weaveSet);
        activeAnimatorSet.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                for (ImageView c : deckCards) {
                    if (c != null) c.setVisibility(View.INVISIBLE);
                }
                if (!isDismissed && onShuffleComplete != null) {
                    onShuffleComplete.run();
                }
            }
        });
        activeAnimatorSet.start();
    }

    private void finishReveal(@Nullable Anime anime) {
        if (isDismissed) return;
        if (anime == null) {
            setHardwareLayer(false);
            isAnimating = false;
            if (tvStatus != null) tvStatus.setText(R.string.surprise_card_empty);
            Toast.makeText(context, R.string.surprise_card_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        currentAnime = anime;
        bindAnimeFrontFace(anime);
        play3DFlipAndShimmer();
    }

    private void bindAnimeFrontFace(Anime anime) {
        if (ivPoster != null) {
            String img = (anime.poster != null && !anime.poster.isEmpty() && !"null".equalsIgnoreCase(anime.poster))
                    ? anime.poster : anime.banner;
            ImageLoader.load(img, ivPoster, 440, 616);
        }
        if (tvTitle != null) {
            tvTitle.setText(anime.getDisplayTitle());
        }
        if (tvMeta != null) {
            StringBuilder meta = new StringBuilder();
            meta.append(anime.format != null && !anime.format.isEmpty() ? anime.format : "TV");
            if (anime.year > 0) meta.append(" · ").append(anime.year);
            if (anime.score > 0) meta.append(String.format(Locale.US, " · ★ %.1f", anime.score));
            tvMeta.setText(meta.toString());
        }
        if (tvGenres != null) {
            if (anime.genres != null && !anime.genres.isEmpty()) {
                int limit = Math.min(3, anime.genres.size());
                StringBuilder g = new StringBuilder();
                for (int i = 0; i < limit; i++) {
                    if (i > 0) g.append(" · ");
                    g.append(anime.genres.get(i));
                }
                tvGenres.setText(g.toString());
                tvGenres.setVisibility(View.VISIBLE);
            } else {
                tvGenres.setVisibility(View.GONE);
            }
        }
    }

    private void play3DFlipAndShimmer() {
        if (flHeroCard == null) {
            isAnimating = false;
            return;
        }
        ObjectAnimator flipOut = ObjectAnimator.ofFloat(flHeroCard, View.ROTATION_Y, 0f, 90f);
        flipOut.setDuration(210);
        flipOut.setInterpolator(new AccelerateInterpolator());
        flipOut.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (isDismissed) return;
                if (ivBackFace != null) ivBackFace.setVisibility(View.GONE);
                if (cardFrontFace != null) cardFrontFace.setVisibility(View.VISIBLE);
            }
        });

        ObjectAnimator flipIn = ObjectAnimator.ofFloat(flHeroCard, View.ROTATION_Y, -90f, 0f);
        flipIn.setDuration(260);
        flipIn.setInterpolator(new DecelerateInterpolator());

        AnimatorSet flipSet = new AnimatorSet();
        flipSet.playSequentially(flipOut, flipIn);
        flipSet.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                setHardwareLayer(false);
                isAnimating = false;
                if (isDismissed) return;
                HapticHelper.performClick(flHeroCard);
                if (tvStatus != null) tvStatus.setVisibility(View.GONE);
                if (layoutActions != null) {
                    layoutActions.setVisibility(View.VISIBLE);
                    layoutActions.animate().alpha(1f).setDuration(200).start();
                }
                if (PlayerKeys.isTv() && btnWatch != null) {
                    btnWatch.post(btnWatch::requestFocus);
                }
                runShimmerSweep();
            }
        });
        activeAnimatorSet = flipSet;
        flipSet.start();
    }

    private void runShimmerSweep() {
        if (viewShimmer == null || cardFrontFace == null || isDismissed) return;
        int cardW = cardFrontFace.getWidth();
        if (cardW <= 0) cardW = (int) (220 * context.getResources().getDisplayMetrics().density);
        viewShimmer.setVisibility(View.VISIBLE);
        viewShimmer.setTranslationX(-cardW * 0.6f);
        viewShimmer.animate()
                .translationX(cardW * 1.2f)
                .setDuration(420)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> {
                    if (viewShimmer != null) viewShimmer.setVisibility(View.INVISIBLE);
                })
                .start();
    }

    private void setHardwareLayer(boolean enabled) {
        int layerType = enabled ? View.LAYER_TYPE_HARDWARE : View.LAYER_TYPE_NONE;
        if (flHeroCard != null) flHeroCard.setLayerType(layerType, null);
        for (ImageView c : deckCards) {
            if (c != null) c.setLayerType(layerType, null);
        }
    }

    private void cancelAnimations() {
        if (activeAnimatorSet != null) {
            activeAnimatorSet.cancel();
            activeAnimatorSet = null;
        }
        setHardwareLayer(false);
    }

    private void applyThemedButton(Button btn, boolean isPrimary, boolean isActive, float density) {
        if (btn == null) return;
        btn.setBackgroundTintList(null);
        btn.setStateListAnimator(null);
        if (btn instanceof com.google.android.material.button.MaterialButton) {
            com.google.android.material.button.MaterialButton mb =
                    (com.google.android.material.button.MaterialButton) btn;
            mb.setStrokeWidth(0);
            mb.setCornerRadius(Math.round(AnimeThemeManager.getThemeCornerRadiusDp(context, 20f) * density));
        }
        AnimeThemeManager.applyBackgroundPreservingPadding(
                btn, AnimeThemeManager.createFrostedGlassButtonDrawable(context, isPrimary, isActive));
        if (isPrimary) {
            btn.setTextColor(AnimeThemeManager.getPrimaryButtonTextColor(context));
        } else {
            btn.setTextColor(0xFFF1F5F9);
        }
    }

    /** Drawable prosedural untuk bagian belakang & bingkai depan kartu agar mengikuti seluruh tema aktif. */
    private static final class ThemedCardDrawable extends Drawable {
        private final boolean isBack;
        private final float d;
        private final float radius;
        private final int accent;
        private final int secondary;
        private final int surface;
        private final int border;
        private final int voidColor;
        private final boolean glossy;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path path = new Path();

        ThemedCardDrawable(boolean isBack, float density, float radius, int accent,
                           int secondary, int surface, int border, int voidColor, boolean glossy) {
            this.isBack = isBack;
            this.d = density;
            this.radius = radius;
            this.accent = accent;
            this.secondary = secondary;
            this.surface = surface;
            this.border = border;
            this.voidColor = voidColor;
            this.glossy = glossy;
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            float w = b.width();
            float h = b.height();
            float cx = b.centerX();
            float cy = b.centerY();

            if (isBack) {
                rect.set(b);
                int topBg = AnimeThemeManager.blendArgb(voidColor, surface, 0.8f) | 0xFF000000;
                int botBg = voidColor | 0xFF000000;
                fillPaint.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom,
                        topBg, botBg, Shader.TileMode.CLAMP));
                canvas.drawRoundRect(rect, radius, radius, fillPaint);

                fillPaint.setShader(new RadialGradient(cx, cy, Math.max(w, h) * 0.45f,
                        AnimeThemeManager.withAlpha(accent, 0x38), 0x00000000, Shader.TileMode.CLAMP));
                canvas.drawRoundRect(rect, radius, radius, fillPaint);
                fillPaint.setShader(null);

                // Kisi berlian halus
                strokePaint.setStrokeWidth(1f * d);
                strokePaint.setColor(AnimeThemeManager.withAlpha(accent, 0x28));
                drawDiamond(canvas, cx, cy, w * 0.40f, h * 0.42f);
                drawDiamond(canvas, cx, cy, w * 0.30f, h * 0.34f);

                // Bingkai luar & dalam
                rect.set(b.left + 8f * d, b.top + 8f * d, b.right - 8f * d, b.bottom - 8f * d);
                strokePaint.setStrokeWidth(1.6f * d);
                strokePaint.setColor(AnimeThemeManager.withAlpha(secondary, 0xAA));
                float rOuter = Math.max(0f, radius - 4f * d);
                canvas.drawRoundRect(rect, rOuter, rOuter, strokePaint);

                rect.set(b.left + 14f * d, b.top + 14f * d, b.right - 14f * d, b.bottom - 14f * d);
                strokePaint.setStrokeWidth(0.9f * d);
                strokePaint.setColor(AnimeThemeManager.withAlpha(border, 0xAA));
                float rInner = Math.max(0f, rOuter - 3f * d);
                canvas.drawRoundRect(rect, rInner, rInner, strokePaint);

                drawCornerBrackets(canvas, b.left + 14f * d, b.top + 14f * d,
                        b.right - 14f * d, b.bottom - 14f * d, 22f * d, 2.4f * d);

                // Astrolab & emblem bintang 4-sudut pusat
                strokePaint.setStrokeWidth(1.4f * d);
                strokePaint.setColor(AnimeThemeManager.withAlpha(accent, 0x99));
                canvas.drawCircle(cx, cy, w * 0.24f, strokePaint);
                strokePaint.setStrokeWidth(0.9f * d);
                strokePaint.setColor(0x66F8FAFC);
                canvas.drawCircle(cx, cy, w * 0.18f, strokePaint);

                strokePaint.setStrokeWidth(1.3f * d);
                strokePaint.setColor(AnimeThemeManager.withAlpha(accent, 0x80));
                canvas.drawLine(cx, cy - h * 0.26f, cx, cy - w * 0.14f, strokePaint);
                canvas.drawLine(cx, cy + w * 0.14f, cx, cy + h * 0.26f, strokePaint);
                canvas.drawLine(cx - w * 0.28f, cy, cx - w * 0.14f, cy, strokePaint);
                canvas.drawLine(cx + w * 0.14f, cy, cx + w * 0.28f, cy, strokePaint);

                drawFourPointStar(canvas, cx, cy, w * 0.16f, AnimeThemeManager.withAlpha(secondary, 0xE6));
                drawFourPointStar(canvas, cx, cy, w * 0.08f, botBg);
                fillPaint.setColor(0xFFFFFFFF);
                canvas.drawCircle(cx, cy, 3.6f * d, fillPaint);

                drawFourPointStar(canvas, cx, b.top + 44f * d, 9f * d, AnimeThemeManager.withAlpha(secondary, 0xCC));
                drawFourPointStar(canvas, cx, b.bottom - 44f * d, 9f * d, AnimeThemeManager.withAlpha(secondary, 0xCC));
            } else {
                // Bingkai kartu depan
                rect.set(b.left + 2f * d, b.top + 2f * d, b.right - 2f * d, b.bottom - 2f * d);
                strokePaint.setStrokeWidth(2.0f * d);
                strokePaint.setColor(AnimeThemeManager.withAlpha(secondary, 0xCC));
                canvas.drawRoundRect(rect, radius, radius, strokePaint);

                rect.set(b.left + 6f * d, b.top + 6f * d, b.right - 6f * d, b.bottom - 6f * d);
                strokePaint.setStrokeWidth(0.9f * d);
                strokePaint.setColor(AnimeThemeManager.withAlpha(border, 0x99));
                float rInner = Math.max(0f, radius - 3f * d);
                canvas.drawRoundRect(rect, rInner, rInner, strokePaint);

                drawCornerBrackets(canvas, b.left + 6f * d, b.top + 6f * d,
                        b.right - 6f * d, b.bottom - 6f * d, 20f * d, 2.8f * d);
            }

            if (glossy) {
                rect.set(b.left, b.top, b.right, b.top + h * 0.45f);
                fillPaint.setShader(new LinearGradient(b.left, b.top, b.left, rect.bottom,
                        0x24FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
                canvas.drawRoundRect(rect, radius, radius, fillPaint);
                fillPaint.setShader(null);
            }
        }

        private void drawDiamond(Canvas canvas, float cx, float cy, float rx, float ry) {
            path.reset();
            path.moveTo(cx, cy - ry);
            path.lineTo(cx + rx, cy);
            path.lineTo(cx, cy + ry);
            path.lineTo(cx - rx, cy);
            path.close();
            canvas.drawPath(path, strokePaint);
        }

        private void drawCornerBrackets(Canvas canvas, float l, float t, float r, float b, float len, float strokePx) {
            strokePaint.setStrokeWidth(strokePx);
            strokePaint.setColor(accent);
            path.reset();
            path.moveTo(l, t + len); path.lineTo(l, t); path.lineTo(l + len, t);
            path.moveTo(r - len, t); path.lineTo(r, t); path.lineTo(r, t + len);
            path.moveTo(l, b - len); path.lineTo(l, b); path.lineTo(l + len, b);
            path.moveTo(r - len, b); path.lineTo(r, b); path.lineTo(r, b - len);
            canvas.drawPath(path, strokePaint);
        }

        private void drawFourPointStar(Canvas canvas, float cx, float cy, float arm, int color) {
            float waist = arm * 0.26f;
            path.reset();
            path.moveTo(cx, cy - arm);
            path.lineTo(cx + waist, cy - waist);
            path.lineTo(cx + arm, cy);
            path.lineTo(cx + waist, cy + waist);
            path.lineTo(cx, cy + arm);
            path.lineTo(cx - waist, cy + waist);
            path.lineTo(cx - arm, cy);
            path.lineTo(cx - waist, cy - waist);
            path.close();
            fillPaint.setColor(color);
            canvas.drawPath(path, fillPaint);
        }

        @Override public void setAlpha(int alpha) {
            fillPaint.setAlpha(alpha);
            strokePaint.setAlpha(alpha);
        }
        @Override public void setColorFilter(@Nullable ColorFilter colorFilter) {
            fillPaint.setColorFilter(colorFilter);
            strokePaint.setColorFilter(colorFilter);
        }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
