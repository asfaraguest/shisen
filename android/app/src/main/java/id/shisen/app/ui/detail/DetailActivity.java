package id.shisen.app.ui.detail;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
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
import id.shisen.app.data.service.OtakudesuScraper;
import id.shisen.app.data.service.StreamResolver;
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
    private TextView tvSynopsis;
    private TextView tvSynopsisToggle;
    private Button btnPlayPrimary;
    private Button btnBookmark;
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
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private int lastWatchedEp = 0;
    private boolean isSynopsisExpanded = false;
    private boolean pendingAutoPlay = false;
    private AniListClient.RelationsResult cachedRelationsResult;
    private String lastSynopsisSource = null;
    private String lastSynopsisTargetLang = null;
    private int synopsisBindSeq = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);
        SystemUiHelper.applySystemBarsTheme(this);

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

        FeedCache.getInstance(this).hydrateAnime(anime);
        FeedCache.syncAiringProgress(anime);
        FeedCache.getInstance(this).saveAnimeMeta(anime);
        DetailDataHolder.setAnime(anime);

        initViews();
        setupWindowInsets();
        bindAnimeData();
        setupEpisodeRecycler();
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
        SystemUiHelper.applySystemBarsTheme(this);
        applyDetailTheme();
        updateBookmarkUI();
        refreshWatchedStates();
        refreshDownloadStates();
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
        btnBack = findViewById(R.id.btn_detail_back);
        tvTitle = findViewById(R.id.tv_detail_title);
        tvRomaji = findViewById(R.id.tv_detail_romaji);
        tvMeta = findViewById(R.id.tv_detail_meta);
        tvSchedule = findViewById(R.id.tv_detail_schedule);
        tvGenres = findViewById(R.id.tv_detail_genres);
        tvSynopsis = findViewById(R.id.tv_detail_synopsis);
        tvSynopsisToggle = findViewById(R.id.tv_synopsis_toggle);
        btnPlayPrimary = findViewById(R.id.btn_play_primary);
        btnBookmark = findViewById(R.id.btn_toggle_bookmark);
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
            finish();
        });

        btnBookmark.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            FeedCache.getInstance(this).saveAnimeMeta(anime);
            MenatapDatabase.getInstance(this).toggleBookmark(anime);
            updateBookmarkUI();
        });

        btnPlayPrimary.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            startPlaybackAtLastOrFirst();
        });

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
        }

        applyDetailTheme();
        if (btnPlayPrimary != null) {
            btnPlayPrimary.post(btnPlayPrimary::requestFocus);
        }
    }

    private void applyDetailTheme() {
        boolean sao = AnimeThemeManager.isMobileSaoEnabled();
        boolean tensura = !id.shisen.app.ui.player.PlayerKeys.isTv() && AnimeThemeManager.isTensuraTheme(this);
        boolean liquidGlass = !id.shisen.app.ui.player.PlayerKeys.isTv() && AnimeThemeManager.isLiquidGlassTheme(this);
        boolean classic = !id.shisen.app.ui.player.PlayerKeys.isTv() && AnimeThemeManager.isClassicTheme(this);
        int accent = AnimeThemeManager.getPrimaryAccentColor(this);
        int surface = AnimeThemeManager.getSurfaceColor(this);
        int border = AnimeThemeManager.getBorderColor(this);
        float d = getResources().getDisplayMetrics().density;

        View scrim = findViewById(R.id.view_detail_gradient_scrim);
        if (layoutDetailRoot != null) {
            if (scrim == null) {
                // Mode landscape 2-panel pakai kanvas gelap #060912 agar backdrop & scrim horizontal persis Shisen-TV
                layoutDetailRoot.setBackgroundColor(0xFF060912);
            } else if (sao) {
                layoutDetailRoot.setBackground(AnimeThemeManager.createSaoCanvasDrawable(this));
            } else if (liquidGlass) {
                layoutDetailRoot.setBackground(AnimeThemeManager.createLiquidGlassCanvasDrawable(this));
            } else {
                layoutDetailRoot.setBackgroundResource(AnimeThemeManager.getCanvasBackgroundResId(this));
            }
        }
        if (ivBackdrop instanceof id.shisen.app.ui.widget.FadingPosterImageView) {
            ((id.shisen.app.ui.widget.FadingPosterImageView) ivBackdrop)
                    .setBottomFadeEnabled(scrim != null && (tensura || liquidGlass), 0.44f);
        }
        if (scrim != null) {
            if (tensura || liquidGlass) {
                scrim.setVisibility(View.GONE);
            } else {
                scrim.setVisibility(View.VISIBLE);
                scrim.setBackground(AnimeThemeManager.createDetailHeroScrimDrawable(this));
            }
            View scrollContent = findViewById(R.id.layout_detail_scroll_content);
            if (scrollContent != null) {
                scrollContent.setBackground(sao ? AnimeThemeManager.createDetailScrollGradientDrawable(this) : null);
            }
        } else if (sao) {
            View backdropContainer = findViewById(R.id.fl_detail_backdrop_container);
            if (backdropContainer instanceof android.view.ViewGroup
                    && ((android.view.ViewGroup) backdropContainer).getChildCount() > 1) {
                View landScrim = ((android.view.ViewGroup) backdropContainer).getChildAt(1);
                landScrim.setBackground(AnimeThemeManager.createDetailLandscapeScrimDrawable(this));
            }
        }
        if (btnBack != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnBack, AnimeThemeManager.createFrostedIconButtonDrawable(this));
            if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
                btnBack.setImageTintList(android.content.res.ColorStateList.valueOf(accent));
            }
        }
        if (btnPlayPrimary != null) {
            btnPlayPrimary.setBackgroundTintList(null);
            if (sao || tensura || liquidGlass) {
                btnPlayPrimary.setStateListAnimator(null);
                if (btnPlayPrimary instanceof com.google.android.material.button.MaterialButton) {
                    com.google.android.material.button.MaterialButton playMb =
                            (com.google.android.material.button.MaterialButton) btnPlayPrimary;
                    playMb.setCornerRadius((tensura || liquidGlass || classic) ? Math.round(22f * d) : 0);
                    playMb.setStrokeWidth(0);
                    playMb.setIconTint(android.content.res.ColorStateList.valueOf(liquidGlass ? 0xFFF0FAFF : 0xFF051224));
                }
            } else if (classic && btnPlayPrimary instanceof com.google.android.material.button.MaterialButton) {
                ((com.google.android.material.button.MaterialButton) btnPlayPrimary).setCornerRadius(Math.round(22f * d));
            }
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnPlayPrimary, AnimeThemeManager.createFrostedGlassButtonDrawable(this, true, true));
            btnPlayPrimary.setTextColor((sao || tensura) ? 0xFF051224 : Color.WHITE);
        }
        if (btnBookmark != null) {
            if (anime != null) {
                updateBookmarkUI();
            } else {
                btnBookmark.setBackgroundTintList(null);
                if (sao || tensura || liquidGlass || classic) {
                    btnBookmark.setStateListAnimator(null);
                    if (btnBookmark instanceof com.google.android.material.button.MaterialButton) {
                        com.google.android.material.button.MaterialButton bmMb =
                                (com.google.android.material.button.MaterialButton) btnBookmark;
                        bmMb.setCornerRadius((tensura || liquidGlass || classic) ? Math.round(22f * d) : 0);
                        bmMb.setStrokeWidth(0);
                    }
                }
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnBookmark, AnimeThemeManager.createFrostedGlassButtonDrawable(this, false, false));
                btnBookmark.setTextColor(ContextCompat.getColor(this, R.color.text_frost_bright));
            }
        }

        com.google.android.material.card.MaterialCardView cardPoster = findViewById(R.id.card_detail_poster);
        if (cardPoster != null) {
            boolean fullBleedCover = findViewById(R.id.fl_detail_left_cover) != null;
            cardPoster.setCardBackgroundColor(surface);
            if (fullBleedCover) {
                cardPoster.setRadius(0f);
                cardPoster.setCardElevation(0f);
                cardPoster.setStrokeWidth(0);
            } else {
                cardPoster.setStrokeColor(liquidGlass ? border : AnimeThemeManager.withAlpha(accent, sao ? 0x80 : 0x99));
                if (sao) {
                    cardPoster.setRadius(0f);
                    cardPoster.setCardElevation(0f);
                    cardPoster.setStrokeWidth(Math.max(1, Math.round(d)));
                } else if (tensura || liquidGlass || classic) {
                    cardPoster.setRadius((liquidGlass ? 16f : 12f) * d);
                    cardPoster.setCardElevation(classic ? 6f * d : 0f);
                    cardPoster.setStrokeWidth(Math.max(1, Math.round(d)));
                }
            }
        }
        com.google.android.material.card.MaterialCardView cardSynopsis = findViewById(R.id.card_detail_synopsis);
        if (cardSynopsis != null) {
            cardSynopsis.setCardBackgroundColor(surface);
            cardSynopsis.setStrokeColor(sao ? AnimeThemeManager.withAlpha(border, 0x66) : border);
            if (sao) {
                cardSynopsis.setRadius(0f);
                cardSynopsis.setCardElevation(0f);
                cardSynopsis.setStrokeWidth(Math.max(1, Math.round(d)));
            } else if (tensura || liquidGlass || classic) {
                cardSynopsis.setRadius((liquidGlass ? 16f : 12f) * d);
                cardSynopsis.setCardElevation(0f);
                cardSynopsis.setStrokeWidth(Math.max(1, Math.round(d)));
            }
        }

        if (tvMeta != null) tvMeta.setTextColor(accent);
        if (tvSynopsisToggle != null) tvSynopsisToggle.setTextColor(accent);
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
        if (pbEpisodesLoading != null) {
            pbEpisodesLoading.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(accent));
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
                View leftCover = findViewById(R.id.fl_detail_left_cover);
                View scrollLeft = findViewById(R.id.scroll_detail_left);
                if (leftCover != null) {
                    if (btnBack != null && btnBack.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) btnBack.getLayoutParams();
                        lp.topMargin = (int) (8 * density) + topInset;
                        lp.leftMargin = (int) (8 * density) + leftInset;
                        btnBack.setLayoutParams(lp);
                    }
                    if (scrollLeft != null) {
                        scrollLeft.setPadding(
                                (int) (10 * density) + leftInset,
                                (int) (8 * density),
                                (int) (10 * density),
                                (int) (12 * density) + bottomInset
                        );
                    }
                } else if (scrollLeft != null) {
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
            tvGenres.setText(gb.toString());
            tvGenres.setVisibility(View.VISIBLE);
        } else {
            tvGenres.setVisibility(View.GONE);
        }

        if (anime.synopsis != null && !anime.synopsis.isEmpty() && !"null".equalsIgnoreCase(anime.synopsis)) {
            String clean = Html.fromHtml(anime.synopsis, Html.FROM_HTML_MODE_LEGACY).toString().trim();
            bindSynopsis(clean);
        } else {
            lastSynopsisSource = null;
            lastSynopsisTargetLang = null;
            tvSynopsis.setText(R.string.detail_synopsis_empty);
        }

        updateBookmarkUI();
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

    private void updateBookmarkUI() {
        if (btnBookmark == null || anime == null) return;
        boolean bookmarked = MenatapDatabase.getInstance(this).isBookmarked(anime.slug);
        btnBookmark.setBackgroundTintList(null);
        if (AnimeThemeManager.isMobileSaoEnabled()) {
            btnBookmark.setStateListAnimator(null);
            if (btnBookmark instanceof com.google.android.material.button.MaterialButton) {
                com.google.android.material.button.MaterialButton bmMb =
                        (com.google.android.material.button.MaterialButton) btnBookmark;
                bmMb.setCornerRadius(0);
                bmMb.setStrokeWidth(0);
            }
        }
        AnimeThemeManager.applyBackgroundPreservingPadding(
                btnBookmark, AnimeThemeManager.createFrostedGlassButtonDrawable(this, false, bookmarked));
        if (bookmarked) {
            btnBookmark.setText(getString(R.string.detail_saved));
            btnBookmark.setTextColor(AnimeThemeManager.getPrimaryAccentColor(this));
        } else {
            btnBookmark.setText(getString(R.string.detail_favorite));
            btnBookmark.setTextColor(ContextCompat.getColor(this, R.color.text_frost_bright));
        }
    }

    public static int calculateEpisodeSpan(int widthPixels, float density) {
        float safeDensity = Math.max(1.0f, density);
        int widthDp = (int) (widthPixels / safeDensity);
        if (widthDp >= 900) return 6;
        if (widthDp >= 600) return 4;
        return 3;
    }

    private int calculateEpisodeSpan() {
        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            return 5;
        }
        int orientation = getResources().getConfiguration().orientation;
        if (orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
            float safeDensity = Math.max(1.0f, getResources().getDisplayMetrics().density);
            int widthDp = (int) (getResources().getDisplayMetrics().widthPixels / safeDensity);
            int rightPanelDp = Math.max(300, widthDp - 280);
            if (rightPanelDp >= 640) return 6;
            if (rightPanelDp >= 440) return 5;
            return 4;
        }
        return calculateEpisodeSpan(getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().density);
    }

    private void setupEpisodeRecycler() {
        episodeAdapter = new EpisodeAdapter(this);
        GridLayoutManager glm = new GridLayoutManager(this, calculateEpisodeSpan());
        rvEpisodes.setLayoutManager(glm);
        rvEpisodes.setAdapter(episodeAdapter);

        episodeAdapter.setListener((episode, position) -> launchPlayerForEpisode(episode));
        episodeAdapter.setLongClickListener((episode, position) -> showEpisodeActionDialog(episode));
        refreshDownloadStates();
    }

    private void refreshDownloadStates() {
        if (episodeAdapter == null || anime == null || anime.slug == null) return;
        java.util.List<MenatapDatabase.DownloadRecord> list =
                MenatapDatabase.getInstance(this).getDownloadsByAnime(anime.slug);
        java.util.Map<Integer, MenatapDatabase.DownloadRecord> map = new java.util.HashMap<>();
        for (MenatapDatabase.DownloadRecord rec : list) {
            map.put(rec.epNumber, rec);
        }
        episodeAdapter.setDownloadMap(map);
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
            actions.add(() -> {
                Toast.makeText(this, getString(R.string.download_toast_started, ep.number), Toast.LENGTH_SHORT).show();
                id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this)
                        .enqueueDownload(anime, ep, (started, msg) -> {
                            if (!started && msg != null && !isFinishing()) {
                                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                            }
                        });
            });
        }

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Episode " + ep.number)
                .setItems(labels.toArray(new String[0]), (d, which) -> {
                    if (which >= 0 && which < actions.size()) {
                        actions.get(which).run();
                    }
                })
                .show();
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
        applyDetailTheme();
        setupWindowInsets();
        bindAnimeData();
        setupEpisodeRecycler();
        if (!allEpisodeList.isEmpty()) {
            setupEpisodeData(new ArrayList<>(allEpisodeList));
        } else if (pbEpisodesLoading != null) {
            pbEpisodesLoading.setVisibility(View.VISIBLE);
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

    private void refreshWatchedStates() {
        lastWatchedEp = MenatapDatabase.getInstance(this).getLastWatchedEpisode(anime.slug);
        java.util.Set<Integer> watchedSet = MenatapDatabase.getInstance(this).getWatchedEpisodeNumbers(anime.slug);
        for (Episode ep : allEpisodeList) {
            ep.isWatched = watchedSet.contains(ep.number);
        }
        for (Episode ep : episodeList) {
            ep.isWatched = watchedSet.contains(ep.number);
        }
        episodeAdapter.notifyDataSetChanged();

        if (allEpisodeList.isEmpty()) {
            boolean isNotYet = "NOT_YET_RELEASED".equalsIgnoreCase(anime.status) ||
                    (("RELEASING".equalsIgnoreCase(anime.status) || "AIRING".equalsIgnoreCase(anime.status)) && anime.nextAiringEpisode == 1 && anime.airedEpisodesCount == 0);
            if (isNotYet) {
                btnPlayPrimary.setText(getString(R.string.detail_not_aired));
            } else {
                btnPlayPrimary.setText(getString(R.string.detail_not_available));
            }
            btnPlayPrimary.setEnabled(false);
            btnPlayPrimary.setAlpha(0.5f);
            if (btnPlayPrimary.hasFocus()) {
                if (btnBookmark != null && btnBookmark.isFocusable()) {
                    btnBookmark.requestFocus();
                } else if (btnBack != null) {
                    btnBack.requestFocus();
                }
            }
        } else {
            btnPlayPrimary.setEnabled(true);
            btnPlayPrimary.setAlpha(1.0f);
            if (lastWatchedEp > 0) {
                MenatapDatabase.PlaybackProgress prog = MenatapDatabase.getInstance(this).getEpisodeProgress(anime.slug, lastWatchedEp);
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
        refreshWatchedStates();
        refreshDownloadStates();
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
    }

    private void renderRangeTabs(int chunkCount) {
        if (layoutEpisodeRanges == null) return;
        layoutEpisodeRanges.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int padH = (int) (14 * density);
        int padV = (int) (6 * density);
        int marginH = (int) (4 * density);

        for (int i = 0; i < chunkCount; i++) {
            final int rangeIdx = i;
            int startEp = i * RANGE_CHUNK_SIZE + 1;
            int endEp = Math.min((i + 1) * RANGE_CHUNK_SIZE, allEpisodeList.size());

            TextView tab = new TextView(this);
            tab.setText(startEp + " - " + endEp);
            tab.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
            tab.setTypeface(android.graphics.Typeface.create("sans-serif-bold", android.graphics.Typeface.BOLD));
            tab.setGravity(android.view.Gravity.CENTER);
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
                            return true;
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
        float density = getResources().getDisplayMetrics().density;
        int accent = AnimeThemeManager.getPrimaryAccentColor(this);
        int surface = AnimeThemeManager.getSurfaceColor(this);
        int border = AnimeThemeManager.getBorderColor(this);

        float tabRadius = AnimeThemeManager.isMobileSaoEnabled() ? 0f : 8 * density;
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

    private void loadAccurateEpisodes() {
        FeedCache.syncAiringProgress(anime);
        boolean isReleasing = "RELEASING".equalsIgnoreCase(anime.status) || "AIRING".equalsIgnoreCase(anime.status);
        boolean isNotYetReleased = "NOT_YET_RELEASED".equalsIgnoreCase(anime.status) ||
                (isReleasing && anime.nextAiringEpisode == 1 && anime.airedEpisodesCount == 0);

        if (isNotYetReleased) {
            setupEpisodeData(new ArrayList<>());
            if (pbEpisodesLoading != null) pbEpisodesLoading.setVisibility(View.GONE);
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
        boolean hasValidEpIds = false;
        if (hasCachedEps) {
            for (Episode ep : cachedEps) {
                if (ep != null && ep.epId != null && !ep.epId.isEmpty()) {
                    hasValidEpIds = true;
                    break;
                }
            }
            anime.airedEpisodesCount = Math.max(anime.airedEpisodesCount, cachedEps.size());
            setupEpisodeData(cachedEps);
            if (pbEpisodesLoading != null) pbEpisodesLoading.setVisibility(View.GONE);

            // Jika anime tamat (FINISHED) dan memiliki provider epId valid -> skip scraping 100%!
            if ("FINISHED".equalsIgnoreCase(anime.status) && hasValidEpIds && cachedEps.size() >= safeAiredCount) {
                triggerAutoPlayIfPending();
                return;
            }

            // Jika anime on-going, cache sudah lengkap hingga episode terakhir tayang, dan belum jam rilis berikutnya -> skip!
            long nowSec = System.currentTimeMillis() / 1000L;
            if (cachedEps.size() >= safeAiredCount && anime.airingAt > 0 && nowSec < anime.airingAt && hasValidEpIds) {
                triggerAutoPlayIfPending();
                return;
            }
        }

        if (!hasCachedEps) {
            List<Episode> dummyList = new ArrayList<>();
            for (int i = 1; i <= safeAiredCount; i++) {
                Episode ep = new Episode(i);
                ep.slug = anime.slug + "-episode-" + i;
                dummyList.add(ep);
            }
            setupEpisodeData(dummyList);
            if (pbEpisodesLoading != null) pbEpisodesLoading.setVisibility(View.VISIBLE);
        }

        // TIER 1: HiAnime Search & Accurate Episode Fetch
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

    // TIER 2 Fallback: AniChan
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

    // TIER 3 Fallback: Otakudesu
    private void fetchOtakudesuFallback() {
        String cleanTitle = (anime.romajiTitle != null && !anime.romajiTitle.isEmpty() && !"null".equalsIgnoreCase(anime.romajiTitle))
                ? anime.romajiTitle : anime.title;
        final String searchTitle = cleanTitle.replaceAll("(?i)(season|part|s\\d+|2nd|3rd|4th)\\b", "").trim();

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
