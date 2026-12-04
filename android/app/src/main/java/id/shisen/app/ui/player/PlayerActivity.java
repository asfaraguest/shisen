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
import androidx.media3.common.ForwardingPlayer;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.upstream.DefaultAllocator;
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter;
import androidx.media3.session.MediaSession;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.DefaultTimeBar;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.TimeBar;
import androidx.recyclerview.widget.GridLayoutManager;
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
import id.shisen.app.data.subtitle.OpenSubtitlesClient;
import id.shisen.app.data.subtitle.SubtitleCue;
import id.shisen.app.data.subtitle.SubtitleManager;
import id.shisen.app.data.subtitle.SubtitleMergeEngine;
import id.shisen.app.data.subtitle.SubtitleParser;
import id.shisen.app.ui.adapter.EpisodeAdapter;
import id.shisen.app.ui.dialog.SettingsDialog;
import id.shisen.app.util.AppSettings;
import id.shisen.app.util.HapticHelper;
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
    private Button btnAspect;
    private Button btnQuality;
    private Button btnSpeed;
    private Button btnSubSelector;

    // Portrait Mode Bottom Panel
    private LinearLayout layoutPortraitBottom;
    private ImageButton btnPortraitBack;
    private TextView tvPortraitAnimeTitle;
    private TextView tvPortraitCurrentEp;
    private Button btnPortraitSub;
    private Button btnPortraitQuality;
    private Button btnPortraitSpeed;
    private Button btnPortraitPip;
    private Button btnPortraitFullscreen;
    private TextView tvPortraitEpCount;
    private Button btnPortraitSort;
    private RecyclerView rvPortraitEpisodes;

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

    private float currentSpeed = 1.0f;
    private boolean isScreenLocked = false;
    private int currentResizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT;
    private String preferredServer = "hianime";
    private boolean isActivityRunning = false;
    private boolean startedInLandscape = false;

    private StreamSource currentStreamSource = null;
    private String lastAppliedQualityKey = "";
    private AudioManager audioManager;
    private float currentVolumeFraction = 0.5f;

    // Multi-source Subtitle Manager
    private SubtitleManager subtitleManager;
    private Dialog currentShowingDialog;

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
                            if (!text.equals(tvSubtitles.getText().toString())) {
                                tvSubtitles.setText(text);
                            }
                            if (tvSubtitles.getVisibility() != View.VISIBLE) {
                                tvSubtitles.setVisibility(View.VISIBLE);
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        isActivityRunning = true;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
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
        startedInLandscape = getIntent().getBooleanExtra("startedInLandscape", false)
                || getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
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
        updateOrientationLayout(getResources().getConfiguration().orientation);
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
        if (btnScreenLock != null) {
            btnScreenLock.setElevation(25f);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                btnScreenLock.setZ(25f);
            }
        }
        btnPlayerBack = findViewById(R.id.btn_player_back);
        tvPlayerTitle = findViewById(R.id.tv_player_title);
        tvSubStatus = findViewById(R.id.tv_sub_status);
        btnAspect = findViewById(R.id.btn_aspect);
        btnQuality = findViewById(R.id.btn_quality);
        btnSpeed = findViewById(R.id.btn_speed);
        btnSubSelector = findViewById(R.id.btn_sub_selector);

        layoutPortraitBottom = findViewById(R.id.layout_portrait_bottom);
        btnPortraitBack = findViewById(R.id.btn_portrait_back);
        tvPortraitAnimeTitle = findViewById(R.id.tv_portrait_anime_title);
        tvPortraitCurrentEp = findViewById(R.id.tv_portrait_current_ep);
        btnPortraitSub = findViewById(R.id.btn_portrait_sub);
        btnPortraitQuality = findViewById(R.id.btn_portrait_quality);
        btnPortraitSpeed = findViewById(R.id.btn_portrait_speed);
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
        applyPlayerTheme();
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
        View playerRoot = findViewById(R.id.layout_player_root);
        if (sao && playerRoot != null) {
            playerRoot.setBackground(AnimeThemeManager.createSaoCanvasDrawable(this));
        }
        if (layoutPortraitBottom != null) {
            if (sao) {
                layoutPortraitBottom.setBackground(AnimeThemeManager.createSaoCanvasDrawable(this));
            } else {
                layoutPortraitBottom.setBackgroundColor(voidColor);
            }
            if (layoutPortraitBottom.getChildCount() > 0) {
                View header = layoutPortraitBottom.getChildAt(0);
                if (sao) {
                    // Transisi gradasi mulus antara header player portrait dan kanvas honeycomb
                    AnimeThemeManager.applyBackgroundPreservingPadding(
                            header,
                            new android.graphics.drawable.GradientDrawable(
                                    android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                                    new int[]{surface, 0x00111317}));
                } else {
                    header.setBackgroundColor(surface);
                }
            }
        }
        if (tvPortraitCurrentEp != null) tvPortraitCurrentEp.setTextColor(accent);
        if (tvPortraitEpCount != null) tvPortraitEpCount.setTextColor(accent);
        if (btnPortraitBack != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(
                    btnPortraitBack, AnimeThemeManager.createFrostedIconButtonDrawable(this));
        }

        Button[] portraitPills = {btnPortraitSub, btnPortraitQuality, btnPortraitSpeed, btnPortraitPip};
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
                } else {
                    mb.setBackgroundTintList(elevatedTint);
                    mb.setStrokeColor(borderTint);
                }
            }
        }
        if (btnPortraitPip instanceof com.google.android.material.button.MaterialButton) {
            ((com.google.android.material.button.MaterialButton) btnPortraitPip).setIconTint(accentTint);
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
            } else {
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
                        mb, AnimeThemeManager.createFrostedGlassButtonDrawable(this, false, true));
            } else {
                mb.setBackgroundTintList(ColorStateList.valueOf(ColorUtils.blendARGB(voidColor, accent, 0.14f)));
                mb.setStrokeColor(accentTint);
            }
            mb.setTextColor(accent);
        }

        float hudRadius = sao ? 0f : 20f;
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
                            1f, sao ? 0f : 16f));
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
                        mb, AnimeThemeManager.createFrostedGlassButtonDrawable(this, false, true));
            } else {
                mb.setBackgroundTintList(ColorStateList.valueOf(AnimeThemeManager.withAlpha(voidColor, 0xD9)));
                mb.setStrokeColor(accentTint);
            }
            mb.setIconTint(accentTint);
            mb.setTextColor(accent);
        }

        if (btnScreenLock != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(btnScreenLock, AnimeThemeManager.createBadgeFrostDrawable(this));
        }
        if (btnPlayerBack != null) {
            AnimeThemeManager.applyBackgroundPreservingPadding(btnPlayerBack, AnimeThemeManager.createExoButtonDrawable(this, false));
        }
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.layout_player_root);
        if (root == null) return;
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int orientation = getResources().getConfiguration().orientation;
            if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
                int padH = PlayerKeys.isTv() ? (int) dpToPx(32) : (int) dpToPx(16);
                int padTop = PlayerKeys.isTv() ? (int) dpToPx(24) : (int) dpToPx(14);
                int padBottom = (int) dpToPx(20);
                if (layoutTopBar != null) {
                    layoutTopBar.setPadding(padH + insets.left, padTop + insets.top, padH + insets.right, padBottom);
                }
                if (btnSkipOpEd != null && PlayerKeys.isTv()) {
                    ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) btnSkipOpEd.getLayoutParams();
                    if (lp != null) {
                        lp.bottomMargin = (int) dpToPx(48);
                        lp.rightMargin = (int) dpToPx(36);
                        btnSkipOpEd.setLayoutParams(lp);
                    }
                }
            } else {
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
            int orient = getResources().getConfiguration().orientation;
            if (!PlayerKeys.isTv() && orient == Configuration.ORIENTATION_LANDSCAPE && !startedInLandscape) {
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

        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(mediaSourceFactory)
                .setLoadControl(loadControl)
                .setBandwidthMeter(bandwidthMeter)
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .build();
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

        // Reparent tvSubtitles ke playerView.getOverlayFrameLayout() agar berada di panggung overlay resmi Media3 di atas SurfaceView
        FrameLayout overlayFrame = playerView.getOverlayFrameLayout();
        if (overlayFrame != null && tvSubtitles != null) {
            ViewGroup oldParent = (ViewGroup) tvSubtitles.getParent();
            if (oldParent != null && oldParent != overlayFrame) {
                oldParent.removeView(tvSubtitles);
                FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
                );
                int marginH = (int) dpToPx(24);
                flp.leftMargin = marginH;
                flp.rightMargin = marginH;
                int marginB = (int) dpToPx(22);
                flp.bottomMargin = marginB;
                overlayFrame.addView(tvSubtitles, flp);
            }
            tvSubtitles.setElevation(25f);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                tvSubtitles.setZ(25f);
            }
        }

        bindExoControlButtons();

        player.addListener(new Player.Listener() {
            @Override
            public void onVideoSizeChanged(@NonNull androidx.media3.common.VideoSize videoSize) {
                if (player != null) {
                    player.setVideoScalingMode(C.VIDEO_SCALING_MODE_SCALE_TO_FIT);
                }
                if (playerView != null) {
                    playerView.setResizeMode(currentResizeMode);
                    playerView.post(playerView::requestLayout);
                }
            }

            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_BUFFERING) {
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
                    if (getNextEpisodeIndex() != -1) {
                        playNextEpisode();
                    } else if (PlayerKeys.isTv()) {
                        showTvController(true);
                    }
                }
            }

            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                if (isPlaying) {
                    startProgressTracker();
                } else {
                    stopProgressTracker();
                    saveCurrentPlayback();
                }
            }

            @Override
            public void onTracksChanged(@NonNull androidx.media3.common.Tracks tracks) {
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

                boolean isConnectionOrSslError = error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
                        || error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                        || (!PlayerKeys.isTv() && error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS)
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

                    // Failover otomatis antar tier provider jika stream saat ini terblokir/gagal
                    if (streamRetryAttempts >= 2 && serverFailoverCount < 2
                            && currentIndex >= 0 && currentIndex < episodeList.size()) {
                        serverFailoverCount++;
                        streamRetryAttempts = 0;
                        String fallbackServer = "anichan";
                        if ("anichan".equalsIgnoreCase(preferredServer)) {
                            fallbackServer = "otakudesu";
                        } else if ("otakudesu".equalsIgnoreCase(preferredServer)) {
                            fallbackServer = "hianimes_se";
                        }
                        Toast.makeText(PlayerActivity.this, "Koneksi terganggu, beralih ke server alternatif...", Toast.LENGTH_SHORT).show();
                        playEpisodeWithServer(currentIndex, fallbackServer, currentPos > 0 ? currentPos : -1);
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
            boolean isLandscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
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
        showTopBar(animate, getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE);
    }

    private void showTopBar(boolean animate, boolean isLandscape) {
        if (layoutTopBar == null) return;
        if (!isLandscape || isScreenLocked) {
            layoutTopBar.setVisibility(View.GONE);
            if (btnScreenLock != null) btnScreenLock.setVisibility(View.GONE);
            return;
        }

        boolean isInPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode();
        if (isInPip) {
            layoutTopBar.setVisibility(View.GONE);
            if (btnScreenLock != null) btnScreenLock.setVisibility(View.GONE);
            return;
        }

        layoutTopBar.setVisibility(View.VISIBLE);
        layoutTopBar.setAlpha(1.0f);
        layoutTopBar.bringToFront();

        if (btnScreenLock != null) {
            if (PlayerKeys.isTv()) {
                btnScreenLock.setVisibility(View.GONE);
            } else {
                btnScreenLock.setVisibility(View.VISIBLE);
                btnScreenLock.setAlpha(1.0f);
                btnScreenLock.bringToFront();
            }
        }
    }

    private void hideTopBar(boolean animate) {
        if (layoutTopBar == null) return;
        layoutTopBar.setVisibility(View.GONE);
        layoutTopBar.setAlpha(1.0f);
        if (btnScreenLock != null) {
            btnScreenLock.setVisibility(View.GONE);
            btnScreenLock.setAlpha(1.0f);
        }
    }

    private void bindExoControlButtons() {
        playerView.post(() -> {
            View controlsBg = playerView.findViewById(androidx.media3.ui.R.id.exo_controls_background);
            if (controlsBg != null) {
                controlsBg.setBackgroundColor(Color.TRANSPARENT);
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
            }

            // 2. Rewind (-5s)
            btnExoRew = playerView.findViewById(androidx.media3.ui.R.id.exo_rew);
            if (btnExoRew == null) {
                btnExoRew = playerView.findViewById(androidx.media3.ui.R.id.exo_rew_with_amount);
            }
            if (btnExoRew != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnExoRew, AnimeThemeManager.createExoButtonDrawable(this, false));
                btnExoRew.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    seekRelative(-5000);
                    showRippleFeedback(tvRippleLeft);
                });
            }

            // 3. Fast Forward (+5s)
            btnExoFfwd = playerView.findViewById(androidx.media3.ui.R.id.exo_ffwd);
            if (btnExoFfwd == null) {
                btnExoFfwd = playerView.findViewById(androidx.media3.ui.R.id.exo_ffwd_with_amount);
            }
            if (btnExoFfwd != null) {
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnExoFfwd, AnimeThemeManager.createExoButtonDrawable(this, false));
                btnExoFfwd.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    seekRelative(5000);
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

            // 8. Fullscreen / Aspect Ratio
            btnExoFullscreen = playerView.findViewById(androidx.media3.ui.R.id.exo_fullscreen);
            if (btnExoFullscreen != null) {
                btnExoFullscreen.setVisibility(View.VISIBLE);
                AnimeThemeManager.applyBackgroundPreservingPadding(
                        btnExoFullscreen, AnimeThemeManager.createExoButtonDrawable(this, false));
                btnExoFullscreen.setOnClickListener(v -> {
                    HapticHelper.performClick(v);
                    int orient = getResources().getConfiguration().orientation;
                    if (PlayerKeys.isTv() || orient == Configuration.ORIENTATION_LANDSCAPE || startedInLandscape) {
                        cycleAspectRatio();
                    } else {
                        toggleFullscreen();
                    }
                });
                btnExoFullscreen.setOnLongClickListener(v -> {
                    HapticHelper.performClick(v);
                    if (PlayerKeys.isTv() || startedInLandscape) {
                        cycleAspectRatio();
                    } else {
                        toggleFullscreen();
                    }
                    return true;
                });
            }

            View[] focusableControls = {
                    btnExoPlayPause, btnExoRew, btnExoFfwd, btnExoPrev, btnExoNext,
                    btnExoSub, btnExoPip, btnExoSettings, btnExoFullscreen,
                    btnPlayerBack, btnSkipOpEd
            };
            for (View ctrl : focusableControls) {
                if (ctrl != null) {
                    ctrl.setFocusable(true);
                    id.shisen.app.util.TvFocusHelper.attachFocusScale(ctrl, 1.12f);
                }
            }
            if (btnPlayerBack != null && btnExoPlayPause != null && btnExoPlayPause.getId() != View.NO_ID) {
                btnPlayerBack.setNextFocusDownId(btnExoPlayPause.getId());
            }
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
            int spanCount = calculatePortraitEpisodeSpan(
                    getResources().getDisplayMetrics().widthPixels,
                    getResources().getDisplayMetrics().density
            );
            GridLayoutManager glm = new GridLayoutManager(this, spanCount);
            rvPortraitEpisodes.setLayoutManager(glm);
            rvPortraitEpisodes.setAdapter(episodeAdapter);
        }

        // Mark watched state (batch lookup)
        java.util.Set<Integer> watchedSet = MenatapDatabase.getInstance(this).getWatchedEpisodeNumbers(anime != null ? anime.slug : "");
        for (Episode ep : episodeList) {
            ep.isWatched = watchedSet.contains(ep.number);
        }
        episodeAdapter.setData(episodeList);
        tvPortraitEpCount.setText(getString(R.string.player_episodes_title) + " (" + episodeList.size() + ")");

        episodeAdapter.setListener((episode, position) -> playEpisode(position));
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
                    boolean isLandscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
                    if (isLandscape) {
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
                boolean isLandscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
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
                if (isScreenLocked || playerView == null) return false;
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
        if (index < 0 || index >= episodeList.size()) return;
        currentIndex = index;
        updateNextPrevButtons();
        preferredServer = server != null ? server : "hianime";
        Episode ep = episodeList.get(index);

        String displayTitle = anime.getDisplayTitle();
        tvPortraitAnimeTitle.setText(displayTitle);
        tvPlayerTitle.setText(displayTitle + " · Ep " + ep.number);
        tvPortraitCurrentEp.setText("Episode " + ep.number + " · Menghubungkan (" + preferredServer.toUpperCase() + ")...");
        episodeAdapter.setCurrentPlayingNumber(ep.number);
        rvPortraitEpisodes.smoothScrollToPosition(index);

        if (layoutBuffering != null) layoutBuffering.setVisibility(View.VISIBLE);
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
        if (tvSubtitles != null) {
            tvSubtitles.setText("");
            tvSubtitles.setVisibility(View.GONE);
        }

        final int reqSeq = ++streamLoadSeq;
        if (preferredServer == null && anime != null) {
            MenatapDatabase.DownloadRecord offlineRec = MenatapDatabase.getInstance(this).getDownload(anime.slug, ep.number);
            if (offlineRec != null
                    && offlineRec.status == MenatapDatabase.DownloadRecord.STATUS_COMPLETED
                    && offlineRec.streamUrl != null && !offlineRec.streamUrl.isEmpty()) {
                StreamSource offlineSource = new StreamSource(offlineRec.streamUrl, "Offline", "Offline", offlineRec.isHls);
                offlineSource.headers = id.shisen.app.data.download.EpisodeDownloadManager.parseHeadersJson(offlineRec.headersJson);
                currentStreamSource = offlineSource;
                tvPortraitCurrentEp.setText("Episode " + ep.number + " · Offline");
                tvSubStatus.setText("Offline Cache");
                startExoPlayback(offlineSource, ep, explicitResumeMs);
                loadLocalOfflineSubtitleIfPresent(offlineRec.subtitlePath);
                return;
            }
        }
        StreamResolver.resolveWithServer(anime, ep, preferredServer, new StreamResolver.Callback() {
            @Override
            public void onSuccess(StreamSource source) {
                runOnUiThread(() -> {
                    if (reqSeq != streamLoadSeq || isFinishing() || isDestroyed()) return;
                    currentStreamSource = source;
                    tvPortraitCurrentEp.setText("Episode " + ep.number + " · " + source.server);
                    tvSubStatus.setText("Server: " + source.server + (source.subtitles.isEmpty() ? " (Hardsub)" : " (Multi-Sub)"));

                    // Sinkronkan daftar episode lokal dari PlaybackDataHolder jika sudah diperkaya
                    if (PlaybackDataHolder.hasData()) {
                        List<Episode> enriched = PlaybackDataHolder.getEpisodes();
                        if (enriched != null && enriched.size() == episodeList.size()) {
                            episodeList.clear();
                            episodeList.addAll(enriched);
                            if (!isSortAscending) {
                                Collections.reverse(episodeList);
                            }
                            int newIdx = episodeAdapter.findPositionByNumber(ep.number);
                            if (newIdx != -1) currentIndex = newIdx;
                        }
                    }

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
        return currentStreamSource != null && "archive".equalsIgnoreCase(currentStreamSource.provider);
    }

    private void loadLocalOfflineSubtitleIfPresent(String subtitlePath) {
        if (subtitlePath == null || subtitlePath.isEmpty() || subtitleManager == null) return;
        java.io.File f = new java.io.File(subtitlePath);
        if (!f.exists() || !f.isFile()) return;
        new Thread(() -> {
            try {
                byte[] bytes = java.nio.file.Files.readAllBytes(f.toPath());
                String raw = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
                List<id.shisen.app.data.subtitle.SubtitleCue> cues =
                        id.shisen.app.data.subtitle.SubtitleParser.parse(raw);
                if (!cues.isEmpty()) {
                    runOnUiThread(() -> {
                        if (isActivityRunning && subtitleManager != null) {
                            subtitleManager.setCustomCues(cues, "Offline");
                        }
                    });
                }
            } catch (Throwable ignored) {}
        }).start();
    }

    private void loadDefaultSubtitle(List<SubtitleTrack> subtitles, String title, int episodeNumber) {
        if (!isActivityRunning || subtitleManager == null) return;
        boolean isMovie = isCurrentAnimeMovie();
        boolean isRaw = isCurrentRawProvider();
        subtitleManager.setMovieContext(isMovie);
        subtitleManager.setRawFallbackContext(isRaw);
        String defaultLang = AppSettings.getDefaultSubtitleLang(this);
        if (AppSettings.SUB_LANG_OFF.equals(defaultLang)) {
            subtitleManager.setSubEnabled(false);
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

    private void startExoPlayback(StreamSource source, Episode ep) {
        startExoPlayback(source, ep, -1);
    }

    private void startExoPlayback(StreamSource source, Episode ep, long explicitResumeMs) {
        if (player == null) return;

        Map<String, String> headers = new HashMap<>();
        headers.put("User-Agent", HttpClientProvider.USER_AGENT);
        if (source.headers != null) {
            headers.putAll(source.headers);
        }

        String host = "";
        try {
            Uri u = Uri.parse(source.url);
            host = u.getHost() != null ? u.getHost().toLowerCase(Locale.US) : "";
        } catch (Exception ignored) {}

        String referer = headers.get("Referer");
        if (referer == null || referer.isEmpty()) {
            referer = NetworkConfig.resolveAppropriateReferer(host, source.provider, source.url);
            headers.put("Referer", referer);
        }
        if (!headers.containsKey("Origin") || headers.get("Origin") == null || headers.get("Origin").isEmpty()) {
            String origin = referer.endsWith("/") ? referer.substring(0, referer.length() - 1) : referer;
            headers.put("Origin", origin);
        }

        DefaultBandwidthMeter bandwidthMeter = DefaultBandwidthMeter.getSingletonInstance(this);
        OkHttpClient okClient = HttpClientProvider.getClient();
        OkHttpDataSource.Factory okHttpFactory = new OkHttpDataSource.Factory(okClient)
                .setUserAgent(HttpClientProvider.USER_AGENT)
                .setDefaultRequestProperties(headers)
                .setTransferListener(bandwidthMeter);

        androidx.media3.datasource.DataSource.Factory mediaDataSourceFactory = new androidx.media3.datasource.cache.CacheDataSource.Factory()
                .setCache(id.shisen.app.data.download.EpisodeDownloadManager.getInstance(this).getCache())
                .setUpstreamDataSourceFactory(okHttpFactory)
                .setCacheWriteDataSinkFactory(null);

        DefaultMediaSourceFactory msFactory = new DefaultMediaSourceFactory(mediaDataSourceFactory);
        MediaItem.Builder mediaItemBuilder = new MediaItem.Builder().setUri(Uri.parse(source.url));

        MediaMetadata.Builder metaBuilder = new MediaMetadata.Builder();
        if (ep != null) {
            metaBuilder.setTitle(ep.title != null && !ep.title.isEmpty() ? ep.title : "Episode " + ep.number);
        }
        if (anime != null) {
            metaBuilder.setArtist(anime.title);
            if (anime.poster != null && !anime.poster.isEmpty()) {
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
        player.setMediaSource(msFactory.createMediaSource(mediaItem));
        player.setPlaybackParameters(new PlaybackParameters(currentSpeed));
        player.prepare();

        String savedQuality = getSharedPreferences("menatap_player_prefs", Context.MODE_PRIVATE)
                .getString("pref_quality", "auto");
        if (!PlayerKeys.isTv() && source != null && source.qualityUrls != null && source.qualityUrls.size() >= 2
                && source.quality != null && !source.quality.isEmpty()) {
            setQualityButtonsText(source.quality);
        } else if (savedQuality != null && !"auto".equalsIgnoreCase(savedQuality)) {
            String qUpper = savedQuality.toUpperCase(Locale.US);
            setQualityButtonsText(qUpper.contains("P") ? qUpper : qUpper + "p");
        } else {
            setQualityButtonsText("Auto");
        }
        applyHlsTrackSelection(savedQuality);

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

        // Fetch AniSkip for refinement / community-submitted timestamps
        if (anime.idMal > 0) {
            AniSkipClient.getSkipTimes(anime.idMal, ep.number, 1420, new AniSkipClient.Callback() {
                @Override
                public void onSuccess(AniSkipClient.SkipResult result) {
                    if (result != null && (result.intro != null || result.outro != null)) {
                        currentSkipTimes = result;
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

        boolean autoSkip = getSharedPreferences("menatap_player_prefs", Context.MODE_PRIVATE)
                .getBoolean("pref_auto_skip", false);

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
            final String title = anime.title;
            final String poster = anime.poster;
            final int epNum = ep.number;
            dbExecutor.execute(() -> {
                try {
                    MenatapDatabase.getInstance(getApplicationContext()).saveHistory(slug, title, poster, epNum, pos, dur);
                } catch (Throwable ignored) {}
            });

            if (!ep.isWatched) {
                ep.isWatched = true;
                if (episodeAdapter != null) {
                    episodeAdapter.notifyItemChanged(currentIndex);
                }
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
        int orientation = getResources().getConfiguration().orientation;
        if (orientation == Configuration.ORIENTATION_PORTRAIT) {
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
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
    }

    private void applyTvLegacyTrackSelection(String quality) {
        if (player == null) return;
        if (quality == null || quality.isEmpty()) quality = "auto";

        androidx.media3.common.TrackSelectionParameters.Builder builder =
                player.getTrackSelectionParameters().buildUpon()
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
        player.setVideoScalingMode(C.VIDEO_SCALING_MODE_SCALE_TO_FIT);
        if (playerView != null) {
            playerView.setResizeMode(currentResizeMode);
            playerView.post(playerView::requestLayout);
        }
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
        player.setVideoScalingMode(C.VIDEO_SCALING_MODE_SCALE_TO_FIT);
        if (playerView != null) {
            playerView.setResizeMode(currentResizeMode);
            playerView.post(playerView::requestLayout);
        }
    }

    private void showServerSelectorDialog() {
        CharSequence[] servers = {
                getString(R.string.player_server_hianime_item),
                getString(R.string.player_server_hianimes_se_item),
                getString(R.string.player_server_anichan_item),
                getString(R.string.player_server_otakudesu_item)
        };
        String[] serverKeys = {"hianime", "hianimes_se", "anichan", "otakudesu"};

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
                        playEpisodeWithServer(currentIndex, preferredServer);
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .create();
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
                        playEpisodeWithServer(currentIndex, preferredServer);
                    }
                })
                .setNeutralButton("Ganti Server", (d, w) -> showServerSelectorDialog())
                .setNegativeButton("Kembali", (d, w) -> finish())
                .create();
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
        if (anime.title != null && !anime.title.trim().isEmpty()) {
            return anime.title.trim();
        }
        if (anime.romajiTitle != null && !anime.romajiTitle.trim().isEmpty()) {
            return anime.romajiTitle.trim();
        }
        return "";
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

        // 7. Local Subtitle File Picker
        options.add(getString(R.string.player_sub_option_pick_local));
        actions.add(this::openSubtitleFilePicker);

        // 8. Custom Subtitle URL
        options.add(getString(R.string.player_sub_option_custom_url));
        actions.add(this::showCustomSubtitleUrlDialog);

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

    private void showSubtitleOffsetPicker() {
        final long[] offsets = {-2000L, -1000L, -500L, -250L, 0L, 250L, 500L, 1000L, 2000L};
        final String[] labels = {
                getString(R.string.player_sub_offset_earlier_2s),
                getString(R.string.player_sub_offset_earlier_1s),
                getString(R.string.player_sub_offset_earlier_05s),
                getString(R.string.player_sub_offset_earlier_025s),
                getString(R.string.player_sub_offset_synced),
                getString(R.string.player_sub_offset_later_025s),
                getString(R.string.player_sub_offset_later_05s),
                getString(R.string.player_sub_offset_later_1s),
                getString(R.string.player_sub_offset_later_2s)
        };

        long curOff = subtitleManager.getSubtitleOffsetMs();
        int checked = 4;
        for (int i = 0; i < offsets.length; i++) {
            if (offsets[i] == curOff) {
                checked = i;
                break;
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.player_dialog_sub_offset_title)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    if (which >= 0 && which < offsets.length) {
                        subtitleManager.setSubtitleOffsetMs(offsets[which]);
                        Toast.makeText(this, getString(R.string.player_toast_offset, labels[which]), Toast.LENGTH_SHORT).show();
                    }
                    d.dismiss();
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .create();
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
    }

    private void applySubtitleStyle() {
        if (tvSubtitles == null) return;
        SharedPreferences sp = getSharedPreferences("menatap_player_prefs", Context.MODE_PRIVATE);
        boolean isTv = PlayerKeys.isTv();
        String pos = sp.getString("sub_pos", "low");
        String bg = sp.getString("sub_bg", "subtle");
        String size = sp.getString("sub_size", getDefaultSubtitleSizeKey(isTv));

        // 1. Posisi
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) tvSubtitles.getLayoutParams();
        int marginDp = "high".equals(pos) ? 54 : ("mid".equals(pos) ? 36 : 22);
        int marginPx = (int) (marginDp * getResources().getDisplayMetrics().density);
        lp.bottomMargin = marginPx;
        tvSubtitles.setLayoutParams(lp);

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

        // 3. Ukuran Huruf, Spasi Baris & Lebar Maksimum (10-Foot UI di Android TV hingga 42sp)
        tvSubtitles.setTextSize(TypedValue.COMPLEX_UNIT_SP, resolveSubtitleSizeSp(size, isTv));
        if (isTv) {
            tvSubtitles.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.82f));
            tvSubtitles.setLineSpacing(0f, 1.25f);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                tvSubtitles.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
                tvSubtitles.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            }
        }
    }

    private void showPlayerUnifiedSettingsDialog() {
        String subLabel = subtitleManager.isSubEnabled() ? subtitleManager.getActiveLanguage().toUpperCase() : getString(R.string.player_status_disabled);
        boolean autoSkip = getSharedPreferences("menatap_player_prefs", Context.MODE_PRIVATE)
                .getBoolean("pref_auto_skip", false);

        String serverDisplay = "hianimes_se".equalsIgnoreCase(preferredServer) ? "HIANIMES.SE" : preferredServer.toUpperCase();
        boolean hasMultiEpisode = episodeList.size() > 1;
        String[] menu = PlayerKeys.isTv() ? (hasMultiEpisode ? new String[]{
                getString(R.string.player_settings_item_sub, subLabel),
                getString(R.string.player_settings_item_style),
                getString(R.string.player_settings_item_offset),
                getString(R.string.player_settings_item_quality, btnQuality.getText()),
                getString(R.string.player_settings_item_server, serverDisplay),
                getString(R.string.player_settings_item_autoskip, (autoSkip ? getString(R.string.label_enabled) : getString(R.string.label_disabled))),
                getString(R.string.player_settings_item_speed, btnSpeed.getText()),
                getString(R.string.player_settings_item_aspect, btnAspect.getText()),
                "Pilih Episode (" + (currentIndex + 1) + "/" + episodeList.size() + ")"
        } : new String[]{
                getString(R.string.player_settings_item_sub, subLabel),
                getString(R.string.player_settings_item_style),
                getString(R.string.player_settings_item_offset),
                getString(R.string.player_settings_item_quality, btnQuality.getText()),
                getString(R.string.player_settings_item_server, serverDisplay),
                getString(R.string.player_settings_item_autoskip, (autoSkip ? getString(R.string.label_enabled) : getString(R.string.label_disabled))),
                getString(R.string.player_settings_item_speed, btnSpeed.getText()),
                getString(R.string.player_settings_item_aspect, btnAspect.getText())
        }) : new String[]{
                getString(R.string.player_settings_item_sub, subLabel),
                getString(R.string.player_settings_item_style),
                getString(R.string.player_settings_item_offset),
                getString(R.string.player_settings_item_quality, btnQuality.getText()),
                getString(R.string.player_settings_item_server, serverDisplay),
                getString(R.string.player_settings_item_autoskip, (autoSkip ? getString(R.string.label_enabled) : getString(R.string.label_disabled))),
                getString(R.string.player_settings_item_speed, btnSpeed.getText()),
                getString(R.string.player_settings_item_aspect, btnAspect.getText()),
                getString(R.string.player_settings_item_lock, (isScreenLocked ? getString(R.string.player_status_locked) : getString(R.string.player_status_unlocked))),
                getString(R.string.player_settings_item_pip)
        };

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.player_dialog_main_title)
                .setItems(menu, (d, which) -> {
                    switch (which) {
                        case 0: showSubtitleSelectorDialog(); break;
                        case 1: showSubtitleStyleDialog(); break;
                        case 2: showSubtitleOffsetPicker(); break;
                        case 3: showQualityDialog(); break;
                        case 4: showServerSelectorDialog(); break;
                        case 5:
                            boolean newAuto = !autoSkip;
                            getSharedPreferences("menatap_player_prefs", Context.MODE_PRIVATE)
                                    .edit().putBoolean("pref_auto_skip", newAuto).apply();
                            Toast.makeText(this, getString(R.string.player_toast_auto_skip, (newAuto ? getString(R.string.label_enabled) : getString(R.string.label_disabled))), Toast.LENGTH_SHORT).show();
                            break;
                        case 6: showSpeedDialog(); break;
                        case 7: cycleAspectRatio(); break;
                        case 8:
                            if (PlayerKeys.isTv()) {
                                showTvEpisodeSelectorDialog();
                            } else {
                                toggleScreenLock();
                            }
                            break;
                        case 9: enterPipMode(); break;
                    }
                })
                .setNegativeButton(R.string.dialog_close, null)
                .create();
        SystemUiHelper.setupDialogBounds(dialog, this);
        dialog.show();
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
        if (getResources().getConfiguration().orientation != Configuration.ORIENTATION_LANDSCAPE) {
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
            boolean isLandscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
            boolean isInPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode();
            btnScreenLock.setVisibility(isLandscape && !isInPip ? View.VISIBLE : View.GONE);
        }
        if (playerView != null) {
            playerView.setUseController(true);
            playerView.showController();
        }
        if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) {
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
                if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE && !startedInLandscape) {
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
        boolean useLandscapeLayout = orientation == Configuration.ORIENTATION_LANDSCAPE
                || (startedInLandscape && !PlayerKeys.isTv());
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

        if (useLandscapeLayout) {
            layoutPortraitBottom.setVisibility(View.GONE);
            boolean isInPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode();
            if (!isScreenLocked && !isInPip) {
                if (playerView != null) playerView.showController();
                showTopBar(false, true);
            } else {
                hideTopBar(false);
            }
            btnPortraitFullscreen.setText(R.string.player_minimize);

            flPlayerWrapper.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            ));

            WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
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
            layoutPortraitBottom.setVisibility(View.VISIBLE);
            hideTopBar(false);
            btnPortraitFullscreen.setText(R.string.player_fullscreen);

            int screenWidth = getResources().getDisplayMetrics().widthPixels;
            int playerHeight = (int) (screenWidth * 9f / 16f);
            if (playerHeight <= 0) playerHeight = (int) (220 * getResources().getDisplayMetrics().density);

            flPlayerWrapper.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    playerHeight
            ));

            WindowCompat.setDecorFitsSystemWindows(getWindow(), true);
            getWindow().setStatusBarColor(Color.BLACK);
            if (controller != null) {
                controller.show(WindowInsetsCompat.Type.systemBars());
                controller.setAppearanceLightStatusBars(false);
                controller.setAppearanceLightNavigationBars(false);
            }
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

            int orientation = getResources().getConfiguration().orientation;
            updateOrientationLayout(orientation);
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
        subtitleHandler.removeCallbacks(subtitleSyncRunnable);
        if (player != null) {
            player.pause();
        }
        stopProgressTracker();
        saveCurrentPlayback(true);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null) {
            player.pause();
        }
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
        startedInLandscape = (intent != null && intent.getBooleanExtra("startedInLandscape", false))
                || getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        updateOrientationLayout(getResources().getConfiguration().orientation);
        if (PlaybackDataHolder.hasData()) {
            anime = PlaybackDataHolder.getAnime();
            episodeList.clear();
            episodeList.addAll(PlaybackDataHolder.getEpisodes());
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

    public void dismissCurrentDialog() {
        if (currentShowingDialog != null && currentShowingDialog.isShowing()) {
            try {
                currentShowingDialog.dismiss();
            } catch (Throwable ignored) {}
        }
        currentShowingDialog = null;
    }
}
