package id.shisen.app.ui.player;

import java.io.Serializable;
import java.util.ArrayList;

import androidx.appcompat.app.AlertDialog;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.app.RemoteAction;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.app.Dialog;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import androidx.core.graphics.ColorUtils;
import id.shisen.app.util.AnimeThemeManager;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Rational;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.ForwardingPlayer;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.ForwardingAudioSink;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.upstream.DefaultAllocator;
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter;
import androidx.media3.session.MediaSession;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.DefaultTimeBar;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.TimeBar;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import id.shisen.app.R;
import id.shisen.app.data.db.MenatapDatabase;
import id.shisen.app.data.subtitle.KitsunekkoClient;
import id.shisen.app.data.model.Anime;
import id.shisen.app.data.model.Episode;
import id.shisen.app.data.model.StreamSource;
import id.shisen.app.data.model.SubtitleTrack;
import id.shisen.app.data.service.AniSkipClient;
import id.shisen.app.data.service.HttpClientProvider;
import id.shisen.app.data.service.NetworkConfig;
import id.shisen.app.data.service.StreamResolver;
import id.shisen.app.data.subtitle.AiSubtitleService;
import id.shisen.app.data.subtitle.AnimeToshoClient;
import id.shisen.app.data.subtitle.AudioSpeechSyncEngine;
import id.shisen.app.data.subtitle.GtxTranslator;
import id.shisen.app.data.subtitle.OpenSubtitlesClient;
import id.shisen.app.data.subtitle.SubtitleCue;
import id.shisen.app.data.subtitle.SubtitleManager;
import id.shisen.app.data.subtitle.SubtitleMergeEngine;
import id.shisen.app.data.subtitle.SubtitleParser;
import id.shisen.app.ui.adapter.AnimeAdapter;
import id.shisen.app.ui.adapter.EpisodeAdapter;
import id.shisen.app.ui.dialog.SettingsDialog;
import id.shisen.app.util.AppSettings;
import id.shisen.app.util.HapticHelper;
import id.shisen.app.util.ImageLoader;
import id.shisen.app.util.LocaleHelper;
import id.shisen.app.util.SystemUiHelper;
import okhttp3.OkHttpClient;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PlayerActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    private static final int REQUEST_CODE_PICK_SUBTITLE = 4042;

    private FrameLayout flPlayerWrapper;
    private PlayerView playerView;
    private Button btnSkipOpEd;
    private ImageButton btnScreenLock;
    private View layoutSafetyUnlock;
    private final Runnable hideSafetyUnlockRunnable = this::hideSafetyUnlockPill;
    private LinearLayout layoutBuffering;
    private ProgressBar pbBuffering;
    private TextView tvBufferingText;
    private TextView tvSubtitles;

    // HUD & Gestures
    private LinearLayout hudHoldSpeed;
    private TextView tvHoldSpeedIcon;
    private TextView tvHoldSpeedText;
    private LinearLayout hudOsd;
    private TextView tvOsdIcon;
    private ProgressBar pbOsdBar;
    private TextView tvOsdVal;
    private TextView tvRippleLeft;
    private TextView tvRippleRight;

    private ScaleGestureDetector scaleGestureDetector;
    private GestureDetector gestureDetector;
    private int activeGestureZone = 0; // 0 = none, 1 = brightness, 2 = volume
    private boolean isHoldingSpeed = false;
    private boolean isHoldingRewind = false;
    private float currentBrightness = -1f;
    private int lastHapticStep = -1;
    private MediaSession mediaSession;
    private final Handler gestureHandler = new Handler(Looper.getMainLooper());
    private final Runnable holdRewindRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isHoldingRewind || player == null) return;
            long curPos = player.getCurrentPosition();
            long newPos = Math.max(0, curPos - 2000);
            player.seekTo(newPos);
            HapticHelper.performTick(playerView);
            if (isHoldingRewind) {
                gestureHandler.postDelayed(this, 250);
            }
        }
    };

    // Landscape Top Bar
    private LinearLayout layoutTopBar;
    private ImageButton btnPlayerBack;
    private TextView tvPlayerTitle;
    private TextView tvSubStatus;
    private TextView tvTopQuality;
    private TextView tvPlayerClock;
    private Button btnAspect;
    private Button btnQuality;
    private Button btnSpeed;
    private Button btnSubSelector;

    // Portrait Mode Bottom Panel
    private LinearLayout layoutPortraitBottom;
    private View viewPlayerSeamDivider;
    private View layoutPortraitHeaderCard;
    private com.google.android.material.card.MaterialCardView cardPortraitPoster;
    private com.google.android.material.card.MaterialCardView cardPortraitSynopsis;
    private ImageView ivPortraitPoster;
    private ImageButton btnPortraitBack;
    private TextView tvPortraitAnimeTitle;
    private TextView tvPortraitCurrentEp;
    private TextView tvPortraitMeta;
    private TextView tvPortraitSynopsis;
    private TextView tvPortraitSynopsisToggle;
    private Button btnPortraitSub;
    private Button btnPortraitQuality;
    private Button btnPortraitSpeed;
    private Button btnPortraitServer;
    private Button btnPortraitPip;
    private Button btnPortraitFullscreen;
    private TextView tvPortraitEpCount;
    private Button btnPortraitSort;
    private RecyclerView rvPortraitEpisodes;
    private boolean isPortraitSynopsisExpanded = false;
    private int portraitTopInset = 0;
    private int landscapeInsetLeft = 0;
    private int landscapeInsetRight = 0;
    private int landscapeInsetBottom = 0;
    private int portraitSynopsisSeq = 0;
    private final id.shisen.app.data.download.EpisodeDownloadManager.DownloadListener portraitDownloadListener =
            this::refreshPortraitDownloads;

    // PiP Remote Action Constants
    private static final String ACTION_PIP_CONTROL = "id.shisen.app.PIP_CONTROL";
    private static final String EXTRA_PIP_ACTION = "pip_action";
    private static final int PIP_ACTION_REWIND = 1;
    private static final int PIP_ACTION_PLAY_PAUSE = 2;
    private static final int PIP_ACTION_FORWARD = 3;
    private BroadcastReceiver pipReceiver;
    private boolean pipReceiverRegistered = false;
    private BroadcastReceiver timeTickReceiver;
    private boolean timeTickReceiverRegistered = false;
    private androidx.activity.result.ActivityResultLauncher<String> postNotificationLauncher;

    // ExoPlayer Built-in Controller Buttons (Tatap OG Parity)
    private View btnExoPlayPause;
    private View btnExoRew;
    private View btnExoFfwd;
    private View btnExoNext;
    private View btnExoPrev;
    private View btnExoSub;
    private View btnExoPip;
    private View btnExoSettings;
    private View btnExoFullscreen;

    private ExoPlayer player;
    private ForwardingPlayer forwardingPlayer;
    private Anime anime;
    private final List<Episode> episodeList = new ArrayList<>();
    private int currentIndex = 0;
    private int streamRetryAttempts = 0;
    private int serverFailoverCount = 0;
    private int streamLoadSeq = 0;
    private EpisodeAdapter episodeAdapter;
    private static final ExecutorService dbExecutor = Executors.newSingleThreadExecutor();
    private long lastHistorySaveTime = 0;
    private long lastHistorySavePosition = -1;

    private boolean isSortAscending = true;

    private volatile AniSkipClient.SkipResult currentSkipTimes;
    private boolean hasAutoSkippedIntro = false;
    private boolean hasAutoSkippedOutro = false;
    private final Handler progressHandler = new Handler(Looper.getMainLooper());
    private Runnable progressRunnable;
    private final Handler autoHideHandler = new Handler(Looper.getMainLooper());
    private final Handler subtitleHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSubLoadRunnable;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Handler sleepTimerHandler = new Handler(Looper.getMainLooper());
    private long sleepTimerEndElapsedMs = 0L;
    private boolean sleepTimerEndOfEpisode = false;
    private int sleepTimerPresetMinutes = 0; // 0=off, >0=menit, -1=akhir episode
    private TextView tvSleepTimerRowValue;
    private final Runnable sleepTimerTickRunnable = new Runnable() {
        @Override
        public void run() {
            if (isFinishing() || isDestroyed() || sleepTimerEndElapsedMs <= 0L) return;
            long remainingMs = sleepTimerEndElapsedMs - android.os.SystemClock.elapsedRealtime();
            if (remainingMs <= 0L) {
                sleepTimerEndElapsedMs = 0L;
                sleepTimerPresetMinutes = 0;
                expireSleepTimer();
                return;
            }
            if (activeQsDialog != null && activeQsDialog.isShowing() && tvSleepTimerRowValue != null) {
                tvSleepTimerRowValue.setText(formatSleepRemaining(remainingMs));
            }
            sleepTimerHandler.postDelayed(this, 1000L);
        }
    };

    private float currentSpeed = 1.0f;
    private boolean isScreenLocked = false;
    private boolean isControllerVisible = false;
    private int currentResizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT;
    private String preferredServer = "miruro";
    private boolean isActivityRunning = false;
    private boolean startedInLandscape = false;
    private int lastAppliedOrientation = Configuration.ORIENTATION_UNDEFINED;

    private StreamSource currentStreamSource = null;
    private String lastAppliedQualityKey = "";
    private AudioManager audioManager;
    private float currentVolumeFraction = 0.5f;

    // Multi-source Subtitle Manager
    private SubtitleManager subtitleManager;
    private AudioSpeechSyncEngine audioSyncEngine;
    private volatile boolean manualSyncOverride = false;
    private TextView tvActiveSyncOffset;
    private TextView tvActiveSyncStatus;
    private Dialog currentShowingDialog;
    private Dialog activeQsDialog;

    private final Runnable subtitleSyncRunnable = new Runnable() {
        @Override
        public void run() {
            try {
                if (player != null && subtitleManager != null) {
                    int pbState = player.getPlaybackState();
                    boolean playerActive = pbState != Player.STATE_IDLE && pbState != Player.STATE_ENDED;
                    if (playerActive && subtitleManager.isSubEnabled()) {
                        String text = subtitleManager.getCurrentText(player.getCurrentPosition());
                        if (text != null && !text.isEmpty()) {
                            boolean textChanged = !text.equals(tvSubtitles.getText().toString());
                            if (textChanged) {
                                tvSubtitles.setText(text);
                            }
                            boolean becameVisible = tvSubtitles.getVisibility() != View.VISIBLE;
                            if (becameVisible) {
                                tvSubtitles.setVisibility(View.VISIBLE);
                                tvSubtitles.bringToFront();
                                if (layoutTopBar != null && layoutTopBar.getVisibility() == View.VISIBLE) {
                                    layoutTopBar.bringToFront();
                                }
                            }
                            if (textChanged || becameVisible) {
                                tvSubtitles.requestLayout();
                                tvSubtitles.invalidate();
                            }
                        } else {
                            if (tvSubtitles.getText().length() > 0) tvSubtitles.setText("");
                            if (tvSubtitles.getVisibility() != View.GONE) {
                                tvSubtitles.setVisibility(View.GONE);
                            }
                        }
                    } else {
                        if (tvSubtitles.getText().length() > 0) tvSubtitles.setText("");
                        if (tvSubtitles.getVisibility() != View.GONE) {
                            tvSubtitles.setVisibility(View.GONE);
                        }
                    }
                }
            } catch (Throwable ignored) {}
            if (isActivityRunning) {
                subtitleHandler.postDelayed(this, 50);
            }
        }
    };

    private void updateKeepScreenOn(boolean keepOn) {
        if (keepOn) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        if (playerView != null) {
            playerView.setKeepScreenOn(keepOn);
        }
    }

    private void expireSleepTimer() {
        if (isFinishing() || isDestroyed()) return;
        updateKeepScreenOn(false);
        stopProgressTracker();
        if (player != null) {
            if (player.isPlaying()) {
                player.pause();
            }
            // Jangan timpa clearEpisodeProgress yang sudah dijadwalkan saat STATE_ENDED
            if (player.getPlaybackState() != Player.STATE_ENDED) {
                saveCurrentPlayback(true);
            }
            try {
                player.stop();
            } catch (Throwable ignored) {}
        }
        if (mediaSession != null) {
            PlaybackService.setActiveSession(null);
            try {
                mediaSession.release();
            } catch (Throwable ignored) {}
            mediaSession = null;
        }
        try {
            stopService(new Intent(this, PlaybackService.class));
        } catch (Throwable ignored) {}
        if (playerView != null) {
            playerView.setPlayer(null);
        }
        if (player != null) {
            try {
                player.release();
            } catch (Throwable ignored) {}
            player = null;
            forwardingPlayer = null;
        }
        Toast.makeText(PlayerActivity.this, R.string.player_toast_sleep_expired, Toast.LENGTH_SHORT).show();
        finishAndRemoveTask();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            id.shisen.app.util.MotionHelper.applyPlayerEnter(this);
        }
        isActivityRunning = true;
        SystemUiHelper.applySystemBarsTheme(this);
        setContentView(R.layout.activity_player);

        initNotificationPermissionLauncher();

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        subtitleManager = new SubtitleManager(this);

        if (PlaybackDataHolder.hasData()) {
            anime = PlaybackDataHolder.getAnime();
            episodeList.clear();
            episodeList.addAll(PlaybackDataHolder.getEpisodes());
            currentIndex = PlaybackDataHolder.getIndex();
        }

        if (getIntent() != null) {
            if (anime == null && getIntent().hasExtra("anime")) {
                anime = (Anime) getIntent().getSerializableExtra("anime");
            }
            if (getIntent().hasExtra("selectedIndex")) {
                currentIndex = getIntent().getIntExtra("selectedIndex", currentIndex);
            }
        }

        if (savedInstanceState != null) {
            currentIndex = savedInstanceState.getInt("saved_index", currentIndex);
            String savedSlug = savedInstanceState.getString("saved_slug", null);
            if ((anime == null || episodeList.isEmpty()) && savedSlug != null) {
                List<Episode> cachedEps = id.shisen.app.data.cache.FeedCache.getInstance(this).getCachedEpisodes(savedSlug);
                if (cachedEps != null && !cachedEps.isEmpty()) {
                    episodeList.clear();
                    episodeList.addAll(cachedEps);
                }
            }
        }

        if (anime == null || episodeList.isEmpty()) {
            Toast.makeText(this, R.string.player_toast_no_episodes, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        long initialResumePos = -1;
        int initialOrientation = getResources().getConfiguration().orientation;
        lastAppliedOrientation = initialOrientation;
        startedInLandscape = getIntent().getBooleanExtra("startedInLandscape", false)
                || initialOrientation == Configuration.ORIENTATION_LANDSCAPE;
        if (savedInstanceState != null) {
            initialResumePos = savedInstanceState.getLong("saved_position", -1);
            startedInLandscape = savedInstanceState.getBoolean("saved_started_in_landscape", startedInLandscape);
        } else if (PlaybackDataHolder.getPositionMs() > 0) {
            initialResumePos = PlaybackDataHolder.getPositionMs();
        }

        PlaybackDataHolder.set(anime, episodeList, currentIndex);

        initViews();
        registerPipReceiver();
        setupSubtitleManager();
        setupPlayer();
        setupPortraitRecycler();
        setupGestureControls();
        setupBackHandler();
        applySubtitleStyle();
        updateOrientationLayout(initialOrientation);
        if (id.shisen.app.data.service.InternetArchiveClient.shouldPreferRawArchiveOverAggregator(anime)) {
            preferredServer = "archive";
        }
        playEpisodeWithServer(currentIndex, preferredServer, initialResumePos);
    }

    private void initViews() {
        View layoutPlayerRoot = findViewById(R.id.layout_player_root);
        if (layoutPlayerRoot != null) {
            layoutPlayerRoot.setBackgroundResource(id.shisen.app.util.AnimeThemeManager.getCanvasBackgroundResId(this));
        }
        flPlayerWrapper = findViewById(R.id.fl_player_wrapper);
        playerView = findViewById(R.id.player_view);
        btnSkipOpEd = findViewById(R.id.btn_skip_op_ed);
        btnScreenLock = findViewById(R.id.btn_screen_lock);
        layoutSafetyUnlock = findViewById(R.id.layout_safety_unlock);
        layoutBuffering = findViewById(R.id.layout_buffering);
        pbBuffering = findViewById(R.id.pb_video_buffering);
        tvBufferingText = findViewById(R.id.tv_buffering_text);
        tvSubtitles = findViewById(R.id.tv_subtitles);
        if (tvSubtitles != null) {
            tvSubtitles.setClickable(false);
            tvSubtitles.setFocusable(false);
        }

        hudHoldSpeed = findViewById(R.id.hud_hold_speed);
        tvHoldSpeedIcon = findViewById(R.id.tv_hold_speed_icon);
        tvHoldSpeedText = findViewById(R.id.tv_hold_speed_text);
        hudOsd = findViewById(R.id.hud_osd);
        tvOsdIcon = findViewById(R.id.tv_osd_icon);
        pbOsdBar = findViewById(R.id.pb_osd_bar);
        tvOsdVal = findViewById(R.id.tv_osd_val);
        tvRippleLeft = findViewById(R.id.tv_ripple_left);
        tvRippleRight = findViewById(R.id.tv_ripple_right);

        layoutTopBar = findViewById(R.id.layout_top_bar);
        if (layoutTopBar != null) {
            layoutTopBar.setElevation(25f);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                layoutTopBar.setZ(25f);
            }
        }
        btnPlayerBack = findViewById(R.id.btn_player_back);
        tvPlayerTitle = findViewById(R.id.tv_player_title);
        tvSubStatus = findViewById(R.id.tv_sub_status);
        tvTopQuality = findViewById(R.id.tv_top_quality);
        tvPlayerClock = findViewById(R.id.tv_player_clock);
        updateTopClock();
        btnAspect = findViewById(R.id.btn_aspect);
        btnQuality = findViewById(R.id.btn_quality);
        btnSpeed = findViewById(R.id.btn_speed);
        btnSubSelector = findViewById(R.id.btn_sub_selector);

        layoutPortraitBottom = findViewById(R.id.layout_portrait_bottom);
        viewPlayerSeamDivider = findViewById(R.id.view_player_seam_divider);
        layoutPortraitHeaderCard = findViewById(R.id.layout_portrait_header_card);
        cardPortraitPoster = findViewById(R.id.card_portrait_poster);
        cardPortraitSynopsis = findViewById(R.id.card_portrait_synopsis);
        ivPortraitPoster = findViewById(R.id.iv_portrait_poster);
        btnPortraitBack = findViewById(R.id.btn_portrait_back);
        tvPortraitAnimeTitle = findViewById(R.id.tv_portrait_anime_title);
        tvPortraitCurrentEp = findViewById(R.id.tv_portrait_current_ep);
        tvPortraitMeta = findViewById(R.id.tv_portrait_meta);
        tvPortraitSynopsis = findViewById(R.id.tv_portrait_synopsis);
        tvPortraitSynopsisToggle = findViewById(R.id.tv_portrait_synopsis_toggle);
        btnPortraitSub = findViewById(R.id.btn_portrait_sub);
        btnPortraitQuality = findViewById(R.id.btn_portrait_quality);
        btnPortraitSpeed = findViewById(R.id.btn_portrait_speed);
        btnPortraitServer = findViewById(R.id.btn_portrait_server);
        btnPortraitPip = findViewById(R.id.btn_portrait_pip);
        if (btnPortraitPip != null) {
            boolean showPip = isPipSupported();
            btnPortraitPip.setVisibility(showPip ? View.VISIBLE : View.GONE);
            btnPortraitPip.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                enterPipMode();
            });
        }
        btnPortraitFullscreen = findViewById(R.id.btn_portrait_fullscreen);
        tvPortraitEpCount = findViewById(R.id.tv_portrait_ep_count);
        btnPortraitSort = findViewById(R.id.btn_portrait_sort);
        rvPortraitEpisodes = findViewById(R.id.rv_portrait_episodes);

        setupClickListeners();
        setupWindowInsets();
        bindPortraitAnimeInfo();
        applyPlayerTheme();
    }

    private void bindPortraitAnimeInfo() {
        updatePortraitServerButton();
        if (anime == null) return;
        id.shisen.app.data.cache.FeedCache.getInstance(this).hydrateAnime(anime);
        if (ivPortraitPoster != null) {
            String cover = (anime.poster != null && !anime.poster.isEmpty() && !"null".equalsIgnoreCase(anime.poster))
                    ? anime.poster : anime.banner;
            if (cover != null && !cover.isEmpty()) {
                ImageLoader.load(cover, ivPortraitPoster, 240, 340);
                if (cardPortraitPoster != null) cardPortraitPoster.setVisibility(View.VISIBLE);
            } else if (cardPortraitPoster != null) {
                cardPortraitPoster.setVisibility(View.GONE);
            }
        }
        if (tvPortraitMeta != null) {
            StringBuilder meta = new StringBuilder();
            meta.append(anime.format != null && !anime.format.isEmpty() ? anime.format : "TV");
            if (anime.year > 0) meta.append(" · ").append(anime.year);
            if (anime.score > 0) meta.append(String.format(Locale.US, " · ★ %.1f", anime.score));
            String badge = AnimeAdapter.getLocalizedBadge(this, anime);
            if (badge != null && !badge.isEmpty()) {
                meta.append(" · ").append(badge);
            }
            tvPortraitMeta.setText(meta.toString());
            tvPortraitMeta.setVisibility(View.VISIBLE);
        }
        if (tvPortraitSynopsis != null) {
            isPortraitSynopsisExpanded = false;
            tvPortraitSynopsis.setMaxLines(2);
            if (tvPortraitSynopsisToggle != null) {
                tvPortraitSynopsisToggle.setText(R.string.detail_read_more);
            }
            if (anime.synopsis != null && !anime.synopsis.isEmpty() && !"null".equalsIgnoreCase(anime.synopsis)) {
                String clean = android.text.Html.fromHtml(anime.synopsis, android.text.Html.FROM_HTML_MODE_LEGACY).toString().trim();
                if (cardPortraitSynopsis != null) cardPortraitSynopsis.setVisibility(View.VISIBLE);
                tvPortraitSynopsis.setVisibility(View.VISIBLE);
                if (tvPortraitSynopsisToggle != null) {
                    tvPortraitSynopsisToggle.setVisibility(clean.length() > 95 ? View.VISIBLE : View.GONE);
                }
                String targetLang = GtxTranslator.toGtxTargetLang(LocaleHelper.getLanguage(this));
                final int seq = ++portraitSynopsisSeq;
                if ("en".equals(targetLang)) {
                    tvPortraitSynopsis.setText(clean);
                } else {
                    String cached = GtxTranslator.getCachedText(this, clean, targetLang);
                    if (cached != null && !cached.isEmpty()) {
                        tvPortraitSynopsis.setText(cached);
                    } else {
                        tvPortraitSynopsis.setText(clean);
                        GtxTranslator.translateTextAsync(this, clean, targetLang, new GtxTranslator.TextTranslateCallback() {
                            @Override
                            public void onSuccess(String translatedText) {
                                mainHandler.post(() -> {
                                    if (isFinishing() || isDestroyed() || seq != portraitSynopsisSeq) return;
                                    if (tvPortraitSynopsis != null && translatedText != null && !translatedText.isEmpty()) {
                                        tvPortraitSynopsis.setText(translatedText);
                                    }
                                });
                            }

                            @Override
                            public void onError() {}
                        });
                    }
                }
            } else {
                if (cardPortraitSynopsis != null) cardPortraitSynopsis.setVisibility(View.GONE);
                tvPortraitSynopsis.setVisibility(View.GONE);
                if (tvPortraitSynopsisToggle != null) tvPortraitSynopsisToggle.setVisibility(View.GONE);
            }
        }
    }

    /** Menyelaraskan seluruh elemen Portrait Video Mode dan overlay HUD video dengan tema aktif. */
    private void applyPlayerTheme() {
        int accent = AnimeThemeManager.getPrimaryAccentColor(this);
        int surface = AnimeThemeManager.getSurfaceColor(this);
        int border = AnimeThemeManager.getBorderColor(this);
        int elevated = AnimeThemeManager.getElevatedColor(this);
        int voidColor = AnimeThemeManager.getVoidColor(this);
        ColorStateList accentTint = ColorStateList.valueOf(accent);
        ColorStateList borderTint = ColorStateList.valueOf(border);
        ColorStateList elevatedTint = ColorStateList.valueOf(elevated);

        boolean sao = AnimeThemeManager.isMobileSaoEnabled();
        boolean tensura = AnimeThemeManager.isTensuraTheme(this);
        boolean liquidGlass = AnimeThemeManager.isLiquidGlassTheme(this);
        boolean aero = AnimeThemeManager.isAeroTheme(this);
        boolean translucentTheme = tensura || liquidGlass || aero;
        float d = getResources().getDisplayMetrics().density;

        View playerRoot = findViewById(R.id.layout_player_root);
        if (playerRoot != null) {
            playerRoot.setBackground(AnimeThemeManager.createRootCanvasDrawable(this));
        }
        if (viewPlayerSeamDivider != null) {
            viewPlayerSeamDivider.setBackground(new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0x00000000, AnimeThemeManager.withAlpha(accent, 0xCC), 0x00000000}));
        }
        if (layoutPortraitBottom != null) {
            if (sao) {
                layoutPortraitBottom.setBackground(AnimeThemeManager.createSaoCanvasDrawable(this));
            } else if (translucentTheme) {
                layoutPortraitBottom.setBackground(new android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{AnimeThemeManager.withAlpha(voidColor, 0x80), AnimeThemeManager.withAlpha(voidColor, 0xE6)}));
            } else {
                layoutPortraitBottom.setBackground(new android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{surface, voidColor}));
            }
        }
        if (layoutPortraitHeaderCard != null) {
            int topColor = translucentTheme
                    ? AnimeThemeManager.withAlpha(surface, liquidGlass ? 0x7A : 0xB8)
                    : surface;
            int bottomColor = sao
                    ? 0x00111317
                    : (translucentTheme
                        ? AnimeThemeManager.withAlpha(voidColor, 0x33)
                        : AnimeThemeManager.withAlpha(voidColor, 0xF2));
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    layoutPortraitHeaderCard,
                    new android.graphics.drawable.GradientDrawable(
                            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                            new int[]{topColor, bottomColor}));
        }
        View portraitHeaderDivider = findViewById(R.id.view_portrait_header_divider);
        if (portraitHeaderDivider != null) {
            int midColor = AnimeThemeManager.withAlpha(sao ? accent : border, sao ? 0x80 : 0x99);
            portraitHeaderDivider.setBackground(new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0x00000000, midColor, 0x00000000}));
        }
        if (cardPortraitPoster != null) {
            cardPortraitPoster.setRadius(AnimeThemeManager.getThemeCornerRadiusDp(this, (liquidGlass || aero) ? 10f : 8f) * d);
            cardPortraitPoster.setStrokeColor(AnimeThemeManager.withAlpha(accent, 0x4D));
        }
        if (cardPortraitSynopsis != null) {
            AnimeThemeManager.applyThemedCardFrame(cardPortraitSynopsis, this, false);
        }
        if (tvPortraitCurrentEp != null) tvPortraitCurrentEp.setTextColor(accent);
        if (tvPortraitEpCount != null) tvPortraitEpCount.setTextColor(accent);
        if (tvPortraitSynopsisToggle != null) tvPortraitSynopsisToggle.setTextColor(accent);
        if (btnPortraitBack != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnPortraitBack, AnimeThemeManager.createFrostedIconButtonDrawable(this));
        }

        Button[] portraitPills = {btnPortraitSub, btnPortraitQuality, btnPortraitSpeed, btnPortraitServer, btnPortraitPip};
        for (Button pill : portraitPills) {
            if (pill instanceof com.google.android.material.button.MaterialButton) {
                com.google.android.material.button.MaterialButton mb = (com.google.android.material.button.MaterialButton) pill;
                if (sao) {
                    mb.setBackgroundTintList(null);
                    mb.setCornerRadius(0);
                    mb.setStrokeWidth(0);
                    mb.setStateListAnimator(null);
                    AnimeThemeManager.applyBackgroundPreservingPadding(
                            mb, AnimeThemeManager.createFrostedGlassButtonDrawable(this, false));
                } else if (liquidGlass || tensura || aero) {
                    mb.setBackgroundTintList(null);
                    mb.setCornerRadius((int) (17f * d));
                    mb.setStrokeWidth(0);
                    mb.setStateListAnimator(null);
                    AnimeThemeManager.applyBackgroundPreservingPadding(
                            mb, AnimeThemeManager.createMobileGlassEpisodeTileDrawable(this, false, false));
                } else {
                    mb.setCornerRadius(Math.round(AnimeThemeManager.getThemeCornerRadiusDp(this, 17f) * d));
                    mb.setBackgroundTintList(elevatedTint);
                    mb.setStrokeColor(borderTint);
                }
                mb.setIconTint(accentTint);
            }
        }
        if (btnPortraitSort instanceof com.google.android.material.button.MaterialButton) {
            com.google.android.material.button.MaterialButton mb = (com.google.android.material.button.MaterialButton) btnPortraitSort;
            if (sao) {
                mb.setBackgroundTintList(null);
                mb.setCornerRadius(0);
                mb.setStrokeWidth(0);
                mb.setStateListAnimator(null);
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        mb, AnimeThemeManager.createFrostedGlassButtonDrawable(this, false));
            } else if (liquidGlass || tensura || aero) {
                mb.setBackgroundTintList(null);
                mb.setCornerRadius((int) (17f * d));
                mb.setStrokeWidth(0);
                mb.setStateListAnimator(null);
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        mb, AnimeThemeManager.createMobileGlassEpisodeTileDrawable(this, false, false));
            } else {
                mb.setCornerRadius(Math.round(AnimeThemeManager.getThemeCornerRadiusDp(this, 17f) * d));
                mb.setBackgroundTintList(ColorStateList.valueOf(surface));
                mb.setStrokeColor(borderTint);
            }
        }
        if (btnPortraitFullscreen instanceof com.google.android.material.button.MaterialButton) {
            com.google.android.material.button.MaterialButton mb = (com.google.android.material.button.MaterialButton) btnPortraitFullscreen;
            if (sao) {
                mb.setBackgroundTintList(null);
                mb.setCornerRadius(0);
                mb.setStrokeWidth(0);
                mb.setStateListAnimator(null);
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        mb, id.shisen.app.ui.detail.DetailActivity.ensureTvFocusRing(
                                this, AnimeThemeManager.createFrostedGlassButtonDrawable(this, false, true), false, 0f));
            } else if (liquidGlass || tensura || aero) {
                mb.setBackgroundTintList(null);
                mb.setCornerRadius((int) (17f * d));
                mb.setStrokeWidth(0);
                mb.setStateListAnimator(null);
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        mb, AnimeThemeManager.createMobileGlassEpisodeTileDrawable(this, true, false));
            } else {
                mb.setCornerRadius(Math.round(AnimeThemeManager.getThemeCornerRadiusDp(this, 17f) * d));
                mb.setBackgroundTintList(ColorStateList.valueOf(ColorUtils.blendARGB(voidColor, accent, 0.16f)));
                mb.setStrokeColor(accentTint);
            }
            mb.setIconTint(accentTint);
            mb.setTextColor(accent);
        }

        float hudRadius = AnimeThemeManager.getThemeCornerRadiusDp(this, 20f);
        int hudStroke = sao ? AnimeThemeManager.withAlpha(border, 0x99) : AnimeThemeManager.withAlpha(accent, 0x4D);
        int hudFill = AnimeThemeManager.withAlpha(sao ? surface : voidColor, sao ? 0xE6 : 0xCC);
        if (hudHoldSpeed != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(hudHoldSpeed,
                    AnimeThemeManager.createPillDrawable(this, hudFill, hudStroke, 1f, hudRadius));
        }
        if (tvHoldSpeedIcon != null) tvHoldSpeedIcon.setTextColor(accent);

        if (hudOsd != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(hudOsd,
                    AnimeThemeManager.createPillDrawable(this, hudFill, hudStroke, 1f, hudRadius));
        }
        if (tvOsdIcon != null) tvOsdIcon.setTextColor(accent);
        if (pbOsdBar != null) {
            pbOsdBar.setProgressTintList(accentTint);
            pbOsdBar.setProgressBackgroundTintList(borderTint);
        }

        if (layoutSafetyUnlock != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(layoutSafetyUnlock,
                    AnimeThemeManager.createPillDrawable(this, hudFill, hudStroke, 1f, hudRadius));
            if (layoutSafetyUnlock instanceof ViewGroup && ((ViewGroup) layoutSafetyUnlock).getChildCount() > 0) {
                View first = ((ViewGroup) layoutSafetyUnlock).getChildAt(0);
                if (first instanceof ImageView) ((ImageView) first).setImageTintList(accentTint);
            }
        }

        if (layoutBuffering != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(layoutBuffering,
                    AnimeThemeManager.createPillDrawable(
                            this, hudFill, AnimeThemeManager.withAlpha(sao ? border : accent, sao ? 0x99 : 0x33),
                            1f, AnimeThemeManager.getThemeCornerRadiusDp(this, 16f)));
        }
        if (pbBuffering != null) pbBuffering.setIndeterminateTintList(accentTint);
        if (tvBufferingText != null) tvBufferingText.setTextColor(accent);

        if (tvRippleLeft != null) tvRippleLeft.setBackground(AnimeThemeManager.createRippleSeekDrawable(this, true));
        if (tvRippleRight != null) tvRippleRight.setBackground(AnimeThemeManager.createRippleSeekDrawable(this, false));

        if (btnSkipOpEd instanceof com.google.android.material.button.MaterialButton) {
            com.google.android.material.button.MaterialButton mb = (com.google.android.material.button.MaterialButton) btnSkipOpEd;
            if (sao) {
                mb.setBackgroundTintList(null);
                mb.setCornerRadius(0);
                mb.setStrokeWidth(0);
                mb.setStateListAnimator(null);
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        mb, id.shisen.app.ui.detail.DetailActivity.ensureTvFocusRing(
                                this, AnimeThemeManager.createFrostedGlassButtonDrawable(this, false, true), false, 0f));
            } else {
                mb.setCornerRadius(Math.round(AnimeThemeManager.getThemeCornerRadiusDp(this, 20f) * d));
                mb.setBackgroundTintList(ColorStateList.valueOf(AnimeThemeManager.withAlpha(voidColor, 0xD9)));
                mb.setStrokeColor(accentTint);
            }
            mb.setIconTint(accentTint);
            mb.setTextColor(accent);
        }

        if (btnScreenLock != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(btnScreenLock, AnimeThemeManager.createBadgeFrostDrawable(this));
        }
        if (tvTopQuality != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(tvTopQuality, AnimeThemeManager.createBadgeFrostDrawable(this));
            tvTopQuality.setTextColor(accent);
        }
        if (tvPlayerClock != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(tvPlayerClock, AnimeThemeManager.createBadgeFrostDrawable(this));
        }
        if (btnPlayerBack != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(btnPlayerBack, AnimeThemeManager.createExoButtonDrawable(this, false));
        }
    }

    private boolean isLandscapeLayoutActive() {
        if (PlayerKeys.isTv()) return true;
        int orientation = lastAppliedOrientation != Configuration.ORIENTATION_UNDEFINED
                ? lastAppliedOrientation
                : getResources().getConfiguration().orientation;
        return orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    static int resolvePortraitPlayerHeightPx(int rootW, int rootH, int displayW, int displayH, int fallbackPx) {
        int portraitWidth = (rootW > 0 && (rootH <= 0 || rootW <= rootH))
                ? rootW
                : Math.min(displayW, displayH);
        int playerHeight = (int) (portraitWidth * 9f / 16f);
        return playerHeight > 0 ? playerHeight : fallbackPx;
    }

    private int calculatePortraitPlayerHeight(@Nullable View root) {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        int rootW = root != null ? root.getWidth() : 0;
        int rootH = root != null ? root.getHeight() : 0;
        return resolvePortraitPlayerHeightPx(rootW, rootH, dm.widthPixels, dm.heightPixels, (int) dpToPx(220));
    }

    private int getEffectiveResizeMode() {
        return isLandscapeLayoutActive() ? currentResizeMode : AspectRatioFrameLayout.RESIZE_MODE_FIT;
    }

    /** Menetapkan resizeMode aman: selalu FIT di Portrait, mengikuti pilihan user di Landscape/TV. */
    private void applyEffectiveResizeMode() {
        if (player != null) {
            player.setVideoScalingMode(C.VIDEO_SCALING_MODE_SCALE_TO_FIT);
        }
        if (playerView != null) {
            int targetMode = getEffectiveResizeMode();
            playerView.setResizeMode(targetMode);
            playerView.post(playerView::requestLayout);
        }
    }

    private void updatePortraitServerButton() {
        if (btnPortraitServer == null) return;
        String key = preferredServer != null ? preferredServer : "miruro";
        String label = "miruro".equalsIgnoreCase(key) ? "Miruro"
                : ("hianimes_se".equalsIgnoreCase(key) ? "HI.SE"
                : ("hianime".equalsIgnoreCase(key) ? "HiAnime"
                : ("anichan".equalsIgnoreCase(key) ? "AniChan"
                : ("otakudesu".equalsIgnoreCase(key) ? "Otakudesu"
                : key.toUpperCase(Locale.US)))));
        btnPortraitServer.setText(label);
    }

    private void updateBufferingLayoutPosition(boolean controllerVisible) {
        if (layoutBuffering == null || !(layoutBuffering.getLayoutParams() instanceof FrameLayout.LayoutParams)) {
            return;
        }
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) layoutBuffering.getLayoutParams();
        boolean moveTop = !isLandscapeLayoutActive() && controllerVisible;
        int targetGravity = moveTop ? (android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL) : android.view.Gravity.CENTER;
        int targetTop = moveTop ? (int) dpToPx(10) : 0;
        if (lp.gravity != targetGravity || lp.topMargin != targetTop) {
            lp.gravity = targetGravity;
            lp.topMargin = targetTop;
            layoutBuffering.setLayoutParams(lp);
        }
    }

    private void setViewSizeIfChanged(@Nullable View view, int widthPx, int heightPx, int marginStartPx, int marginEndPx) {
        if (view == null || !(view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) return;
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
        boolean changed = lp.width != widthPx || lp.height != heightPx;
        if (lp.leftMargin != marginStartPx || lp.rightMargin != marginEndPx) {
            lp.leftMargin = marginStartPx;
            lp.rightMargin = marginEndPx;
            changed = true;
        }
        if (changed) {
            lp.width = widthPx;
            lp.height = heightPx;
            view.setLayoutParams(lp);
        }
    }

    /** Menyesuaikan skala kontrol PlayerView agar tidak bertabrakan pada viewport Portrait ~202dp. */
    private void updateControllerResponsiveLayout(boolean isLandscape, boolean controllerVisible) {
        if (playerView != null) {
            View centerControls = playerView.findViewById(androidx.media3.ui.R.id.exo_center_controls);
            if (centerControls != null && centerControls.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                FrameLayout.LayoutParams clp = (FrameLayout.LayoutParams) centerControls.getLayoutParams();
                int targetBottom = (isLandscape || PlayerKeys.isTv()) ? 0 : (int) dpToPx(56);
                if (clp.bottomMargin != targetBottom) {
                    clp.bottomMargin = targetBottom;
                    centerControls.setLayoutParams(clp);
                }
            }
            int playSize = (int) dpToPx(isLandscape ? 58 : 48);
            int rewSize = (int) dpToPx(isLandscape ? 44 : 38);
            int prevNextSize = (int) dpToPx(isLandscape ? 44 : 38);
            int actionSize = (int) dpToPx(isLandscape ? 42 : 36);
            int actionGap = (int) dpToPx(isLandscape ? 6 : 4);
            setViewSizeIfChanged(btnExoPlayPause, playSize, playSize, 0, 0);
            setViewSizeIfChanged(btnExoRew, rewSize, rewSize, 0, (int) dpToPx(isLandscape ? 16 : 6));
            setViewSizeIfChanged(btnExoFfwd, rewSize, rewSize, (int) dpToPx(isLandscape ? 16 : 6), 0);
            setViewSizeIfChanged(btnExoPrev, prevNextSize, prevNextSize, 0, (int) dpToPx(isLandscape ? 12 : 6));
            setViewSizeIfChanged(btnExoNext, prevNextSize, prevNextSize, (int) dpToPx(isLandscape ? 12 : 6), 0);
            setViewSizeIfChanged(btnExoSub, actionSize, actionSize, 0, actionGap);
            setViewSizeIfChanged(btnExoPip, actionSize, actionSize, 0, actionGap);
            setViewSizeIfChanged(btnExoSettings, actionSize, actionSize, 0, actionGap);
            setViewSizeIfChanged(btnExoFullscreen, actionSize, actionSize, 0, 0);

            applyExoBottomBarInsets(isLandscape);
        }
        if (hudHoldSpeed != null && hudHoldSpeed.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams hlp = (ViewGroup.MarginLayoutParams) hudHoldSpeed.getLayoutParams();
            int topM = (int) dpToPx(isLandscape ? 20 : 8);
            if (hlp.topMargin != topM) {
                hlp.topMargin = topM;
                hudHoldSpeed.setLayoutParams(hlp);
            }
            int hPad = (int) dpToPx(isLandscape ? 18 : 12);
            int vPad = (int) dpToPx(isLandscape ? 8 : 5);
            if (hudHoldSpeed.getPaddingLeft() != hPad || hudHoldSpeed.getPaddingTop() != vPad) {
                hudHoldSpeed.setPadding(hPad, vPad, hPad, vPad);
            }
        }
        if (btnSkipOpEd != null && btnSkipOpEd.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams slp = (ViewGroup.MarginLayoutParams) btnSkipOpEd.getLayoutParams();
            int bottomM = PlayerKeys.isTv()
                    ? (int) dpToPx(48)
                    : (int) dpToPx(isLandscape ? (controllerVisible ? 118 : 24) : (controllerVisible ? 82 : 16))
                            + (isLandscape ? landscapeInsetBottom : 0);
            int rightM = PlayerKeys.isTv()
                    ? (int) dpToPx(36)
                    : (int) dpToPx(16) + (isLandscape ? landscapeInsetRight : 0);
            if (slp.bottomMargin != bottomM || slp.rightMargin != rightM) {
                slp.bottomMargin = bottomM;
                slp.rightMargin = rightM;
                btnSkipOpEd.setLayoutParams(slp);
            }
            btnSkipOpEd.setTextSize(TypedValue.COMPLEX_UNIT_SP, isLandscape ? 13f : 11.5f);
            btnSkipOpEd.setMinHeight((int) dpToPx(44));
        }
        updateBufferingLayoutPosition(controllerVisible);
    }

    private void applyExoBottomBarInsets(boolean isLandscape) {
        if (playerView == null) return;
        boolean compactPortrait = !isLandscape && !PlayerKeys.isTv();
        View exoBottomBar = playerView.findViewById(androidx.media3.ui.R.id.exo_bottom_bar);
        if (exoBottomBar == null) return;
        int basePadH = PlayerKeys.isTv() ? (int) dpToPx(32) : (int) dpToPx(isLandscape ? 16 : 8);
        int padLeft = isLandscape ? (basePadH + landscapeInsetLeft) : basePadH;
        int padRight = isLandscape ? (basePadH + landscapeInsetRight) : basePadH;
        int padTop = (int) dpToPx(compactPortrait ? 2 : 16);
        int basePadBottom = PlayerKeys.isTv() ? (int) dpToPx(20) : (int) dpToPx(isLandscape ? 10 : 4);
        int padBottom = isLandscape ? (basePadBottom + landscapeInsetBottom) : basePadBottom;
        if (exoBottomBar.getPaddingLeft() != padLeft || exoBottomBar.getPaddingTop() != padTop
                || exoBottomBar.getPaddingRight() != padRight || exoBottomBar.getPaddingBottom() != padBottom) {
            exoBottomBar.setPadding(padLeft, padTop, padRight, padBottom);
        }
        View bottomRow = playerView.findViewById(R.id.exo_bottom_controls_row);
        if (bottomRow != null) {
            int rowMinH = (int) dpToPx(compactPortrait ? 36 : 40);
            if (bottomRow.getMinimumHeight() != rowMinH) {
                bottomRow.setMinimumHeight(rowMinH);
            }
        }
        View timeBar = playerView.findViewById(androidx.media3.ui.R.id.exo_progress);
        if (timeBar != null && timeBar.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams tlp = (ViewGroup.MarginLayoutParams) timeBar.getLayoutParams();
            int targetH = (int) dpToPx(compactPortrait ? 28 : 36);
            int targetTop = (int) dpToPx(compactPortrait ? 0 : 2);
            if (tlp.height != targetH || tlp.topMargin != targetTop) {
                tlp.height = targetH;
                tlp.topMargin = targetTop;
                timeBar.setLayoutParams(tlp);
            }
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.layout_player_root);
        if (root == null) return;
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            if (isLandscapeLayoutActive()) {
                if (layoutPortraitBottom != null && layoutPortraitBottom.getVisibility() != View.GONE) {
                    layoutPortraitBottom.setVisibility(View.GONE);
                }
                if (viewPlayerSeamDivider != null && viewPlayerSeamDivider.getVisibility() != View.GONE) {
                    viewPlayerSeamDivider.setVisibility(View.GONE);
                }
                if (flPlayerWrapper != null) {
                    if (flPlayerWrapper.getPaddingLeft() != 0 || flPlayerWrapper.getPaddingTop() != 0
                            || flPlayerWrapper.getPaddingRight() != 0 || flPlayerWrapper.getPaddingBottom() != 0) {
                        flPlayerWrapper.setPadding(0, 0, 0, 0);
                    }
                    ViewGroup.LayoutParams flp = flPlayerWrapper.getLayoutParams();
                    if (flp != null && (flp.width != ViewGroup.LayoutParams.MATCH_PARENT
                            || flp.height != ViewGroup.LayoutParams.MATCH_PARENT)) {
                        flp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                        flp.height = ViewGroup.LayoutParams.MATCH_PARENT;
                        flPlayerWrapper.setLayoutParams(flp);
                    }
                }
                landscapeInsetLeft = insets.left;
                landscapeInsetRight = insets.right;
                landscapeInsetBottom = insets.bottom;
                int padH = PlayerKeys.isTv() ? (int) dpToPx(32) : (int) dpToPx(16);
                int padTop = PlayerKeys.isTv() ? (int) dpToPx(24) : (int) dpToPx(14);
                int padBottom = (int) dpToPx(20);
                if (layoutTopBar != null) {
                    layoutTopBar.setPadding(padH + insets.left, padTop + insets.top, padH + insets.right, padBottom);
                }
                applyExoBottomBarInsets(true);
                if (btnSkipOpEd != null && PlayerKeys.isTv()) {
                    ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) btnSkipOpEd.getLayoutParams();
                    if (lp != null) {
                        lp.bottomMargin = (int) dpToPx(48);
                        lp.rightMargin = (int) dpToPx(36);
                        btnSkipOpEd.setLayoutParams(lp);
                    }
                }
            } else {
                portraitTopInset = insets.top;
                if (flPlayerWrapper != null) {
                    if (flPlayerWrapper.getPaddingLeft() != 0 || flPlayerWrapper.getPaddingTop() != portraitTopInset
                            || flPlayerWrapper.getPaddingRight() != 0 || flPlayerWrapper.getPaddingBottom() != 0) {
                        flPlayerWrapper.setPadding(0, portraitTopInset, 0, 0);
                    }
                    int playerHeight = calculatePortraitPlayerHeight(v);
                    ViewGroup.LayoutParams lp = flPlayerWrapper.getLayoutParams();
                    if (lp != null && lp.height != playerHeight + portraitTopInset) {
                        lp.height = playerHeight + portraitTopInset;
                        flPlayerWrapper.setLayoutParams(lp);
                    }
                }
                if (layoutPortraitBottom != null) {
                    layoutPortraitBottom.setPadding(insets.left, 0, insets.right, 0);
                }
                if (rvPortraitEpisodes != null) {
                    Insets navInsets = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars());
                    int padH = (int) dpToPx(12);
                    int padTop = (int) dpToPx(4);
                    int padBottom = (int) dpToPx(20) + navInsets.bottom;
                    rvPortraitEpisodes.setPadding(padH, padTop, padH, padBottom);
                }
            }
            return windowInsets;
        });

        // Safeguard untuk perangkat yang mengubah bounds window ke landscape/portrait tanpa update tepat waktu
        root.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (isFinishing() || isDestroyed()) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode()) return;
            int w = right - left;
            int h = bottom - top;
            if (w <= 0 || h <= 0) return;
            if (w > h) {
                boolean wrapperMismatch = flPlayerWrapper != null && flPlayerWrapper.getHeight() < h - (int) dpToPx(8);
                boolean portraitPanelVisible = layoutPortraitBottom != null && layoutPortraitBottom.getVisibility() == View.VISIBLE;
                if (!isLandscapeLayoutActive() || wrapperMismatch || portraitPanelVisible) {
                    v.post(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode()) return;
                        if (v.getWidth() <= v.getHeight()) return;
                        updateOrientationLayout(Configuration.ORIENTATION_LANDSCAPE);
                        v.requestApplyInsets();
                    });
                }
            } else if (w < h && !PlayerKeys.isTv()) {
                if (isLandscapeLayoutActive()) {
                    v.post(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode()) return;
                        if (v.getWidth() >= v.getHeight()) return;
                        updateOrientationLayout(Configuration.ORIENTATION_PORTRAIT);
                        v.requestApplyInsets();
                    });
                } else if (flPlayerWrapper != null) {
                    int expectedHeight = calculatePortraitPlayerHeight(v) + portraitTopInset;
                    boolean heightMismatch = Math.abs(flPlayerWrapper.getHeight() - expectedHeight) > 2;
                    boolean resizeMismatch = playerView != null && playerView.getResizeMode() != AspectRatioFrameLayout.RESIZE_MODE_FIT;
                    if (heightMismatch || resizeMismatch) {
                        v.post(() -> {
                            if (isFinishing() || isDestroyed() || isLandscapeLayoutActive()) return;
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode()) return;
                            if (v.getWidth() >= v.getHeight()) return;
                            ViewGroup.LayoutParams flp = flPlayerWrapper.getLayoutParams();
                            int targetH = calculatePortraitPlayerHeight(v) + portraitTopInset;
                            if (flp != null && flp.height != targetH) {
                                flp.height = targetH;
                                flPlayerWrapper.setLayoutParams(flp);
                            }
                            applyEffectiveResizeMode();
                        });
                    }
                }
            }
        });
    }

    private void setupSubtitleManager() {
        subtitleManager.setListener(new SubtitleManager.SubtitleStateListener() {
            @Override
            public void onSubtitleLoaded(String label, int count) {
                runOnUiThread(() -> {
                    if (subtitleManager == null || !subtitleManager.isSubEnabled()) return;
                    tvSubStatus.setText(getString(R.string.player_sub_status_lines, label, count));
                    String activeLang = subtitleManager.getActiveLanguage();
                    String shortLabel = "id".equalsIgnoreCase(activeLang) ? "Sub: ID"
                            : ("en".equalsIgnoreCase(activeLang) ? "Sub: EN" : "Sub: ON");
                    btnPortraitSub.setText(shortLabel);
                    btnPortraitSub.setAlpha(1.0f);
                    enforceExoSubButtonReady();
                    updateAudioSyncForLoadedSubtitles();
                });
            }

            @Override
            public void onSubtitleLoading(String message) {
                runOnUiThread(() -> {
                    if (subtitleManager == null || !subtitleManager.isSubEnabled()) return;
                    tvSubStatus.setText("Subtitle: " + message);
                    enforceExoSubButtonReady();
                });
            }

            @Override
            public void onSubtitleError(String error) {
                runOnUiThread(() -> {
                    if (subtitleManager == null || !subtitleManager.isSubEnabled()) return;
                    tvSubStatus.setText("Sub: " + error);
                    enforceExoSubButtonReady();
                });
            }

            @Override
            public void onSubtitleStatusToast(String message) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || message == null || message.isEmpty()) return;
                    Toast.makeText(PlayerActivity.this, message, Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void setupClickListeners() {
        btnPortraitBack.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            finish();
        });

        btnPlayerBack.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            if (!PlayerKeys.isTv() && isLandscapeLayoutActive() && !startedInLandscape) {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            } else {
                finish();
            }
        });

        btnPortraitFullscreen.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            toggleFullscreen();
        });

        btnAspect.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            cycleAspectRatio();
        });

        btnPortraitQuality.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            showQualityDialog();
        });

        btnQuality.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            showQualityDialog();
        });

        btnPortraitSpeed.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            showSpeedDialog();
        });

        btnSpeed.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            showSpeedDialog();
        });

        btnPortraitSub.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            showSubtitleSelectorDialog();
        });

        if (btnPortraitServer != null) {
            btnPortraitServer.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                showServerSelectorDialog();
            });
        }

        if (tvPortraitSynopsis != null) {
            View.OnClickListener toggleSynopsisListener = v -> {
                if (tvPortraitSynopsisToggle == null || tvPortraitSynopsisToggle.getVisibility() != View.VISIBLE) {
                    return;
                }
                HapticHelper.performClick(v);
                isPortraitSynopsisExpanded = !isPortraitSynopsisExpanded;
                if (isPortraitSynopsisExpanded) {
                    tvPortraitSynopsis.setMaxLines(7);
                    tvPortraitSynopsisToggle.setText(R.string.detail_hide);
                } else {
                    tvPortraitSynopsis.setMaxLines(2);
                    tvPortraitSynopsisToggle.setText(R.string.detail_read_more);
                }
            };
            if (tvPortraitSynopsisToggle != null) {
                tvPortraitSynopsisToggle.setOnClickListener(toggleSynopsisListener);
            }
            if (cardPortraitSynopsis != null) {
                cardPortraitSynopsis.setOnClickListener(toggleSynopsisListener);
            }
        }

        btnSubSelector.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            showSubtitleSelectorDialog();
        });

        btnPortraitSort.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            toggleEpisodeSort();
        });

        btnScreenLock.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            toggleScreenLock();
        });

        if (layoutSafetyUnlock != null) {
            layoutSafetyUnlock.setOnClickListener(v -> unlockScreen(true));
        }

        btnSkipOpEd.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            if (player == null || currentSkipTimes == null) return;
            long posSec = player.getCurrentPosition() / 1000;
            if (currentSkipTimes.intro != null && posSec >= currentSkipTimes.intro.startTime && posSec < currentSkipTimes.intro.endTime) {
                hasAutoSkippedIntro = true;
                player.seekTo((long) (currentSkipTimes.intro.endTime * 1000) + 200);
            } else if (currentSkipTimes.outro != null && posSec >= currentSkipTimes.outro.startTime && posSec < currentSkipTimes.outro.endTime) {
                hasAutoSkippedOutro = true;
                player.seekTo((long) (currentSkipTimes.outro.endTime * 1000) + 200);
            }
            hideSkipButtonSafely();
        });
    }

    private void setupPlayer() {
        id.shisen.app.util.PerfLogger.markEpisodeTap();
        OkHttpClient okClient = HttpClientProvider.getClient();
        OkHttpDataSource.Factory okHttpFactory = new OkHttpDataSource.Factory(okClient)
                .setUserAgent(HttpClientProvider.USER_AGENT);

        DefaultMediaSourceFactory mediaSourceFactory = new DefaultMediaSourceFactory(okHttpFactory);

        // Konfigurasi buffer agresif & stabil (Baseline Sukses 8 Nov 11:57):
        // - minBufferMs: 60s, maxBufferMs: 300s (5 menit buffer ke depan)
        // - bufferForPlayback: 4.0s
        // - bufferForPlaybackAfterRebuffer: 10.0s (cukup untuk 1 segmen HLS ZokoAnime/Megaplay utuh agar bebas stutter loop)
        // - prioritizeTimeOverSizeThresholds: true (terus buffer hingga target waktu tanpa dipotong batas byte)
        // - backBuffer: 30s (seek mundur instan tanpa download ulang)
        DefaultLoadControl loadControl = new DefaultLoadControl.Builder()
                .setAllocator(new DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE))
                .setBufferDurationsMs(
                        60_000,
                        300_000,
                        4_000,
                        10_000
                )
                .setPrioritizeTimeOverSizeThresholds(true)
                .setBackBuffer(30_000, true)
                .build();

        DefaultBandwidthMeter bandwidthMeter = DefaultBandwidthMeter.getSingletonInstance(this);

        androidx.media3.common.AudioAttributes audioAttributes = new androidx.media3.common.AudioAttributes.Builder()
                .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
                .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                .build();

        if (audioSyncEngine == null) {
            audioSyncEngine = new AudioSpeechSyncEngine((candidateOffsetMs, corr, bursts) -> runOnUiThread(() -> {
                if (!isActivityRunning || subtitleManager == null || manualSyncOverride) return;
                if (!AppSettings.isSubtitleAutoSyncEnabled(PlayerActivity.this)) return;
                subtitleManager.setSubtitleOffsetMs(candidateOffsetMs);
                saveCurrentSyncPrefs();
                refreshSyncDialogLiveState();
                String formatted = formatOffsetSeconds(candidateOffsetMs);
                Toast.makeText(PlayerActivity.this,
                        getString(R.string.player_sync_toast_applied, formatted), Toast.LENGTH_SHORT).show();
            }));
        }

        DefaultRenderersFactory renderersFactory = new DefaultRenderersFactory(this) {
            @Override
            @Nullable
            protected AudioSink buildAudioSink(@NonNull Context context, boolean enableFloatOutput, boolean enableAudioTrackPlaybackParams) {
                AudioSink delegate = super.buildAudioSink(context, enableFloatOutput, enableAudioTrackPlaybackParams);
                if (delegate == null) return null;
                return new ForwardingAudioSink(delegate) {
                    private long streamOffsetUs = 0L;
                    private boolean isRawPcm = false;

                    @Override
                    public void configure(@NonNull Format inputFormat, int specifiedBufferSize, @Nullable int[] outputChannels)
                            throws AudioSink.ConfigurationException {
                        super.configure(inputFormat, specifiedBufferSize, outputChannels);
                        isRawPcm = MimeTypes.AUDIO_RAW.equals(inputFormat.sampleMimeType);
                        if (isRawPcm && audioSyncEngine != null) {
                            audioSyncEngine.configureFormat(inputFormat.sampleRate, inputFormat.channelCount, inputFormat.pcmEncoding);
                        }
                    }

                    @Override
                    public void setOutputStreamOffsetUs(long outputStreamOffsetUs) {
                        super.setOutputStreamOffsetUs(outputStreamOffsetUs);
                        this.streamOffsetUs = outputStreamOffsetUs;
                    }

                    @Override
                    public void flush() {
                        super.flush();
                        if (audioSyncEngine != null) {
                            audioSyncEngine.onAudioFlushed();
                        }
                    }

                    @Override
                    public boolean handleBuffer(@NonNull java.nio.ByteBuffer buffer, long presentationTimeUs, int encodedAccessUnitCount)
                            throws AudioSink.InitializationException, AudioSink.WriteException {
                        int posBefore = buffer.position();
                        boolean handled = super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount);
                        int consumed = buffer.position() - posBefore;
                        if (isRawPcm && consumed > 0 && audioSyncEngine != null) {
                            long mediaMs = Math.max(0L, (presentationTimeUs - streamOffsetUs) / 1000L);
                            audioSyncEngine.ingestPcm(mediaMs, buffer, posBefore, consumed);
                        }
                        return handled;
                    }
                };
            }
        };

        player = new ExoPlayer.Builder(this, renderersFactory)
                .setMediaSourceFactory(mediaSourceFactory)
                .setLoadControl(loadControl)
                .setBandwidthMeter(bandwidthMeter)
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .build();
        player.setTrackSelectionParameters(
                player.getTrackSelectionParameters().buildUpon()
                        .setPreferredAudioLanguages("ja", "jpn", "jp")
                        .build()
        );
        player.setVideoScalingMode(C.VIDEO_SCALING_MODE_SCALE_TO_FIT);

        // Fase 2.1: Jika pemutaran dilanjutkan dari notifikasi saat layar mati,
        // tahan wake lock jaringan agar audio tidak tersendat. Tidak ada efek saat fg.
        try {
            player.setWakeMode(C.WAKE_MODE_NETWORK);
        } catch (Throwable ignored) {}

        // Logger performa DEBUG-ONLY: first frame, dropped frames, rebuffering
        androidx.media3.exoplayer.analytics.AnalyticsListener perfListener = id.shisen.app.util.PerfLogger.exoPlayerListener();
        if (perfListener != null) {
            player.addAnalyticsListener(perfListener);
        }
        forwardingPlayer = new ForwardingPlayer(player) {
            @Override
            public boolean isCommandAvailable(int command) {
                if (command == Player.COMMAND_SEEK_TO_NEXT || command == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM) {
                    return getNextEpisodeIndex() != -1;
                }
                if (command == Player.COMMAND_SEEK_TO_PREVIOUS || command == Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM) {
                    return getPrevEpisodeIndex() != -1;
                }
                return super.isCommandAvailable(command);
            }

            @Override
            public Player.Commands getAvailableCommands() {
                Player.Commands.Builder builder = super.getAvailableCommands().buildUpon();
                if (getNextEpisodeIndex() != -1) {
                    builder.add(Player.COMMAND_SEEK_TO_NEXT);
                    builder.add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM);
                } else {
                    builder.remove(Player.COMMAND_SEEK_TO_NEXT);
                    builder.remove(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM);
                }
                if (getPrevEpisodeIndex() != -1) {
                    builder.add(Player.COMMAND_SEEK_TO_PREVIOUS);
                    builder.add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM);
                } else {
                    builder.remove(Player.COMMAND_SEEK_TO_PREVIOUS);
                    builder.remove(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM);
                }
                return builder.build();
            }

            @Override
            public void seekToNext() {
                playNextEpisode();
            }

            @Override
            public void seekToNextMediaItem() {
                playNextEpisode();
            }

            @Override
            public void seekToPrevious() {
                playPrevEpisode();
            }

            @Override
            public void seekToPreviousMediaItem() {
                playPrevEpisode();
            }
        };
        playerView.setPlayer(forwardingPlayer);
        playerView.setShowNextButton(true);
        playerView.setShowPreviousButton(true);
        playerView.setShowRewindButton(true);
        playerView.setShowFastForwardButton(true);
        playerView.setShowSubtitleButton(true);
        playerView.setShowVrButton(isPipSupported());

        // Initialize Media3 MediaSession & background PlaybackService
        try {
            Intent sessionIntent = new Intent(this, PlayerActivity.class);
            if (anime != null) sessionIntent.putExtra("slug", anime.slug);
            sessionIntent.putExtra("selectedIndex", currentIndex);

            PendingIntent pi = PendingIntent.getActivity(this, 0, sessionIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
            mediaSession = new MediaSession.Builder(this, forwardingPlayer)
                    .setSessionActivity(pi)
                    // Whitelist controller: hanya app sendiri, controller notifikasi media,
                    // dan sistem tepercaya (lockscreen/headset). Pihak ketiga ditolak.
                    .setCallback(PlaybackService.createControllerCallback(this))
                    .build();
            PlaybackService.setActiveSession(mediaSession);

            checkAndStartPlaybackService();
        } catch (Throwable ignored) {}

        // Hide default ExoPlayer subtitle view since we use seamless custom overlay
        androidx.media3.ui.SubtitleView subView = playerView.getSubtitleView();
        if (subView != null) {
            subView.setVisibility(View.GONE);
            subView.setUserDefaultStyle();
        }

        // Pertahankan tvSubtitles di fl_player_wrapper (di atas player_view SurfaceView) agar tetap ter-composite saat HUD TV disembunyikan
        if (tvSubtitles != null) {
            tvSubtitles.setElevation(25f);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                tvSubtitles.setZ(25f);
            }
            tvSubtitles.bringToFront();
        }

        bindExoControlButtons();

        player.addListener(new Player.Listener() {
            @Override
            public void onVideoSizeChanged(@NonNull androidx.media3.common.VideoSize videoSize) {
                applyEffectiveResizeMode();
            }

            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_BUFFERING) {
                    if (tvBufferingText != null) tvBufferingText.setText(R.string.player_buffering_stream);
                    updateBufferingLayoutPosition(isControllerVisible);
                    if (layoutBuffering != null) layoutBuffering.setVisibility(View.VISIBLE);
                } else {
                    if (layoutBuffering != null) layoutBuffering.setVisibility(View.GONE);
                }
                if (playbackState == Player.STATE_READY) {
                    streamRetryAttempts = 0;
                    serverFailoverCount = 0;
                }

                if (playbackState == Player.STATE_ENDED) {
                    if (anime != null && currentIndex >= 0 && currentIndex < episodeList.size()) {
                        Episode currEp = episodeList.get(currentIndex);
                        dbExecutor.execute(() -> {
                            try {
                                MenatapDatabase.getInstance(getApplicationContext()).clearEpisodeProgress(anime.slug, currEp.number);
                            } catch (Throwable ignored) {}
                        });
                    }
                    if (sleepTimerEndOfEpisode) {
                        sleepTimerEndOfEpisode = false;
                        sleepTimerPresetMinutes = 0;
                        expireSleepTimer();
                    } else if (AppSettings.isAutoNextEpisodeEnabled(PlayerActivity.this) && getNextEpisodeIndex() != -1) {
                        playNextEpisode();
                    } else if (PlayerKeys.isTv()) {
                        showTvController(true);
                    } else if (playerView != null) {
                        playerView.showController();
                    }
                }
            }

            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                updateKeepScreenOn(isPlaying);
                if (btnExoPlayPause instanceof ImageView) {
                    ((ImageView) btnExoPlayPause).setImageResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
                }
                if (isPlaying) {
                    startProgressTracker();
                } else {
                    stopProgressTracker();
                    saveCurrentPlayback();
                }
            }

            @Override
            public void onTracksChanged(@NonNull androidx.media3.common.Tracks tracks) {
                preferJapaneseAudioTrack(tracks);
                if (currentStreamSource != null && "Offline".equals(currentStreamSource.provider)) {
                    syncQualityButtonWithActiveTrack();
                    return;
                }
                String savedQuality = getSharedPreferences("menatap_player_prefs", Context.MODE_PRIVATE)
                        .getString("pref_quality", "auto");
                if (PlayerKeys.isTv()) {
                    if (savedQuality != null && !"auto".equalsIgnoreCase(savedQuality)) {
                        applyHlsTrackSelection(savedQuality);
                    }
                    return;
                }
                if (currentStreamSource != null && currentStreamSource.qualityUrls != null
                        && currentStreamSource.qualityUrls.size() >= 2) {
                    return;
                }
                if (savedQuality != null && !"auto".equalsIgnoreCase(savedQuality)) {
                    if (!savedQuality.equalsIgnoreCase(lastAppliedQualityKey)) {
                        applyHlsTrackSelection(savedQuality);
                    }
                } else {
                    syncQualityButtonWithActiveTrack();
                }
            }

            @Override
            public void onEvents(@NonNull Player player, @NonNull Player.Events events) {
                // Media3 PlayerControlView men-disable exo_subtitle saat track teks internal kosong;
                // jalankan post agar tombol CC eksternal selalu aktif & dapat diklik/difokuskan.
                if (playerView != null) {
                    playerView.post(PlayerActivity.this::enforceExoSubButtonReady);
                }
            }

            @Override
            public void onPlayerError(@NonNull androidx.media3.common.PlaybackException error) {
                if (layoutBuffering != null) layoutBuffering.setVisibility(View.GONE);
                Throwable cause = error.getCause();
                String msg = cause != null ? cause.getMessage() : error.getMessage();

                if (currentStreamSource != null && "Offline".equals(currentStreamSource.provider)) {
                    streamRetryAttempts = 0;
                    String offlineErr = getString(R.string.player_toast_offline_failed, msg != null ? msg : "Unknown");
                    if (PlayerKeys.isTv()) {
                        showTvStreamErrorDialog(offlineErr);
                    } else {
                        Toast.makeText(PlayerActivity.this, offlineErr, Toast.LENGTH_LONG).show();
                    }
                    return;
                }

                boolean isBadHttpStatus = error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS;
                boolean isConnectionOrSslError = error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
                        || error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                        || isBadHttpStatus
                        || (msg != null && (
                        msg.contains("Connection reset")
                        || msg.contains("Failed to connect to")
                        || msg.contains("SSLHandshakeException")
                        || msg.contains("SSL handshake aborted")
                        || msg.contains("I/O error during system call")
                        || msg.contains("Socket is closed")
                        || msg.contains("Socket closed")
                        || msg.contains("Software caused connection abort")
                        || msg.contains("Broken pipe")
                ));

                if (player != null && !isFinishing() && isConnectionOrSslError && streamRetryAttempts < 3) {
                    streamRetryAttempts++;
                    long currentPos = player.getCurrentPosition();

                    // Failover otomatis antar tier provider jika stream saat ini terblokir/gagal (HTTP 403 langsung failover)
                    if ((isBadHttpStatus || streamRetryAttempts >= 2) && serverFailoverCount < 3
                            && currentIndex >= 0 && currentIndex < episodeList.size()) {
                        serverFailoverCount++;
                        streamRetryAttempts = 0;
                        String fallbackServer = "anichan";
                        if (preferredServer == null || "miruro".equalsIgnoreCase(preferredServer)
                                || "auto".equalsIgnoreCase(preferredServer)) {
                            fallbackServer = "hianime";
                        } else if ("anichan".equalsIgnoreCase(preferredServer)) {
                            fallbackServer = "otakudesu";
                        } else if ("otakudesu".equalsIgnoreCase(preferredServer)) {
                            fallbackServer = "hianimes_se";
                        }
                        Toast.makeText(PlayerActivity.this, "Koneksi terganggu, beralih ke server alternatif...", Toast.LENGTH_SHORT).show();
                        playEpisodeWithServer(currentIndex, fallbackServer, currentPos > 0 ? currentPos : -1, false);
                        return;
                    }

                    player.prepare();
                    if (currentPos > 0) {
                        player.seekTo(currentPos);
                    }
                    player.play();
                    return;
                }

                // Fallback otomatis ke resolusi lebih rendah jika hardware decoder TV / perangkat gagal memutar 1080p
                boolean isCodecOrRendererError = error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
                        || error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_FAILED
                        || (msg != null && (msg.contains("Decoder") || msg.contains("MediaCodec") || msg.contains("renderer")));
                if (player != null && !isFinishing() && isCodecOrRendererError && streamRetryAttempts < 2) {
                    streamRetryAttempts++;
                    applyHlsTrackSelection("720p");
                    player.prepare();
                    player.play();
                    Toast.makeText(PlayerActivity.this, "Menyesuaikan video ke 720p untuk kompatibilitas perangkat...", Toast.LENGTH_SHORT).show();
                    return;
                }
                streamRetryAttempts = 0;
                String finalMsg = getString(R.string.player_toast_stream_failed, msg);
                if (PlayerKeys.isTv()) {
                    showTvStreamErrorDialog(finalMsg);
                } else {
                    Toast.makeText(PlayerActivity.this, finalMsg, Toast.LENGTH_LONG).show();
                }
            }
        });

        // Controller visibility listener to sync landscape top bar
        playerView.setControllerVisibilityListener((PlayerView.ControllerVisibilityListener) visibility -> {
            if (visibility == View.VISIBLE) {
                updateNextPrevButtons();
                playerView.post(this::enforceExoSubButtonReady);
                if (PlayerKeys.isTv() && btnExoPlayPause != null && !isAnyDialogShowing()) {
                    View curFocus = getCurrentFocus();
                    if (curFocus == null || curFocus == playerView || !curFocus.isShown()) {
                        btnExoPlayPause.post(btnExoPlayPause::requestFocus);
                    }
                }
            }
            isControllerVisible = (visibility == View.VISIBLE);
            boolean isLandscape = isLandscapeLayoutActive();
            updateControllerResponsiveLayout(isLandscape, isControllerVisible);
            if (PlayerKeys.isTv()) {
                applySubtitleStyle();
            }
            if (isLandscape && !isScreenLocked) {
                if (visibility == View.VISIBLE) {
                    showTopBar(false, true);
                } else {
                    hideTopBar(false);
                }
            } else {
                hideTopBar(false);
            }
            // Kembalikan fokus dari tombol overlay tersembunyi ke playerView saat auto-hide di TV
            if (visibility != View.VISIBLE && PlayerKeys.isTv() && !isAnyDialogShowing()) {
                View curFocus = getCurrentFocus();
                boolean keepSkipFocus = curFocus == btnSkipOpEd && btnSkipOpEd != null && btnSkipOpEd.getVisibility() == View.VISIBLE;
                if (!keepSkipFocus && curFocus != null && curFocus != playerView) {
                    playerView.requestFocus();
                }
            }
        });
    }

    private void initNotificationPermissionLauncher() {
        postNotificationLauncher = registerForActivityResult(
                new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
                isGranted -> {
                    if (!isGranted) {
                        Toast.makeText(this, R.string.player_toast_notification_disabled, Toast.LENGTH_SHORT).show();
                    }
                    startPlaybackServiceDirectly();
                }
        );
    }

    private void checkAndStartPlaybackService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                if (postNotificationLauncher != null) {
                    postNotificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS);
                    return;
                }
            }
        }
        startPlaybackServiceDirectly();
    }

    private void startPlaybackServiceDirectly() {
        Intent serviceIntent = new Intent(this, PlaybackService.class);
        try {
            startService(serviceIntent);
        } catch (Throwable ignored) {}
    }

    private void showTopBar(boolean animate) {
        showTopBar(animate, isLandscapeLayoutActive());
    }

    private void updateTopClock() {
        if (tvPlayerClock == null) return;
        String now = new java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(new java.util.Date());
        tvPlayerClock.setText(now);
    }

    private void showTopBar(boolean animate, boolean isLandscape) {
        if (layoutTopBar == null) return;
        if (!isLandscape || isScreenLocked) {
            layoutTopBar.setVisibility(View.GONE);
            return;
        }

        boolean isInPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode();
        if (isInPip) {
            layoutTopBar.setVisibility(View.GONE);
            return;
        }

        updateTopClock();
        if (btnScreenLock != null) {
            btnScreenLock.setVisibility(PlayerKeys.isTv() ? View.GONE : View.VISIBLE);
        }
        if (tvPlayerClock != null) {
            tvPlayerClock.setVisibility(View.VISIBLE);
        }
        layoutTopBar.setVisibility(View.VISIBLE);
        layoutTopBar.setAlpha(1.0f);
        layoutTopBar.bringToFront();
    }

    private void hideTopBar(boolean animate) {
        if (layoutTopBar == null) return;
        layoutTopBar.setVisibility(View.GONE);
        layoutTopBar.setAlpha(1.0f);
    }

    private void bindExoControlButtons() {
        playerView.post(() -> {
            View controlsBg = playerView.findViewById(androidx.media3.ui.R.id.exo_controls_background);
            if (controlsBg != null) {
                controlsBg.setBackgroundResource(R.drawable.bg_exo_controls_scrim);
            }

            View exoBottomBar = playerView.findViewById(androidx.media3.ui.R.id.exo_bottom_bar);
            if (exoBottomBar != null) {
                exoBottomBar.setBackgroundResource(R.drawable.bg_player_bottom_scrim);
            }

            View posView = playerView.findViewById(androidx.media3.ui.R.id.exo_position);
            if (posView instanceof TextView) {
                ((TextView) posView).setTextColor(0xFFF5F5F7);
                ((TextView) posView).setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            }

            View durView = playerView.findViewById(androidx.media3.ui.R.id.exo_duration);
            if (durView instanceof TextView) {
                ((TextView) durView).setTextColor(0xFFA1A1A6);
                ((TextView) durView).setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            }

            int exoAccent = AnimeThemeManager.getPrimaryAccentColor(this);
            TimeBar timeBar = playerView.findViewById(androidx.media3.ui.R.id.exo_progress);
            if (timeBar instanceof DefaultTimeBar) {
                DefaultTimeBar dtb = (DefaultTimeBar) timeBar;
                dtb.setPlayedColor(exoAccent);
                dtb.setScrubberColor(exoAccent);
                dtb.setBufferedColor(AnimeThemeManager.withAlpha(exoAccent, 0x66));
                dtb.setUnplayedColor(0x33FFFFFF);
                dtb.setKeyTimeIncrement(10000);
                dtb.addListener(new TimeBar.OnScrubListener() {
                    @Override
                    public void onScrubStart(TimeBar timeBar, long position) {
                        HapticHelper.performClick(playerView);
                    }

                    @Override
                    public void onScrubMove(TimeBar timeBar, long position) {
                        HapticHelper.performTick(playerView);
                    }

                    @Override
                    public void onScrubStop(TimeBar timeBar, long position, boolean canceled) {
                        HapticHelper.performClick(playerView);
                    }
                });
            }

            // 1. Play / Pause Center
            btnExoPlayPause = playerView.findViewById(androidx.media3.ui.R.id.exo_play_pause);
            if (btnExoPlayPause == null) {
                btnExoPlayPause = playerView.findViewById(androidx.media3.ui.R.id.exo_play);
            }
            if (btnExoPlayPause != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnExoPlayPause, AnimeThemeManager.createExoButtonDrawable(this, true));
                if (btnExoPlayPause instanceof ImageView) {
                    boolean playing = player != null && player.isPlaying();
                    ((ImageView) btnExoPlayPause).setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
                }
            }

            // 2. Rewind (-10s sinkron dengan ikon ic_replay_10 & double-tap)
            btnExoRew = playerView.findViewById(androidx.media3.ui.R.id.exo_rew);
            if (btnExoRew == null) {
                btnExoRew = playerView.findViewById(androidx.media3.ui.R.id.exo_rew_with_amount);
            }
            if (btnExoRew != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnExoRew, AnimeThemeManager.createExoButtonDrawable(this, false));
                btnExoRew.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    seekRelative(-10000);
                    showRippleFeedback(tvRippleLeft);
                });
            }

            // 3. Fast Forward (+10s sinkron dengan ikon ic_forward_10 & double-tap)
            btnExoFfwd = playerView.findViewById(androidx.media3.ui.R.id.exo_ffwd);
            if (btnExoFfwd == null) {
                btnExoFfwd = playerView.findViewById(androidx.media3.ui.R.id.exo_ffwd_with_amount);
            }
            if (btnExoFfwd != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnExoFfwd, AnimeThemeManager.createExoButtonDrawable(this, false));
                btnExoFfwd.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    seekRelative(10000);
                    showRippleFeedback(tvRippleRight);
                });
            }

            // 4. Next & Prev Episode
            btnExoNext = playerView.findViewById(androidx.media3.ui.R.id.exo_next);
            if (btnExoNext != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnExoNext, AnimeThemeManager.createExoButtonDrawable(this, false));
                btnExoNext.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    playNextEpisode();
                });
            }

            btnExoPrev = playerView.findViewById(androidx.media3.ui.R.id.exo_prev);
            if (btnExoPrev != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnExoPrev, AnimeThemeManager.createExoButtonDrawable(this, false));
                btnExoPrev.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    playPrevEpisode();
                });
            }
            updateNextPrevButtons();

            // 5. Subtitle Button (CC)
            btnExoSub = playerView.findViewById(androidx.media3.ui.R.id.exo_subtitle);
            if (btnExoSub != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnExoSub, AnimeThemeManager.createExoButtonDrawable(this, false));
                btnExoSub.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    showSubtitleSelectorDialog();
                });
                enforceExoSubButtonReady();
            }

            // 6. Picture-in-Picture (exo_vr)
            btnExoPip = playerView.findViewById(androidx.media3.ui.R.id.exo_vr);
            if (btnExoPip != null) {
                boolean showPip = !PlayerKeys.isTv() && isPipSupported();
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnExoPip, AnimeThemeManager.createExoButtonDrawable(this, false));
                if (btnExoPip instanceof ImageView) {
                    ((ImageView) btnExoPip).setImageResource(R.drawable.ic_pip);
                }
                btnExoPip.setVisibility(showPip ? View.VISIBLE : View.GONE);
                btnExoPip.setEnabled(showPip);
                btnExoPip.setClickable(showPip);
                btnExoPip.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    enterPipMode();
                });
            }

            // 7. Settings Button
            btnExoSettings = playerView.findViewById(androidx.media3.ui.R.id.exo_settings);
            if (btnExoSettings != null) {
                btnExoSettings.setVisibility(View.VISIBLE);
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnExoSettings, AnimeThemeManager.createExoButtonDrawable(this, false));
                btnExoSettings.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    showPlayerUnifiedSettingsDialog();
                });
            }

            // 8. Fullscreen / Aspect Ratio (sembunyikan di TV agar D-pad tidak memicu zoom; rasio tetap ada di Quick Settings)
            btnExoFullscreen = playerView.findViewById(androidx.media3.ui.R.id.exo_fullscreen);
            if (btnExoFullscreen != null) {
                if (PlayerKeys.isTv()) {
                    btnExoFullscreen.setVisibility(View.GONE);
                    btnExoFullscreen.setFocusable(false);
                } else {
                    btnExoFullscreen.setVisibility(View.VISIBLE);
                    AnimeThemeManager.applyBackgroundPreservingPadding(
                            btnExoFullscreen, AnimeThemeManager.createExoButtonDrawable(this, false));
                    btnExoFullscreen.setOnClickListener(v -> {
                        HapticHelper.performClick(v);
                        if (isLandscapeLayoutActive()) {
                            cycleAspectRatio();
                        } else {
                            toggleFullscreen();
                        }
                    });
                    btnExoFullscreen.setOnLongClickListener(v -> {
                        HapticHelper.performClick(v);
                        if (isLandscapeLayoutActive()) {
                            cycleAspectRatio();
                        } else {
                            toggleFullscreen();
                        }
                        return true;
                    });
                }
            }

            View[] focusableControls = {
                    btnExoPlayPause, btnExoRew, btnExoFfwd, btnExoPrev, btnExoNext,
                    btnExoSub, btnExoPip, btnExoSettings, btnExoFullscreen,
                    btnPlayerBack, btnSkipOpEd
            };
            for (View ctrl : focusableControls) {
                if (ctrl != null && !(PlayerKeys.isTv() && ctrl == btnExoFullscreen)) {
                    ctrl.setFocusable(true);
                    id.shisen.app.util.TvFocusHelper.attachFocusScale(ctrl, 1.12f);
                }
            }
            if (btnPlayerBack != null && btnExoPlayPause != null && btnExoPlayPause.getId() != View.NO_ID) {
                btnPlayerBack.setNextFocusDownId(btnExoPlayPause.getId());
            }
            updateControllerResponsiveLayout(isLandscapeLayoutActive(), isControllerVisible);
        });
    }

    private void enforceExoSubButtonReady() {
        if (btnExoSub != null) {
            btnExoSub.setVisibility(View.VISIBLE);
            btnExoSub.setEnabled(true);
            btnExoSub.setClickable(true);
            btnExoSub.setFocusable(true);
            updateExoSubButtonState(subtitleManager != null && subtitleManager.isSubEnabled());
        }
    }

    private void updateExoSubButtonState(boolean enabled) {
        if (btnExoSub != null) {
            btnExoSub.setEnabled(true);
            btnExoSub.setClickable(true);
            btnExoSub.setAlpha(enabled ? 1.0f : 0.55f);
            if (btnExoSub instanceof ImageView) {
                ((ImageView) btnExoSub).setColorFilter(enabled ? AnimeThemeManager.getPrimaryAccentColor(this) : 0xFFFFFFFF);
            }
        }
    }

    private void seekRelative(long deltaMs) {
        if (player == null) return;
        long cur = player.getCurrentPosition();
        long dur = player.getDuration();
        long target = cur + deltaMs;
        if (target < 0) target = 0;
        if (dur > 0 && target > dur) target = dur;
        player.seekTo(target);
    }

    public boolean isPipSupported() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);
    }

    private void registerPipReceiver() {
        if (pipReceiver == null && isPipSupported()) {
            pipReceiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (intent == null || !ACTION_PIP_CONTROL.equals(intent.getAction()) || player == null) return;
                    int action = intent.getIntExtra(EXTRA_PIP_ACTION, 0);
                    if (action == PIP_ACTION_REWIND) {
                        seekRelative(-10000);
                    } else if (action == PIP_ACTION_PLAY_PAUSE) {
                        if (player.isPlaying()) {
                            player.pause();
                        } else {
                            player.play();
                        }
                        updatePipParams();
                    } else if (action == PIP_ACTION_FORWARD) {
                        seekRelative(10000);
                    }
                }
            };
            IntentFilter filter = new IntentFilter(ACTION_PIP_CONTROL);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(pipReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(pipReceiver, filter);
            }
            pipReceiverRegistered = true;
        }
    }

    private PictureInPictureParams buildPipParams() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null;

        PictureInPictureParams.Builder builder = new PictureInPictureParams.Builder();

        // 1. Native Video Aspect Ratio
        Rational rational = new Rational(16, 9);
        if (player != null && player.getVideoSize() != null && player.getVideoSize().width > 0 && player.getVideoSize().height > 0) {
            int w = player.getVideoSize().width;
            int h = player.getVideoSize().height;
            float ratio = (float) w / (float) h;
            if (ratio >= 0.418410f && ratio <= 2.39f) {
                rational = new Rational(w, h);
            }
        }
        builder.setAspectRatio(rational);

        // 2. Source Rect Hint
        if (playerView != null) {
            Rect sourceRect = new Rect();
            playerView.getGlobalVisibleRect(sourceRect);
            if (!sourceRect.isEmpty()) {
                builder.setSourceRectHint(sourceRect);
            }
        }

        // 3. Android 12+ (API 31) Auto-Enter and Seamless Resize
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(player != null && player.isPlaying());
            builder.setSeamlessResizeEnabled(true);
        }

        // 4. Remote Actions
        ArrayList<RemoteAction> actions = new ArrayList<>();

        // Action 1: Mundur 10 detik
        Intent rewindIntent = new Intent(ACTION_PIP_CONTROL).putExtra(EXTRA_PIP_ACTION, PIP_ACTION_REWIND);
        rewindIntent.setPackage(getPackageName());
        PendingIntent rewindPendingIntent = PendingIntent.getBroadcast(this, PIP_ACTION_REWIND, rewindIntent, PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0));
        Icon rewindIcon = Icon.createWithResource(this, R.drawable.ic_replay_10);
        actions.add(new RemoteAction(rewindIcon, "Mundur 10d", "Mundur 10 detik", rewindPendingIntent));

        // Action 2: Play / Pause
        boolean isPlaying = (player != null && player.isPlaying());
        Intent playPauseIntent = new Intent(ACTION_PIP_CONTROL).putExtra(EXTRA_PIP_ACTION, PIP_ACTION_PLAY_PAUSE);
        playPauseIntent.setPackage(getPackageName());
        PendingIntent playPausePendingIntent = PendingIntent.getBroadcast(this, PIP_ACTION_PLAY_PAUSE, playPauseIntent, PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0));
        Icon playPauseIcon = Icon.createWithResource(this, isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
        actions.add(new RemoteAction(playPauseIcon, isPlaying ? "Jeda" : "Putar", isPlaying ? "Jeda video" : "Putar video", playPausePendingIntent));

        // Action 3: Maju 10 detik
        Intent forwardIntent = new Intent(ACTION_PIP_CONTROL).putExtra(EXTRA_PIP_ACTION, PIP_ACTION_FORWARD);
        forwardIntent.setPackage(getPackageName());
        PendingIntent forwardPendingIntent = PendingIntent.getBroadcast(this, PIP_ACTION_FORWARD, forwardIntent, PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0));
        Icon forwardIcon = Icon.createWithResource(this, R.drawable.ic_forward_10);
        actions.add(new RemoteAction(forwardIcon, "Maju 10d", "Maju 10 detik", forwardPendingIntent));

        builder.setActions(actions);

        return builder.build();
    }

    private void updatePipParams() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isPipSupported()) {
            try {
                PictureInPictureParams params = buildPipParams();
                if (params != null) {
                    setPictureInPictureParams(params);
                }
            } catch (Throwable ignored) {}
        }
    }

    private void enterPipMode() {
        if (!isPipSupported() || player == null) return;

        // Safety Screen Lock MUTLAK TIDAK DIBERLAKUKAN di PiP!
        if (isScreenLocked) {
            unlockScreen(false);
        }
        if (layoutSafetyUnlock != null) {
            layoutSafetyUnlock.setVisibility(View.GONE);
        }

        if (playerView != null) {
            playerView.hideController();
        }
        hideTopBar(false);
        if (layoutPortraitBottom != null) layoutPortraitBottom.setVisibility(View.GONE);
        if (btnScreenLock != null) btnScreenLock.setVisibility(View.GONE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                PictureInPictureParams params = buildPipParams();
                if (params != null) {
                    enterPictureInPictureMode(params);
                }
            } catch (Throwable t) {
                Toast.makeText(this, getString(R.string.player_toast_pip_failed, t.getMessage()), Toast.LENGTH_SHORT).show();
            }
        }
    }

    public static int calculatePortraitEpisodeSpan(int widthPixels, float density) {
        float safeDensity = Math.max(1.0f, density);
        int widthDp = (int) (widthPixels / safeDensity);
        if (widthDp >= 900) return 6;
        if (widthDp >= 600) return 5;
        return 4;
    }

    private void setupPortraitRecycler() {
        episodeAdapter = new EpisodeAdapter(this);
        if (!PlayerKeys.isTv()) {
            episodeAdapter.setListMode(true);
            rvPortraitEpisodes.setLayoutManager(new LinearLayoutManager(this));
            rvPortraitEpisodes.setAdapter(episodeAdapter);
        }

        // Mark watched state, progress & download badge (batch lookup)
        String slug = anime != null ? anime.slug : "";
        MenatapDatabase db = MenatapDatabase.getInstance(this);
        java.util.Set<Integer> watchedSet = db.getWatchedEpisodeNumbers(slug);
        for (Episode ep : episodeList) {
            ep.isWatched = watchedSet.contains(ep.number);
        }
        episodeAdapter.setProgressMap(db.getEpisodeProgressMap(slug));
        episodeAdapter.setData(episodeList);
        refreshPortraitDownloads();
        tvPortraitEpCount.setText(getString(R.string.player_episodes_title) + " (" + episodeList.size() + ")");

        episodeAdapter.setListener((episode, position) -> playEpisode(position));
    }

    private void refreshPortraitDownloads() {
        if (episodeAdapter == null || anime == null || anime.slug == null) return;
        mainHandler.post(() -> {
            if (isFinishing() || isDestroyed() || episodeAdapter == null) return;
            java.util.List<MenatapDatabase.DownloadRecord> records =
                    MenatapDatabase.getInstance(this).getDownloadsByAnime(anime.slug);
            java.util.Map<Integer, MenatapDatabase.DownloadRecord> dlMap = new java.util.HashMap<>();
            for (MenatapDatabase.DownloadRecord r : records) {
                dlMap.put(r.epNumber, r);
            }
            episodeAdapter.setDownloadMap(dlMap);
        });
    }

    private void toggleEpisodeSort() {
        int currentEpNumber = (currentIndex >= 0 && currentIndex < episodeList.size())
                ? episodeList.get(currentIndex).number : -1;
        isSortAscending = !isSortAscending;
        btnPortraitSort.setText(isSortAscending ? R.string.player_order_asc : R.string.player_order_desc);
        Collections.reverse(episodeList);
        episodeAdapter.setData(episodeList);
        if (currentEpNumber != -1) {
            int newIdx = episodeAdapter.findPositionByNumber(currentEpNumber);
            if (newIdx != -1) currentIndex = newIdx;
            episodeAdapter.setCurrentPlayingNumber(currentEpNumber);
        }
        updateNextPrevButtons();
    }

    private float dpToPx(float dp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }

    private void startHoldingSpeed() {
        if (player == null || isHoldingSpeed || isHoldingRewind) return;
        isHoldingSpeed = true;
        player.setPlaybackParameters(new PlaybackParameters(2.0f));
        if (tvHoldSpeedIcon != null) tvHoldSpeedIcon.setText("⚡");
        if (tvHoldSpeedText != null) tvHoldSpeedText.setText(R.string.player_fast_forward);
        hudHoldSpeed.setVisibility(View.VISIBLE);
        HapticHelper.performTick(playerView);
    }

    private void stopHoldingSpeed() {
        if (!isHoldingSpeed) return;
        isHoldingSpeed = false;
        if (player != null) {
            player.setPlaybackParameters(new PlaybackParameters(currentSpeed));
        }
        hudHoldSpeed.setVisibility(View.GONE);
    }

    private void startHoldingRewind() {
        if (player == null || isHoldingRewind || isHoldingSpeed) return;
        isHoldingRewind = true;
        if (tvHoldSpeedIcon != null) tvHoldSpeedIcon.setText("⏪");
        if (tvHoldSpeedText != null) tvHoldSpeedText.setText(R.string.player_rewind);
        hudHoldSpeed.setVisibility(View.VISIBLE);
        HapticHelper.performTick(playerView);
        gestureHandler.post(holdRewindRunnable);
    }

    private void stopHoldingRewind() {
        if (!isHoldingRewind) return;
        isHoldingRewind = false;
        gestureHandler.removeCallbacks(holdRewindRunnable);
        hudHoldSpeed.setVisibility(View.GONE);
    }

    private void setupGestureControls() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(@NonNull MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                if (isScreenLocked) return false;
                boolean isControlsShowing = (layoutTopBar != null && layoutTopBar.getVisibility() == View.VISIBLE)
                        || (playerView != null && playerView.isControllerFullyVisible());
                if (isControlsShowing) {
                    if (playerView != null) playerView.hideController();
                    hideTopBar(false);
                } else {
                    if (playerView != null) playerView.showController();
                    if (isLandscapeLayoutActive()) {
                        showTopBar(false, true);
                    }
                }
                return true;
            }

            @Override
            public boolean onDoubleTap(@NonNull MotionEvent e) {
                if (player == null || isScreenLocked || playerView == null) return false;
                int width = playerView.getWidth();
                if (width <= 0) return false;
                float x = e.getX();

                if (x < width * 0.35f) {
                    seekRelative(-10000);
                    showRippleFeedback(tvRippleLeft);
                } else if (x > width * 0.65f) {
                    seekRelative(10000);
                    showRippleFeedback(tvRippleRight);
                } else {
                    if (player.isPlaying()) {
                        player.pause();
                    } else {
                        player.play();
                    }
                }
                HapticHelper.performTick(playerView);
                return true;
            }

            @Override
            public void onLongPress(@NonNull MotionEvent e) {
                if (player == null || isScreenLocked || activeGestureZone != 0 || playerView == null) return;
                int width = playerView.getWidth();
                if (width <= 0) return;
                float x = e.getX();

                if (x >= width * 0.5f) {
                    startHoldingSpeed();
                } else {
                    startHoldingRewind();
                }
            }

            @Override
            public boolean onScroll(MotionEvent e1, @NonNull MotionEvent e2, float distanceX, float distanceY) {
                if (isScreenLocked || isHoldingSpeed || isHoldingRewind || e1 == null || e2 == null || playerView == null) return false;

                float viewHeight = playerView.getHeight();
                float viewWidth = playerView.getWidth();
                if (viewHeight <= 0 || viewWidth <= 0) return false;

                // Exclusion zones: cegah swipe saat menyentuh status bar atau navigation bar
                boolean isLandscape = isLandscapeLayoutActive();
                float topExclusion = isLandscape ? Math.max(dpToPx(50), viewHeight * 0.12f) : dpToPx(24);
                float bottomExclusion = viewHeight - (isLandscape ? Math.max(dpToPx(40), viewHeight * 0.10f) : dpToPx(24));
                if (e1.getY() < topExclusion || e1.getY() > bottomExclusion) {
                    return false;
                }

                // Disambiguasi awal dan penguncian zona (Edge zoning: kiri 35% kecerahan, kanan 35% volume, tengah 30% deadzone)
                if (activeGestureZone == 0) {
                    float totalDeltaY = Math.abs(e1.getY() - e2.getY());
                    float totalDeltaX = Math.abs(e1.getX() - e2.getX());
                    if (totalDeltaY < dpToPx(12) || totalDeltaY <= totalDeltaX * 1.2f) {
                        return false;
                    }
                    if (e1.getX() <= viewWidth * 0.35f) {
                        activeGestureZone = 1;
                    } else if (e1.getX() >= viewWidth * 0.65f) {
                        activeGestureZone = 2;
                    } else {
                        return false; // Deadzone di tengah layar
                    }
                }

                if (activeGestureZone == 1) {
                    handleBrightnessSwipe(distanceY / viewHeight);
                    return true;
                } else if (activeGestureZone == 2) {
                    handleVolumeSwipe(distanceY / viewHeight);
                    return true;
                }
                return false;
            }
        });

        scaleGestureDetector = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                if (isScreenLocked || playerView == null || !isLandscapeLayoutActive()) return false;
                float factor = detector.getScaleFactor();
                if (factor > 1.08f && currentResizeMode != AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
                    currentResizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM;
                    playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
                    btnAspect.setText(R.string.player_zoom);
                    showOsd("⛶", 100);
                    HapticHelper.performClick(playerView);
                    return true;
                } else if (factor < 0.92f && currentResizeMode != AspectRatioFrameLayout.RESIZE_MODE_FIT) {
                    currentResizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT;
                    playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
                    btnAspect.setText(R.string.player_fit);
                    showOsd("⛶", 0);
                    HapticHelper.performClick(playerView);
                    return true;
                }
                return false;
            }
        });

        playerView.setOnTouchListener((v, event) -> {
            if (isScreenLocked) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    showSafetyUnlockPill();
                }
                return true;
            }

            if (scaleGestureDetector != null && event.getPointerCount() > 1) {
                scaleGestureDetector.onTouchEvent(event);
                activeGestureZone = 0;
                return true;
            }

            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                activeGestureZone = 0;
                if (audioManager != null) {
                    int maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    int curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
                    currentVolumeFraction = maxVol > 0 ? ((float) curVol / (float) maxVol) : 0f;
                }
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                currentBrightness = lp.screenBrightness < 0 ? 0.5f : lp.screenBrightness;
                lastHapticStep = (int) (currentBrightness * 100) / 5;
            } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                currentVolumeFraction = -1f;
                activeGestureZone = 0;
                if (isHoldingSpeed) {
                    stopHoldingSpeed();
                }
                if (isHoldingRewind) {
                    stopHoldingRewind();
                }
            }

            boolean handled = gestureDetector.onTouchEvent(event);
            return handled || activeGestureZone != 0 || isHoldingSpeed || isHoldingRewind;
        });
    }

    private void handleBrightnessSwipe(float deltaFraction) {
        if (currentBrightness < 0) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            currentBrightness = lp.screenBrightness < 0 ? 0.5f : lp.screenBrightness;
        }
        currentBrightness = Math.max(0.01f, Math.min(1.0f, currentBrightness + deltaFraction * 1.5f));
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = currentBrightness;
        getWindow().setAttributes(lp);

        int percent = Math.round(currentBrightness * 100);
        int step = percent / 5;
        if (step != lastHapticStep) {
            lastHapticStep = step;
            HapticHelper.performTick(playerView);
        }
        showOsd("☀", percent);
    }

    private void handleVolumeSwipe(float deltaFraction) {
        if (audioManager == null) return;
        int maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        if (maxVol <= 0) return;

        if (currentVolumeFraction < 0) {
            int curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            currentVolumeFraction = (float) curVol / (float) maxVol;
        }

        currentVolumeFraction = Math.max(0f, Math.min(1.0f, currentVolumeFraction + deltaFraction * 1.5f));
        int targetVol = Math.round(currentVolumeFraction * maxVol);
        int curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        if (targetVol != curVol) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0);
            HapticHelper.performTick(playerView);
        }

        int percent = Math.round(currentVolumeFraction * 100);
        int step = percent / 5;
        if (step != lastHapticStep) {
            lastHapticStep = step;
            HapticHelper.performTick(playerView);
        }
        String icon = targetVol == 0 ? "🔇" : (percent < 50 ? "🔉" : "🔊");
        showOsd(icon, percent);
    }

    private void showOsd(String icon, int percent) {
        tvOsdIcon.setText(icon);
        pbOsdBar.setProgress(percent);
        tvOsdVal.setText(percent + "%");
        hudOsd.bringToFront();
        if (hudOsd.getVisibility() != View.VISIBLE) {
            hudOsd.setAlpha(0f);
            hudOsd.setVisibility(View.VISIBLE);
            hudOsd.animate().alpha(1f).setDuration(120).start();
        } else {
            hudOsd.animate().cancel();
            hudOsd.setAlpha(1f);
        }

        autoHideHandler.removeCallbacksAndMessages(null);
        autoHideHandler.postDelayed(() -> {
            if (hudOsd != null && hudOsd.getVisibility() == View.VISIBLE) {
                hudOsd.animate().alpha(0f).setDuration(180).withEndAction(() -> hudOsd.setVisibility(View.GONE)).start();
            }
        }, 1200);
    }

    private void showRippleFeedback(View rippleView) {
        rippleView.setVisibility(View.VISIBLE);
        rippleView.setAlpha(1.0f);
        rippleView.animate().alpha(0.0f).setDuration(500).withEndAction(() -> rippleView.setVisibility(View.GONE)).start();
    }

    private void playEpisode(int index) {
        playEpisodeWithServer(index, preferredServer, -1);
    }

    private void playEpisode(int index, long explicitResumeMs) {
        playEpisodeWithServer(index, preferredServer, explicitResumeMs);
    }

    private void playEpisodeWithServer(int index, String server) {
        serverFailoverCount = 0;
        streamRetryAttempts = 0;
        playEpisodeWithServer(index, server, -1);
    }

    private void playEpisodeWithServer(int index, String server, long explicitResumeMs) {
        playEpisodeWithServer(index, server, explicitResumeMs, true);
    }

    private void playEpisodeWithServer(int index, String server, long explicitResumeMs, boolean allowOffline) {
        if (index < 0 || index >= episodeList.size()) return;
        currentIndex = index;
        updateNextPrevButtons();
        preferredServer = server != null ? server : "miruro";
        updatePortraitServerButton();
        Episode ep = episodeList.get(index);

        String displayTitle = anime.getDisplayTitle();
        tvPortraitAnimeTitle.setText(displayTitle);
        tvPlayerTitle.setText(displayTitle + " · Ep " + ep.number);
        tvPortraitCurrentEp.setText("Episode " + ep.number + " · Menghubungkan (" + preferredServer.toUpperCase() + ")...");
        episodeAdapter.setCurrentPlayingNumber(ep.number);
        rvPortraitEpisodes.smoothScrollToPosition(index);

        if (tvBufferingText != null) tvBufferingText.setText(R.string.player_preparing_stream);
        updateBufferingLayoutPosition(isControllerVisible);
        if (layoutBuffering != null) layoutBuffering.setVisibility(View.VISIBLE);
        if (btnPortraitSub != null) {
            if (AppSettings.SUB_LANG_OFF.equalsIgnoreCase(AppSettings.getDefaultSubtitleLang(this))) {
                btnPortraitSub.setText(R.string.player_sub_off_short);
                btnPortraitSub.setAlpha(0.6f);
            } else {
                btnPortraitSub.setText("Sub: ...");
                btnPortraitSub.setAlpha(0.85f);
            }
        }
        btnSkipOpEd.setVisibility(View.GONE);
        currentSkipTimes = null;
        hasAutoSkippedIntro = false;
        hasAutoSkippedOutro = false;

        if (player != null) {
            player.stop();
        }

        // Reset subtitle cues & pending load callback for new episode
        if (pendingSubLoadRunnable != null) {
            subtitleHandler.removeCallbacks(pendingSubLoadRunnable);
            pendingSubLoadRunnable = null;
        }
        subtitleManager.clearCues();
        manualSyncOverride = false;
        if (audioSyncEngine != null) {
            audioSyncEngine.resetEpisode();
            audioSyncEngine.setMaskedIntervals(null);
            audioSyncEngine.setActive(false);
        }
        if (tvSubtitles != null) {
            tvSubtitles.setText("");
            tvSubtitles.setVisibility(View.GONE);
        }

        final int reqSeq = ++streamLoadSeq;
        if (allowOffline && anime != null && anime.slug != null && !anime.slug.isEmpty()) {
            id.shisen.app.data.download.EpisodeDownloadManager edm =
                    id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this);
            androidx.media3.exoplayer.offline.Download media3Dl =
                    edm.getCompletedMedia3Download(anime.slug, ep.number);
            MenatapDatabase.DownloadRecord offlineRec =
                    MenatapDatabase.getInstance(this).getDownload(anime.slug, ep.number);
            boolean hasLocalFileUrl = offlineRec != null
                    && offlineRec.status == MenatapDatabase.DownloadRecord.STATUS_COMPLETED
                    && isLocalMediaUri(offlineRec.streamUrl);
            if ((media3Dl != null && media3Dl.request != null && media3Dl.request.uri != null) || hasLocalFileUrl) {
                String offlineUrl = (offlineRec != null && offlineRec.streamUrl != null && !offlineRec.streamUrl.isEmpty())
                        ? offlineRec.streamUrl
                        : media3Dl.request.uri.toString();
                boolean isHlsOffline = offlineRec != null
                        ? offlineRec.isHls
                        : (media3Dl != null && androidx.media3.common.MimeTypes.APPLICATION_M3U8.equals(media3Dl.request.mimeType));
                Map<String, String> offlineHeaders = offlineRec != null
                        ? id.shisen.app.data.download.EpisodeDownloadManager.parseHeadersJson(offlineRec.headersJson)
                        : null;
                StreamSource offlineSource = buildOfflineStreamSource(offlineUrl, isHlsOffline, offlineHeaders);
                currentStreamSource = offlineSource;
                applySavedSyncSettingsForSource(offlineSource);
                tvPortraitCurrentEp.setText("Episode " + ep.number + " · Offline");
                tvSubStatus.setText("Offline Cache");
                startExoPlayback(offlineSource, ep, explicitResumeMs, media3Dl);
                loadLocalOfflineSubtitleForEpisode(
                        anime.slug,
                        ep.number,
                        offlineRec != null ? offlineRec.subtitlePath : null);
                return;
            }
            if (offlineRec != null && offlineRec.status == MenatapDatabase.DownloadRecord.STATUS_COMPLETED
                    && !isNetworkConnected()) {
                if (layoutBuffering != null) layoutBuffering.setVisibility(View.GONE);
                String offlineErr = getString(R.string.player_toast_offline_failed, "Cache offline tidak ditemukan");
                if (PlayerKeys.isTv()) {
                    showTvStreamErrorDialog(offlineErr);
                } else {
                    Toast.makeText(this, offlineErr, Toast.LENGTH_LONG).show();
                }
                return;
            }
        }
        StreamResolver.resolveWithServer(anime, ep, preferredServer, new StreamResolver.Callback() {
            @Override
            public void onSuccess(StreamSource source) {
                runOnUiThread(() -> {
                    if (reqSeq != streamLoadSeq || isFinishing() || isDestroyed()) return;
                    currentStreamSource = source;
                    applySavedSyncSettingsForSource(source);
                    String audioLabel = "dub".equalsIgnoreCase(source.audioType)
                            ? " [ENG DUB]"
                            : ("raw".equalsIgnoreCase(source.audioType) ? " [JP RAW]" : "");
                    tvPortraitCurrentEp.setText("Episode " + ep.number + " · " + source.server + audioLabel);
                    tvSubStatus.setText("Server: " + source.server + audioLabel + (source.subtitles.isEmpty() ? " (Hardsub/Ext)" : " (Multi-Sub)"));

                    // Sinkronkan daftar episode lokal dari PlaybackDataHolder jika sudah diperkaya
                    if (PlaybackDataHolder.hasData()) {
                        List<Episode> enriched = PlaybackDataHolder.getEpisodes();
                        if (enriched != null && enriched.size() == episodeList.size()) {
                            episodeList.clear();
                            episodeList.addAll(enriched);
                            if (!isSortAscending) {
                                Collections.reverse(episodeList);
                            }
                            if (episodeAdapter != null) {
                                episodeAdapter.setData(episodeList);
                                episodeAdapter.setCurrentPlayingNumber(ep.number);
                            }
                            int newIdx = episodeAdapter.findPositionByNumber(ep.number);
                            if (newIdx != -1) currentIndex = newIdx;
                        }
                    }
                    updatePortraitServerButton();

                    startExoPlayback(source, ep, explicitResumeMs);

                    // Beri prioritas throughput 400ms pertama untuk ExoPlayer mengunduh manifest & chunk video awal
                    // sebelum SubtitleManager memulai pencarian/translasi fansub di background
                    if (pendingSubLoadRunnable != null) {
                        subtitleHandler.removeCallbacks(pendingSubLoadRunnable);
                    }
                    pendingSubLoadRunnable = () -> {
                        loadDefaultSubtitle(source.subtitles, getSafeAnimeTitle(), ep.number);
                    };
                    subtitleHandler.postDelayed(pendingSubLoadRunnable, 400);
                });
            }

            @Override
            public void onError(Throwable t) {
                runOnUiThread(() -> {
                    if (reqSeq != streamLoadSeq || isFinishing() || isDestroyed()) return;
                    if (layoutBuffering != null) layoutBuffering.setVisibility(View.GONE);
                    String raw = t.getMessage() != null ? t.getMessage() : "";
                    String errMsg = raw.contains("CLEARTEXT")
                            ? "Sumber ini hanya HTTP tanpa enkripsi — diblokir oleh kebijakan keamanan."
                            : "Gagal memuat stream:\n" + raw;
                    if (PlayerKeys.isTv()) {
                        showTvStreamErrorDialog(errMsg);
                    } else {
                        Toast.makeText(PlayerActivity.this, errMsg, Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private boolean isCurrentAnimeMovie() {
        return anime != null && "MOVIE".equalsIgnoreCase(anime.format);
    }

    private boolean isCurrentRawProvider() {
        return currentStreamSource != null && ("archive".equalsIgnoreCase(currentStreamSource.provider)
                || "raw".equalsIgnoreCase(currentStreamSource.audioType));
    }

    private boolean isTokuplaySource(StreamSource source) {
        return (source != null && "tokuplay".equalsIgnoreCase(source.provider))
                || (anime != null && anime.slug != null && anime.slug.startsWith("tokuplay:"));
    }

    /** Mengembalikan file subtitle lokal {aiFile, idFile, enFile} untuk episode offline. */
    private java.io.File[] resolveOfflineSubtitleFiles(String slug, int epNumber, String dbSubtitlePath) {
        java.io.File aiFile = null;
        java.io.File idFile = null;
        java.io.File enFile = null;

        if (dbSubtitlePath != null && !dbSubtitlePath.isEmpty()) {
            java.io.File f = new java.io.File(dbSubtitlePath);
            if (f.isFile()) {
                String n = f.getName().toLowerCase(Locale.US);
                if (n.endsWith(".ai.vtt")) aiFile = f;
                else if (n.endsWith(".en.vtt")) enFile = f;
                else idFile = f;
            }
        }
        if (slug != null && !slug.isEmpty()) {
            String dlId = MenatapDatabase.buildDownloadId(slug, epNumber);
            java.io.File fAi = id.shisen.app.util.DownloadStorageHelper.getSubtitleFile(this, dlId, ".ai.vtt");
            java.io.File fId = id.shisen.app.util.DownloadStorageHelper.getSubtitleFile(this, dlId, ".vtt");
            java.io.File fEn = id.shisen.app.util.DownloadStorageHelper.getSubtitleFile(this, dlId, ".en.vtt");
            if (aiFile == null && fAi.isFile()) aiFile = fAi;
            if (idFile == null && fId.isFile()) idFile = fId;
            if (enFile == null && fEn.isFile()) enFile = fEn;
        }
        return new java.io.File[]{aiFile, idFile, enFile};
    }

    private void loadLocalOfflineSubtitleForEpisode(String slug, int epNumber, String dbSubtitlePath) {
        if (subtitleManager == null) return;
        String defaultLang = AppSettings.getDefaultSubtitleLang(this);
        if (AppSettings.SUB_LANG_OFF.equalsIgnoreCase(defaultLang)) {
            subtitleManager.setSubEnabled(false);
            if (btnPortraitSub != null) {
                btnPortraitSub.setText(R.string.player_sub_off_short);
                btnPortraitSub.setAlpha(0.6f);
            }
            if (tvSubStatus != null) {
                tvSubStatus.setText(R.string.player_sub_off);
            }
            return;
        }

        java.io.File[] files = resolveOfflineSubtitleFiles(slug, epNumber, dbSubtitlePath);
        java.io.File aiFile = files[0];
        java.io.File idFile = files[1];
        java.io.File enFile = files[2];

        java.io.File chosenFile = null;
        String label = "Bahasa Indonesia [Offline]";
        String lang = "id";
        String engine = "custom";

        if (AppSettings.SUB_LANG_EN.equalsIgnoreCase(defaultLang)) {
            if (enFile != null) {
                chosenFile = enFile;
                label = "English (Original · Offline)";
                lang = "en";
                engine = "raw";
            } else if (idFile != null) {
                chosenFile = idFile;
            } else if (aiFile != null) {
                chosenFile = aiFile;
                label = "Bahasa Indonesia [AI Offline]";
                engine = "ai";
            }
        } else {
            String aiKey = AiSubtitleService.getKey(this);
            boolean hasAiKey = aiKey != null && !aiKey.trim().isEmpty();
            if (hasAiKey && aiFile != null) {
                chosenFile = aiFile;
                label = "Bahasa Indonesia [AI Offline]";
                engine = "ai";
            } else if (idFile != null) {
                chosenFile = idFile;
            } else if (aiFile != null) {
                chosenFile = aiFile;
                label = "Bahasa Indonesia [AI Offline]";
                engine = "ai";
            } else if (enFile != null) {
                chosenFile = enFile;
                label = "English (Original · Offline)";
                lang = "en";
                engine = "raw";
            }
        }

        if (chosenFile != null) {
            loadLocalSubtitleFile(chosenFile, label, lang, engine);
        }
    }

    private void loadLocalSubtitleFile(java.io.File f, String label, String lang, String engine) {
        if (f == null || !f.isFile() || subtitleManager == null) return;
        subtitleManager.setSubEnabled(true);
        subtitleManager.setMode(lang, engine);
        new Thread(() -> {
            try {
                byte[] bytes = java.nio.file.Files.readAllBytes(f.toPath());
                String raw = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
                List<id.shisen.app.data.subtitle.SubtitleCue> cues =
                        id.shisen.app.data.subtitle.SubtitleParser.parse(raw);
                if (!cues.isEmpty()) {
                    runOnUiThread(() -> {
                        if (isActivityRunning && subtitleManager != null) {
                            subtitleManager.setCustomCues(cues, label, lang, engine);
                        }
                    });
                }
            } catch (Throwable ignored) {}
        }).start();
    }

    private void loadDefaultSubtitle(List<SubtitleTrack> subtitles, String title, int episodeNumber) {
        if (!isActivityRunning || subtitleManager == null) return;
        // Tokuplay sudah Sub Indo hardsub; bypass SmartSub paksa dan hanya muat softsub jika tersedia
        if (isTokuplaySource(currentStreamSource)) {
            if (subtitles != null && !subtitles.isEmpty()) {
                SubtitleTrack chosen = subtitles.get(0);
                for (SubtitleTrack st : subtitles) {
                    if (st != null && st.lang != null && ("id".equalsIgnoreCase(st.lang)
                            || st.lang.toLowerCase(Locale.US).contains("indo"))) {
                        chosen = st;
                        break;
                    }
                }
                subtitleManager.setSubEnabled(true);
                subtitleManager.setMode(chosen.lang != null ? chosen.lang : "id", "raw");
                subtitleManager.loadRawTrack(chosen.url, chosen.label, chosen.lang, chosen.referer);
                return;
            }
            subtitleManager.setSubEnabled(false);
            if (btnPortraitSub != null) {
                btnPortraitSub.setText(R.string.player_sub_off_short);
                btnPortraitSub.setAlpha(0.6f);
            }
            if (tvSubStatus != null) {
                tvSubStatus.setText(R.string.player_sub_hardsub_id);
            }
            enforceExoSubButtonReady();
            return;
        }
        boolean isMovie = isCurrentAnimeMovie();
        boolean isRaw = isCurrentRawProvider();
        subtitleManager.setMovieContext(isMovie);
        subtitleManager.setRawFallbackContext(isRaw);
        String defaultLang = AppSettings.getDefaultSubtitleLang(this);
        if (AppSettings.SUB_LANG_OFF.equalsIgnoreCase(defaultLang)) {
            subtitleManager.setSubEnabled(false);
            if (btnPortraitSub != null) {
                btnPortraitSub.setText(R.string.player_sub_off_short);
                btnPortraitSub.setAlpha(0.6f);
            }
            if (tvSubStatus != null) {
                tvSubStatus.setText(R.string.player_sub_off);
            }
            enforceExoSubButtonReady();
            return;
        }

        subtitleManager.setSubEnabled(true);
        if (AppSettings.SUB_LANG_EN.equals(defaultLang)) {
            SubtitleTrack enTrack = subtitles != null ? SubtitleTrack.findEnglishTrack(subtitles) : null;
            if (enTrack != null && SubtitleTrack.isAnyEnglish(enTrack)) {
                subtitleManager.setMode("en", "raw");
                subtitleManager.loadRawTrack(enTrack.url, "English (Original)", "en", enTrack.referer);
                return;
            }
            if (isMovie || isRaw) {
                subtitleManager.loadEnglishOnlineFallback(title, episodeNumber);
                return;
            }
        }

        subtitleManager.setMode("id", "smart_merge");
        subtitleManager.loadFromTracks(subtitles, title, episodeNumber, false);
    }

    public static boolean isLocalMediaUri(String url) {
        if (url == null) return false;
        String lower = url.trim().toLowerCase(Locale.US);
        return lower.startsWith("file://") || lower.startsWith("content://");
    }

    public static StreamSource buildOfflineStreamSource(String offlineUrl, boolean isHlsOffline, Map<String, String> headers) {
        StreamSource offlineSource = new StreamSource(offlineUrl, "Offline", "Offline", isHlsOffline);
        offlineSource.provider = "Offline";
        if (headers != null && !headers.isEmpty()) {
            offlineSource.headers = headers;
        }
        // Pertahankan provider="Offline" agar seluruh jalur pemutaran offline tetap aktif;
        // tandai audioType="raw" untuk archive.org agar fallback subtitle raw tetap dikenali.
        if (offlineUrl != null && offlineUrl.contains("archive.org")) {
            offlineSource.audioType = "raw";
        }
        return offlineSource;
    }

    private boolean isNetworkConnected() {
        try {
            android.net.ConnectivityManager cm =
                    (android.net.ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            android.net.Network active = cm.getActiveNetwork();
            if (active == null) return false;
            android.net.NetworkCapabilities caps = cm.getNetworkCapabilities(active);
            return caps != null && caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Throwable ignored) {
            return true;
        }
    }

    private void startExoPlayback(StreamSource source, Episode ep) {
        startExoPlayback(source, ep, -1, null);
    }

    private void startExoPlayback(StreamSource source, Episode ep, long explicitResumeMs) {
        startExoPlayback(source, ep, explicitResumeMs, null);
    }

    private void startExoPlayback(StreamSource source, Episode ep, long explicitResumeMs,
                                  androidx.media3.exoplayer.offline.Download preloadedDownload) {
        if (player == null) return;

        boolean isLocalUri = isLocalMediaUri(source != null ? source.url : null);
        boolean isOfflinePlayback = isLocalUri || (source != null && "Offline".equals(source.provider));
        androidx.media3.exoplayer.offline.Download completedDl = preloadedDownload;
        if (completedDl == null && isOfflinePlayback && !isLocalUri && anime != null && ep != null) {
            completedDl = id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this)
                    .getCompletedMedia3Download(anime.slug, ep.number);
        }

        DefaultMediaSourceFactory msFactory;
        if (isLocalUri) {
            msFactory = new DefaultMediaSourceFactory(
                    new androidx.media3.datasource.DefaultDataSource.Factory(this));
        } else if (completedDl != null) {
            androidx.media3.datasource.cache.CacheDataSource.Factory cacheDataSourceFactory =
                    new androidx.media3.datasource.cache.CacheDataSource.Factory()
                            .setCache(id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this).getCache())
                            .setCacheWriteDataSinkFactory(null)
                            .setFlags(androidx.media3.datasource.cache.CacheDataSource.FLAG_BLOCK_ON_CACHE);
            msFactory = new DefaultMediaSourceFactory(cacheDataSourceFactory);
        } else {
            Map<String, String> headers = new HashMap<>();
            headers.put("User-Agent", HttpClientProvider.USER_AGENT);
            if (source != null && source.headers != null) {
                for (Map.Entry<String, String> entry : source.headers.entrySet()) {
                    String k = entry.getKey();
                    String v = entry.getValue();
                    if (k == null || v == null || v.isEmpty()) continue;
                    if ("user-agent".equalsIgnoreCase(k)) {
                        headers.put("User-Agent", v);
                    } else if ("referer".equalsIgnoreCase(k)) {
                        headers.put("Referer", v);
                    } else if ("origin".equalsIgnoreCase(k)) {
                        headers.put("Origin", v);
                    } else {
                        headers.put(k, v);
                    }
                }
            }

            String host = "";
            try {
                if (source != null && source.url != null) {
                    Uri u = Uri.parse(source.url);
                    host = u.getHost() != null ? u.getHost().toLowerCase(Locale.US) : "";
                }
            } catch (Exception ignored) {}

            boolean isTokuplay = isTokuplaySource(source);
            String referer = headers.get("Referer");
            if ((referer == null || referer.isEmpty()) && source != null && source.url != null) {
                referer = isTokuplay
                        ? "https://tokuplay.xyz/"
                        : NetworkConfig.resolveAppropriateReferer(host, source.provider, source.url);
                headers.put("Referer", referer);
            }
            boolean isMiruroSource = source != null && source.provider != null
                    && source.provider.toLowerCase(Locale.US).startsWith("miruro");
            if (!isMiruroSource && referer != null && (!headers.containsKey("Origin") || headers.get("Origin") == null || headers.get("Origin").isEmpty())) {
                String origin = referer.endsWith("/") ? referer.substring(0, referer.length() - 1) : referer;
                headers.put("Origin", origin);
            }

            DefaultBandwidthMeter bandwidthMeter = DefaultBandwidthMeter.getSingletonInstance(this);
            OkHttpClient okClient = HttpClientProvider.getClient();
            OkHttpDataSource.Factory okHttpFactory = new OkHttpDataSource.Factory(okClient)
                    .setUserAgent(headers.get("User-Agent"))
                    .setDefaultRequestProperties(headers)
                    .setTransferListener(bandwidthMeter);

            androidx.media3.datasource.cache.CacheDataSource.Factory cacheDataSourceFactory =
                    new androidx.media3.datasource.cache.CacheDataSource.Factory()
                            .setCache(id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this).getCache())
                            .setCacheWriteDataSinkFactory(null)
                            .setUpstreamDataSourceFactory(okHttpFactory);
            msFactory = new DefaultMediaSourceFactory(cacheDataSourceFactory);
        }

        MediaItem.Builder mediaItemBuilder;
        if (completedDl != null) {
            mediaItemBuilder = completedDl.request.toMediaItem().buildUpon();
            if ((completedDl.request.mimeType == null || completedDl.request.mimeType.isEmpty())
                    && source != null && source.isHls) {
                mediaItemBuilder.setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8);
            }
        } else {
            mediaItemBuilder = new MediaItem.Builder().setUri(Uri.parse(source.url));
            if (source != null && source.isHls) {
                mediaItemBuilder.setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8);
            }
        }

        MediaMetadata.Builder metaBuilder = new MediaMetadata.Builder();
        if (ep != null) {
            metaBuilder.setTitle(ep.title != null && !ep.title.isEmpty() ? ep.title : "Episode " + ep.number);
        }
        if (anime != null) {
            metaBuilder.setArtist(anime.getDisplayTitle());
            if (!isOfflinePlayback && anime.poster != null && !anime.poster.isEmpty()) {
                metaBuilder.setArtworkUri(Uri.parse(anime.poster));
            }
        }
        mediaItemBuilder.setMediaMetadata(metaBuilder.build());

        long seekTargetMs = 0;
        boolean shouldPromptResume = false;
        MenatapDatabase.PlaybackProgress resumeProg = null;

        if (explicitResumeMs >= 0) {
            seekTargetMs = explicitResumeMs;
        } else if (anime != null && ep != null) {
            MenatapDatabase.PlaybackProgress prog = MenatapDatabase.getInstance(this).getEpisodeProgress(anime.slug, ep.number);
            if (prog != null && prog.shouldResume()) {
                shouldPromptResume = true;
                resumeProg = prog;
            }
        }

        MediaItem mediaItem = mediaItemBuilder.build();
        lastAppliedQualityKey = "";
        player.setTrackSelectionParameters(
                player.getTrackSelectionParameters().buildUpon()
                        .clearOverridesOfType(androidx.media3.common.C.TRACK_TYPE_AUDIO)
                        .clearOverridesOfType(androidx.media3.common.C.TRACK_TYPE_VIDEO)
                        .clearVideoSizeConstraints()
                        .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, isOfflinePlayback)
                        .setPreferredAudioLanguages("ja", "jpn", "jp")
                        .build()
        );
        player.setMediaSource(msFactory.createMediaSource(mediaItem));
        player.setPlaybackParameters(new PlaybackParameters(currentSpeed));
        player.prepare();

        String savedQuality = getSharedPreferences("menatap_player_prefs", Context.MODE_PRIVATE)
                .getString("pref_quality", "auto");
        if (isOfflinePlayback) {
            setQualityButtonsText("Offline");
        } else if (!PlayerKeys.isTv() && source != null && source.qualityUrls != null && source.qualityUrls.size() >= 2
                && source.quality != null && !source.quality.isEmpty()) {
            setQualityButtonsText(source.quality);
        } else if (savedQuality != null && !"auto".equalsIgnoreCase(savedQuality)) {
            String qUpper = savedQuality.toUpperCase(Locale.US);
            setQualityButtonsText(qUpper.contains("P") ? qUpper : qUpper + "p");
        } else {
            setQualityButtonsText("Auto");
        }
        if (!isOfflinePlayback) {
            applyHlsTrackSelection(savedQuality);
        }

        if (shouldPromptResume && resumeProg != null) {
            showResumeConfirmationDialog(resumeProg.progressMs, resumeProg.getFormattedTime(), ep.number);
        } else {
            if (seekTargetMs > 0) {
                player.seekTo(seekTargetMs);
            }
            player.play();
        }

        // Init Skip Times from StreamSource (Intro/Outro tagging)
        if (source != null && source.skipTimes != null) {
            currentSkipTimes = source.skipTimes;
        } else {
            currentSkipTimes = null;
        }
        if (audioSyncEngine != null) {
            audioSyncEngine.setMaskedIntervals(currentSkipTimes);
        }

        // Fetch AniSkip only when streaming anime online (bypass untuk Tokuplay)
        if (!isOfflinePlayback && !isTokuplaySource(source) && anime != null && anime.idMal > 0 && ep != null) {
            AniSkipClient.getSkipTimes(anime.idMal, ep.number, 1420, new AniSkipClient.Callback() {
                @Override
                public void onSuccess(AniSkipClient.SkipResult result) {
                    if (result != null && (result.intro != null || result.outro != null)) {
                        currentSkipTimes = result;
                        if (audioSyncEngine != null) {
                            audioSyncEngine.setMaskedIntervals(result);
                        }
                    }
                }

                @Override
                public void onError(Throwable t) {}
            });
        }
    }

    private void showResumeConfirmationDialog(long resumeMs, String formattedTime, int epNumber) {
        if (isFinishing()) return;
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.player_dialog_resume_title)
                .setMessage(getString(R.string.player_dialog_resume_message, epNumber, formattedTime))
                .setPositiveButton(getString(R.string.player_dialog_resume_action_resume, formattedTime), (d, which) -> {
                    if (player != null) {
                        player.seekTo(resumeMs);
                        player.play();
                        Toast.makeText(this, getString(R.string.player_toast_resumed, formattedTime), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.player_dialog_resume_action_restart, (d, which) -> {
                    if (player != null) {
                        player.seekTo(0);
                        player.play();
                    }
                    if (anime != null && anime.slug != null) {
                        final String aSlug = anime.slug;
                        final int aEp = epNumber;
                        dbExecutor.execute(() -> MenatapDatabase.getInstance(PlayerActivity.this).clearEpisodeProgress(aSlug, aEp));
                    }
                })
                .setOnCancelListener(d -> {
                    if (player != null) {
                        player.seekTo(resumeMs);
                        player.play();
                    }
                })
                .create();
        trackDialog(dialog);
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
    }

    private void startProgressTracker() {
        stopProgressTracker();
        progressRunnable = new Runnable() {
            @Override
            public void run() {
                try {
                    if (player != null && player.isPlaying()) {
                        checkSkipTimes();
                        saveCurrentPlayback(false);
                    }
                } catch (Throwable ignored) {}
                if (isActivityRunning) {
                    progressHandler.postDelayed(this, 1000);
                }
            }
        };
        progressHandler.postDelayed(progressRunnable, 1000);
    }

    private void stopProgressTracker() {
        if (progressRunnable != null) {
            progressHandler.removeCallbacks(progressRunnable);
            progressRunnable = null;
        }
    }

    private void checkSkipTimes() {
        if (player == null || currentSkipTimes == null) return;
        long posSec = player.getCurrentPosition() / 1000;

        boolean autoSkip = AppSettings.isAutoSkipEnabled(this);

        if (currentSkipTimes.intro != null && posSec >= currentSkipTimes.intro.startTime && posSec < currentSkipTimes.intro.endTime) {
            if (autoSkip) {
                if (!hasAutoSkippedIntro) {
                    hasAutoSkippedIntro = true;
                    player.seekTo((long) (currentSkipTimes.intro.endTime * 1000) + 200);
                    Toast.makeText(this, R.string.player_toast_auto_op, Toast.LENGTH_SHORT).show();
                }
                hideSkipButtonSafely();
            } else {
                btnSkipOpEd.setText(getString(R.string.player_skip_op));
                btnSkipOpEd.setVisibility(View.VISIBLE);
            }
        } else if (currentSkipTimes.outro != null && posSec >= currentSkipTimes.outro.startTime && posSec < currentSkipTimes.outro.endTime) {
            if (autoSkip) {
                if (!hasAutoSkippedOutro) {
                    hasAutoSkippedOutro = true;
                    player.seekTo((long) (currentSkipTimes.outro.endTime * 1000) + 200);
                    Toast.makeText(this, R.string.player_toast_auto_ed, Toast.LENGTH_SHORT).show();
                }
                hideSkipButtonSafely();
            } else {
                btnSkipOpEd.setText(getString(R.string.player_skip_ed));
                btnSkipOpEd.setVisibility(View.VISIBLE);
            }
        } else {
            hideSkipButtonSafely();
        }
    }

    private void saveCurrentPlayback() {
        saveCurrentPlayback(false);
    }

    private void saveCurrentPlayback(boolean force) {
        try {
            if (player == null || anime == null || episodeList.isEmpty() || currentIndex >= episodeList.size()) return;
            Episode ep = episodeList.get(currentIndex);
            final long pos = player.getCurrentPosition();
            long durVal = player.getDuration();
            if (durVal <= 0) durVal = 1;
            final long dur = durVal;

            PlaybackDataHolder.setPositionMs(pos);

            long now = System.currentTimeMillis();
            // Debounce disk SQLite writes: write at most once every 10s unless forced (e.g. pause/stop/episode change)
            if (!force && (now - lastHistorySaveTime < 10000) && Math.abs(pos - lastHistorySavePosition) < 10000) {
                return;
            }
            lastHistorySaveTime = now;
            lastHistorySavePosition = pos;

            final String slug = anime.slug;
            final String title = anime.getDisplayTitle();
            final String poster = anime.poster;
            final int epNum = ep.number;
            dbExecutor.execute(() -> {
                try {
                    MenatapDatabase.getInstance(getApplicationContext()).saveHistory(slug, title, poster, epNum, pos, dur);
                } catch (Throwable ignored) {}
            });

            if (!ep.isWatched) {
                ep.isWatched = true;
            }
            if (episodeAdapter != null && (rvPortraitEpisodes == null || !rvPortraitEpisodes.isComputingLayout())) {
                episodeAdapter.updateEpisodeProgress(epNum, pos, dur);
            }
        } catch (Throwable ignored) {}
    }

    public int getNextEpisodeIndex() {
        if (episodeList.isEmpty() || currentIndex < 0 || currentIndex >= episodeList.size()) return -1;
        Episode curr = episodeList.get(currentIndex);
        for (int i = 0; i < episodeList.size(); i++) {
            if (episodeList.get(i).number == curr.number + 1) {
                return i;
            }
        }
        if (isSortAscending) {
            return (currentIndex + 1 < episodeList.size()) ? currentIndex + 1 : -1;
        } else {
            return (currentIndex - 1 >= 0) ? currentIndex - 1 : -1;
        }
    }

    public int getPrevEpisodeIndex() {
        if (episodeList.isEmpty() || currentIndex < 0 || currentIndex >= episodeList.size()) return -1;
        Episode curr = episodeList.get(currentIndex);
        for (int i = 0; i < episodeList.size(); i++) {
            if (episodeList.get(i).number == curr.number - 1) {
                return i;
            }
        }
        if (isSortAscending) {
            return (currentIndex - 1 >= 0) ? currentIndex - 1 : -1;
        } else {
            return (currentIndex + 1 < episodeList.size()) ? currentIndex + 1 : -1;
        }
    }

    public void playNextEpisode() {
        int nextIndex = getNextEpisodeIndex();
        if (nextIndex != -1) {
            Toast.makeText(this, R.string.player_toast_next_ep, Toast.LENGTH_SHORT).show();
            playEpisode(nextIndex);
        }
    }

    public void playPrevEpisode() {
        int prevIndex = getPrevEpisodeIndex();
        if (prevIndex != -1) {
            Toast.makeText(this, R.string.player_toast_prev_ep, Toast.LENGTH_SHORT).show();
            playEpisode(prevIndex);
        }
    }

    private void updateNextPrevButtons() {
        int nextIdx = getNextEpisodeIndex();
        int prevIdx = getPrevEpisodeIndex();
        if (btnExoNext != null) {
            btnExoNext.setEnabled(nextIdx != -1);
            btnExoNext.setAlpha(nextIdx != -1 ? 1.0f : 0.35f);
            btnExoNext.setFocusable(nextIdx != -1);
        }
        if (btnExoPrev != null) {
            btnExoPrev.setEnabled(prevIdx != -1);
            btnExoPrev.setAlpha(prevIdx != -1 ? 1.0f : 0.35f);
            btnExoPrev.setFocusable(prevIdx != -1);
        }
    }

    private void toggleFullscreen() {
        if (!isLandscapeLayoutActive()) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        }
    }

    private void cycleAspectRatio() {
        if (currentResizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT) {
            currentResizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM;
            btnAspect.setText("Zoom");
            Toast.makeText(this, R.string.player_toast_aspect_zoom, Toast.LENGTH_SHORT).show();
        } else if (currentResizeMode == AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
            currentResizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL;
            btnAspect.setText("Fill");
            Toast.makeText(this, R.string.player_toast_aspect_fill, Toast.LENGTH_SHORT).show();
        } else {
            currentResizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT;
            btnAspect.setText("Fit");
            Toast.makeText(this, R.string.player_toast_aspect_fit, Toast.LENGTH_SHORT).show();
        }
        playerView.setResizeMode(currentResizeMode);
    }

    private void setQualityButtonsText(String label) {
        if (btnQuality != null) btnQuality.setText(label);
        if (btnPortraitQuality != null) btnPortraitQuality.setText(label);
        if (tvTopQuality != null) tvTopQuality.setText(label);
    }

    private int getActiveVideoHeight() {
        if (player == null) return 0;
        for (androidx.media3.common.Tracks.Group group : player.getCurrentTracks().getGroups()) {
            if (group.getType() != androidx.media3.common.C.TRACK_TYPE_VIDEO) continue;
            for (int i = 0; i < group.length; i++) {
                if (group.isTrackSelected(i)) {
                    int h = group.getTrackFormat(i).height;
                    if (h > 0) return h;
                }
            }
        }
        return 0;
    }

    private List<Integer> getSupportedVideoHeights() {
        List<Integer> heights = new ArrayList<>();
        if (player == null) return heights;
        for (androidx.media3.common.Tracks.Group group : player.getCurrentTracks().getGroups()) {
            if (group.getType() != androidx.media3.common.C.TRACK_TYPE_VIDEO) continue;
            for (int i = 0; i < group.length; i++) {
                if (!group.isTrackSupported(i)) continue;
                int h = group.getTrackFormat(i).height;
                if (h > 0 && !heights.contains(h)) {
                    heights.add(h);
                }
            }
        }
        Collections.sort(heights, Collections.reverseOrder());
        return heights;
    }

    private void syncQualityButtonWithActiveTrack() {
        if (currentStreamSource != null && currentStreamSource.qualityUrls != null
                && currentStreamSource.qualityUrls.size() >= 2
                && currentStreamSource.quality != null && !currentStreamSource.quality.isEmpty()) {
            setQualityButtonsText(currentStreamSource.quality);
            return;
        }
        int activeH = getActiveVideoHeight();
        List<Integer> supported = getSupportedVideoHeights();
        if (supported.size() == 1) {
            setQualityButtonsText(supported.get(0) + "p");
        } else if (activeH > 0) {
            setQualityButtonsText("Auto · " + activeH + "p");
        } else {
            setQualityButtonsText("Auto");
        }
    }

    private void showQualityDialog() {
        if (PlayerKeys.isTv()) {
            showTvLegacyQualityDialog();
            return;
        }
        // 1. Jika sumber non-ABR menyediakan mirror URL per resolusi (mis. Otakudesu 720p/480p/360p)
        if (currentStreamSource != null && currentStreamSource.qualityUrls != null
                && currentStreamSource.qualityUrls.size() >= 2) {
            List<String> labels = new ArrayList<>(currentStreamSource.qualityUrls.keySet());
            int selectedIndex = 0;
            String curQ = currentStreamSource.quality != null ? currentStreamSource.quality : "";
            for (int i = 0; i < labels.size(); i++) {
                if (labels.get(i).equalsIgnoreCase(curQ)) {
                    selectedIndex = i;
                    break;
                }
            }
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle(R.string.player_dialog_quality_title)
                    .setSingleChoiceItems(labels.toArray(new CharSequence[0]), selectedIndex, (d, which) -> {
                        String chosenKey = labels.get(which);
                        String chosenUrl = currentStreamSource.qualityUrls.get(chosenKey);
                        if (chosenUrl != null && !chosenUrl.isEmpty() && player != null && currentIndex >= 0 && currentIndex < episodeList.size()) {
                            long resumeMs = player.getCurrentPosition();
                            currentStreamSource.url = chosenUrl;
                            currentStreamSource.quality = chosenKey;
                            currentStreamSource.isHls = chosenUrl.contains(".m3u8");
                            setQualityButtonsText(chosenKey);
                            startExoPlayback(currentStreamSource, episodeList.get(currentIndex), resumeMs);
                            Toast.makeText(this, getString(R.string.player_toast_quality_changed, chosenKey), Toast.LENGTH_SHORT).show();
                        }
                        d.dismiss();
                    })
                    .setNegativeButton(R.string.dialog_cancel, null)
                    .create();
            trackDialog(dialog);
        SystemUiHelper.setupDialogBounds(dialog, this);
            dialog.show();
            return;
        }

        // 2. Periksa varian resolusi HLS nyata yang didukung perangkat
        List<Integer> availableHeights = getSupportedVideoHeights();
        List<CharSequence> qualitiesList = new ArrayList<>();
        List<String> keysList = new ArrayList<>();

        if (availableHeights.size() == 1) {
            int singleH = availableHeights.get(0);
            qualitiesList.add(getString(R.string.player_quality_single_item, singleH));
            keysList.add("auto");
        } else if (availableHeights.size() >= 2) {
            int activeH = getActiveVideoHeight();
            qualitiesList.add(activeH > 0
                    ? getString(R.string.player_quality_auto_active_item, activeH)
                    : getString(R.string.player_quality_auto_item));
            keysList.add("auto");
            for (int h : availableHeights) {
                String label = h >= 1080 ? getString(R.string.player_quality_1080_item)
                        : h >= 720 ? getString(R.string.player_quality_720_item)
                        : h >= 480 ? getString(R.string.player_quality_480_item)
                        : h >= 360 ? getString(R.string.player_quality_360_item)
                        : (h + "p");
                if (h != 1080 && h != 720 && h != 480 && h != 360) {
                    label = h + "p";
                }
                qualitiesList.add(label);
                keysList.add(String.valueOf(h));
            }
        } else {
            // Stream belum STATE_READY / tinggi belum terdeteksi: fallback standar
            Collections.addAll(qualitiesList,
                    getString(R.string.player_quality_auto_item),
                    getString(R.string.player_quality_1080_item),
                    getString(R.string.player_quality_720_item),
                    getString(R.string.player_quality_480_item),
                    getString(R.string.player_quality_360_item));
            Collections.addAll(keysList, "auto", "1080", "720", "480", "360");
        }

        String savedQuality = getSharedPreferences("menatap_player_prefs", Context.MODE_PRIVATE)
                .getString("pref_quality", "auto");
        int selectedIndex = 0;
        if (availableHeights.size() != 1 && savedQuality != null) {
            for (int i = 0; i < keysList.size(); i++) {
                if (savedQuality.toLowerCase(Locale.US).contains(keysList.get(i))) {
                    selectedIndex = i;
                    break;
                }
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.player_dialog_quality_title)
                .setSingleChoiceItems(qualitiesList.toArray(new CharSequence[0]), selectedIndex, (d, which) -> {
                    String key = keysList.get(which);
                    String label = availableHeights.size() == 1
                            ? (availableHeights.get(0) + "p")
                            : ("auto".equals(key) ? "Auto" : (key + "p"));
                    setQualityButtonsText(label);
                    applyHlsTrackSelection(key);
                    getSharedPreferences("menatap_player_prefs", Context.MODE_PRIVATE)
                            .edit().putString("pref_quality", key).apply();
                    Toast.makeText(this, getString(R.string.player_toast_quality_changed, label), Toast.LENGTH_SHORT).show();
                    d.dismiss();
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .create();
        trackDialog(dialog);
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
    }

    private void showTvLegacyQualityDialog() {
        CharSequence[] qualities = {
                getString(R.string.player_quality_auto_item),
                getString(R.string.player_quality_1080_item),
                getString(R.string.player_quality_720_item),
                getString(R.string.player_quality_480_item),
                getString(R.string.player_quality_360_item)
        };
        String[] qKeys = {"auto", "1080", "720", "480", "360"};

        int selectedIndex = 0;
        String cur = btnQuality.getText().toString();
        for (int i = 0; i < qKeys.length; i++) {
            if (cur.toLowerCase().contains(qKeys[i])) {
                selectedIndex = i;
                break;
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.player_dialog_quality_title)
                .setSingleChoiceItems(qualities, selectedIndex, (d, which) -> {
                    String key = qKeys[which];
                    String label = qualities[which].toString().split(" ")[0];
                    setQualityButtonsText(label);
                    applyHlsTrackSelection(key);
                    getSharedPreferences("menatap_player_prefs", Context.MODE_PRIVATE)
                            .edit().putString("pref_quality", key).apply();
                    Toast.makeText(this, getString(R.string.player_toast_quality_changed, label), Toast.LENGTH_SHORT).show();
                    d.dismiss();
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .create();
        trackDialog(dialog);
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
    }

    private void applyTvLegacyTrackSelection(String quality) {
        if (player == null) return;
        if (quality == null || quality.isEmpty()) quality = "auto";

        androidx.media3.common.TrackSelectionParameters.Builder builder =
                player.getTrackSelectionParameters().buildUpon()
                        .setPreferredAudioLanguages("ja", "jpn", "jp")
                        .clearOverridesOfType(androidx.media3.common.C.TRACK_TYPE_VIDEO)
                        .clearVideoSizeConstraints();

        if (!"auto".equalsIgnoreCase(quality)) {
            int targetH = 1080;
            if (quality.contains("1080")) {
                targetH = 1080;
            } else if (quality.contains("720")) {
                targetH = 720;
            } else if (quality.contains("480")) {
                targetH = 480;
            } else if (quality.contains("360")) {
                targetH = 360;
            }

            androidx.media3.common.Tracks currentTracks = player.getCurrentTracks();
            androidx.media3.common.TrackGroup targetGroup = null;
            int targetIndex = -1;
            int bestDiff = Integer.MAX_VALUE;

            for (androidx.media3.common.Tracks.Group group : currentTracks.getGroups()) {
                if (group.getType() == androidx.media3.common.C.TRACK_TYPE_VIDEO) {
                    androidx.media3.common.TrackGroup tg = group.getMediaTrackGroup();
                    for (int i = 0; i < tg.length; i++) {
                        androidx.media3.common.Format format = tg.getFormat(i);
                        int diff = Math.abs(format.height - targetH);
                        if (diff < bestDiff) {
                            bestDiff = diff;
                            targetGroup = tg;
                            targetIndex = i;
                        }
                    }
                }
            }

            if (targetGroup != null && targetIndex >= 0) {
                builder.addOverride(new androidx.media3.common.TrackSelectionOverride(targetGroup, targetIndex));
            } else {
                int maxH = Integer.MAX_VALUE;
                int maxW = Integer.MAX_VALUE;
                if (quality.contains("1080")) {
                    maxH = 1080; maxW = 1920;
                } else if (quality.contains("720")) {
                    maxH = 720; maxW = 1280;
                } else if (quality.contains("480")) {
                    maxH = 480; maxW = 854;
                } else if (quality.contains("360")) {
                    maxH = 360; maxW = 640;
                }
                builder.setMaxVideoSize(maxW, maxH);
            }
        } else {
            int screenH = getResources().getDisplayMetrics().heightPixels;
            if (screenH <= 768) {
                builder.setMaxVideoSize(1280, 720);
            } else {
                builder.setMaxVideoSize(1920, 1080);
            }
        }
        player.setTrackSelectionParameters(builder.build());
        applyEffectiveResizeMode();
    }

    private void applyHlsTrackSelection(String quality) {
        if (PlayerKeys.isTv()) {
            applyTvLegacyTrackSelection(quality);
            return;
        }
        if (player == null) return;
        if (quality == null || quality.isEmpty()) quality = "auto";
        lastAppliedQualityKey = quality;

        androidx.media3.common.TrackSelectionParameters.Builder builder =
                player.getTrackSelectionParameters().buildUpon()
                        .setPreferredAudioLanguages("ja", "jpn", "jp")
                        .clearOverridesOfType(androidx.media3.common.C.TRACK_TYPE_VIDEO)
                        .clearVideoSizeConstraints();

        if (!"auto".equalsIgnoreCase(quality)) {
            int targetH = 1080;
            if (quality.contains("1080")) {
                targetH = 1080;
            } else if (quality.contains("720")) {
                targetH = 720;
            } else if (quality.contains("480")) {
                targetH = 480;
            } else if (quality.contains("360")) {
                targetH = 360;
            } else {
                try { targetH = Integer.parseInt(quality.replaceAll("[^0-9]", "")); } catch (Exception ignored) {}
            }

            androidx.media3.common.Tracks currentTracks = player.getCurrentTracks();
            androidx.media3.common.TrackGroup targetGroup = null;
            int targetIndex = -1;
            int bestDiff = Integer.MAX_VALUE;
            int supportedCount = 0;

            for (androidx.media3.common.Tracks.Group group : currentTracks.getGroups()) {
                if (group.getType() == androidx.media3.common.C.TRACK_TYPE_VIDEO) {
                    androidx.media3.common.TrackGroup tg = group.getMediaTrackGroup();
                    for (int i = 0; i < tg.length; i++) {
                        if (!group.isTrackSupported(i)) continue;
                        androidx.media3.common.Format format = tg.getFormat(i);
                        if (format.height <= 0) continue;
                        supportedCount++;
                        int diff = Math.abs(format.height - targetH);
                        if (diff < bestDiff) {
                            bestDiff = diff;
                            targetGroup = tg;
                            targetIndex = i;
                        }
                    }
                }
            }

            if (targetGroup != null && targetIndex >= 0 && supportedCount > 1) {
                builder.addOverride(new androidx.media3.common.TrackSelectionOverride(targetGroup, targetIndex));
                setQualityButtonsText(targetGroup.getFormat(targetIndex).height + "p");
            } else if (supportedCount == 1 && targetGroup != null) {
                setQualityButtonsText(targetGroup.getFormat(targetIndex).height + "p");
            } else {
                int maxH = targetH > 0 ? targetH : Integer.MAX_VALUE;
                int maxW = maxH == 1080 ? 1920 : maxH == 720 ? 1280 : maxH == 480 ? 854 : maxH == 360 ? 640 : Integer.MAX_VALUE;
                builder.setMaxVideoSize(maxW, maxH);
            }
        } else {
            if (PlayerKeys.isTv()) {
                int screenH = getResources().getDisplayMetrics().heightPixels;
                if (screenH <= 768) {
                    builder.setMaxVideoSize(1280, 720);
                } else {
                    builder.setMaxVideoSize(1920, 1080);
                }
            }
            syncQualityButtonWithActiveTrack();
        }
        player.setTrackSelectionParameters(builder.build());
        applyEffectiveResizeMode();
    }

    /** Memaksa ExoPlayer beralih ke track audio Jepang jika stream/kontainer menyediakan audio multi-bahasa. */
    private void preferJapaneseAudioTrack(androidx.media3.common.Tracks tracks) {
        if (player == null || tracks == null) return;
        androidx.media3.common.TrackGroup jpGroup = null;
        int jpIndex = -1;
        boolean hasAnySelectedAudio = false;
        boolean alreadySelectedJp = false;

        for (androidx.media3.common.Tracks.Group group : tracks.getGroups()) {
            if (group.getType() != androidx.media3.common.C.TRACK_TYPE_AUDIO) continue;
            androidx.media3.common.TrackGroup tg = group.getMediaTrackGroup();
            for (int i = 0; i < tg.length; i++) {
                if (!group.isTrackSupported(i)) continue;
                androidx.media3.common.Format fmt = tg.getFormat(i);
                boolean isJp = StreamResolver.isJapaneseAudioTrack(fmt.language, fmt.label);
                if (group.isTrackSelected(i)) {
                    hasAnySelectedAudio = true;
                    if (isJp) alreadySelectedJp = true;
                }
                if (isJp && jpGroup == null) {
                    jpGroup = tg;
                    jpIndex = i;
                }
            }
        }
        if (jpGroup != null && (!alreadySelectedJp || !hasAnySelectedAudio)) {
            player.setTrackSelectionParameters(
                    player.getTrackSelectionParameters().buildUpon()
                            .clearOverridesOfType(androidx.media3.common.C.TRACK_TYPE_AUDIO)
                            .setPreferredAudioLanguages("ja", "jpn", "jp")
                            .addOverride(new androidx.media3.common.TrackSelectionOverride(jpGroup, jpIndex))
                            .build()
            );
        }
    }

    private void showServerSelectorDialog() {
        int miruroResId = getResources().getIdentifier("player_server_miruro_item", "string", getPackageName());
        CharSequence miruroLabel = miruroResId != 0 ? getString(miruroResId) : "Miruro (Auto)";
        CharSequence[] servers = {
                miruroLabel,
                getString(R.string.player_server_hianime_item),
                getString(R.string.player_server_hianimes_se_item),
                getString(R.string.player_server_anichan_item),
                getString(R.string.player_server_otakudesu_item),
                getString(R.string.player_server_archive_item)
        };
        String[] serverKeys = {"miruro", "hianime", "hianimes_se", "anichan", "otakudesu", "archive"};

        int selectedIdx = 0;
        for (int i = 0; i < serverKeys.length; i++) {
            if (serverKeys[i].equalsIgnoreCase(preferredServer)) {
                selectedIdx = i;
                break;
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.player_dialog_server_title)
                .setSingleChoiceItems(servers, selectedIdx, (d, which) -> {
                    preferredServer = serverKeys[which];
                    d.dismiss();
                    Toast.makeText(this, getString(R.string.player_toast_server_switching, servers[which].toString().split(" ")[0]), Toast.LENGTH_SHORT).show();
                    if (!episodeList.isEmpty() && currentIndex < episodeList.size()) {
                        playEpisodeWithServer(currentIndex, preferredServer, -1, false);
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .create();
        trackDialog(dialog);
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
    }

    private void showTvStreamErrorDialog(String message) {
        if (isFinishing() || isDestroyed()) return;
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Stream Bermasalah")
                .setMessage(message)
                .setPositiveButton("Coba Lagi", (d, w) -> {
                    if (!episodeList.isEmpty() && currentIndex < episodeList.size()) {
                        playEpisodeWithServer(currentIndex, preferredServer, -1, true);
                    }
                })
                .setNeutralButton("Ganti Server", (d, w) -> showServerSelectorDialog())
                .setNegativeButton("Kembali", (d, w) -> finish())
                .create();
        trackDialog(dialog);
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
    }

    private void showTvEpisodeSelectorDialog() {
        if (episodeList.isEmpty()) return;
        CharSequence[] items = new CharSequence[episodeList.size()];
        for (int i = 0; i < episodeList.size(); i++) {
            Episode ep = episodeList.get(i);
            items[i] = "Episode " + ep.number + (i == currentIndex ? " " + getString(R.string.player_badge_active) : "");
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Pilih Episode")
                .setSingleChoiceItems(items, currentIndex, (d, which) -> {
                    d.dismiss();
                    if (which >= 0 && which < episodeList.size() && which != currentIndex) {
                        playEpisodeWithServer(which, preferredServer);
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .create();
        trackDialog(dialog);
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
    }

    private void showSpeedDialog() {
        CharSequence[] speeds = {"0.5x", "0.75x", getString(R.string.player_speed_normal_item), "1.25x", "1.5x", "2.0x"};
        float[] speedVals = {0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f};

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.player_dialog_speed_title)
                .setItems(speeds, (d, which) -> {
                    currentSpeed = speedVals[which];
                    if (player != null) {
                        player.setPlaybackParameters(new PlaybackParameters(currentSpeed));
                    }
                    String label = String.format(Locale.US, "%.1fx", currentSpeed);
                    btnPortraitSpeed.setText(label);
                    btnSpeed.setText(label);
                    d.dismiss();
                })
                .create();
        trackDialog(dialog);
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
    }

    // --- SUBTITLE ENGINE MULTI-SOURCE & DIALOGS (Tatap OG Parity) ---

    private int getCurrentEpisodeNumberSafe() {
        if (episodeList != null && currentIndex >= 0 && currentIndex < episodeList.size()) {
            Episode ep = episodeList.get(currentIndex);
            if (ep != null) return ep.number;
        }
        return 1;
    }

    private String getSafeAnimeTitle() {
        if (anime == null) return "";
        String displayTitle = anime.getDisplayTitle("");
        return displayTitle != null ? displayTitle.trim() : "";
    }

    private SubtitleTrack findEnglishTrack(List<SubtitleTrack> tracks) {
        return SubtitleTrack.findEnglishTrack(tracks);
    }

    private void showSubtitleSelectorDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.player_dialog_sub_title);

        subtitleManager.setMovieContext(isCurrentAnimeMovie());
        subtitleManager.setRawFallbackContext(isCurrentRawProvider());
        List<String> options = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();

        boolean isSubOn = subtitleManager.isSubEnabled();
        String curLang = subtitleManager.getActiveLanguage();
        String curEngine = subtitleManager.getActiveEngine();

        String activeBadge = " " + getString(R.string.player_badge_active);
        boolean isOffline = currentStreamSource != null && "Offline".equals(currentStreamSource.provider);

        if (isOffline) {
            String slug = anime != null ? anime.slug : "";
            int epNum = getCurrentEpisodeNumberSafe();
            MenatapDatabase.DownloadRecord dlRec = !slug.isEmpty()
                    ? MenatapDatabase.getInstance(this).getDownload(slug, epNum) : null;
            java.io.File[] files = resolveOfflineSubtitleFiles(slug, epNum, dlRec != null ? dlRec.subtitlePath : null);
            java.io.File aiFile = files[0];
            java.io.File idFile = files[1];
            java.io.File enFile = files[2];

            if (aiFile != null) {
                boolean isAiActive = isSubOn && "id".equals(curLang) && "ai".equals(curEngine);
                options.add("[AI] Bahasa Indonesia (Offline)" + (isAiActive ? activeBadge : ""));
                actions.add(() -> loadLocalSubtitleFile(aiFile, "Bahasa Indonesia [AI Offline]", "id", "ai"));
            }
            if (idFile != null) {
                boolean isIdActive = isSubOn && "id".equals(curLang) && !"ai".equals(curEngine);
                options.add("[ID] Bahasa Indonesia (Offline)" + (isIdActive ? activeBadge : ""));
                actions.add(() -> loadLocalSubtitleFile(idFile, "Bahasa Indonesia [Offline]", "id", "custom"));
            }
            if (enFile != null) {
                boolean isEnActive = isSubOn && "en".equals(curLang);
                options.add("[EN] English (Original · Offline)" + (isEnActive ? activeBadge : ""));
                actions.add(() -> loadLocalSubtitleFile(enFile, "English (Original · Offline)", "en", "raw"));
            }
        } else {
            // 1. [ID] Smart Fansub & Merge (AnimeTosho ID + Google Translate GTX + Smart Lexicon)
        boolean isSmartIdSelected = isSubOn && "id".equals(curLang) && "smart_merge".equals(curEngine);
        options.add(getString(R.string.player_sub_option_smart_id) + (isSmartIdSelected ? activeBadge : ""));
        actions.add(() -> {
            if (currentStreamSource != null) {
                subtitleManager.setSubEnabled(true);
                subtitleManager.setMode("id", "smart_merge"); // Set state SEBELUM load
                subtitleManager.loadFromTracks(currentStreamSource.subtitles, getSafeAnimeTitle(), getCurrentEpisodeNumberSafe(), false);
            }
        });

        // 2. [AI] Bahasa Indonesia (AI Fansub LLM / AI Mimic GPT-4.1)
        boolean isAiSelected = isSubOn && "id".equals(curLang) && "ai".equals(curEngine);
        options.add(getString(R.string.player_sub_option_ai) + (isAiSelected ? activeBadge : ""));
        actions.add(() -> {
            if (currentStreamSource != null) {
                subtitleManager.setSubEnabled(true);
                subtitleManager.setMode("id", "ai");
                subtitleManager.loadAiOrMimicSubtitleFromTracks(currentStreamSource.subtitles, getSafeAnimeTitle(), getCurrentEpisodeNumberSafe(), false);
            }
        });

        // 3. [ID] Asli / Bawaan (jika tersedia di track asli)
        if (currentStreamSource != null && currentStreamSource.subtitles != null) {
            SubtitleTrack fullIdTrack = SubtitleTrack.findFullIndonesianTrack(currentStreamSource.subtitles);
            SubtitleTrack forcedIdTrack = SubtitleTrack.findForcedIndonesianTrack(currentStreamSource.subtitles);

            if (fullIdTrack != null) {
                boolean isIdRawSelected = isSubOn && "id".equals(curLang) && "raw".equals(curEngine)
                        && fullIdTrack.label.equals(subtitleManager.getActiveLabel());
                options.add(getString(R.string.player_sub_option_native_id) + (isIdRawSelected ? activeBadge : ""));
                actions.add(() -> {
                    subtitleManager.setSubEnabled(true);
                    subtitleManager.setMode("id", "raw");
                    subtitleManager.loadRawTrack(fullIdTrack.url, fullIdTrack.label, "id", fullIdTrack.referer);
                });
            }

            if (forcedIdTrack != null) {
                boolean isForcedSelected = isSubOn && "id".equals(curLang) && "raw".equals(curEngine)
                        && forcedIdTrack.label.equals(subtitleManager.getActiveLabel());
                options.add("[ID] Bahasa Indonesia (Tanda/Lirik Saja · Forced)" + (isForcedSelected ? activeBadge : ""));
                actions.add(() -> {
                    subtitleManager.setSubEnabled(true);
                    subtitleManager.setMode("id", "raw");
                    subtitleManager.loadRawTrack(forcedIdTrack.url, forcedIdTrack.label, "id", forcedIdTrack.referer);
                });
            }
        }

        // 4. AI Subtitle BYOK & Custom Prompt Quick Configuration
        String aiKey = AiSubtitleService.getKey(this);
        String aiLabel = (aiKey != null && !aiKey.isEmpty())
                ? getString(R.string.player_sub_option_ai_fmt, AiSubtitleService.Provider.detect(aiKey).displayName)
                : getString(R.string.player_sub_option_ai_default);
        options.add(aiLabel);
        actions.add(this::showAiSubtitleSettingsDialog);

        // 5. [EN] English (Original)
        boolean isEnSelected = isSubOn && "en".equals(curLang) && "raw".equals(curEngine);
        options.add(getString(R.string.player_sub_option_native_en) + (isEnSelected ? activeBadge : ""));
        actions.add(() -> {
            subtitleManager.setMovieContext(isCurrentAnimeMovie());
            subtitleManager.setRawFallbackContext(isCurrentRawProvider());
            subtitleManager.setSubEnabled(true);
            subtitleManager.setMode("en", "raw");
            if (currentStreamSource != null) {
                SubtitleTrack enTrack = findEnglishTrack(currentStreamSource.subtitles);
                if (enTrack != null && SubtitleTrack.isAnyEnglish(enTrack)) {
                    subtitleManager.loadRawTrack(enTrack.url, "English (Original)", "en", enTrack.referer);
                    return;
                }
            }
            subtitleManager.loadEnglishOnlineFallback(getSafeAnimeTitle(), getCurrentEpisodeNumberSafe());
        });

        // 6. Other tracks from stream
        if (currentStreamSource != null && currentStreamSource.subtitles != null) {
            for (SubtitleTrack st : currentStreamSource.subtitles) {
                if (SubtitleTrack.isIndonesian(st) || SubtitleTrack.isAnyEnglish(st)) continue;
                options.add(st.label);
                actions.add(() -> {
                    subtitleManager.setSubEnabled(true);
                    subtitleManager.setMode(st.lang, "raw");
                    subtitleManager.loadRawTrack(st.url, st.label, st.lang, st.referer);
                });
            }
        }

        // 7. Refresh / Re-translate (Bypass Cache) — hanya untuk jalur terjemahan (AI atau GTX/Smart Merge non-Official)
        if (isSubOn && "id".equals(curLang)) {
            if ("ai".equals(curEngine)) {
                options.add(getString(R.string.player_sub_option_refresh_ai));
                actions.add(() -> {
                    Toast.makeText(this, R.string.player_toast_retranslating, Toast.LENGTH_SHORT).show();
                    if (currentStreamSource != null) {
                        subtitleManager.loadAiOrMimicSubtitleFromTracks(currentStreamSource.subtitles, getSafeAnimeTitle(), getCurrentEpisodeNumberSafe(), true);
                    }
                });
            } else if ("smart_merge".equals(curEngine) && !subtitleManager.getActiveLabel().contains("Official")) {
                options.add(getString(R.string.player_sub_option_refresh_gtx));
                actions.add(() -> {
                    Toast.makeText(this, R.string.player_toast_retranslating, Toast.LENGTH_SHORT).show();
                    if (currentStreamSource != null) {
                        subtitleManager.loadFromTracks(currentStreamSource.subtitles, getSafeAnimeTitle(), getCurrentEpisodeNumberSafe(), true);
                    }
                });
            }
        }

            // 6. Search AnimeTosho & OpenSubtitles
            options.add(getString(R.string.player_sub_option_search_online));
            actions.add(this::showOpenSubtitlesSearchDialog);
        }

        // 7. Local Subtitle File Picker
        options.add(getString(R.string.player_sub_option_pick_local));
        actions.add(this::openSubtitleFilePicker);

        if (!isOffline) {
            // 8. Custom Subtitle URL
            options.add(getString(R.string.player_sub_option_custom_url));
            actions.add(this::showCustomSubtitleUrlDialog);
        }

        // 9. Time Sync (Offset)
        long curOff = subtitleManager.getSubtitleOffsetMs();
        String offStr = curOff == 0L ? getString(R.string.player_sub_offset_synced) : String.format(Locale.US, "%+.2fs", curOff / 1000.0);
        options.add(getString(R.string.player_sub_option_sync_offset, offStr));
        actions.add(this::showSubtitleOffsetPicker);

        // 10. Styling / Appearance
        options.add(getString(R.string.player_sub_option_appearance));
        actions.add(this::showSubtitleStyleDialog);

        // 11. Disable Subtitles
        options.add(getString(R.string.player_sub_option_disable) + (!isSubOn ? activeBadge : ""));
        actions.add(() -> {
            subtitleManager.setSubEnabled(false);
            if (tvSubtitles != null) {
                tvSubtitles.setText("");
                tvSubtitles.setVisibility(View.GONE);
            }
            btnPortraitSub.setText(R.string.player_sub_off_short);
            btnPortraitSub.setAlpha(0.6f);
            tvSubStatus.setText(R.string.player_sub_off);
            updateExoSubButtonState(false);
        });

        builder.setItems(options.toArray(new String[0]), (dialog, which) -> {
            if (which >= 0 && which < actions.size()) {
                actions.get(which).run();
            }
        });
        builder.setNegativeButton(R.string.dialog_close, null);
        AlertDialog dialog = builder.create();
        trackDialog(dialog);
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
    }

    private void showOpenSubtitlesSearchDialog() {
        Toast.makeText(this, R.string.player_toast_searching_subs, Toast.LENGTH_SHORT).show();
        String safeTitle = getSafeAnimeTitle();
        int epNumber = getCurrentEpisodeNumberSafe();

        final List<AnimeToshoClient.SubtitleSearchResult> atResults = new ArrayList<>();
        final List<OpenSubtitlesClient.SubtitleSearchResult> osResults = new ArrayList<>();
        final List<KitsunekkoClient.SubtitleSearchResult> kitResults = new ArrayList<>();
        final java.util.concurrent.atomic.AtomicInteger pending = new java.util.concurrent.atomic.AtomicInteger(3);
        final StringBuilder lastError = new StringBuilder();

        Runnable onFinished = () -> {
            if (pending.decrementAndGet() == 0) {
                runOnUiThread(() -> {
                    if (isFinishing()) return;
                    if (atResults.isEmpty() && osResults.isEmpty() && kitResults.isEmpty()) {
                        String msg = lastError.length() > 0
                                ? lastError.toString()
                                : getString(R.string.player_toast_subs_not_found);
                        Toast.makeText(PlayerActivity.this, msg, Toast.LENGTH_LONG).show();
                        return;
                    }

                    List<String> labels = new ArrayList<>();
                    List<Runnable> itemActions = new ArrayList<>();

                    for (AnimeToshoClient.SubtitleSearchResult at : atResults) {
                        labels.add("[AnimeTosho] " + at.filename);
                        itemActions.add(() -> downloadAndApplyAnimeToshoSub(at.downloadUrl, at.filename));
                    }

                    for (OpenSubtitlesClient.SubtitleSearchResult os : osResults) {
                        labels.add("[OpenSubtitles] " + os.filename);
                        itemActions.add(() -> downloadAndApplyOpenSubtitlesSub(os.downloadUrl, os.filename));
                    }

                    for (KitsunekkoClient.SubtitleSearchResult kr : kitResults) {
                        labels.add("[Kitsunekko] " + kr.filename);
                        itemActions.add(() -> downloadAndApplyKitsunekkoSub(kr.downloadUrl, kr.filename, epNumber));
                    }

                    AlertDialog dialog = new AlertDialog.Builder(PlayerActivity.this)
                            .setTitle(R.string.player_dialog_fansub_title)
                            .setItems(labels.toArray(new String[0]), (d, which) -> {
                                if (which >= 0 && which < itemActions.size()) {
                                    itemActions.get(which).run();
                                }
                            })
                            .setNegativeButton(R.string.dialog_cancel, null)
                            .create();
                    trackDialog(dialog);
                    SystemUiHelper.setupDialogBounds(dialog, PlayerActivity.this);
                    dialog.show();
                });
            }
        };

        final boolean isMovie = isCurrentAnimeMovie();
        AnimeToshoClient.searchAsync(safeTitle, epNumber, isMovie, isMovie, new AnimeToshoClient.SearchCallback() {
            @Override
            public void onSuccess(List<AnimeToshoClient.SubtitleSearchResult> results) {
                if (results != null) {
                    synchronized (atResults) {
                        atResults.addAll(results);
                    }
                }
                onFinished.run();
            }

            @Override
            public void onError(String error) {
                synchronized (lastError) {
                    if (lastError.length() == 0 && error != null) {
                        lastError.append(error);
                    }
                }
                onFinished.run();
            }
        });

        OpenSubtitlesClient.searchAsync(safeTitle, epNumber, isMovie, isMovie ? "both" : "id", new OpenSubtitlesClient.SearchCallback() {
            @Override
            public void onSuccess(List<OpenSubtitlesClient.SubtitleSearchResult> results) {
                if (results != null) {
                    synchronized (osResults) {
                        osResults.addAll(results);
                    }
                }
                onFinished.run();
            }

            @Override
            public void onError(String error) {
                synchronized (lastError) {
                    if (lastError.length() == 0 && error != null) {
                        lastError.append(error);
                    }
                }
                onFinished.run();
            }
        });

        KitsunekkoClient.searchAsync(safeTitle, epNumber, true, new KitsunekkoClient.SearchCallback() {
            @Override
            public void onSuccess(List<KitsunekkoClient.SubtitleSearchResult> results) {
                if (results != null) {
                    synchronized (kitResults) {
                        kitResults.addAll(results);
                    }
                }
                onFinished.run();
            }

            @Override
            public void onError(String error) {
                onFinished.run();
            }
        });
    }

    private void downloadAndApplyKitsunekkoSub(String url, String filename, int epNumber) {
        Toast.makeText(this, getString(R.string.player_toast_downloading_sub, filename), Toast.LENGTH_SHORT).show();
        KitsunekkoClient.downloadAndParseAsync(url, epNumber, new KitsunekkoClient.DownloadCallback() {
            @Override
            public void onSuccess(List<SubtitleCue> cues) {
                runOnUiThread(() -> {
                    subtitleManager.setCustomCues(cues, "[Kitsunekko] " + filename);
                    Toast.makeText(PlayerActivity.this, getString(R.string.player_toast_sub_loaded, cues.size()), Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> Toast.makeText(PlayerActivity.this, error, Toast.LENGTH_LONG).show());
            }
        });
    }

    private void downloadAndApplyAnimeToshoSub(String url, String filename) {
        Toast.makeText(this, getString(R.string.player_toast_downloading_sub, filename), Toast.LENGTH_SHORT).show();
        AnimeToshoClient.downloadAndParseAsync(url, new AnimeToshoClient.DownloadCallback() {
            @Override
            public void onSuccess(List<SubtitleCue> cues) {
                runOnUiThread(() -> {
                    subtitleManager.setCustomCues(cues, "[AnimeTosho] " + filename);
                    Toast.makeText(PlayerActivity.this, getString(R.string.player_toast_sub_loaded, cues.size()), Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> Toast.makeText(PlayerActivity.this, error, Toast.LENGTH_LONG).show());
            }
        });
    }

    private void downloadAndApplyOpenSubtitlesSub(String url, String filename) {
        Toast.makeText(this, getString(R.string.player_toast_downloading_sub, filename), Toast.LENGTH_SHORT).show();
        OpenSubtitlesClient.downloadAndParseAsync(url, new OpenSubtitlesClient.DownloadCallback() {
            @Override
            public void onSuccess(List<SubtitleCue> cues) {
                runOnUiThread(() -> {
                    subtitleManager.setCustomCues(cues, "[OpenSubtitles] " + filename);
                    Toast.makeText(PlayerActivity.this, getString(R.string.player_toast_sub_loaded, cues.size()), Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> Toast.makeText(PlayerActivity.this, error, Toast.LENGTH_LONG).show());
            }
        });
    }

    private void openSubtitleFilePicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            String[] mimeTypes = {"text/plain", "text/vtt", "application/x-subrip", "application/octet-stream"};
            intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
            startActivityForResult(intent, REQUEST_CODE_PICK_SUBTITLE);
        } catch (Exception e) {
            try {
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.setType("*/*");
                startActivityForResult(intent, REQUEST_CODE_PICK_SUBTITLE);
            } catch (Exception ex) {
                Toast.makeText(this, "Gagal membuka pengelola berkas: " + ex.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CODE_PICK_SUBTITLE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            loadCustomSubtitleFromUri(uri);
        }
    }

    private void loadCustomSubtitleFromUri(Uri uri) {
        new Thread(() -> {
            try {
                InputStream is = getContentResolver().openInputStream(uri);
                if (is == null) throw new Exception("Tidak dapat membaca berkas");
                BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append("\n");
                }
                reader.close();

                List<SubtitleCue> cues = SubtitleParser.parse(sb.toString());
                if (cues.isEmpty()) {
                    runOnUiThread(() -> Toast.makeText(this, R.string.player_toast_sub_empty, Toast.LENGTH_LONG).show());
                    return;
                }

                runOnUiThread(() -> {
                    subtitleManager.setCustomCues(cues, "Subtitle Lokal");
                    Toast.makeText(this, getString(R.string.player_toast_sub_loaded, cues.size()), Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Gagal memuat berkas subtitle: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void showCustomSubtitleUrlDialog() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(R.string.player_dialog_custom_sub_title);
        final EditText input = new EditText(this);
        input.setHint("https://example.com/sub.vtt atau .srt");
        input.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.text_frost_bright));
        input.setHintTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.text_frost_dim));
        input.setSingleLine(true);
        input.setPadding(40, 30, 40, 30);
        b.setView(input);

        b.setPositiveButton(R.string.dialog_load, (dialog, which) -> {
            String url = input.getText().toString().trim();
            if (!url.isEmpty()) {
                subtitleManager.loadRawTrack(url, "Kustom URL", "custom");
            }
        });
        b.setNegativeButton(R.string.dialog_cancel, null);
        AlertDialog dialog = b.create();
        trackDialog(dialog);
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
    }

    private static final String[] TV_SUB_SIZE_KEYS = {"small", "medium", "large", "xlarge", "xxlarge", "jumbo", "max"};
    private static final float[] TV_SUB_SIZE_SP = {18f, 22f, 26f, 30f, 34f, 38f, 42f};
    private static final int[] TV_SUB_SIZE_RES = {
            R.string.player_tv_sub_size_small, R.string.player_tv_sub_size_medium, R.string.player_tv_sub_size_large,
            R.string.player_tv_sub_size_xlarge, R.string.player_tv_sub_size_xxlarge,
            R.string.player_tv_sub_size_jumbo, R.string.player_tv_sub_size_max
    };
    private static final String[] MOBILE_SUB_SIZE_KEYS = {"small", "medium", "large", "xlarge"};
    private static final float[] MOBILE_SUB_SIZE_SP = {14f, 17f, 21f, 25f};
    private static final int[] MOBILE_SUB_SIZE_RES = {
            R.string.player_sub_size_small, R.string.player_sub_size_medium,
            R.string.player_sub_size_large, R.string.player_sub_size_xlarge
    };

    public static String getDefaultSubtitleSizeKey(boolean isTv) {
        return isTv ? "large" : "medium";
    }

    private static int findSizeIndex(String[] keys, String target, int fallbackIdx) {
        for (int i = 0; i < keys.length; i++) {
            if (keys[i].equals(target)) return i;
        }
        return fallbackIdx;
    }

    public static float resolveSubtitleSizeSp(String size, boolean isTv) {
        if (isTv) {
            return TV_SUB_SIZE_SP[findSizeIndex(TV_SUB_SIZE_KEYS, size, 2)];
        }
        return MOBILE_SUB_SIZE_SP[findSizeIndex(MOBILE_SUB_SIZE_KEYS, size, 1)];
    }

    private String getSubtitleSizeLabel(String size, boolean isTv) {
        if (isTv) {
            return getString(TV_SUB_SIZE_RES[findSizeIndex(TV_SUB_SIZE_KEYS, size, 2)]);
        }
        return getString(MOBILE_SUB_SIZE_RES[findSizeIndex(MOBILE_SUB_SIZE_KEYS, size, 1)]);
    }

    private void showSubtitleStyleDialog() {
        SharedPreferences sp = getSharedPreferences("menatap_player_prefs", Context.MODE_PRIVATE);
        boolean isTv = PlayerKeys.isTv();
        String defaultSize = getDefaultSubtitleSizeKey(isTv);
        String curPos = sp.getString("sub_pos", "low");
        String curBg = sp.getString("sub_bg", "subtle");
        String curSize = sp.getString("sub_size", defaultSize);

        String posLabel = "low".equals(curPos) ? getString(R.string.player_sub_pos_low) : ("mid".equals(curPos) ? getString(R.string.player_sub_pos_mid) : getString(R.string.player_sub_pos_high));
        String bgLabel = "transparent".equals(curBg) ? getString(R.string.player_sub_bg_transparent) : ("subtle".equals(curBg) ? getString(R.string.player_sub_bg_subtle) : ("medium".equals(curBg) ? getString(R.string.player_sub_bg_medium) : getString(R.string.player_sub_bg_dark)));
        String sizeLabel = getSubtitleSizeLabel(curSize, isTv);

        long curOff = subtitleManager.getSubtitleOffsetMs();
        String offLabel = curOff == 0L ? getString(R.string.player_sub_offset_synced) : String.format(Locale.US, "%+.2fs", curOff / 1000.0);

        String[] menu = new String[]{
                getString(R.string.player_sub_style_pos_fmt, posLabel),
                getString(R.string.player_sub_style_bg_fmt, bgLabel),
                getString(R.string.player_sub_style_size_fmt, sizeLabel),
                getString(R.string.player_sub_style_offset_fmt, offLabel),
                getString(R.string.player_sub_reset_default)
        };

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.player_dialog_sub_style_title)
                .setItems(menu, (d, which) -> {
                    if (which == 0) {
                        showPositionPicker(sp);
                    } else if (which == 1) {
                        showBackgroundPicker(sp);
                    } else if (which == 2) {
                        showSizePicker(sp);
                    } else if (which == 3) {
                        showSubtitleOffsetPicker();
                    } else if (which == 4) {
                        subtitleManager.setSubtitleOffsetMs(0L);
                        sp.edit().putString("sub_pos", "low").putString("sub_bg", "subtle").putString("sub_size", defaultSize).apply();
                        applySubtitleStyle();
                        Toast.makeText(this, R.string.player_toast_sub_style_reset, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.dialog_close, null)
                .create();
        trackDialog(dialog);
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
    }

    private void showPositionPicker(SharedPreferences sp) {
        String[] options = {
                getString(R.string.player_sub_pos_low),
                getString(R.string.player_sub_pos_mid),
                getString(R.string.player_sub_pos_high)
        };
        String cur = sp.getString("sub_pos", "low");
        int checked = "high".equals(cur) ? 2 : ("mid".equals(cur) ? 1 : 0);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.player_dialog_sub_pos_title)
                .setSingleChoiceItems(options, checked, (d, which) -> {
                    String val = which == 2 ? "high" : (which == 1 ? "mid" : "low");
                    sp.edit().putString("sub_pos", val).apply();
                    applySubtitleStyle();
                    d.dismiss();
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .create();
        trackDialog(dialog);
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
    }

    private void showBackgroundPicker(SharedPreferences sp) {
        String[] options = {
                getString(R.string.player_sub_bg_transparent),
                getString(R.string.player_sub_bg_subtle),
                getString(R.string.player_sub_bg_medium),
                getString(R.string.player_sub_bg_dark)
        };
        String cur = sp.getString("sub_bg", "subtle");
        int checked = "dark".equals(cur) ? 3 : ("medium".equals(cur) ? 2 : ("transparent".equals(cur) ? 0 : 1));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.player_dialog_sub_bg_title)
                .setSingleChoiceItems(options, checked, (d, which) -> {
                    String val = which == 3 ? "dark" : (which == 2 ? "medium" : (which == 0 ? "transparent" : "subtle"));
                    sp.edit().putString("sub_bg", val).apply();
                    applySubtitleStyle();
                    d.dismiss();
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .create();
        trackDialog(dialog);
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
    }

    private void showSizePicker(SharedPreferences sp) {
        boolean isTv = PlayerKeys.isTv();
        String[] keys = isTv ? TV_SUB_SIZE_KEYS : MOBILE_SUB_SIZE_KEYS;
        int[] resIds = isTv ? TV_SUB_SIZE_RES : MOBILE_SUB_SIZE_RES;
        String[] options = new String[resIds.length];
        for (int i = 0; i < resIds.length; i++) {
            options[i] = getString(resIds[i]);
        }
        String defaultSize = getDefaultSubtitleSizeKey(isTv);
        String cur = sp.getString("sub_size", defaultSize);
        int checked = findSizeIndex(keys, cur, isTv ? 2 : 1);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.player_dialog_sub_size_title)
                .setSingleChoiceItems(options, checked, (d, which) -> {
                    String val = (which >= 0 && which < keys.length) ? keys[which] : defaultSize;
                    sp.edit().putString("sub_size", val).apply();
                    applySubtitleStyle();
                    d.dismiss();
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .create();
        trackDialog(dialog);
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
    }

    private void showAiSubtitleSettingsDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_ai_subtitle_settings, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextView tvBadge = dialogView.findViewById(R.id.tv_ai_provider_badge);
        EditText etKey = dialogView.findViewById(R.id.et_ai_api_key);
        LinearLayout layoutChips = dialogView.findViewById(R.id.layout_model_chips);
        EditText etModel = dialogView.findViewById(R.id.et_ai_model);
        EditText etCustomPrompt = dialogView.findViewById(R.id.et_ai_custom_prompt);
        TextView btnResetPrompt = dialogView.findViewById(R.id.btn_reset_ai_prompt);
        Button btnSave = dialogView.findViewById(R.id.btn_save_ai_key);
        Button btnClear = dialogView.findViewById(R.id.btn_clear_ai_key);
        ImageButton btnClose = dialogView.findViewById(R.id.btn_close_ai_dialog);

        String currentKey = AiSubtitleService.getKey(this);
        if (currentKey != null && !currentKey.isEmpty()) {
            etKey.setText(currentKey);
            AiSubtitleService.Provider p = AiSubtitleService.Provider.detect(currentKey);
            tvBadge.setText(getString(R.string.settings_ai_badge_active, p.displayName));
        }

        AiSubtitleService.Provider activeProv = AiSubtitleService.getActiveProvider(this);
        String savedModel = AiSubtitleService.getModel(this);
        String effectiveModel = AiSubtitleService.getEffectiveModel(activeProv, savedModel);
        if (etModel != null) {
            etModel.setText(effectiveModel);
        }

        SettingsDialog.populateModelChips(layoutChips, this, activeProv, etModel);

        if (etCustomPrompt != null) {
            etCustomPrompt.setText(AiSubtitleService.getCustomPrompt(this));
        }

        if (btnResetPrompt != null && etCustomPrompt != null) {
            btnResetPrompt.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                etCustomPrompt.setText("");
                AiSubtitleService.clearCustomPrompt(this);
                Toast.makeText(this, R.string.settings_toast_prompt_reset, Toast.LENGTH_SHORT).show();
            });
        }

        etKey.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                String input = s != null ? s.toString().trim() : "";
                AiSubtitleService.Provider p = AiSubtitleService.Provider.detect(input);
                if (!input.isEmpty()) {
                    tvBadge.setText(getString(R.string.settings_ai_badge_detected, p.displayName));
                } else {
                    tvBadge.setText(R.string.settings_ai_badge_none);
                }
                SettingsDialog.populateModelChips(layoutChips, PlayerActivity.this, p, etModel);
                if (etModel != null && etModel.getText().toString().trim().isEmpty()) {
                    etModel.setText(AiSubtitleService.getDefaultModel(p));
                }
            }
        });

        final Runnable autoSaveTask = () -> {
            String newKey = etKey.getText().toString().trim();
            if (!newKey.isEmpty()) {
                boolean saved = AiSubtitleService.saveKey(PlayerActivity.this, newKey);
                if (!saved) {
                    android.widget.Toast.makeText(PlayerActivity.this, R.string.secure_store_failed, android.widget.Toast.LENGTH_LONG).show();
                }
            }
            if (etCustomPrompt != null) {
                AiSubtitleService.saveCustomPrompt(PlayerActivity.this, etCustomPrompt.getText().toString().trim());
            }
            if (etModel != null) {
                String modelText = etModel.getText().toString().trim();
                if (!modelText.isEmpty()) {
                    AiSubtitleService.saveModel(PlayerActivity.this, modelText);
                }
            }
        };

        dialog.setOnDismissListener(d -> autoSaveTask.run());

        btnSave.setOnClickListener(v -> {
            autoSaveTask.run();
            String newKey = etKey.getText().toString().trim();
            AiSubtitleService.Provider p = !newKey.isEmpty()
                    ? AiSubtitleService.Provider.detect(newKey)
                    : AiSubtitleService.getActiveProvider(this);
            Toast.makeText(this, getString(R.string.settings_toast_ai_saved, p.displayName), Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });

        btnClear.setOnClickListener(v -> {
            AiSubtitleService.clearKey(this);
            AiSubtitleService.clearCustomPrompt(this);
            AiSubtitleService.clearModel(this);
            etKey.setText("");
            if (etModel != null) {
                etModel.setText(AiSubtitleService.getDefaultModel(AiSubtitleService.Provider.GEMINI));
            }
            SettingsDialog.populateModelChips(layoutChips, this, AiSubtitleService.Provider.GEMINI, etModel);
            if (etCustomPrompt != null) {
                etCustomPrompt.setText("");
            }
            tvBadge.setText(R.string.settings_ai_badge_none);
            Toast.makeText(this, R.string.settings_toast_ai_cleared, Toast.LENGTH_SHORT).show();
        });

        btnClose.setOnClickListener(v -> {
            autoSaveTask.run();
            dialog.dismiss();
        });

        if (id.shisen.app.ui.player.PlayerKeys.isTv()) {
            if (btnClose != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnClose, 1.1f);
            if (btnSave != null) {
                id.shisen.app.util.TvFocusHelper.attachFocusScale(btnSave, 1.05f);
                btnSave.post(btnSave::requestFocus);
            }
            if (btnClear != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnClear, 1.05f);
            if (btnResetPrompt != null) id.shisen.app.util.TvFocusHelper.attachFocusScale(btnResetPrompt, 1.05f);
        }

        SystemUiHelper.setupCustomDialogBounds(dialog, this);
        dialog.show();
    }

    private static final double FPS_RATE_25_TO_23976 = 23.976 / 25.0;
    private static final double FPS_RATE_23976_TO_25 = 25.0 / 23.976;
    private static final long MAX_SUB_OFFSET_MS = 120_000L;

    private String resolveSyncProviderKey(StreamSource source) {
        if (source == null) return "";
        if (source.provider != null && !source.provider.isEmpty()) return source.provider;
        return source.server != null ? source.server : "";
    }

    private void applySavedSyncSettingsForSource(StreamSource source) {
        if (subtitleManager == null) return;
        String slug = anime != null ? anime.slug : "";
        String prov = resolveSyncProviderKey(source);
        long savedOff = AppSettings.getSubtitleOffsetMs(this, slug, prov);
        double savedRate = AppSettings.getSubtitleRateScale(this, slug, prov);
        subtitleManager.setSubtitleOffsetMs(savedOff);
        subtitleManager.setSubtitleRateScale(savedRate);
        if (audioSyncEngine != null) {
            audioSyncEngine.setCurrentAppliedOffsetMs(savedOff);
        }
    }

    private void saveCurrentSyncPrefs() {
        if (subtitleManager == null || anime == null) return;
        String prov = resolveSyncProviderKey(currentStreamSource);
        AppSettings.setSubtitleOffsetMs(this, anime.slug, prov, subtitleManager.getSubtitleOffsetMs());
        AppSettings.setSubtitleRateScale(this, anime.slug, prov, subtitleManager.getSubtitleRateScale());
    }

    private void updateAudioSyncForLoadedSubtitles() {
        if (audioSyncEngine == null || subtitleManager == null) return;
        List<SubtitleCue> snapshot = subtitleManager.getActiveCuesSnapshot();
        audioSyncEngine.setSubtitleTimeline(snapshot, subtitleManager.getSubtitleRateScale());
        boolean autoWanted = !snapshot.isEmpty()
                && subtitleManager.isSubEnabled()
                && AppSettings.isSubtitleAutoSyncEnabled(this)
                && !manualSyncOverride
                && (isCurrentRawProvider() || subtitleManager.isUnalignedExternalSource());
        audioSyncEngine.setActive(autoWanted);
        refreshSyncDialogLiveState();
    }

    private String formatOffsetSeconds(long offsetMs) {
        if (offsetMs == 0L) return "0.00s";
        return String.format(Locale.US, "%+.2fs", offsetMs / 1000.0);
    }

    private void refreshSyncDialogLiveState() {
        if (tvActiveSyncOffset != null && subtitleManager != null) {
            tvActiveSyncOffset.setText(formatOffsetSeconds(subtitleManager.getSubtitleOffsetMs()));
        }
        if (tvActiveSyncStatus != null) {
            boolean autoOn = AppSettings.isSubtitleAutoSyncEnabled(this);
            if (!autoOn) {
                tvActiveSyncStatus.setText(R.string.player_sync_status_off);
            } else if (manualSyncOverride) {
                tvActiveSyncStatus.setText(R.string.player_sync_status_manual);
            } else if (audioSyncEngine != null && audioSyncEngine.getLastCorrelation() >= 0.34) {
                tvActiveSyncStatus.setText(getString(R.string.player_sync_status_locked, audioSyncEngine.getLastCorrelation()));
            } else {
                tvActiveSyncStatus.setText(R.string.player_sync_status_listening);
            }
        }
    }

    private void showSubtitleOffsetPicker() {
        if (subtitleManager == null) return;
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_subtitle_sync, null);
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(view);
        trackDialog(dialog);
        AnimeThemeManager.applyCustomDialogTheme(view, this);

        tvActiveSyncOffset = view.findViewById(R.id.tv_sync_offset_value);
        tvActiveSyncStatus = view.findViewById(R.id.tv_sync_status);
        ImageView ivIcon = view.findViewById(R.id.iv_sync_header_icon);
        int accent = AnimeThemeManager.getPrimaryAccentColor(this);
        if (ivIcon != null) ivIcon.setImageTintList(ColorStateList.valueOf(accent));

        View btnClose = view.findViewById(R.id.btn_sync_close);
        Button btnM10 = view.findViewById(R.id.btn_sync_m10);
        Button btnM2 = view.findViewById(R.id.btn_sync_m2);
        Button btnM05 = view.findViewById(R.id.btn_sync_m05);
        Button btnReset = view.findViewById(R.id.btn_sync_reset);
        Button btnP05 = view.findViewById(R.id.btn_sync_p05);
        Button btnP2 = view.findViewById(R.id.btn_sync_p2);
        Button btnP10 = view.findViewById(R.id.btn_sync_p10);
        Button btnFpsNormal = view.findViewById(R.id.btn_sync_fps_normal);
        Button btnFps25To23 = view.findViewById(R.id.btn_sync_fps_pal_to_ntsc);
        Button btnFps23To25 = view.findViewById(R.id.btn_sync_fps_ntsc_to_pal);
        com.google.android.material.switchmaterial.SwitchMaterial switchAuto = view.findViewById(R.id.switch_sub_auto_sync);
        Button btnRescan = view.findViewById(R.id.btn_sync_rescan);

        Runnable refreshFpsButtons = () -> {
            double r = subtitleManager.getSubtitleRateScale();
            int defColor = androidx.core.content.ContextCompat.getColor(this, R.color.text_frost_bright);
            btnFpsNormal.setTextColor(Math.abs(r - 1.0) < 0.005 ? accent : defColor);
            btnFps25To23.setTextColor(Math.abs(r - FPS_RATE_25_TO_23976) < 0.005 ? accent : defColor);
            btnFps23To25.setTextColor(Math.abs(r - FPS_RATE_23976_TO_25) < 0.005 ? accent : defColor);
        };

        View.OnClickListener stepAction = v -> {
            HapticHelper.performClick(v);
            long delta = 0L;
            int id = v.getId();
            if (id == R.id.btn_sync_m10) delta = -10_000L;
            else if (id == R.id.btn_sync_m2) delta = -2_000L;
            else if (id == R.id.btn_sync_m05) delta = -500L;
            else if (id == R.id.btn_sync_p05) delta = 500L;
            else if (id == R.id.btn_sync_p2) delta = 2_000L;
            else if (id == R.id.btn_sync_p10) delta = 10_000L;

            long next = (id == R.id.btn_sync_reset)
                    ? 0L
                    : Math.max(-MAX_SUB_OFFSET_MS, Math.min(MAX_SUB_OFFSET_MS, subtitleManager.getSubtitleOffsetMs() + delta));
            manualSyncOverride = (id != R.id.btn_sync_reset);
            if (audioSyncEngine != null) {
                audioSyncEngine.setCurrentAppliedOffsetMs(next);
                if (manualSyncOverride) {
                    audioSyncEngine.setActive(false);
                } else {
                    updateAudioSyncForLoadedSubtitles();
                }
            }
            subtitleManager.setSubtitleOffsetMs(next);
            saveCurrentSyncPrefs();
            refreshSyncDialogLiveState();
        };

        btnM10.setOnClickListener(stepAction);
        btnM2.setOnClickListener(stepAction);
        btnM05.setOnClickListener(stepAction);
        btnReset.setOnClickListener(stepAction);
        btnP05.setOnClickListener(stepAction);
        btnP2.setOnClickListener(stepAction);
        btnP10.setOnClickListener(stepAction);

        View.OnClickListener fpsAction = v -> {
            HapticHelper.performClick(v);
            double rate = 1.0;
            if (v.getId() == R.id.btn_sync_fps_pal_to_ntsc) rate = FPS_RATE_25_TO_23976;
            else if (v.getId() == R.id.btn_sync_fps_ntsc_to_pal) rate = FPS_RATE_23976_TO_25;
            subtitleManager.setSubtitleRateScale(rate);
            if (audioSyncEngine != null) {
                audioSyncEngine.setSubtitleTimeline(subtitleManager.getActiveCuesSnapshot(), rate);
            }
            saveCurrentSyncPrefs();
            refreshFpsButtons.run();
        };
        btnFpsNormal.setOnClickListener(fpsAction);
        btnFps25To23.setOnClickListener(fpsAction);
        btnFps23To25.setOnClickListener(fpsAction);

        switchAuto.setChecked(AppSettings.isSubtitleAutoSyncEnabled(this));
        switchAuto.setOnCheckedChangeListener((buttonView, isChecked) -> {
            AppSettings.setSubtitleAutoSyncEnabled(this, isChecked);
            if (isChecked) {
                manualSyncOverride = false;
                updateAudioSyncForLoadedSubtitles();
            } else if (audioSyncEngine != null) {
                audioSyncEngine.setActive(false);
            }
            refreshSyncDialogLiveState();
        });

        btnRescan.setOnClickListener(v -> {
            HapticHelper.performClick(v);
            manualSyncOverride = false;
            AppSettings.setSubtitleAutoSyncEnabled(this, true);
            switchAuto.setChecked(true);
            if (audioSyncEngine != null) {
                audioSyncEngine.setSubtitleTimeline(subtitleManager.getActiveCuesSnapshot(), subtitleManager.getSubtitleRateScale());
                audioSyncEngine.setActive(true);
                dbExecutor.execute(() -> {
                    AudioSpeechSyncEngine.EvaluationResult res = audioSyncEngine.evaluateNow(true);
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (res.confident) {
                            subtitleManager.setSubtitleOffsetMs(res.bestOffsetMs);
                            saveCurrentSyncPrefs();
                            Toast.makeText(this, getString(R.string.player_sync_toast_applied,
                                    formatOffsetSeconds(res.bestOffsetMs)), Toast.LENGTH_SHORT).show();
                        } else if (res.observedBins < 180) {
                            int sec = res.observedBins / 10;
                            Toast.makeText(this, getString(R.string.player_sync_toast_rescan_waiting, sec), Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(this, getString(R.string.player_sync_toast_rescan_no_match, res.bestCorrelation), Toast.LENGTH_SHORT).show();
                        }
                        refreshSyncDialogLiveState();
                    });
                });
            }
            refreshSyncDialogLiveState();
        });

        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.setOnDismissListener(d -> {
            tvActiveSyncOffset = null;
            tvActiveSyncStatus = null;
        });

        refreshSyncDialogLiveState();
        refreshFpsButtons.run();

        if (PlayerKeys.isTv()) {
            View[] focusables = {btnClose, btnM10, btnM2, btnM05, btnReset, btnP05, btnP2, btnP10,
                    btnFpsNormal, btnFps25To23, btnFps23To25, switchAuto, btnRescan};
            for (View f : focusables) {
                id.shisen.app.util.TvFocusHelper.attachFocusScale(f, 1.06f);
            }
            btnReset.post(btnReset::requestFocus);
        }

        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawableResource(android.R.color.transparent);
            win.setDimAmount(0.48f);
        }
        SystemUiHelper.setupCustomDialogBounds(dialog, this);
        dialog.show();
    }

    private void applySubtitleStyle() {
        if (tvSubtitles == null) return;
        boolean isTv = PlayerKeys.isTv();
        boolean isPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode();
        boolean isPortraitMobile = !isTv && !isPip && !isLandscapeLayoutActive();
        String pos = AppSettings.getSubtitlePos(this);
        String bg = AppSettings.getSubtitleBg(this);
        String size = AppSettings.getSubtitleSize(this, isTv);

        // 1. Posisi (TV menghormati title-safe area & naik di atas seekbar saat controller tampil)
        float density = getResources().getDisplayMetrics().density;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) tvSubtitles.getLayoutParams();
        int marginDp;
        if (isTv) {
            marginDp = "high".equals(pos) ? 72 : ("mid".equals(pos) ? 52 : 34);
            if (isControllerVisible) {
                marginDp = Math.max(marginDp, 96);
            }
            int padH = (int) (18 * density);
            int padV = (int) (8 * density);
            tvSubtitles.setPadding(padH, padV, padH, padV);
        } else if (isPortraitMobile) {
            marginDp = "high".equals(pos) ? 28 : ("mid".equals(pos) ? 18 : 10);
        } else {
            marginDp = "high".equals(pos) ? 54 : ("mid".equals(pos) ? 36 : 22);
        }
        int marginPx = (int) (marginDp * density);
        if (lp.bottomMargin != marginPx) {
            lp.bottomMargin = marginPx;
            tvSubtitles.setLayoutParams(lp);
        }

        // 2. Latar Belakang
        if ("transparent".equals(bg)) {
            tvSubtitles.setBackground(null);
            tvSubtitles.setShadowLayer(5.0f, 2.0f, 2.0f, 0xFF000000);
        } else if ("medium".equals(bg)) {
            tvSubtitles.setBackgroundResource(R.drawable.bg_subtitle_pill);
            if (tvSubtitles.getBackground() != null) {
                tvSubtitles.getBackground().setAlpha((int) (255 * 0.55f));
            }
            tvSubtitles.setShadowLayer(3.5f, 1.5f, 1.5f, 0xFF000000);
        } else if ("dark".equals(bg)) {
            tvSubtitles.setBackgroundResource(R.drawable.bg_subtitle_pill);
            if (tvSubtitles.getBackground() != null) {
                tvSubtitles.getBackground().setAlpha((int) (255 * 0.85f));
            }
            tvSubtitles.setShadowLayer(2.0f, 1.0f, 1.0f, 0xFF000000);
        } else { // subtle (30%)
            tvSubtitles.setBackgroundResource(R.drawable.bg_subtitle_pill);
            if (tvSubtitles.getBackground() != null) {
                tvSubtitles.getBackground().setAlpha((int) (255 * 0.30f));
            }
            tvSubtitles.setShadowLayer(4.0f, 1.5f, 1.5f, 0xFF000000);
        }

        // 3. Ukuran Huruf, Spasi Baris & Lebar Maksimum (10-Foot UI proporsional di TV)
        float baseSp = resolveSubtitleSizeSp(size, isTv);
        float effectiveSp = isPip ? 10f
                : (isPortraitMobile ? Math.max(11f, baseSp * 0.72f)
                : (isTv ? Math.min(34f, baseSp * 0.85f) : baseSp));
        tvSubtitles.setTextSize(TypedValue.COMPLEX_UNIT_SP, effectiveSp);
        if (isTv) {
            tvSubtitles.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.82f));
            tvSubtitles.setLineSpacing(0f, 1.25f);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                tvSubtitles.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
                tvSubtitles.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            }
        } else {
            tvSubtitles.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * (isPortraitMobile ? 0.90f : 0.85f)));
        }
    }

    private void showPlayerUnifiedSettingsDialog() {
        if (activeQsDialog != null && activeQsDialog.isShowing()) {
            activeQsDialog.dismiss();
        }
        String subLabel = subtitleManager.isSubEnabled()
                ? subtitleManager.getActiveLanguage().toUpperCase(Locale.US)
                : getString(R.string.player_status_disabled);
        long curOff = subtitleManager.getSubtitleOffsetMs();
        String offsetLabel = curOff == 0L ? "0.0s" : String.format(Locale.US, "%+.2fs", curOff / 1000.0);
        String qualityLabel = btnQuality != null && btnQuality.getText() != null ? btnQuality.getText().toString() : "Auto";
        String serverLabel = "hianimes_se".equalsIgnoreCase(preferredServer) ? "HIANIMES.SE" : preferredServer.toUpperCase(Locale.US);
        String speedLabel = btnSpeed != null && btnSpeed.getText() != null ? btnSpeed.getText().toString() : "1.0x";
        String aspectLabel = btnAspect != null && btnAspect.getText() != null ? btnAspect.getText().toString() : "Fit";

        boolean isTv = PlayerKeys.isTv();
        boolean isLandscape = isLandscapeLayoutActive();

        View sheetView = LayoutInflater.from(this).inflate(R.layout.dialog_player_quick_settings, null);
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(sheetView);
        activeQsDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (activeQsDialog == d) activeQsDialog = null;
            tvSleepTimerRowValue = null;
        });
        trackDialog(dialog);

        AnimeThemeManager.applyCustomDialogTheme(sheetView, this);
        View handle = sheetView.findViewById(R.id.view_qs_handle);
        if (handle != null) {
            handle.setVisibility(isLandscape ? View.GONE : View.VISIBLE);
        }
        if (!isLandscape) {
            final int origL = sheetView.getPaddingLeft();
            final int origT = sheetView.getPaddingTop();
            final int origR = sheetView.getPaddingRight();
            final int origB = sheetView.getPaddingBottom();
            ViewCompat.setOnApplyWindowInsetsListener(sheetView, (v, wi) -> {
                Insets nav = wi.getInsets(WindowInsetsCompat.Type.navigationBars());
                v.setPadding(origL, origT, origR, origB + nav.bottom);
                return wi;
            });
        }
        ImageView headerIcon = sheetView.findViewById(R.id.iv_qs_header_icon);
        int accent = AnimeThemeManager.getPrimaryAccentColor(this);
        if (headerIcon != null) headerIcon.setImageTintList(ColorStateList.valueOf(accent));

        View btnClose = sheetView.findViewById(R.id.btn_qs_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                dialog.dismiss();
            });
        }

        LinearLayout container = sheetView.findViewById(R.id.layout_qs_items);
        if (container != null) {
            addQuickSettingRow(container, dialog, R.drawable.ic_subtitles, getString(R.string.player_qs_sub_track), subLabel, this::showSubtitleSelectorDialog);
            addQuickSettingRow(container, dialog, R.drawable.ic_tune, getString(R.string.settings_sub_style_title),
                    getSubtitleSizeLabel(AppSettings.getSubtitleSize(this, isTv), isTv), this::showSubtitleStyleDialog);
            addQuickSettingRow(container, dialog, R.drawable.ic_speed, getString(R.string.player_qs_sub_offset), offsetLabel, this::showSubtitleOffsetPicker);
            addQuickSettingRow(container, dialog, R.drawable.ic_tune, getString(R.string.player_qs_quality), qualityLabel, this::showQualityDialog);
            addQuickSettingRow(container, dialog, R.drawable.ic_server, getString(R.string.player_qs_server), serverLabel, this::showServerSelectorDialog);
            addQuickSettingRow(container, dialog, R.drawable.ic_speed, getString(R.string.player_qs_speed), speedLabel, this::showSpeedDialog);
            boolean autoNextOn = AppSettings.isAutoNextEpisodeEnabled(this);
            addQuickSettingRow(container, dialog, R.drawable.ic_skip_next, getString(R.string.player_qs_auto_next),
                    getString(autoNextOn ? R.string.label_enabled : R.string.label_disabled), () -> {
                        boolean next = !AppSettings.isAutoNextEpisodeEnabled(this);
                        AppSettings.setAutoNextEpisodeEnabled(this, next);
                        Toast.makeText(this, getString(R.string.player_toast_auto_next,
                                getString(next ? R.string.label_enabled : R.string.label_disabled)), Toast.LENGTH_SHORT).show();
                    });
            View sleepRow = addQuickSettingRow(container, dialog, R.drawable.ic_speed,
                    getString(R.string.player_qs_sleep_timer), getSleepTimerStatusLabel(), this::showSleepTimerDialog);
            tvSleepTimerRowValue = sleepRow.findViewById(R.id.tv_qs_row_value);
            if (isLandscape) {
                addQuickSettingRow(container, dialog, R.drawable.ic_fullscreen, getString(R.string.player_qs_aspect), aspectLabel, this::cycleAspectRatio);
            }
            if (isTv && episodeList.size() > 1) {
                addQuickSettingRow(container, dialog, R.drawable.ic_menu, getString(R.string.player_qs_episodes),
                        (currentIndex + 1) + "/" + episodeList.size(), this::showTvEpisodeSelectorDialog);
            } else if (!isTv && isPipSupported()) {
                addQuickSettingRow(container, dialog, R.drawable.ic_pip, getString(R.string.player_qs_pip), "PiP", this::enterPipMode);
            }
        }

        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawableResource(android.R.color.transparent);
            win.setDimAmount(0.48f);
            WindowManager.LayoutParams lp = win.getAttributes();
            if (isLandscape) {
                lp.gravity = android.view.Gravity.END;
                lp.width = (int) dpToPx(340);
                lp.height = WindowManager.LayoutParams.MATCH_PARENT;
            } else {
                lp.gravity = android.view.Gravity.BOTTOM;
                int screenW = getResources().getDisplayMetrics().widthPixels;
                lp.width = Math.min(screenW, (int) dpToPx(520));
                lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            }
            win.setAttributes(lp);
        }

        dialog.show();
        if (isTv && container != null && container.getChildCount() > 0) {
            View first = container.getChildAt(0);
            if (first != null) first.post(first::requestFocus);
        }
    }

    private View addQuickSettingRow(LinearLayout container,
                                    Dialog parentDialog,
                                    int iconRes,
                                    String label,
                                    String value,
                                    Runnable action) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_player_quick_setting, container, false);
        AnimeThemeManager.applyBackgroundPreservingPadding(row, AnimeThemeManager.createDialogItemSelectorDrawable(this));
        int accent = AnimeThemeManager.getPrimaryAccentColor(this);

        ImageView iv = row.findViewById(R.id.iv_qs_row_icon);
        TextView tvLabel = row.findViewById(R.id.tv_qs_row_label);
        TextView tvValue = row.findViewById(R.id.tv_qs_row_value);

        if (iv != null) {
            iv.setImageResource(iconRes);
            iv.setImageTintList(ColorStateList.valueOf(accent));
        }
        if (tvLabel != null) tvLabel.setText(label);
        if (tvValue != null) {
            if (value == null || value.isEmpty()) {
                tvValue.setVisibility(View.GONE);
            } else {
                tvValue.setText(value);
                tvValue.setTextColor(accent);
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        tvValue, AnimeThemeManager.createBadgeFrostDrawable(this));
            }
        }
        if (PlayerKeys.isTv()) {
            id.shisen.app.util.TvFocusHelper.attachFocusScale(row, 1.03f);
        }
        row.setOnClickListener(v -> {
            HapticHelper.performSelection(v);
            parentDialog.dismiss();
            if (action != null) action.run();
        });
        container.addView(row);
        return row;
    }

    private void showSleepTimerDialog() {
        boolean isTv = PlayerKeys.isTv();
        boolean isLandscape = isLandscapeLayoutActive();

        View sheetView = LayoutInflater.from(this).inflate(R.layout.dialog_player_quick_settings, null);
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(sheetView);
        trackDialog(dialog);

        AnimeThemeManager.applyCustomDialogTheme(sheetView, this);
        View handle = sheetView.findViewById(R.id.view_qs_handle);
        if (handle != null) {
            handle.setVisibility(isLandscape ? View.GONE : View.VISIBLE);
        }
        if (!isLandscape) {
            final int origL = sheetView.getPaddingLeft();
            final int origT = sheetView.getPaddingTop();
            final int origR = sheetView.getPaddingRight();
            final int origB = sheetView.getPaddingBottom();
            ViewCompat.setOnApplyWindowInsetsListener(sheetView, (v, wi) -> {
                Insets nav = wi.getInsets(WindowInsetsCompat.Type.navigationBars());
                v.setPadding(origL, origT, origR, origB + nav.bottom);
                return wi;
            });
        }
        ImageView headerIcon = sheetView.findViewById(R.id.iv_qs_header_icon);
        int accent = AnimeThemeManager.getPrimaryAccentColor(this);
        if (headerIcon != null) {
            headerIcon.setImageResource(R.drawable.ic_speed);
            headerIcon.setImageTintList(ColorStateList.valueOf(accent));
        }
        TextView tvTitle = sheetView.findViewById(R.id.tv_qs_title);
        if (tvTitle != null) tvTitle.setText(R.string.player_qs_sleep_timer);

        View btnClose = sheetView.findViewById(R.id.btn_qs_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> {
                HapticHelper.performClick(v);
                dialog.dismiss();
            });
        }

        LinearLayout container = sheetView.findViewById(R.id.layout_qs_items);
        if (container != null) {
            int[] presets = {0, 15, 30, 45, 60, -1};
            String activeBadge = getString(R.string.player_badge_active);
            for (int preset : presets) {
                String label;
                if (preset == 0) label = getString(R.string.player_sleep_off);
                else if (preset == -1) label = getString(R.string.player_sleep_end_of_ep);
                else label = getString(R.string.player_sleep_minutes, preset);

                boolean isActive = (preset == sleepTimerPresetMinutes)
                        && (preset == 0 || (preset == -1 && sleepTimerEndOfEpisode) || sleepTimerEndElapsedMs > 0L);
                String val = isActive
                        ? (preset > 0 ? formatSleepRemaining(Math.max(0L, sleepTimerEndElapsedMs - android.os.SystemClock.elapsedRealtime())) : activeBadge)
                        : "";
                addQuickSettingRow(container, dialog, R.drawable.ic_speed, label, val, () -> applySleepTimer(preset));
            }
        }

        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawableResource(android.R.color.transparent);
            win.setDimAmount(0.48f);
            WindowManager.LayoutParams lp = win.getAttributes();
            if (isLandscape) {
                lp.gravity = android.view.Gravity.END;
                lp.width = (int) dpToPx(340);
                lp.height = WindowManager.LayoutParams.MATCH_PARENT;
            } else {
                lp.gravity = android.view.Gravity.BOTTOM;
                int screenW = getResources().getDisplayMetrics().widthPixels;
                lp.width = Math.min(screenW, (int) dpToPx(520));
                lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            }
            win.setAttributes(lp);
        }

        dialog.show();
        if (isTv && container != null && container.getChildCount() > 0) {
            View first = container.getChildAt(0);
            if (first != null) first.post(first::requestFocus);
        }
    }

    private void applySleepTimer(int presetMinutes) {
        sleepTimerHandler.removeCallbacks(sleepTimerTickRunnable);
        sleepTimerEndElapsedMs = 0L;
        sleepTimerEndOfEpisode = false;
        sleepTimerPresetMinutes = presetMinutes;

        if (presetMinutes == 0) {
            Toast.makeText(this, R.string.player_toast_sleep_off, Toast.LENGTH_SHORT).show();
            return;
        }
        if (presetMinutes == -1) {
            sleepTimerEndOfEpisode = true;
            Toast.makeText(this, getString(R.string.player_toast_sleep_set,
                    getString(R.string.player_sleep_end_of_ep)), Toast.LENGTH_SHORT).show();
            return;
        }
        sleepTimerEndElapsedMs = android.os.SystemClock.elapsedRealtime() + presetMinutes * 60_000L;
        sleepTimerHandler.post(sleepTimerTickRunnable);
        Toast.makeText(this, getString(R.string.player_toast_sleep_set,
                getString(R.string.player_sleep_minutes, presetMinutes)), Toast.LENGTH_SHORT).show();
    }

    private String getSleepTimerStatusLabel() {
        if (sleepTimerEndOfEpisode) {
            return getString(R.string.player_sleep_end_of_ep);
        }
        if (sleepTimerEndElapsedMs > 0L) {
            long rem = Math.max(0L, sleepTimerEndElapsedMs - android.os.SystemClock.elapsedRealtime());
            return formatSleepRemaining(rem);
        }
        return getString(R.string.player_sleep_off);
    }

    private String formatSleepRemaining(long remainingMs) {
        long totalSec = (remainingMs + 999L) / 1000L;
        long mins = totalSec / 60L;
        long secs = totalSec % 60L;
        return String.format(Locale.US, "%02d:%02d", mins, secs);
    }

    private void showSafetyUnlockPill() {
        if (layoutSafetyUnlock == null) return;
        mainHandler.removeCallbacks(hideSafetyUnlockRunnable);
        layoutSafetyUnlock.setVisibility(View.VISIBLE);
        layoutSafetyUnlock.setAlpha(1.0f);
        mainHandler.postDelayed(hideSafetyUnlockRunnable, 3500);
    }

    private void hideSafetyUnlockPill() {
        if (layoutSafetyUnlock == null || layoutSafetyUnlock.getVisibility() != View.VISIBLE) return;
        layoutSafetyUnlock.animate()
                .alpha(0f)
                .setDuration(250)
                .withEndAction(() -> {
                    if (layoutSafetyUnlock != null) layoutSafetyUnlock.setVisibility(View.GONE);
                })
                .start();
    }

    private void lockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode()) {
            return;
        }
        if (!isLandscapeLayoutActive()) {
            Toast.makeText(this, R.string.player_toast_lock_fullscreen_only, Toast.LENGTH_SHORT).show();
            return;
        }
        isScreenLocked = true;
        if (btnScreenLock != null) {
            btnScreenLock.setImageResource(R.drawable.ic_lock);
            btnScreenLock.setVisibility(View.GONE);
        }
        if (playerView != null) {
            playerView.hideController();
            playerView.setUseController(false);
        }
        hideTopBar(false);
        if (btnSkipOpEd != null) btnSkipOpEd.setVisibility(View.GONE);
        showSafetyUnlockPill();
        HapticHelper.performClick(layoutSafetyUnlock != null ? layoutSafetyUnlock : playerView);
        Toast.makeText(this, R.string.player_toast_screen_locked, Toast.LENGTH_SHORT).show();
    }

    private void unlockScreen(boolean showFeedback) {
        if (!isScreenLocked) return;
        isScreenLocked = false;
        mainHandler.removeCallbacks(hideSafetyUnlockRunnable);
        if (layoutSafetyUnlock != null) {
            layoutSafetyUnlock.setVisibility(View.GONE);
        }
        if (btnScreenLock != null) {
            btnScreenLock.setImageResource(R.drawable.ic_lock_open);
            boolean isLandscape = isLandscapeLayoutActive();
            boolean isInPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode();
            btnScreenLock.setVisibility(isLandscape && !isInPip ? View.VISIBLE : View.GONE);
        }
        if (playerView != null) {
            playerView.setUseController(true);
            playerView.showController();
        }
        if (isLandscapeLayoutActive()) {
            showTopBar(false, true);
        }
        if (showFeedback) {
            HapticHelper.performClick(layoutSafetyUnlock != null ? layoutSafetyUnlock : playerView);
            Toast.makeText(this, R.string.player_toast_screen_unlocked, Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleScreenLock() {
        if (isScreenLocked) {
            unlockScreen(true);
        } else {
            lockScreen();
        }
    }

    private void setupBackHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isScreenLocked) {
                    showSafetyUnlockPill();
                    Toast.makeText(PlayerActivity.this, R.string.player_toast_lock_hint, Toast.LENGTH_SHORT).show();
                    return;
                }
                if (PlayerKeys.handleBack(PlayerActivity.this)) {
                    return;
                }
                if (isLandscapeLayoutActive() && !startedInLandscape) {
                    setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
                    return;
                }
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
                setEnabled(true);
            }
        });
    }

    public boolean isControllerVisible() {
        if (playerView == null) return false;
        return playerView.isControllerFullyVisible()
                || (layoutTopBar != null && layoutTopBar.getVisibility() == View.VISIBLE);
    }

    public void showTvController(boolean requestPrimaryFocus) {
        if (playerView == null) return;
        playerView.showController();
        showTopBar(false, true);
        if (requestPrimaryFocus && btnExoPlayPause != null) {
            btnExoPlayPause.post(btnExoPlayPause::requestFocus);
        }
    }

    public void hideTvController() {
        if (playerView != null) {
            playerView.hideController();
        }
        hideTopBar(false);
        if (PlayerKeys.isTv() && playerView != null) {
            View cur = getCurrentFocus();
            if (cur == null || cur == btnPlayerBack || cur == btnSkipOpEd) {
                playerView.requestFocus();
            }
        }
    }

    private void hideSkipButtonSafely() {
        if (btnSkipOpEd == null) return;
        boolean hadFocus = btnSkipOpEd.hasFocus();
        btnSkipOpEd.setVisibility(View.GONE);
        if (hadFocus && PlayerKeys.isTv()) {
            if (isControllerVisible() && btnExoPlayPause != null) {
                btnExoPlayPause.requestFocus();
            } else if (playerView != null) {
                playerView.requestFocus();
            }
        }
    }

    public boolean performSkipIfVisible() {
        if (btnSkipOpEd != null && btnSkipOpEd.getVisibility() == View.VISIBLE) {
            btnSkipOpEd.performClick();
            return true;
        }
        return false;
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateOrientationLayout(newConfig.orientation);
        if (rvPortraitEpisodes != null && rvPortraitEpisodes.getLayoutManager() instanceof GridLayoutManager) {
            int span = calculatePortraitEpisodeSpan(
                    getResources().getDisplayMetrics().widthPixels,
                    getResources().getDisplayMetrics().density
            );
            ((GridLayoutManager) rvPortraitEpisodes.getLayoutManager()).setSpanCount(span);
            if (episodeAdapter != null) {
                episodeAdapter.notifyDataSetChanged();
            }
        }
        View root = findViewById(R.id.layout_player_root);
        if (root != null) {
            root.requestApplyInsets();
        }
    }

    private void updateOrientationLayout(int orientation) {
        if (orientation != Configuration.ORIENTATION_UNDEFINED) {
            lastAppliedOrientation = orientation;
        }
        if (activeQsDialog != null && activeQsDialog.isShowing()) {
            activeQsDialog.dismiss();
        }
        boolean useLandscapeLayout = isLandscapeLayoutActive();
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            if (useLandscapeLayout) {
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            } else {
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
            }
            getWindow().setAttributes(lp);
        }

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        if (useLandscapeLayout) {
            layoutPortraitBottom.setVisibility(View.GONE);
            if (viewPlayerSeamDivider != null) viewPlayerSeamDivider.setVisibility(View.GONE);
            boolean isInPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode();
            if (!isScreenLocked && !isInPip) {
                if (playerView != null) playerView.showController();
                showTopBar(false, true);
            } else {
                hideTopBar(false);
            }
            btnPortraitFullscreen.setText(R.string.player_minimize);

            flPlayerWrapper.setPadding(0, 0, 0, 0);
            flPlayerWrapper.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            ));

            if (controller != null) {
                controller.hide(WindowInsetsCompat.Type.systemBars());
                controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            if (isScreenLocked) {
                unlockScreen(false); // Otomatis buka kunci bila diputar ke Portrait!
            }
            if (layoutSafetyUnlock != null) {
                layoutSafetyUnlock.setVisibility(View.GONE);
            }
            if (viewPlayerSeamDivider != null) viewPlayerSeamDivider.setVisibility(View.VISIBLE);
            layoutPortraitBottom.setVisibility(View.VISIBLE);
            hideTopBar(false);
            btnPortraitFullscreen.setText(R.string.player_fullscreen);

            View root = findViewById(R.id.layout_player_root);
            int playerHeight = calculatePortraitPlayerHeight(root);

            flPlayerWrapper.setPadding(0, portraitTopInset, 0, 0);
            flPlayerWrapper.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    playerHeight + portraitTopInset
            ));
            ViewCompat.requestApplyInsets(root != null ? root : flPlayerWrapper);

            getWindow().setStatusBarColor(Color.BLACK);
            if (controller != null) {
                controller.show(WindowInsetsCompat.Type.systemBars());
                controller.setAppearanceLightStatusBars(false);
                controller.setAppearanceLightNavigationBars(false);
            }
            boolean isInPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode();
            if (!isInPip && !isScreenLocked && playerView != null) {
                playerView.showController();
            }
        }
        applyEffectiveResizeMode();
        applySubtitleStyle();
        if (playerView != null) {
            playerView.post(() -> updateControllerResponsiveLayout(useLandscapeLayout, isControllerVisible));
        }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && isPipSupported() && player != null && player.isPlaying()) {
            enterPipMode();
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        if (isInPictureInPictureMode) {
            if (isScreenLocked) {
                unlockScreen(false); // MUTLAK BEBAS KUNCI DI PIP
            }
            if (layoutSafetyUnlock != null) {
                layoutSafetyUnlock.setVisibility(View.GONE);
            }
            if (playerView != null) {
                playerView.hideController();
                playerView.setUseController(false);
            }
            hideTopBar(false);
            if (layoutPortraitBottom != null) layoutPortraitBottom.setVisibility(View.GONE);
            if (btnScreenLock != null) btnScreenLock.setVisibility(View.GONE);
            if (hudOsd != null) hudOsd.setVisibility(View.GONE);
            if (hudHoldSpeed != null) hudHoldSpeed.setVisibility(View.GONE);
            if (tvSubtitles != null) {
                tvSubtitles.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
            }
        } else {
            isScreenLocked = false;
            if (playerView != null) {
                playerView.setUseController(true);
            }
            applySubtitleStyle();

            int orientation = (newConfig != null && newConfig.orientation != Configuration.ORIENTATION_UNDEFINED)
                    ? newConfig.orientation
                    : getResources().getConfiguration().orientation;
            updateOrientationLayout(orientation);
            View root = findViewById(R.id.layout_player_root);
            if (root != null) {
                root.requestApplyInsets();
            }
            updatePipParams();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        backgroundStopHandler.removeCallbacks(backgroundStopRunnable);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode()) {
            return;
        }
        isActivityRunning = true;
        if (player == null && anime != null && currentIndex >= 0 && currentIndex < episodeList.size()) {
            long resumeMs = Math.max(0L, PlaybackDataHolder.getPositionMs());
            setupPlayer();
            playEpisodeWithServer(currentIndex, preferredServer, resumeMs);
        }
        updateOrientationLayout(getResources().getConfiguration().orientation);
        View root = findViewById(R.id.layout_player_root);
        if (root != null) {
            root.requestApplyInsets();
        }
        updateTopClock();
        if (!timeTickReceiverRegistered) {
            if (timeTickReceiver == null) {
                timeTickReceiver = new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context context, Intent intent) {
                        updateTopClock();
                    }
                };
            }
            try {
                registerReceiver(timeTickReceiver, new IntentFilter(Intent.ACTION_TIME_TICK));
                timeTickReceiverRegistered = true;
            } catch (Throwable ignored) {}
        }
        id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this).addListener(portraitDownloadListener);
        refreshPortraitDownloads();
        if (episodeAdapter != null && anime != null && anime.slug != null) {
            episodeAdapter.setProgressMap(MenatapDatabase.getInstance(this).getEpisodeProgressMap(anime.slug));
        }
        subtitleHandler.removeCallbacks(subtitleSyncRunnable);
        subtitleHandler.post(subtitleSyncRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode()) {
            return;
        }
        isActivityRunning = false;
        if (timeTickReceiverRegistered && timeTickReceiver != null) {
            try {
                unregisterReceiver(timeTickReceiver);
            } catch (IllegalArgumentException ignored) {}
            timeTickReceiverRegistered = false;
        }
        id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this).removeListener(portraitDownloadListener);
        subtitleHandler.removeCallbacks(subtitleSyncRunnable);
        if (player != null) {
            player.pause();
        }
        updateKeepScreenOn(false);
        stopProgressTracker();
        saveCurrentPlayback(true);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null) {
            player.pause();
        }
        updateKeepScreenOn(false);
        stopProgressTracker();
        saveCurrentPlayback(true);

        // Fase 2.1(b): Pause di background lebih dari 3 menit → hentikan service & release player
        // (menghemat memori/wake lock; sesi media dihentikan, data progres sudah disimpan).
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N || !isInPictureInPictureMode()) {
            backgroundStopHandler.postDelayed(backgroundStopRunnable, 3 * 60 * 1000L);
        }
    }

    private final Handler backgroundStopHandler = new Handler(Looper.getMainLooper());

    private final Runnable backgroundStopRunnable = new Runnable() {
        @Override
        public void run() {
            if (isActivityRunning) return; // user sudah kembali ke foreground
            if (player == null || mediaSession == null) return;
            if (player.isPlaying()) return; // tetap hidup jika ternyata masih memutar
            try {
                PlaybackService.setActiveSession(null);
                mediaSession.release();
            } catch (Throwable ignored) {}
            mediaSession = null;
            try {
                stopService(new Intent(PlayerActivity.this, PlaybackService.class));
            } catch (Throwable ignored) {}
            if (playerView != null) {
                playerView.setPlayer(null);
            }
            try {
                player.release();
            } catch (Throwable ignored) {}
            player = null;
            forwardingPlayer = null;
        }
    };

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (anime != null) {
            outState.putString("saved_slug", anime.slug);
            outState.putInt("saved_anilist_id", anime.anilistId);
            outState.putString("saved_title", anime.title);
        }
        outState.putInt("saved_index", currentIndex);
        outState.putBoolean("saved_started_in_landscape", startedInLandscape);
        if (player != null) {
            long pos = player.getCurrentPosition();
            outState.putLong("saved_position", pos);
            PlaybackDataHolder.setPositionMs(pos);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        int newOrient = getResources().getConfiguration().orientation;
        lastAppliedOrientation = newOrient;
        startedInLandscape = intent != null && intent.getBooleanExtra("startedInLandscape", false);
        updateOrientationLayout(newOrient);
        if (PlaybackDataHolder.hasData()) {
            anime = PlaybackDataHolder.getAnime();
            isSortAscending = true;
            episodeList.clear();
            episodeList.addAll(PlaybackDataHolder.getEpisodes());
            bindPortraitAnimeInfo();
            if (episodeAdapter != null) {
                episodeAdapter.setData(episodeList);
                if (anime != null && anime.slug != null) {
                    episodeAdapter.setProgressMap(MenatapDatabase.getInstance(this).getEpisodeProgressMap(anime.slug));
                }
            }
            refreshPortraitDownloads();
            if (tvPortraitEpCount != null) {
                tvPortraitEpCount.setText(getString(R.string.player_episodes_title) + " (" + episodeList.size() + ")");
            }
            int newIndex = intent != null ? intent.getIntExtra("selectedIndex", PlaybackDataHolder.getIndex()) : PlaybackDataHolder.getIndex();
            if (newIndex >= 0 && newIndex < episodeList.size()) {
                currentIndex = newIndex;
                playEpisode(currentIndex);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        backgroundStopHandler.removeCallbacks(backgroundStopRunnable);
        backgroundStopHandler.removeCallbacksAndMessages(null);
        autoHideHandler.removeCallbacksAndMessages(null);
        gestureHandler.removeCallbacksAndMessages(null);
        subtitleHandler.removeCallbacksAndMessages(null);
        mainHandler.removeCallbacksAndMessages(null);
        sleepTimerHandler.removeCallbacksAndMessages(null);
        tvSleepTimerRowValue = null;
        progressHandler.removeCallbacksAndMessages(null);
        if (pipReceiverRegistered && pipReceiver != null) {
            try {
                unregisterReceiver(pipReceiver);
            } catch (IllegalArgumentException ignored) {}
            pipReceiverRegistered = false;
            pipReceiver = null;
        }
        if (timeTickReceiverRegistered && timeTickReceiver != null) {
            try {
                unregisterReceiver(timeTickReceiver);
            } catch (IllegalArgumentException ignored) {}
            timeTickReceiverRegistered = false;
            timeTickReceiver = null;
        }
        isActivityRunning = false;
        id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this).removeListener(portraitDownloadListener);
        subtitleHandler.removeCallbacks(subtitleSyncRunnable);
        stopProgressTracker();
        if (player != null) {
            saveCurrentPlayback(true);
        }
        if (mediaSession != null) {
            PlaybackService.setActiveSession(null);
            try {
                mediaSession.release();
            } catch (Throwable ignored) {}
            mediaSession = null;
        }
        if (audioSyncEngine != null) {
            audioSyncEngine.shutdown();
            audioSyncEngine = null;
        }
        if (player != null) {
            player.release();
            player = null;
            forwardingPlayer = null;
        }
    }

    @Override
    public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (PlayerKeys.isTv() && event.getAction() == android.view.KeyEvent.ACTION_DOWN && isControllerVisible()) {
            View cur = getCurrentFocus();
            if (cur == btnPlayerBack || cur == btnSkipOpEd) {
                if (playerView != null) playerView.showController();
            }
        }
        if (id.shisen.app.ui.player.PlayerKeys.handle(this, event)) {
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    public void togglePlayPause() {
        if (player == null) return;
        if (player.isPlaying()) {
            player.pause();
        } else {
            if (player.getPlaybackState() == Player.STATE_IDLE) {
                player.prepare();
            }
            player.play();
        }
    }

    public void handleTvSeek(long deltaMs) {
        seekRelative(deltaMs);
        if (deltaMs < 0 && tvRippleLeft != null) {
            showRippleFeedback(tvRippleLeft);
        } else if (deltaMs > 0 && tvRippleRight != null) {
            showRippleFeedback(tvRippleRight);
        }
    }

    public void openSubtitleMenu() {
        showSubtitleSelectorDialog();
    }

    public void trackDialog(Dialog dialog) {
        this.currentShowingDialog = dialog;
    }

    public boolean isAnyDialogShowing() {
        if (currentShowingDialog != null) {
            if (currentShowingDialog.isShowing()) {
                return true;
            } else {
                currentShowingDialog = null;
            }
        }
        return false;
    }

    @Override
    public void finish() {
        super.finish();
        id.shisen.app.util.MotionHelper.applyPlayerExit(this);
    }

    public void dismissCurrentDialog() {
        if (currentShowingDialog != null && currentShowingDialog.isShowing()) {
            try {
                currentShowingDialog.dismiss();
            } catch (Throwable ignored) {}
        }
        currentShowingDialog = null;
    }
}
