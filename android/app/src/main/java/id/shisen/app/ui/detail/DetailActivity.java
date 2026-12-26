package id.shisen.app.ui.detail;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import id.shisen.app.R;
import id.shisen.app.data.cache.FeedCache;
import id.shisen.app.data.db.MenatapDatabase;
import id.shisen.app.data.model.Anime;
import id.shisen.app.data.model.Episode;
import id.shisen.app.data.service.AniChanClient;
import id.shisen.app.data.service.AniListClient;
import id.shisen.app.data.service.HiAnimeClient;
import id.shisen.app.data.service.MiruroClient;
import id.shisen.app.data.service.OtakudesuScraper;
import id.shisen.app.data.service.StreamResolver;
import id.shisen.app.data.service.TokuplayClient;
import id.shisen.app.data.subtitle.GtxTranslator;
import id.shisen.app.ui.adapter.AnimeAdapter;
import id.shisen.app.ui.adapter.EpisodeAdapter;
import id.shisen.app.ui.adapter.RelatedAnimeAdapter;
import id.shisen.app.ui.player.PlaybackDataHolder;
import id.shisen.app.ui.player.PlayerActivity;
import id.shisen.app.util.AnimeThemeManager;
import id.shisen.app.util.HapticHelper;
import id.shisen.app.util.ImageLoader;
import id.shisen.app.util.LocaleHelper;
import id.shisen.app.util.SystemUiHelper;
import id.shisen.app.util.TitleMatcher;

public class DetailActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    private View layoutDetailRoot;
    private ImageView ivBackdrop;
    private ImageView ivPoster;
    private ImageButton btnBack;
    private TextView tvTitle;
    private TextView tvRomaji;
    private TextView tvMeta;
    private TextView tvSchedule;
    private TextView tvGenres;
    private com.google.android.material.chip.ChipGroup chipGroupMeta;
    private com.google.android.material.chip.ChipGroup chipGroupGenres;
    private TextView tvSynopsis;
    private TextView tvSynopsisToggle;
    private View layoutDetailActions;
    private Button btnPlayPrimary;
    private Button btnBookmark;
    private com.google.android.material.button.MaterialButton btnBatchDownload;
    private ProgressBar pbEpisodesLoading;
    private RecyclerView rvEpisodes;

    private View layoutRelatedSeasons;
    private TextView tvRelatedSeasonsCount;
    private RecyclerView rvRelatedSeasons;
    private RelatedAnimeAdapter seasonsAdapter;

    private View layoutRelatedMovies;
    private TextView tvRelatedMoviesCount;
    private RecyclerView rvRelatedMovies;
    private RelatedAnimeAdapter moviesAdapter;

    private Anime anime;
    private EpisodeAdapter episodeAdapter;
    private final id.shisen.app.data.download.EpisodeDownloadManager.DownloadListener downloadListener =
            this::refreshDownloadStates;
    private final List<Episode> episodeList = new ArrayList<>();
    private final List<Episode> allEpisodeList = new ArrayList<>();
    private HorizontalScrollView scrollEpisodeRanges;
    private LinearLayout layoutEpisodeRanges;
    private int selectedRangeIndex = 0;
    private static final int RANGE_CHUNK_SIZE = 100;
    private static final java.util.concurrent.ExecutorService DETAIL_DB_IO =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private int lastWatchedEp = 0;
    private int lastAppliedThemeVersion = -1;
    private int dbRefreshSeq = 0;
    private boolean isBookmarkedCached = false;
    private boolean isSynopsisExpanded = false;
    private boolean pendingAutoPlay = false;
    private AniListClient.RelationsResult cachedRelationsResult;
    private String lastSynopsisSource = null;
    private String lastSynopsisTargetLang = null;
    private int synopsisBindSeq = 0;
    private boolean enterTransitionStarted = false;

    private void startPostponedEnterTransitionOnce() {
        if (enterTransitionStarted) return;
        enterTransitionStarted = true;
        if (!isFinishing() && !isDestroyed()) {
            supportStartPostponedEnterTransition();
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        id.shisen.app.util.MotionHelper.configureDetailWindowTransitions(this);
        setContentView(R.layout.activity_detail);
        SystemUiHelper.applySystemBarsTheme(this);
        if (savedInstanceState == null && !id.shisen.app.util.MotionHelper.isReducedMotion(this)) {
            supportPostponeEnterTransition();
            mainHandler.postDelayed(this::startPostponedEnterTransitionOnce, 220L);
        } else {
            enterTransitionStarted = true;
        }

        if (getIntent() != null) {
            if (getIntent().hasExtra("anime")) {
                anime = (Anime) getIntent().getSerializableExtra("anime");
            }
            if (savedInstanceState == null && getIntent().getBooleanExtra("autoPlay", false)) {
                pendingAutoPlay = true;
                getIntent().removeExtra("autoPlay");
            }
        }
        if (anime == null && savedInstanceState != null) {
            anime = (Anime) savedInstanceState.getSerializable("saved_anime");
        }
        if (anime == null) {
            anime = DetailDataHolder.getAnime();
        }

        if (anime == null) {
            finish();
            return;
        }

        FeedCache.syncAiringProgress(anime);
        DetailDataHolder.setAnime(anime);

        initViews();
        setupWindowInsets();
        bindAnimeData();
        setupEpisodeRecycler();
        if (savedInstanceState == null) {
            id.shisen.app.util.MotionHelper.runStaggeredReveal(
                    this,
                    tvTitle,
                    tvRomaji,
                    chipGroupMeta,
                    tvMeta,
                    chipGroupGenres,
                    tvGenres,
                    layoutDetailActions,
                    btnBatchDownload,
                    rvEpisodes
            );
        }

        final Anime targetAnime = anime;
        final Anime snapshot = Anime.fromJson(targetAnime.toJson());
        snapshot.lastPlayedEp = targetAnime.lastPlayedEp;
        final boolean hadEmptySynopsis = (targetAnime.synopsis == null || targetAnime.synopsis.isEmpty());
        DETAIL_DB_IO.execute(() -> {
            FeedCache cache = FeedCache.getInstance(this);
            cache.hydrateAnime(snapshot);
            cache.saveAnimeMeta(snapshot);
            mainHandler.post(() -> {
                if (!isFinishing() && !isDestroyed() && targetAnime == anime) {
                    boolean keepHistoryBadge = targetAnime.lastPlayedEp > 0;
                    String savedHistoryBadge = targetAnime.epsCounter;
                    targetAnime.mergeMetadataFrom(snapshot);
                    FeedCache.syncAiringProgress(targetAnime);
                    if (keepHistoryBadge) {
                        targetAnime.epsCounter = savedHistoryBadge;
                    } else if (snapshot.epsCounter != null && !snapshot.epsCounter.isEmpty()) {
                        targetAnime.epsCounter = snapshot.epsCounter;
                    }
                    if (hadEmptySynopsis && targetAnime.synopsis != null && !targetAnime.synopsis.isEmpty()) {
                        bindAnimeData();
                    }
                }
            });
        });

        loadAccurateEpisodes();
        loadRelations();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (anime != null) {
            outState.putSerializable("saved_anime", anime);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (lastAppliedThemeVersion != AnimeThemeManager.getThemeVersion()) {
            SystemUiHelper.applySystemBarsTheme(this);
            applyDetailTheme();
        }
        refreshDetailDbStatesAsync();
        id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this).addListener(downloadListener);
        if (lastSynopsisSource != null && !lastSynopsisSource.isEmpty()) {
            String activeTarget = GtxTranslator.toGtxTargetLang(LocaleHelper.getLanguage(this));
            if (!activeTarget.equals(lastSynopsisTargetLang)) {
                bindSynopsis(lastSynopsisSource);
            }
        }
        restoreFallbackFocus();
    }

    private void restoreFallbackFocus() {
        if (layoutDetailRoot == null) return;
        layoutDetailRoot.post(() -> {
            if (getCurrentFocus() == null) {
                if (btnPlayPrimary != null && btnPlayPrimary.isEnabled()) {
                    btnPlayPrimary.requestFocus();
                } else if (btnBack != null) {
                    btnBack.requestFocus();
                }
            }
        });
    }

    private void initViews() {
        layoutDetailRoot = findViewById(R.id.layout_detail_root);
        ivBackdrop = findViewById(R.id.iv_detail_backdrop);
        ivPoster = findViewById(R.id.iv_detail_poster);
        View cardDetailPoster = findViewById(R.id.card_detail_poster);
        View transitionTarget = (cardDetailPoster != null && cardDetailPoster.getVisibility() == View.VISIBLE)
                ? cardDetailPoster : ivBackdrop;
        if (transitionTarget != null) {
            ViewCompat.setTransitionName(transitionTarget, id.shisen.app.util.MotionHelper.TRANSITION_POSTER);
            if (!enterTransitionStarted) {
                transitionTarget.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
                    @Override
                    public boolean onPreDraw() {
                        if (transitionTarget.getViewTreeObserver().isAlive()) {
                            transitionTarget.getViewTreeObserver().removeOnPreDrawListener(this);
                        }
                        startPostponedEnterTransitionOnce();
                        return true;
                    }
                });
            }
        }
        btnBack = findViewById(R.id.btn_detail_back);
        tvTitle = findViewById(R.id.tv_detail_title);
        tvRomaji = findViewById(R.id.tv_detail_romaji);
        tvMeta = findViewById(R.id.tv_detail_meta);
        tvSchedule = findViewById(R.id.tv_detail_schedule);
        tvGenres = findViewById(R.id.tv_detail_genres);
        chipGroupMeta = findViewById(R.id.chipgroup_detail_meta);
        chipGroupGenres = findViewById(R.id.chipgroup_detail_genres);
        tvSynopsis = findViewById(R.id.tv_detail_synopsis);
        tvSynopsisToggle = findViewById(R.id.tv_synopsis_toggle);
        layoutDetailActions = findViewById(R.id.layout_detail_actions);
        btnPlayPrimary = findViewById(R.id.btn_play_primary);
        btnBookmark = findViewById(R.id.btn_toggle_bookmark);
        btnBatchDownload = findViewById(R.id.btn_batch_download);
        pbEpisodesLoading = findViewById(R.id.pb_episodes_loading);
        scrollEpisodeRanges = findViewById(R.id.scroll_episode_ranges);
        layoutEpisodeRanges = findViewById(R.id.layout_episode_ranges);
        rvEpisodes = findViewById(R.id.rv_detail_episodes);

        layoutRelatedSeasons = findViewById(R.id.layout_related_seasons);
        tvRelatedSeasonsCount = findViewById(R.id.tv_related_seasons_count);
        rvRelatedSeasons = findViewById(R.id.rv_detail_seasons);
        seasonsAdapter = new RelatedAnimeAdapter(this);
        rvRelatedSeasons.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        rvRelatedSeasons.setAdapter(seasonsAdapter);

        layoutRelatedMovies = findViewById(R.id.layout_related_movies);
        tvRelatedMoviesCount = findViewById(R.id.tv_related_movies_count);
        rvRelatedMovies = findViewById(R.id.rv_detail_movies);
        moviesAdapter = new RelatedAnimeAdapter(this);
        rvRelatedMovies.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        rvRelatedMovies.setAdapter(moviesAdapter);

        btnBack.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            supportFinishAfterTransition();
        });

        btnBookmark.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            if (anime == null) return;
            isBookmarkedCached = !isBookmarkedCached;
            applyBookmarkUiState(isBookmarkedCached);
            final Anime targetAnime = anime;
            DETAIL_DB_IO.execute(() -> {
                FeedCache.getInstance(this).saveAnimeMeta(targetAnime);
                MenatapDatabase.getInstance(this).toggleBookmark(targetAnime);
                boolean actual = MenatapDatabase.getInstance(this).isBookmarked(targetAnime.slug);
                mainHandler.post(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        isBookmarkedCached = actual;
                        applyBookmarkUiState(actual);
                    }
                });
            });
        });

        btnPlayPrimary.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            startPlaybackAtLastOrFirst();
        });

        if (btnBatchDownload != null) {
            btnBatchDownload.setVisibility(!allEpisodeList.isEmpty() ? View.VISIBLE : View.GONE);
            btnBatchDownload.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                id.shisen.app.ui.dialog.DownloadSelectionDialog.showBatchDialog(
                        this, anime, allEpisodeList, episodeList, getActiveRangeLabel());
            });
            id.shisen.app.util.TvFocusHelper.attachFocusScale(btnBatchDownload, 1.06f);
            if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
                btnBatchDownload.setOnKeyListener((v, keyCode, event) -> {
                    if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                        if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT) {
                            View leftTarget = btnBookmark != null ? btnBookmark : btnPlayPrimary;
                            if (leftTarget != null && leftTarget.requestFocus()) return true;
                        } else if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN) {
                            if (scrollEpisodeRanges != null && scrollEpisodeRanges.getVisibility() == View.VISIBLE
                                    && layoutEpisodeRanges != null && layoutEpisodeRanges.getChildCount() > 0) {
                                View activeTab = layoutEpisodeRanges.getChildAt(selectedRangeIndex);
                                if (activeTab == null) activeTab = layoutEpisodeRanges.getChildAt(0);
                                if (activeTab != null && activeTab.requestFocus()) return true;
                            }
                            if (rvEpisodes != null && rvEpisodes.getChildCount() > 0) {
                                View first = rvEpisodes.getChildAt(0);
                                if (first != null && first.requestFocus()) return true;
                            }
                        }
                    }
                    return false;
                });
            }
        }
        updateEpisodeRecyclerNextFocusUp();

        tvSynopsisToggle.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            isSynopsisExpanded = !isSynopsisExpanded;
            if (isSynopsisExpanded) {
                tvSynopsis.setMaxLines(Integer.MAX_VALUE);
                tvSynopsisToggle.setText(getString(R.string.detail_hide));
            } else {
                tvSynopsis.setMaxLines(3);
                tvSynopsisToggle.setText(getString(R.string.detail_read_more));
            }
        });

        View[] detailButtons = {btnBack, btnPlayPrimary, btnBookmark, tvSynopsisToggle};
        for (View btn : detailButtons) {
            if (btn != null) {
                btn.setFocusable(true);
                btn.setClickable(true);
                id.shisen.app.util.TvFocusHelper.attachFocusScale(btn, 1.05f);
            }
        }
        for (View lgBtn : new View[]{btnBack, btnPlayPrimary, btnBookmark, btnBatchDownload}) {
            id.shisen.app.util.MotionHelper.attachLiquidGlassTouch(lgBtn);
        }

        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            View.OnKeyListener toEpisodesListener = (v, keyCode, event) -> {
                if (event.getAction() == android.view.KeyEvent.ACTION_DOWN && keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) {
                    if (scrollEpisodeRanges != null && scrollEpisodeRanges.getVisibility() == View.VISIBLE
                            && layoutEpisodeRanges != null && layoutEpisodeRanges.getChildCount() > 0) {
                        View activeTab = layoutEpisodeRanges.getChildAt(selectedRangeIndex);
                        if (activeTab == null) activeTab = layoutEpisodeRanges.getChildAt(0);
                        if (activeTab != null && activeTab.requestFocus()) {
                            return true;
                        }
                    }
                    if (rvEpisodes != null && rvEpisodes.getChildCount() > 0) {
                        View first = rvEpisodes.getChildAt(0);
                        if (first != null && first.requestFocus()) {
                            return true;
                        }
                    }
                    RecyclerView[] fallbackRelated = {rvRelatedSeasons, rvRelatedMovies};
                    for (RecyclerView rv : fallbackRelated) {
                        if (rv != null && rv.getVisibility() == View.VISIBLE && rv.getChildCount() > 0) {
                            View firstRel = rv.getChildAt(0);
                            if (firstRel != null && firstRel.requestFocus()) {
                                return true;
                            }
                        }
                    }
                }
                return false;
            };
            if (btnBack != null) btnBack.setOnKeyListener(toEpisodesListener);
            if (btnBookmark != null) btnBookmark.setOnKeyListener(toEpisodesListener);
            if (tvSynopsisToggle != null) tvSynopsisToggle.setOnKeyListener(toEpisodesListener);
            syncSynopsisToggleFocusDown();
        }

        applyDetailTheme();
        if (btnPlayPrimary != null) {
            btnPlayPrimary.post(btnPlayPrimary::requestFocus);
        }
    }

    private void applyDetailTheme() {
        lastAppliedThemeVersion = AnimeThemeManager.getThemeVersion();
        boolean sao = AnimeThemeManager.isMobileSaoEnabled();
        boolean tensura = !id.shisen.app.ui.player.PlayerKeys.isTv() && AnimeThemeManager.isTensuraTheme(this);
        boolean isLiquidGlassTheme = AnimeThemeManager.isLiquidGlassTheme(this);
        boolean liquidGlass = !id.shisen.app.ui.player.PlayerKeys.isTv() && isLiquidGlassTheme;
        boolean classic = !id.shisen.app.ui.player.PlayerKeys.isTv() && AnimeThemeManager.isClassicTheme(this);
        int accent = AnimeThemeManager.getPrimaryAccentColor(this);
        int surface = AnimeThemeManager.getSurfaceColor(this);
        int border = AnimeThemeManager.getBorderColor(this);
        float d = getResources().getDisplayMetrics().density;

        View scrim = findViewById(R.id.view_detail_gradient_scrim);
        if (layoutDetailRoot != null) {
            if (scrim == null) {
                layoutDetailRoot.setBackgroundColor(AnimeThemeManager.getVoidColor(this));
            } else {
                layoutDetailRoot.setBackground(AnimeThemeManager.createRootCanvasDrawable(this));
            }
        }
        boolean aero = !id.shisen.app.ui.player.PlayerKeys.isTv() && AnimeThemeManager.isAeroTheme(this);
        if (ivBackdrop instanceof id.shisen.app.ui.widget.FadingPosterImageView) {
            ((id.shisen.app.ui.widget.FadingPosterImageView) ivBackdrop)
                    .setBottomFadeEnabled(scrim != null && (tensura || liquidGlass || aero), 0.44f);
        }
        if (scrim != null) {
            if (tensura || liquidGlass || aero) {
                scrim.setVisibility(View.GONE);
            } else {
                scrim.setVisibility(View.VISIBLE);
                scrim.setBackground(AnimeThemeManager.createDetailHeroScrimDrawable(this));
            }
            View scrollContent = findViewById(R.id.layout_detail_scroll_content);
            if (scrollContent != null) {
                scrollContent.setBackground(sao ? AnimeThemeManager.createDetailScrollGradientDrawable(this) : null);
            }
        } else {
            View backdropContainer = findViewById(R.id.fl_detail_backdrop_container);
            if (backdropContainer instanceof android.view.ViewGroup
                    && ((android.view.ViewGroup) backdropContainer).getChildCount() > 1) {
                View landScrim = ((android.view.ViewGroup) backdropContainer).getChildAt(1);
                landScrim.setBackground(AnimeThemeManager.createDetailLandscapeScrimDrawable(this));
            }
        }
        if (btnBack != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnBack, ensureTvFocusRing(this, AnimeThemeManager.createFrostedIconButtonDrawable(this), false, 17f));
            if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
                btnBack.setImageTintList(android.content.res.ColorStateList.valueOf(isLiquidGlassTheme ? 0xFFF0FAFF : accent));
            } else {
                btnBack.setImageTintList(android.content.res.ColorStateList.valueOf(
                        isLiquidGlassTheme ? 0xFFF0FAFF : ContextCompat.getColor(this, R.color.text_frost_bright)));
            }
        }
        if (btnPlayPrimary != null) {
            btnPlayPrimary.setBackgroundTintList(null);
            int playFg = AnimeThemeManager.getPrimaryButtonTextColor(this);
            btnPlayPrimary.setStateListAnimator(null);
            if (btnPlayPrimary instanceof com.google.android.material.button.MaterialButton) {
                com.google.android.material.button.MaterialButton playMb =
                        (com.google.android.material.button.MaterialButton) btnPlayPrimary;
                playMb.setCornerRadius(Math.round(AnimeThemeManager.getThemeCornerRadiusDp(this, 22f) * d));
                playMb.setStrokeWidth(0);
                playMb.setIconTint(android.content.res.ColorStateList.valueOf(playFg));
            }
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnPlayPrimary, ensureTvFocusRing(this, AnimeThemeManager.createFrostedGlassButtonDrawable(this, true, true), true, 22f));
            btnPlayPrimary.setTextColor(playFg);
        }
        if (btnBookmark != null) {
            if (anime != null) {
                applyBookmarkUiState(isBookmarkedCached);
            } else {
                btnBookmark.setBackgroundTintList(null);
                btnBookmark.setStateListAnimator(null);
                if (btnBookmark instanceof com.google.android.material.button.MaterialButton) {
                    com.google.android.material.button.MaterialButton bmMb =
                            (com.google.android.material.button.MaterialButton) btnBookmark;
                    bmMb.setCornerRadius(Math.round(AnimeThemeManager.getThemeCornerRadiusDp(this, 22f) * d));
                    bmMb.setStrokeWidth(0);
                }
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnBookmark, ensureTvFocusRing(this, AnimeThemeManager.createFrostedGlassButtonDrawable(this, false, false), false, 22f));
                btnBookmark.setTextColor(ContextCompat.getColor(this, R.color.text_frost_bright));
            }
        }

        com.google.android.material.card.MaterialCardView cardPoster = findViewById(R.id.card_detail_poster);
        if (cardPoster != null) {
            cardPoster.setCardBackgroundColor(surface);
            cardPoster.setStrokeColor(isLiquidGlassTheme ? 0x73FFFFFF
                    : (aero ? border : AnimeThemeManager.withAlpha(accent, sao ? 0x80 : 0x99)));
            cardPoster.setRadius(AnimeThemeManager.getThemeCornerRadiusDp(this, (isLiquidGlassTheme || aero) ? 16f : 12f) * d);
            cardPoster.setCardElevation(classic ? 6f * d : 0f);
            cardPoster.setStrokeWidth(Math.max(1, Math.round((isLiquidGlassTheme ? 1.15f : 1f) * d)));
        }
        com.google.android.material.card.MaterialCardView cardSynopsis = findViewById(R.id.card_detail_synopsis);
        if (cardSynopsis != null) {
            AnimeThemeManager.applyThemedCardFrame(cardSynopsis, this, false);
        }

        if (tvRomaji != null) tvRomaji.setTextColor(AnimeThemeManager.getSecondaryAccentColor(this));
        if (tvMeta != null) tvMeta.setTextColor(accent);
        if (tvSynopsisToggle != null) {
            tvSynopsisToggle.setTextColor(accent);
            if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        tvSynopsisToggle, AnimeThemeManager.createTvFocusDrawable(this, false));
            }
        }
        int[] headerIds = {
                R.id.tv_synopsis_header,
                R.id.tv_episode_header,
                R.id.tv_related_seasons_header,
                R.id.tv_related_movies_header
        };
        for (int id : headerIds) {
            TextView tvHeader = findViewById(id);
            if (tvHeader != null) tvHeader.setTextColor(accent);
        }
        int[] barIds = {
                R.id.view_synopsis_bar,
                R.id.view_related_seasons_bar,
                R.id.view_related_movies_bar,
                R.id.view_episode_bar
        };
        for (int id : barIds) {
            View bar = findViewById(id);
            if (bar != null) bar.setBackgroundColor(accent);
        }
        int dividerColor = AnimeThemeManager.withAlpha(border, 0x80);
        int[] dividerIds = {
                R.id.view_synopsis_divider,
                R.id.view_related_seasons_divider,
                R.id.view_related_movies_divider,
                R.id.view_episode_divider
        };
        for (int id : dividerIds) {
            View div = findViewById(id);
            if (div != null) div.setBackgroundColor(dividerColor);
        }
        int seamId = getResources().getIdentifier("view_detail_vertical_seam", "id", getPackageName());
        if (seamId != 0) {
            View seam = findViewById(seamId);
            if (seam != null) seam.setBackgroundColor(dividerColor);
        }
        if (anime != null) {
            renderDetailPills();
        }
        if (pbEpisodesLoading != null) {
            pbEpisodesLoading.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(accent));
        }
        if (btnBatchDownload != null) {
            btnBatchDownload.setBackgroundTintList(null);
            btnBatchDownload.setCornerRadius(Math.round(AnimeThemeManager.getThemeCornerRadiusDp(this, 20f) * d));
            btnBatchDownload.setStrokeWidth(0);
            btnBatchDownload.setIconTint(android.content.res.ColorStateList.valueOf(accent));
            btnBatchDownload.setTextColor(ContextCompat.getColor(this, R.color.text_frost_bright));
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnBatchDownload, ensureTvFocusRing(this, AnimeThemeManager.createFrostedGlassButtonDrawable(this, false, true), false, 15f));
        }
        if (layoutEpisodeRanges != null) {
            for (int i = 0; i < layoutEpisodeRanges.getChildCount(); i++) {
                View child = layoutEpisodeRanges.getChildAt(i);
                if (child instanceof TextView) {
                    updateTabVisualState((TextView) child, child.isSelected());
                }
            }
        }
        if (episodeAdapter != null) episodeAdapter.notifyDataSetChanged();
        if (seasonsAdapter != null) seasonsAdapter.notifyDataSetChanged();
        if (moviesAdapter != null) moviesAdapter.notifyDataSetChanged();
    }

    private void setupWindowInsets() {
        if (layoutDetailRoot == null) return;
        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            return;
        }
        ViewCompat.setOnApplyWindowInsetsListener(layoutDetailRoot, (v, windowInsets) -> {
            androidx.core.graphics.Insets statusBars = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars());
            androidx.core.graphics.Insets displayCutout = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout());
            androidx.core.graphics.Insets navBars = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars());

            int topInset = Math.max(statusBars.top, displayCutout.top);
            int bottomInset = navBars.bottom;
            int leftInset = Math.max(navBars.left, displayCutout.left);
            int rightInset = Math.max(navBars.right, displayCutout.right);
            float density = getResources().getDisplayMetrics().density;

            boolean isLand = getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;

            View backdropContainer = findViewById(R.id.fl_detail_backdrop_container);
            if (backdropContainer != null && !isLand) {
                ViewGroup.LayoutParams lp = backdropContainer.getLayoutParams();
                if (lp != null) {
                    // Cover memenuhi separuh tinggi viewport agar tampil lega dengan gradasi halus ke bawah
                    lp.height = Math.max((int) (360 * density), getResources().getDisplayMetrics().heightPixels / 2);
                    backdropContainer.setLayoutParams(lp);
                }
            }

            if (isLand) {
                View scrollLeft = findViewById(R.id.scroll_detail_left);
                if (scrollLeft != null) {
                    scrollLeft.setPadding(
                            (int) (14 * density) + leftInset,
                            (int) (12 * density) + topInset,
                            (int) (14 * density),
                            (int) (20 * density) + bottomInset
                    );
                }
                View scrollRight = findViewById(R.id.scroll_detail_right);
                if (scrollRight != null) {
                    scrollRight.setPadding(
                            (int) (14 * density),
                            (int) (12 * density) + topInset,
                            (int) (16 * density) + rightInset,
                            (int) (24 * density) + bottomInset
                    );
                }
            } else {
                if (btnBack != null) {
                    ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) btnBack.getLayoutParams();
                    if (lp != null) {
                        lp.topMargin = (int) (16 * density) + topInset;
                        btnBack.setLayoutParams(lp);
                    }
                }

                View scrollContent = findViewById(R.id.layout_detail_scroll_content);
                if (scrollContent != null) {
                    scrollContent.setPadding(
                            scrollContent.getPaddingLeft(),
                            scrollContent.getPaddingTop(),
                            scrollContent.getPaddingRight(),
                            (int) (50 * density) + bottomInset
                    );
                }
            }

            return windowInsets;
        });
    }

    private void bindAnimeData() {
        boolean isLand = getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                || id.shisen.app.ui.player.PlayerKeys.isTv();
        // 1. Character Cover Poster: Prioritas mutlak poster resmi yang memfokuskan visual pada karakter anime terkait
        String characterCoverUrl = (anime.poster != null && !anime.poster.isEmpty() && !"null".equalsIgnoreCase(anime.poster))
                ? anime.poster : anime.banner;
        if (!isLand) {
            // Portrait: tampilkan cover utama mengisi separuh atas layar dengan ketajaman penuh
            ImageLoader.load(characterCoverUrl, ivBackdrop, 900, 1350);
        } else {
            if (ivPoster != null) {
                ImageLoader.load(characterCoverUrl, ivPoster);
            }

            // 2. Ambient Backdrop: Gunakan banner lanskap bila ada, atau fallback ke poster karakter dengan efek ambient
            String backdropUrl = (anime.banner != null && !anime.banner.isEmpty() && !"null".equalsIgnoreCase(anime.banner))
                    ? anime.banner : characterCoverUrl;
            ImageLoader.load(backdropUrl, ivBackdrop);
        }

        // 3. Judul Utama (Romaji)
        String safeTitle = anime.getDisplayTitle();
        tvTitle.setText(safeTitle);

        // 4. Subjudul English & Judul Asli Jepang (Kanji/Katakana)
        StringBuilder subTitle = new StringBuilder();
        String engSub = anime.getSecondaryEnglishTitle();
        if (!engSub.isEmpty()) {
            subTitle.append(engSub);
        }
        if (anime.nativeTitle != null && !anime.nativeTitle.isEmpty() && !"null".equalsIgnoreCase(anime.nativeTitle)) {
            if (subTitle.length() > 0) subTitle.append(" • ");
            subTitle.append(anime.nativeTitle);
        }

        if (subTitle.length() > 0) {
            tvRomaji.setText(subTitle.toString());
            tvRomaji.setVisibility(View.VISIBLE);
        } else {
            tvRomaji.setVisibility(View.GONE);
        }

        StringBuilder meta = new StringBuilder();
        if (anime.season != null && !anime.season.isEmpty() && !"null".equalsIgnoreCase(anime.season)) {
            meta.append(AnimeAdapter.getLocalizedSeasonName(this, anime.season)).append(" ");
            if (anime.year > 0) meta.append(anime.year).append(" · ");
        } else if (anime.year > 0) {
            meta.append(anime.year).append(" · ");
        }

        meta.append(anime.format != null ? anime.format : "TV");

        boolean isNotYet = "NOT_YET_RELEASED".equalsIgnoreCase(anime.status) ||
                (("RELEASING".equalsIgnoreCase(anime.status) || "AIRING".equalsIgnoreCase(anime.status)) && anime.nextAiringEpisode == 1 && anime.airedEpisodesCount == 0);

        if (anime.airedEpisodesCount > 0) {
            meta.append(" · ").append(getString(R.string.detail_aired_format, anime.airedEpisodesCount));
            if (anime.episodesCount > 0) {
                meta.append(" ").append(getString(R.string.detail_total_format, anime.episodesCount));
            }
        } else if (isNotYet) {
            meta.append(" · ").append(getString(R.string.detail_not_aired));
            if (anime.episodesCount > 0) {
                meta.append(" ").append(getString(R.string.detail_planned_format, anime.episodesCount));
            }
        } else if (anime.episodesCount > 0) {
            meta.append(" · ").append(anime.episodesCount).append(" ").append(getString(R.string.detail_episode_word));
        } else {
            String badge = AnimeAdapter.getLocalizedBadge(this, anime);
            if (badge != null && !badge.isEmpty()) {
                meta.append(" · ").append(badge);
            } else if (anime.epsCounter != null && !anime.epsCounter.isEmpty() && !"null".equalsIgnoreCase(anime.epsCounter)) {
                meta.append(" · ").append(anime.epsCounter);
            }
        }

        if (anime.score > 0) {
            meta.append(String.format(Locale.US, " · %.1f ★", anime.score));
        }

        tvMeta.setText(meta.toString());

        if (tvSchedule != null) {
            if (anime.airingAt > 0L) {
                String schedStr = AnimeAdapter.formatAiringSchedule(this, anime.airingAt);
                if (!schedStr.isEmpty()) {
                    if (anime.nextAiringEpisode > 0) {
                        tvSchedule.setText(getString(R.string.detail_airing_schedule_format, anime.nextAiringEpisode, schedStr));
                    } else {
                        tvSchedule.setText(getString(R.string.detail_airing_schedule_no_ep_format, schedStr));
                    }
                    tvSchedule.setVisibility(View.VISIBLE);
                } else {
                    tvSchedule.setVisibility(View.GONE);
                }
            } else {
                tvSchedule.setVisibility(View.GONE);
            }
        }

        if (anime.genres != null && !anime.genres.isEmpty()) {
            StringBuilder gb = new StringBuilder();
            int c = Math.min(4, anime.genres.size());
            for (int i = 0; i < c; i++) {
                gb.append(anime.genres.get(i));
                if (i < c - 1) gb.append(" • ");
            }
            if (tvGenres != null) tvGenres.setText(gb.toString());
        } else if (tvGenres != null) {
            tvGenres.setText("");
        }

        renderDetailPills();

        if (anime.synopsis != null && !anime.synopsis.isEmpty() && !"null".equalsIgnoreCase(anime.synopsis)) {
            String clean = Html.fromHtml(anime.synopsis, Html.FROM_HTML_MODE_LEGACY).toString().trim();
            bindSynopsis(clean);
        } else {
            lastSynopsisSource = null;
            lastSynopsisTargetLang = null;
            tvSynopsis.setText(R.string.detail_synopsis_empty);
        }

        applyBookmarkUiState(isBookmarkedCached);
    }

    private void bindSynopsis(String cleanSynopsis) {
        if (tvSynopsis == null) return;
        String targetLang = GtxTranslator.toGtxTargetLang(LocaleHelper.getLanguage(this));
        lastSynopsisSource = cleanSynopsis;
        lastSynopsisTargetLang = targetLang;
        final int bindSeq = ++synopsisBindSeq;

        if ("en".equals(targetLang)) {
            tvSynopsis.setText(cleanSynopsis);
            return;
        }

        String cached = GtxTranslator.getCachedText(this, cleanSynopsis, targetLang);
        if (cached != null && !cached.isEmpty()) {
            tvSynopsis.setText(cached);
            return;
        }

        tvSynopsis.setText(cleanSynopsis);
        GtxTranslator.translateTextAsync(this, cleanSynopsis, targetLang, new GtxTranslator.TextTranslateCallback() {
            @Override
            public void onSuccess(String translatedText) {
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed() || bindSeq != synopsisBindSeq) return;
                    if (tvSynopsis != null && translatedText != null && !translatedText.isEmpty()) {
                        tvSynopsis.setText(translatedText);
                    }
                });
            }

            @Override
            public void onError() {
                // Pertahankan fallback sinopsis asli jika offline/gagal
            }
        });
    }

    private void renderDetailPills() {
        if (anime == null) return;
        boolean compact = !id.shisen.app.ui.player.PlayerKeys.isTv()
                && getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        boolean sao = AnimeThemeManager.isMobileSaoEnabled();
        int accent = AnimeThemeManager.getPrimaryAccentColor(this);
        int surface = AnimeThemeManager.getSurfaceColor(this);
        int border = AnimeThemeManager.getBorderColor(this);
        int brightText = ContextCompat.getColor(this, R.color.text_frost_bright);
        int subtleText = ContextCompat.getColor(this, R.color.text_frost_subtle);
        int gold = ContextCompat.getColor(this, R.color.star_gold);
        float radiusDp = AnimeThemeManager.getThemeCornerRadiusDp(this, 12f);

        if (chipGroupMeta != null) {
            chipGroupMeta.removeAllViews();
            StringBuilder seasonBuilder = new StringBuilder();
            if (anime.season != null && !anime.season.isEmpty() && !"null".equalsIgnoreCase(anime.season)) {
                seasonBuilder.append(AnimeAdapter.getLocalizedSeasonName(this, anime.season));
            }
            if (anime.year > 0) {
                if (seasonBuilder.length() > 0) seasonBuilder.append(" ");
                seasonBuilder.append(anime.year);
            }
            if (seasonBuilder.length() > 0) {
                addDetailPill(chipGroupMeta, seasonBuilder.toString(),
                        brightText, AnimeThemeManager.withAlpha(surface, 0xD9),
                        AnimeThemeManager.withAlpha(border, 0xC0), radiusDp, false, compact);
            }

            String formatLabel = (anime.format != null && !anime.format.isEmpty()) ? anime.format : "TV";
            addDetailPill(chipGroupMeta, formatLabel,
                    accent, AnimeThemeManager.withAlpha(accent, 0x1F),
                    AnimeThemeManager.withAlpha(accent, 0x7A), radiusDp, true, compact);

            boolean isNotYet = "NOT_YET_RELEASED".equalsIgnoreCase(anime.status) ||
                    (("RELEASING".equalsIgnoreCase(anime.status) || "AIRING".equalsIgnoreCase(anime.status))
                            && anime.nextAiringEpisode == 1 && anime.airedEpisodesCount == 0);
            String epLabel = null;
            if (anime.airedEpisodesCount > 0) {
                epLabel = getString(R.string.detail_aired_format, anime.airedEpisodesCount);
                if (anime.episodesCount > 0) {
                    epLabel += " " + getString(R.string.detail_total_format, anime.episodesCount);
                }
            } else if (isNotYet) {
                epLabel = getString(R.string.detail_not_aired);
                if (anime.episodesCount > 0) {
                    epLabel += " " + getString(R.string.detail_planned_format, anime.episodesCount);
                }
            } else if (anime.episodesCount > 0) {
                epLabel = anime.episodesCount + " " + getString(R.string.detail_episode_word);
            } else {
                String badge = AnimeAdapter.getLocalizedBadge(this, anime);
                if (badge != null && !badge.isEmpty()) {
                    epLabel = badge;
                } else if (anime.epsCounter != null && !anime.epsCounter.isEmpty() && !"null".equalsIgnoreCase(anime.epsCounter)) {
                    epLabel = anime.epsCounter;
                }
            }
            if (epLabel != null && !epLabel.isEmpty()) {
                addDetailPill(chipGroupMeta, epLabel,
                        brightText, AnimeThemeManager.withAlpha(surface, 0xCC),
                        AnimeThemeManager.withAlpha(border, 0xAA), radiusDp, false, compact);
            }

            if (anime.score > 0) {
                addDetailPill(chipGroupMeta, String.format(Locale.US, "★ %.1f", anime.score),
                        gold, AnimeThemeManager.withAlpha(gold, 0x22),
                        AnimeThemeManager.withAlpha(gold, 0x80), radiusDp, true, compact);
            }
            chipGroupMeta.setVisibility(chipGroupMeta.getChildCount() > 0 ? View.VISIBLE : View.GONE);
        } else if (tvMeta != null) {
            tvMeta.setVisibility(View.VISIBLE);
        }

        if (chipGroupGenres != null) {
            chipGroupGenres.removeAllViews();
            if (anime.genres != null && !anime.genres.isEmpty()) {
                int maxGenres = compact ? 4 : 5;
                int count = Math.min(maxGenres, anime.genres.size());
                int genreFill = AnimeThemeManager.withAlpha(surface, 0xB8);
                int genreStroke = AnimeThemeManager.withAlpha(border, 0x88);
                int genreText = AnimeThemeManager.isLiquidGlassTheme(this) ? 0xFFDCEEFB : subtleText;
                for (int i = 0; i < count; i++) {
                    String g = anime.genres.get(i);
                    if (g != null && !g.trim().isEmpty()) {
                        addDetailPill(chipGroupGenres, g.trim(), genreText, genreFill, genreStroke,
                                radiusDp, false, compact);
                    }
                }
            }
            chipGroupGenres.setVisibility(chipGroupGenres.getChildCount() > 0 ? View.VISIBLE : View.GONE);
        }
    }

    private void addDetailPill(ViewGroup container, String text, int textColor,
                               int fillColor, int strokeColor, float radiusDp,
                               boolean bold, boolean compact) {
        if (container == null || text == null || text.isEmpty()) return;
        float d = getResources().getDisplayMetrics().density;
        TextView pill = new TextView(this);
        pill.setText(text);
        pill.setTextColor(textColor);
        pill.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, compact ? 10.5f : 11.5f);
        pill.setTypeface(null, bold ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        pill.setMaxLines(1);
        pill.setSingleLine(true);
        pill.setEllipsize(TextUtils.TruncateAt.END);
        int padH = Math.round((compact ? 9f : 11f) * d);
        int padV = Math.round((compact ? 4.5f : 6f) * d);
        pill.setPadding(padH, padV, padH, padV);
        pill.setBackground(AnimeThemeManager.isLiquidGlassTheme(this)
                ? AnimeThemeManager.createBadgeFrostDrawable(this)
                : AnimeThemeManager.createPillDrawable(this, fillColor, strokeColor, 1f, radiusDp));
        container.addView(pill);
    }

    private void applyBookmarkUiState(boolean bookmarked) {
        if (btnBookmark == null || anime == null) return;
        int accent = AnimeThemeManager.getPrimaryAccentColor(this);
        int fgColor = bookmarked ? accent : ContextCompat.getColor(this, R.color.text_frost_bright);
        float d = getResources().getDisplayMetrics().density;
        btnBookmark.setBackgroundTintList(null);
        btnBookmark.setStateListAnimator(null);
        if (btnBookmark instanceof com.google.android.material.button.MaterialButton) {
            com.google.android.material.button.MaterialButton bmMb =
                    (com.google.android.material.button.MaterialButton) btnBookmark;
            bmMb.setCornerRadius(Math.round(AnimeThemeManager.getThemeCornerRadiusDp(this, 22f) * d));
            bmMb.setStrokeWidth(0);
        }
        if (btnBookmark instanceof com.google.android.material.button.MaterialButton) {
            com.google.android.material.button.MaterialButton bmMb =
                    (com.google.android.material.button.MaterialButton) btnBookmark;
            bmMb.setIconResource(bookmarked ? R.drawable.ic_star_filled : R.drawable.ic_star_outline);
            bmMb.setIconTint(android.content.res.ColorStateList.valueOf(fgColor));
        }
        AnimeThemeManager.applyBackgroundPreservingPadding(
                btnBookmark, ensureTvFocusRing(this, AnimeThemeManager.createFrostedGlassButtonDrawable(this, false, bookmarked), false, 22f));
        btnBookmark.setText(getString(bookmarked ? R.string.detail_saved : R.string.detail_favorite));
        btnBookmark.setTextColor(fgColor);
    }

    /** Menjamin tombol TV memiliki focus ring bertema di seluruh 9 tema. */
    public static android.graphics.drawable.Drawable ensureTvFocusRing(
            Context ctx, android.graphics.drawable.Drawable base, boolean isPrimary, float cornerRadiusDp) {
        if (ctx == null || base == null || !id.shisen.app.ui.player.PlayerKeys.isTv()) return base;
        float d = ctx.getResources().getDisplayMetrics().density;
        int accent = AnimeThemeManager.getPrimaryAccentColor(ctx);
        float radiusPx = AnimeThemeManager.getThemeCornerRadiusDp(ctx, cornerRadiusDp) * d;
        android.graphics.drawable.GradientDrawable ring = new android.graphics.drawable.GradientDrawable();
        ring.setColor(Color.TRANSPARENT);
        ring.setCornerRadius(radiusPx);
        ring.setStroke(Math.max(3, Math.round(2.5f * d)), isPrimary ? Color.WHITE : accent);
        android.graphics.drawable.LayerDrawable focused =
                new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{base, ring});
        android.graphics.drawable.StateListDrawable sld = new android.graphics.drawable.StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_focused}, focused);
        sld.addState(new int[]{}, base);
        return sld;
    }

    public static int calculateEpisodeSpan(int widthPixels, float density) {
        return calculateEpisodeSpan(widthPixels, density, false, false);
    }

    public static int calculateEpisodeSpan(int widthPixels, float density, boolean isTv, boolean isLandscape) {
        float safeDensity = Math.max(1.0f, density);
        int widthDp = (int) (widthPixels / safeDensity);
        if (isTv) {
            return widthDp >= 1100 ? 5 : 4;
        }
        if (isLandscape) {
            int rightPanelDp = Math.max(300, widthDp - 340);
            if (rightPanelDp >= 600) return 5;
            if (rightPanelDp >= 420) return 4;
            return 3;
        }
        if (widthDp >= 900) return 6;
        if (widthDp >= 600) return 4;
        return 3;
    }

    private int calculateEpisodeSpan() {
        boolean isTv = id.shisen.app.ui.player.PlayerKeys.isTv();
        boolean isLand = getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        return calculateEpisodeSpan(dm.widthPixels, dm.density, isTv, isLand);
    }

    private void setupEpisodeRecycler() {
        episodeAdapter = new EpisodeAdapter(this);
        GridLayoutManager glm = new GridLayoutManager(this, calculateEpisodeSpan());
        rvEpisodes.setLayoutManager(glm);
        rvEpisodes.setAdapter(episodeAdapter);

        episodeAdapter.setListener((episode, position) -> launchPlayerForEpisode(episode));
        episodeAdapter.setLongClickListener((episode, position) -> showEpisodeActionDialog(episode));
    }

    private void refreshDownloadStates() {
        if (episodeAdapter == null || anime == null || anime.slug == null) return;
        final String slug = anime.slug;
        DETAIL_DB_IO.execute(() -> {
            java.util.List<MenatapDatabase.DownloadRecord> list =
                    MenatapDatabase.getInstance(this).getDownloadsByAnime(slug);
            java.util.Map<Integer, MenatapDatabase.DownloadRecord> map = new java.util.HashMap<>();
            for (MenatapDatabase.DownloadRecord rec : list) {
                map.put(rec.epNumber, rec);
            }
            mainHandler.post(() -> {
                if (!isFinishing() && !isDestroyed() && episodeAdapter != null) {
                    episodeAdapter.setDownloadMap(map);
                }
            });
        });
    }

    private void showEpisodeActionDialog(Episode ep) {
        if (ep == null || anime == null || isFinishing() || isDestroyed()) return;
        String dlId = MenatapDatabase.buildDownloadId(anime.slug, ep.number);
        MenatapDatabase.DownloadRecord rec = MenatapDatabase.getInstance(this).getDownloadById(dlId);

        java.util.List<String> labels = new java.util.ArrayList<>();
        java.util.List<Runnable> actions = new java.util.ArrayList<>();

        if (rec != null && rec.status == MenatapDatabase.DownloadRecord.STATUS_COMPLETED) {
            labels.add(getString(R.string.download_action_play));
            actions.add(() -> launchPlayerForEpisode(ep));
            labels.add(getString(R.string.download_action_delete));
            actions.add(() -> {
                id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this).removeDownload(dlId);
                Toast.makeText(this, getString(R.string.download_toast_deleted, ep.number), Toast.LENGTH_SHORT).show();
            });
        } else if (rec != null && (rec.status == MenatapDatabase.DownloadRecord.STATUS_DOWNLOADING
                || rec.status == MenatapDatabase.DownloadRecord.STATUS_QUEUED)) {
            labels.add(getString(R.string.download_action_pause));
            actions.add(() -> id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this).pauseDownload(dlId));
            labels.add(getString(R.string.download_action_delete));
            actions.add(() -> id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this).removeDownload(dlId));
        } else if (rec != null && rec.status == MenatapDatabase.DownloadRecord.STATUS_PAUSED) {
            labels.add(getString(R.string.download_action_resume));
            actions.add(() -> id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this).resumeDownload(dlId));
            labels.add(getString(R.string.download_action_delete));
            actions.add(() -> id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this).removeDownload(dlId));
        } else {
            labels.add(getString(R.string.download_action_download));
            actions.add(() -> id.shisen.app.ui.dialog.DownloadSelectionDialog.showSingleQualityPicker(this, anime, ep));
        }

        androidx.appcompat.app.AlertDialog epActionDialog = new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Episode " + ep.number)
                .setItems(labels.toArray(new String[0]), (d, which) -> {
                    if (which >= 0 && which < actions.size()) {
                        actions.get(which).run();
                    }
                })
                .create();
        SystemUiHelper.setupDialogBounds(epActionDialog, this);
        epActionDialog.show();
    }

    @Override
    public void onConfigurationChanged(@NonNull android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (!id.shisen.app.ui.player.PlayerKeys.isTv()) {
            rebindOrientationLayout();
        } else {
            if (rvEpisodes != null && rvEpisodes.getLayoutManager() instanceof GridLayoutManager) {
                ((GridLayoutManager) rvEpisodes.getLayoutManager()).setSpanCount(calculateEpisodeSpan());
                if (episodeAdapter != null) episodeAdapter.notifyDataSetChanged();
            }
            if (layoutDetailRoot != null) {
                layoutDetailRoot.requestApplyInsets();
            }
        }
    }

    private void rebindOrientationLayout() {
        setContentView(R.layout.activity_detail);
        SystemUiHelper.applySystemBarsTheme(this);
        initViews();
        lastAppliedThemeVersion = -1;
        applyDetailTheme();
        setupWindowInsets();
        bindAnimeData();
        setupEpisodeRecycler();
        if (!allEpisodeList.isEmpty()) {
            setupEpisodeData(new ArrayList<>(allEpisodeList));
        } else if (pbEpisodesLoading != null) {
            pbEpisodesLoading.setVisibility(View.VISIBLE);
            refreshDetailDbStatesAsync();
        }
        if (cachedRelationsResult != null) {
            applyRelationsResult(cachedRelationsResult);
        } else {
            loadRelations();
        }
        if (layoutDetailRoot != null) {
            layoutDetailRoot.requestApplyInsets();
        }
    }

    private void refreshDetailDbStatesAsync() {
        if (anime == null || anime.slug == null) return;
        final String slug = anime.slug;
        final int seq = ++dbRefreshSeq;
        DETAIL_DB_IO.execute(() -> {
            MenatapDatabase db = MenatapDatabase.getInstance(this);
            boolean bookmarked = db.isBookmarked(slug);
            int watchedEp = db.getLastWatchedEpisode(slug);
            MenatapDatabase.PlaybackProgress prog = watchedEp > 0 ? db.getEpisodeProgress(slug, watchedEp) : null;
            java.util.Set<Integer> watchedSet = db.getWatchedEpisodeNumbers(slug);
            java.util.List<MenatapDatabase.DownloadRecord> downloads = db.getDownloadsByAnime(slug);
            java.util.Map<Integer, MenatapDatabase.DownloadRecord> dlMap = new java.util.HashMap<>();
            for (MenatapDatabase.DownloadRecord rec : downloads) {
                dlMap.put(rec.epNumber, rec);
            }
            mainHandler.post(() -> {
                if (seq != dbRefreshSeq || isFinishing() || isDestroyed()) return;
                isBookmarkedCached = bookmarked;
                applyBookmarkUiState(bookmarked);
                lastWatchedEp = watchedEp;
                applyWatchedAndPrimaryButtonState(watchedSet, prog);
                if (episodeAdapter != null) {
                    episodeAdapter.setDownloadMap(dlMap);
                }
            });
        });
    }

    private void applyWatchedAndPrimaryButtonState(
            java.util.Set<Integer> watchedSet, MenatapDatabase.PlaybackProgress prog) {
        if (watchedSet != null) {
            for (Episode ep : allEpisodeList) {
                ep.isWatched = watchedSet.contains(ep.number);
            }
            for (Episode ep : episodeList) {
                ep.isWatched = watchedSet.contains(ep.number);
            }
        }

        if (allEpisodeList.isEmpty()) {
            boolean isNotYet = "NOT_YET_RELEASED".equalsIgnoreCase(anime.status) ||
                    (("RELEASING".equalsIgnoreCase(anime.status) || "AIRING".equalsIgnoreCase(anime.status))
                            && anime.nextAiringEpisode == 1 && anime.airedEpisodesCount == 0);
            if (isNotYet) {
                btnPlayPrimary.setText(getString(R.string.detail_not_aired));
            } else {
                btnPlayPrimary.setText(getString(R.string.detail_not_available));
            }
            btnPlayPrimary.setEnabled(false);
            btnPlayPrimary.setFocusable(false);
            btnPlayPrimary.setAlpha(0.5f);
            if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
                if (btnBack != null && btnBookmark != null) btnBack.setNextFocusDownId(btnBookmark.getId());
                if (tvSynopsisToggle != null && btnBookmark != null) tvSynopsisToggle.setNextFocusUpId(btnBookmark.getId());
                if (btnBookmark != null) btnBookmark.setNextFocusLeftId(View.NO_ID);
                syncSynopsisToggleFocusDown();
            }
            if (btnPlayPrimary.hasFocus()) {
                if (btnBookmark != null && btnBookmark.isFocusable()) {
                    btnBookmark.requestFocus();
                } else if (btnBack != null) {
                    btnBack.requestFocus();
                }
            }
        } else {
            btnPlayPrimary.setEnabled(true);
            btnPlayPrimary.setFocusable(true);
            btnPlayPrimary.setAlpha(1.0f);
            if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
                if (btnBack != null) btnBack.setNextFocusDownId(btnPlayPrimary.getId());
                if (tvSynopsisToggle != null) tvSynopsisToggle.setNextFocusUpId(btnPlayPrimary.getId());
                if (btnBookmark != null) btnBookmark.setNextFocusLeftId(btnPlayPrimary.getId());
                syncSynopsisToggleFocusDown();
            }
            if (lastWatchedEp > 0 && prog != null) {
                if (!prog.shouldResume() && prog.durationMs > 0 && prog.progressMs >= prog.durationMs - 30_000) {
                    btnPlayPrimary.setText(getString(R.string.detail_resume_format, lastWatchedEp + 1));
                } else {
                    btnPlayPrimary.setText(getString(R.string.detail_resume_format, lastWatchedEp));
                }
            } else {
                btnPlayPrimary.setText(getString(R.string.detail_play_ep1));
            }
        }
    }

    private void setupEpisodeData(List<Episode> fullList) {
        allEpisodeList.clear();
        if (fullList != null) {
            allEpisodeList.addAll(fullList);
        }
        if (btnBatchDownload != null) {
            btnBatchDownload.setVisibility(!allEpisodeList.isEmpty() ? View.VISIBLE : View.GONE);
        }
        id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this).addListener(downloadListener);
        restoreFallbackFocus();

        if (allEpisodeList.size() <= 50) {
            if (scrollEpisodeRanges != null) scrollEpisodeRanges.setVisibility(View.GONE);
            episodeList.clear();
            episodeList.addAll(allEpisodeList);
            episodeAdapter.setData(episodeList);
        } else {
            if (scrollEpisodeRanges != null) scrollEpisodeRanges.setVisibility(View.VISIBLE);
            int chunkCount = (int) Math.ceil((double) allEpisodeList.size() / RANGE_CHUNK_SIZE);
            selectedRangeIndex = 0;
            if (lastWatchedEp > 0) {
                for (int i = 0; i < chunkCount; i++) {
                    int startNum = i * RANGE_CHUNK_SIZE + 1;
                    int endNum = Math.min((i + 1) * RANGE_CHUNK_SIZE, allEpisodeList.size());
                    if (lastWatchedEp >= startNum && lastWatchedEp <= endNum) {
                        selectedRangeIndex = i;
                        break;
                    }
                }
            }
            renderRangeTabs(chunkCount);
            applyDisplayedEpisodesForRange(selectedRangeIndex);
        }
        updateEpisodeRecyclerNextFocusUp();
        refreshDetailDbStatesAsync();
    }

    private void updateEpisodeRecyclerNextFocusUp() {
        if (rvEpisodes == null) return;
        int nextUpId = View.NO_ID;
        if (scrollEpisodeRanges != null && scrollEpisodeRanges.getVisibility() == View.VISIBLE) {
            nextUpId = R.id.scroll_episode_ranges;
        } else if (btnBatchDownload != null && btnBatchDownload.getVisibility() == View.VISIBLE) {
            nextUpId = R.id.btn_batch_download;
        }
        rvEpisodes.setNextFocusUpId(nextUpId);
    }

    private void renderRangeTabs(int chunkCount) {
        if (layoutEpisodeRanges == null) return;
        layoutEpisodeRanges.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int padH = Math.round(14f * density);
        int padV = Math.round(8f * density);
        int minH = Math.round(40f * density);
        int marginH = Math.round(4f * density);

        for (int i = 0; i < chunkCount; i++) {
            final int rangeIdx = i;
            int startEp = i * RANGE_CHUNK_SIZE + 1;
            int endEp = Math.min((i + 1) * RANGE_CHUNK_SIZE, allEpisodeList.size());

            TextView tab = new TextView(this);
            tab.setText(startEp + " - " + endEp);
            tab.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
            tab.setTypeface(android.graphics.Typeface.create("sans-serif-bold", android.graphics.Typeface.BOLD));
            tab.setGravity(android.view.Gravity.CENTER);
            tab.setMinHeight(minH);
            tab.setMaxLines(1);
            tab.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tab.setPadding(padH, padV, padH, padV);
            tab.setFocusable(true);
            tab.setClickable(true);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.setMargins(marginH, 0, marginH, 0);
            tab.setLayoutParams(lp);

            updateTabVisualState(tab, rangeIdx == selectedRangeIndex);

            tab.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                selectEpisodeRange(rangeIdx);
            });

            View.OnFocusChangeListener scrollListener = (v, hasFocus) -> {
                if (hasFocus && scrollEpisodeRanges != null) {
                    int scrollX = v.getLeft() - (scrollEpisodeRanges.getWidth() / 2) + (v.getWidth() / 2);
                    scrollEpisodeRanges.smoothScrollTo(Math.max(0, scrollX), 0);
                }
            };

            if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
                id.shisen.app.util.TvFocusHelper.attachFocusScale(tab, 1.06f);
                View.OnFocusChangeListener scaleListener = tab.getOnFocusChangeListener();
                tab.setOnFocusChangeListener((v, hasFocus) -> {
                    if (scaleListener != null) scaleListener.onFocusChange(v, hasFocus);
                    scrollListener.onFocusChange(v, hasFocus);
                });
                tab.setOnKeyListener((v, keyCode, event) -> {
                    if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                        if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP) {
                            if (btnBatchDownload != null && btnBatchDownload.getVisibility() == View.VISIBLE
                                    && btnBatchDownload.requestFocus()) {
                                return true;
                            }
                        } else if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT && rangeIdx == 0) {
                            if (btnBookmark != null && btnBookmark.requestFocus()) {
                                return true;
                            } else if (btnPlayPrimary != null && btnPlayPrimary.requestFocus()) {
                                return true;
                            }
                        } else if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN) {
                            if (rvEpisodes != null && rvEpisodes.getChildCount() > 0) {
                                View first = rvEpisodes.getChildAt(0);
                                if (first != null && first.requestFocus()) {
                                    return true;
                                }
                            }
                        }
                    }
                    return false;
                });
            } else {
                tab.setOnFocusChangeListener(scrollListener);
            }

            layoutEpisodeRanges.addView(tab);
        }
    }

    private void updateTabVisualState(TextView tab, boolean isSelected) {
        tab.setSelected(isSelected);
        if (AnimeThemeManager.isLiquidGlassTheme(this)) {
            tab.setTextColor(isSelected ? AnimeThemeManager.getOnAccentTextColor(this) : 0xFFDCEEFB);
            AnimeThemeManager.applyBackgroundPreservingPadding(tab, AnimeThemeManager.createChipDrawable(this, isSelected));
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        int accent = AnimeThemeManager.getPrimaryAccentColor(this);
        int surface = AnimeThemeManager.getSurfaceColor(this);
        int border = AnimeThemeManager.getBorderColor(this);

        float tabRadius = AnimeThemeManager.getThemeCornerRadiusDp(this, 8f) * density;
        android.graphics.drawable.GradientDrawable focused = new android.graphics.drawable.GradientDrawable();
        focused.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        focused.setCornerRadius(tabRadius);
        focused.setColor(AnimeThemeManager.withAlpha(accent, 0x4D));
        focused.setStroke(Math.max(3, (int) (2.2f * density)), isSelected ? Color.WHITE : accent);

        android.graphics.drawable.GradientDrawable normal = new android.graphics.drawable.GradientDrawable();
        normal.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        normal.setCornerRadius(tabRadius);
        if (isSelected) {
            normal.setColor(AnimeThemeManager.withAlpha(accent, 0x33));
            normal.setStroke((int) (1.5f * density), accent);
            tab.setTextColor(accent);
        } else {
            normal.setColor(AnimeThemeManager.withAlpha(surface, 0xB3));
            normal.setStroke((int) (1f * density), border);
            tab.setTextColor(ContextCompat.getColor(this, R.color.text_frost_subtle));
        }

        android.graphics.drawable.StateListDrawable sld = new android.graphics.drawable.StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_focused}, focused);
        sld.addState(new int[]{}, normal);
        AnimeThemeManager.applyBackgroundPreservingPadding(tab, sld);
    }

    private void selectEpisodeRange(int rangeIdx) {
        selectedRangeIndex = rangeIdx;
        if (layoutEpisodeRanges != null) {
            for (int i = 0; i < layoutEpisodeRanges.getChildCount(); i++) {
                View child = layoutEpisodeRanges.getChildAt(i);
                if (child instanceof TextView) {
                    updateTabVisualState((TextView) child, i == selectedRangeIndex);
                }
            }
        }
        applyDisplayedEpisodesForRange(selectedRangeIndex);
        if (rvEpisodes != null) {
            rvEpisodes.scrollToPosition(0);
        }
    }

    private void applyDisplayedEpisodesForRange(int rangeIdx) {
        episodeList.clear();
        int start = rangeIdx * RANGE_CHUNK_SIZE;
        int end = Math.min(start + RANGE_CHUNK_SIZE, allEpisodeList.size());
        if (start < allEpisodeList.size()) {
            for (int i = start; i < end; i++) {
                episodeList.add(allEpisodeList.get(i));
            }
        }
        episodeAdapter.setData(episodeList);
    }

    private String getActiveRangeLabel() {
        if (allEpisodeList.size() <= RANGE_CHUNK_SIZE || episodeList.isEmpty()) return "";
        int startEp = selectedRangeIndex * RANGE_CHUNK_SIZE + 1;
        int endEp = Math.min((selectedRangeIndex + 1) * RANGE_CHUNK_SIZE, allEpisodeList.size());
        return startEp + " - " + endEp;
    }

    public static List<Episode> mergeCompletedLocalDownloads(List<Episode> baseEpisodes, String slug,
                                                             List<MenatapDatabase.DownloadRecord> localDownloads) {
        List<Episode> merged = new ArrayList<>();
        java.util.Set<Integer> existingNums = new java.util.HashSet<>();
        if (baseEpisodes != null) {
            for (Episode ep : baseEpisodes) {
                if (ep != null && existingNums.add(ep.number)) {
                    merged.add(ep);
                }
            }
        }
        boolean addedLocal = false;
        if (localDownloads != null) {
            for (MenatapDatabase.DownloadRecord rec : localDownloads) {
                if (rec != null && rec.status == MenatapDatabase.DownloadRecord.STATUS_COMPLETED
                        && existingNums.add(rec.epNumber)) {
                    Episode ep = new Episode(rec.epNumber);
                    ep.slug = (slug != null ? slug : "") + "-episode-" + rec.epNumber;
                    ep.title = rec.epTitle;
                    merged.add(ep);
                    addedLocal = true;
                }
            }
        }
        if (addedLocal) {
            java.util.Collections.sort(merged, (a, b) -> Integer.compare(a.number, b.number));
        }
        return merged;
    }

    private List<MenatapDatabase.DownloadRecord> getLocalDownloadsForCurrentAnime() {
        if (anime == null || anime.slug == null || anime.slug.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return MenatapDatabase.getInstance(this).getDownloadsByAnime(anime.slug);
    }

    private void loadAccurateEpisodes() {
        FeedCache.syncAiringProgress(anime);
        boolean isReleasing = "RELEASING".equalsIgnoreCase(anime.status) || "AIRING".equalsIgnoreCase(anime.status);
        boolean isNotYetReleased = "NOT_YET_RELEASED".equalsIgnoreCase(anime.status) ||
                (isReleasing && anime.nextAiringEpisode == 1 && anime.airedEpisodesCount == 0);
        List<MenatapDatabase.DownloadRecord> localDls = getLocalDownloadsForCurrentAnime();

        if (isNotYetReleased) {
            List<Episode> localOnly = mergeCompletedLocalDownloads(null, anime.slug, localDls);
            setupEpisodeData(localOnly);
            if (pbEpisodesLoading != null) pbEpisodesLoading.setVisibility(View.GONE);
            if (!localOnly.isEmpty()) {
                triggerAutoPlayIfPending();
            }
            return;
        }

        // Safe airing count (anti-overflow on on-going anime)
        int safeAiredCount = 1;
        if (isReleasing) {
            if (anime.nextAiringEpisode > 1) {
                safeAiredCount = anime.nextAiringEpisode - 1;
            } else if (anime.airedEpisodesCount > 0) {
                safeAiredCount = anime.airedEpisodesCount;
            } else {
                safeAiredCount = 1; // Default to 1 episode until provider confirms more
            }
        } else {
            if ("MOVIE".equalsIgnoreCase(anime.format)) {
                safeAiredCount = 1;
            } else if (anime.episodesCount > 0) {
                safeAiredCount = anime.episodesCount;
            } else if (anime.airedEpisodesCount > 0) {
                safeAiredCount = anime.airedEpisodesCount;
            } else {
                safeAiredCount = 12;
            }
        }

        List<Episode> cachedEps = FeedCache.getInstance(this).getCachedEpisodes(anime.slug);
        boolean hasCachedEps = (cachedEps != null && !cachedEps.isEmpty());
        boolean hasMiruroEpIds = false;
        if (hasCachedEps) {
            for (Episode ep : cachedEps) {
                if (ep != null && ep.epId != null && !ep.epId.isEmpty()
                        && ("miruro".equalsIgnoreCase(ep.provider) || ep.epId.contains("::"))) {
                    hasMiruroEpIds = true;
                    break;
                }
            }
            List<Episode> mergedCached = mergeCompletedLocalDownloads(cachedEps, anime.slug, localDls);
            anime.airedEpisodesCount = Math.max(anime.airedEpisodesCount, mergedCached.size());
            setupEpisodeData(mergedCached);
            if (pbEpisodesLoading != null) pbEpisodesLoading.setVisibility(View.GONE);

            if (isTokuplay()) {
                triggerAutoPlayIfPending();
                return;
            }

            // Jika anime tamat (FINISHED) dan memiliki epId Miruro valid -> skip scraping 100%!
            if ("FINISHED".equalsIgnoreCase(anime.status) && hasMiruroEpIds && cachedEps.size() >= safeAiredCount) {
                triggerAutoPlayIfPending();
                return;
            }

            // Jika anime on-going, cache sudah lengkap hingga episode terakhir tayang, dan belum jam rilis berikutnya -> skip!
            long nowSec = System.currentTimeMillis() / 1000L;
            if (cachedEps.size() >= safeAiredCount && anime.airingAt > 0 && nowSec < anime.airingAt && hasMiruroEpIds) {
                triggerAutoPlayIfPending();
                return;
            }
        }

        if (isTokuplay()) {
            List<Episode> localTokuEps = mergeCompletedLocalDownloads(null, anime.slug, localDls);
            if (!localTokuEps.isEmpty()) {
                setupEpisodeData(localTokuEps);
                triggerAutoPlayIfPending();
            }
            if (pbEpisodesLoading != null) pbEpisodesLoading.setVisibility(View.VISIBLE);
            TokuplayClient.getEpisodes(this, anime.slug, new TokuplayClient.Callback<List<Episode>>() {
                @Override
                public void onSuccess(List<Episode> episodes) {
                    if (episodes != null && !episodes.isEmpty()) {
                        applyLoadedEpisodes(null, mergeCompletedLocalDownloads(episodes, anime.slug, localDls));
                    } else {
                        mainHandler.post(() -> {
                            if (pbEpisodesLoading != null) pbEpisodesLoading.setVisibility(View.GONE);
                        });
                    }
                }

                @Override
                public void onError(Throwable t) {
                    mainHandler.post(() -> {
                        if (pbEpisodesLoading != null) pbEpisodesLoading.setVisibility(View.GONE);
                        if (allEpisodeList == null || allEpisodeList.isEmpty()) {
                            Toast.makeText(DetailActivity.this, R.string.error_load_tokusatsu, Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            });
            return;
        }

        if (!hasCachedEps) {
            List<Episode> dummyList = new ArrayList<>();
            for (int i = 1; i <= safeAiredCount; i++) {
                Episode ep = new Episode(i);
                ep.slug = anime.slug + "-episode-" + i;
                dummyList.add(ep);
            }
            setupEpisodeData(mergeCompletedLocalDownloads(dummyList, anime.slug, localDls));
            if (pbEpisodesLoading != null) pbEpisodesLoading.setVisibility(View.VISIBLE);
        }

        // TIER 1: Miruro (Primary) -> fallback HiAnime -> AniChan -> Otakudesu
        final int miruroEpHint = (isReleasing && anime.nextAiringEpisode > 1)
                ? safeAiredCount
                : (anime.episodesCount > 0 ? anime.episodesCount : 0);
        MiruroClient.resolveMiruroId(anime, new MiruroClient.Callback<String>() {
            @Override
            public void onSuccess(String miruroId) {
                if (miruroId == null || miruroId.isEmpty()) {
                    fetchHiAnimeFallback();
                    return;
                }
                StreamResolver.cacheMiruroId(anime, miruroId);
                MiruroClient.getEpisodes(miruroId, miruroEpHint, new MiruroClient.Callback<List<Episode>>() {
                    @Override
                    public void onSuccess(List<Episode> miruroEpisodes) {
                        List<Episode> filtered = filterAccurateEpisodes(miruroEpisodes);
                        if (!filtered.isEmpty()) {
                            applyLoadedEpisodes(null, filtered);
                            return;
                        }
                        fetchHiAnimeFallback();
                    }

                    @Override
                    public void onError(Throwable t) {
                        fetchHiAnimeFallback();
                    }
                });
            }

            @Override
            public void onError(Throwable t) {
                fetchHiAnimeFallback();
            }
        });
    }

    // TIER 2 Fallback: HiAnime
    private void fetchHiAnimeFallback() {
        String primaryTitle = (anime.title != null && !anime.title.isEmpty() && !"null".equalsIgnoreCase(anime.title))
                ? anime.title : anime.romajiTitle;
        final String targetQuery = primaryTitle != null ? primaryTitle : "Anime";
        final String altQuery = (anime.romajiTitle != null && !anime.romajiTitle.isEmpty() && !"null".equalsIgnoreCase(anime.romajiTitle))
                ? anime.romajiTitle : "";
        final String cleanTarget = TitleMatcher.cleanSearchQuery(targetQuery);
        final String primarySearch = (!cleanTarget.isEmpty()) ? cleanTarget : targetQuery;

        HiAnimeClient.searchAnime(primarySearch, new HiAnimeClient.Callback<List<Anime>>() {
            @Override
            public void onSuccess(List<Anime> results) {
                String matchedSlug = pickBestSlug(results, targetQuery, altQuery);
                if (matchedSlug != null) {
                    HiAnimeClient.getEpisodes(matchedSlug, new HiAnimeClient.Callback<List<Episode>>() {
                        @Override
                        public void onSuccess(List<Episode> hiEpisodes) {
                            List<Episode> filtered = filterAccurateEpisodes(hiEpisodes);
                            if (!filtered.isEmpty()) {
                                applyLoadedEpisodes(matchedSlug, filtered);
                                return;
                            }
                            fetchAniChanFallback();
                        }

                        @Override
                        public void onError(Throwable t) {
                            fetchAniChanFallback();
                        }
                    });
                } else if (!altQuery.isEmpty() && !altQuery.equalsIgnoreCase(targetQuery)) {
                    String cleanAlt = TitleMatcher.cleanSearchQuery(altQuery);
                    String altSearch = (!cleanAlt.isEmpty()) ? cleanAlt : altQuery;
                    HiAnimeClient.searchAnime(altSearch, new HiAnimeClient.Callback<List<Anime>>() {
                        @Override
                        public void onSuccess(List<Anime> res2) {
                            String matched2 = pickBestSlug(res2, targetQuery, altQuery);
                            if (matched2 != null) {
                                HiAnimeClient.getEpisodes(matched2, new HiAnimeClient.Callback<List<Episode>>() {
                                    @Override
                                    public void onSuccess(List<Episode> hiEps) {
                                        List<Episode> filtered = filterAccurateEpisodes(hiEps);
                                        if (!filtered.isEmpty()) {
                                            applyLoadedEpisodes(matched2, filtered);
                                            return;
                                        }
                                        fetchAniChanFallback();
                                    }

                                    @Override
                                    public void onError(Throwable t) {
                                        fetchAniChanFallback();
                                    }
                                });
                            } else {
                                fetchAniChanFallback();
                            }
                        }

                        @Override
                        public void onError(Throwable t) {
                            fetchAniChanFallback();
                        }
                    });
                } else {
                    fetchAniChanFallback();
                }
            }

            @Override
            public void onError(Throwable t) {
                fetchAniChanFallback();
            }
        });
    }

    private List<Episode> filterAccurateEpisodes(List<Episode> rawList) {
        if (rawList == null || rawList.isEmpty()) return new ArrayList<>();
        boolean isReleasing = "RELEASING".equalsIgnoreCase(anime.status) || "AIRING".equalsIgnoreCase(anime.status);
        int maxAired = Integer.MAX_VALUE;
        if (isReleasing) {
            if (anime.nextAiringEpisode > 1) {
                maxAired = anime.nextAiringEpisode - 1;
            } else if (anime.airedEpisodesCount > 0) {
                maxAired = anime.airedEpisodesCount;
            }
        }

        List<Episode> result = new ArrayList<>();
        for (Episode ep : rawList) {
            if (isReleasing && maxAired < Integer.MAX_VALUE && ep.number > maxAired) {
                // Skip episodes that have not aired yet
                continue;
            }
            result.add(ep);
        }
        return result;
    }

    private String pickBestSlug(List<Anime> list, String target, String alt) {
        return TitleMatcher.pickBestSlug(list, anime, target, alt);
    }

    private void syncSynopsisToggleFocusDown() {
        if (!id.shisen.app.ui.player.PlayerKeys.isTv()) return;
        int downId = (tvSynopsisToggle != null && tvSynopsisToggle.getVisibility() == View.VISIBLE)
                ? tvSynopsisToggle.getId() : View.NO_ID;
        if (btnPlayPrimary != null) btnPlayPrimary.setNextFocusDownId(downId);
        if (btnBookmark != null) btnBookmark.setNextFocusDownId(downId);
    }

    // TIER 3 Fallback: AniChan
    private void fetchAniChanFallback() {
        if (anime.id <= 0) {
            fetchOtakudesuFallback();
            return;
        }

        AniChanClient.getEpisodes(anime.id, new AniChanClient.Callback<List<Episode>>() {
            @Override
            public void onSuccess(List<Episode> aniChanEps) {
                List<Episode> filtered = filterAccurateEpisodes(aniChanEps);
                if (!filtered.isEmpty()) {
                    applyLoadedEpisodes(null, filtered);
                    return;
                }
                fetchOtakudesuFallback();
            }

            @Override
            public void onError(Throwable t) {
                fetchOtakudesuFallback();
            }
        });
    }

    // TIER 4 Fallback: Otakudesu
    private void fetchOtakudesuFallback() {
        String rawTitle = (anime != null && anime.romajiTitle != null && !anime.romajiTitle.isEmpty() && !"null".equalsIgnoreCase(anime.romajiTitle))
                ? anime.romajiTitle : (anime != null ? anime.title : null);
        if (rawTitle == null || rawTitle.trim().isEmpty() || "null".equalsIgnoreCase(rawTitle.trim())) {
            mainHandler.post(() -> {
                if (pbEpisodesLoading != null) pbEpisodesLoading.setVisibility(View.GONE);
                triggerAutoPlayIfPending();
            });
            return;
        }
        String cleaned = rawTitle.replaceAll("(?i)(season|part|s\\d+|2nd|3rd|4th)\\b", "").trim();
        final String searchTitle = cleaned.isEmpty() ? rawTitle.trim() : cleaned;

        OtakudesuScraper.searchAnime(searchTitle, new OtakudesuScraper.Callback<List<Anime>>() {
            @Override
            public void onSuccess(List<Anime> results) {
                mainHandler.post(() -> {
                    if (pbEpisodesLoading != null) pbEpisodesLoading.setVisibility(View.GONE);
                });
                if (results != null && !results.isEmpty()) {
                    String matchedSlug = TitleMatcher.pickBestSlug(results, anime, anime.title, anime.romajiTitle);
                    if (matchedSlug == null) {
                        mainHandler.post(DetailActivity.this::triggerAutoPlayIfPending);
                        return;
                    }
                    OtakudesuScraper.getEpisodes(matchedSlug, new OtakudesuScraper.Callback<List<Episode>>() {
                        @Override
                        public void onSuccess(List<Episode> otakuEpisodes) {
                            List<Episode> filtered = filterAccurateEpisodes(otakuEpisodes);
                            if (!filtered.isEmpty()) {
                                applyLoadedEpisodes(null, filtered);
                            } else {
                                mainHandler.post(DetailActivity.this::triggerAutoPlayIfPending);
                            }
                        }

                        @Override
                        public void onError(Throwable t) {
                            mainHandler.post(DetailActivity.this::triggerAutoPlayIfPending);
                        }
                    });
                } else {
                    mainHandler.post(DetailActivity.this::triggerAutoPlayIfPending);
                }
            }

            @Override
            public void onError(Throwable t) {
                mainHandler.post(() -> {
                    if (pbEpisodesLoading != null) pbEpisodesLoading.setVisibility(View.GONE);
                    triggerAutoPlayIfPending();
                });
            }
        });
    }

    private void triggerAutoPlayIfPending() {
        if (!pendingAutoPlay || isFinishing() || isDestroyed()) return;
        pendingAutoPlay = false;
        if (!episodeList.isEmpty()) {
            startPlaybackAtLastOrFirst();
        }
    }

    private boolean isTokuplay() {
        return anime != null && anime.slug != null && anime.slug.startsWith("tokuplay:");
    }

    private void applyLoadedEpisodes(String matchedSlug, List<Episode> filtered) {
        if (filtered == null || filtered.isEmpty()) return;
        if (matchedSlug != null && !matchedSlug.isEmpty()) {
            StreamResolver.cacheSlug(anime.slug, matchedSlug);
            if (anime.id > 0) StreamResolver.cacheSlug(String.valueOf(anime.id), matchedSlug);
        }
        FeedCache.getInstance(this).saveEpisodeList(anime.slug, filtered);
        mainHandler.post(() -> {
            if (pbEpisodesLoading != null) pbEpisodesLoading.setVisibility(View.GONE);
            anime.airedEpisodesCount = filtered.size();
            setupEpisodeData(filtered);

            if (PlaybackDataHolder.hasData() && PlaybackDataHolder.getAnime() != null &&
                    (PlaybackDataHolder.getAnime().id == anime.id || anime.slug.equals(PlaybackDataHolder.getAnime().slug))) {
                PlaybackDataHolder.set(anime, allEpisodeList, PlaybackDataHolder.getIndex());
            }
            triggerAutoPlayIfPending();
        });
    }

    private void applyRelationsResult(AniListClient.RelationsResult result) {
        if (result == null) return;
        cachedRelationsResult = result;
        if (result.seasons != null && !result.seasons.isEmpty()) {
            if (seasonsAdapter != null) seasonsAdapter.setData(result.seasons);
            if (tvRelatedSeasonsCount != null) {
                tvRelatedSeasonsCount.setText(getString(R.string.detail_series_count_format, result.seasons.size()));
            }
            if (layoutRelatedSeasons != null) {
                layoutRelatedSeasons.setVisibility(View.VISIBLE);
            }
        } else if (layoutRelatedSeasons != null) {
            layoutRelatedSeasons.setVisibility(View.GONE);
        }

        if (result.movies != null && !result.movies.isEmpty()) {
            if (moviesAdapter != null) moviesAdapter.setData(result.movies);
            if (tvRelatedMoviesCount != null) {
                tvRelatedMoviesCount.setText(getString(R.string.detail_movies_count_format, result.movies.size()));
            }
            if (layoutRelatedMovies != null) {
                layoutRelatedMovies.setVisibility(View.VISIBLE);
            }
        } else if (layoutRelatedMovies != null) {
            layoutRelatedMovies.setVisibility(View.GONE);
        }
    }

    private void loadRelations() {
        AniListClient.RelationsResult cachedRel = FeedCache.getInstance(this).getCachedRelations(anime.id);
        if (cachedRel != null) {
            applyRelationsResult(cachedRel);
            if (FeedCache.getInstance(this).isRelationsFresh(anime.id)) {
                return;
            }
        }

        String queryTitle = (anime.title != null && !anime.title.isEmpty() && !"null".equalsIgnoreCase(anime.title))
                ? anime.title : anime.romajiTitle;

        AniListClient.getRelations(anime.id, queryTitle, new AniListClient.Callback<AniListClient.RelationsResult>() {
            @Override
            public void onSuccess(AniListClient.RelationsResult result) {
                if (result != null) {
                    FeedCache.getInstance(DetailActivity.this).saveRelations(anime.id, result);
                }
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (result != null) {
                        applyRelationsResult(result);
                    } else if (cachedRel == null) {
                        if (layoutRelatedSeasons != null) layoutRelatedSeasons.setVisibility(View.GONE);
                        if (layoutRelatedMovies != null) layoutRelatedMovies.setVisibility(View.GONE);
                    }
                });
            }

            @Override
            public void onError(Throwable t) {
                mainHandler.post(() -> {
                    if (cachedRel == null) {
                        if (layoutRelatedSeasons != null) layoutRelatedSeasons.setVisibility(View.GONE);
                        if (layoutRelatedMovies != null) layoutRelatedMovies.setVisibility(View.GONE);
                    }
                });
            }
        });
    }

    private void startPlaybackAtLastOrFirst() {
        if (allEpisodeList.isEmpty()) {
            Toast.makeText(this, R.string.detail_loading_episodes, Toast.LENGTH_SHORT).show();
            return;
        }

        Episode targetEp = allEpisodeList.get(0);
        if (lastWatchedEp > 0) {
            MenatapDatabase.PlaybackProgress prog = MenatapDatabase.getInstance(this).getEpisodeProgress(anime.slug, lastWatchedEp);
            int targetEpNum = lastWatchedEp;
            if (!prog.shouldResume() && prog.durationMs > 0 && prog.progressMs >= prog.durationMs - 30_000) {
                targetEpNum = lastWatchedEp + 1;
            }
            for (Episode ep : allEpisodeList) {
                if (ep.number == targetEpNum) {
                    targetEp = ep;
                    break;
                }
            }
        }
        launchPlayerForEpisode(targetEp);
    }

    private void launchPlayerForEpisode(Episode targetEp) {
        if (targetEp == null || allEpisodeList.isEmpty()) return;

        int targetIndex = 0;
        for (int i = 0; i < allEpisodeList.size(); i++) {
            if (allEpisodeList.get(i).number == targetEp.number) {
                targetIndex = i;
                break;
            }
        }

        PlaybackDataHolder.set(anime, allEpisodeList, targetIndex);

        Intent intent = new Intent(this, PlayerActivity.class);
        if (anime != null) {
            intent.putExtra("slug", anime.slug);
        }
        intent.putExtra("selectedIndex", targetIndex);
        intent.putExtra("startedInLandscape",
                !id.shisen.app.ui.player.PlayerKeys.isTv()
                        && getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE);
        startActivity(intent);
        id.shisen.app.util.MotionHelper.applyPlayerEnter(this);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this).removeListener(downloadListener);
        if (isFinishing()) {
            DetailDataHolder.clear();
        }
    }
}
