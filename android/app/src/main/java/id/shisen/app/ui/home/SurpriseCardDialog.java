package id.shisen.app.ui.home;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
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
        if (flHeroCard != null) {
            flHeroCard.setCameraDistance(8000f * density);
        }

        int accent = AnimeThemeManager.getPrimaryAccentColor(context);
        AnimeThemeManager.applyCustomDialogTheme(root, context);
        TextView tvHeader = root.findViewById(R.id.tv_surprise_header);
        if (tvHeader != null) tvHeader.setTextColor(accent);
        if (cardFrontFace instanceof androidx.cardview.widget.CardView) {
            androidx.cardview.widget.CardView cv = (androidx.cardview.widget.CardView) cardFrontFace;
            cv.setCardBackgroundColor(AnimeThemeManager.getSurfaceColor(context));
            cv.setRadius(AnimeThemeManager.getThemeCornerRadiusDp(context, 16f) * density);
        }
        if (btnWatch != null) {
            btnWatch.setBackgroundTintList(null);
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnWatch, AnimeThemeManager.createFrostedGlassButtonDrawable(context, true, true));
        }
        if (btnDetail != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnDetail, AnimeThemeManager.createFrostedGlassButtonDrawable(context, false, true));
        }
        if (btnDrawAgain != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnDrawAgain, AnimeThemeManager.createFrostedGlassButtonDrawable(context, false, false));
        }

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
        float dp = context.getResources().getDisplayMetrics().density;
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
}
