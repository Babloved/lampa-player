package com.brouken.player;

import static android.content.pm.PackageManager.FEATURE_EXPANDED_PICTURE_IN_PICTURE;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.Dialog;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.app.RemoteAction;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.UriPermission;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Icon;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.media.audiofx.AudioEffect;
import android.media.audiofx.LoudnessEnhancer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Base64;
import android.util.DisplayMetrics;
import android.util.Rational;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.accessibility.CaptioningManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.content.ContextCompat;
import androidx.documentfile.provider.DocumentFile;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.TrackGroup;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.Tracks;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.audio.AudioCapabilities;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.DefaultAudioSink;
import androidx.media3.exoplayer.ExoPlaybackException;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.RenderersFactory;
import androidx.media3.exoplayer.SeekParameters;
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.extractor.DefaultExtractorsFactory;
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory;
import androidx.media3.extractor.ts.TsExtractor;
import androidx.media3.session.MediaSession;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.CaptionStyleCompat;
import androidx.media3.ui.DefaultTimeBar;
import androidx.media3.ui.PlayerControlView;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.SubtitleView;
import androidx.media3.ui.TimeBar;

import com.brouken.player.dtpv.DoubleTapPlayerView;
import com.brouken.player.dtpv.youtube.YouTubeOverlay;
import com.getkeepsafe.taptargetview.TapTarget;
import com.getkeepsafe.taptargetview.TapTargetView;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

public class PlayerActivity extends Activity {

    private PlayerListener playerListener;
    private BroadcastReceiver mReceiver;
    private AudioManager mAudioManager;
    private MediaSession mediaSession;
    private DefaultTrackSelector trackSelector;
    public static LoudnessEnhancer loudnessEnhancer;

    public CustomPlayerView playerView;
    public static ExoPlayer player;
    private YouTubeOverlay youTubeOverlay;

    private Object mPictureInPictureParamsBuilder;

    public Prefs mPrefs;
    public BrightnessControl mBrightnessControl;
    public static boolean haveMedia;
    private boolean videoLoading;
    public static boolean controllerVisible;
    public static boolean controllerVisibleFully;
    public static Snackbar snackbar;
    private ExoPlaybackException errorToShow;
    public static int boostLevel = 0;
    private boolean isScaling = false;
    private boolean isScaleStarting = false;
    private float scaleFactor = 1.0f;

    private static final int REQUEST_CHOOSER_VIDEO = 1;
    private static final int REQUEST_CHOOSER_SUBTITLE = 2;
    private static final int REQUEST_CHOOSER_SCOPE_DIR = 10;
    private static final int REQUEST_CHOOSER_VIDEO_MEDIASTORE = 20;
    private static final int REQUEST_CHOOSER_SUBTITLE_MEDIASTORE = 21;
    private static final int REQUEST_SETTINGS = 100;
    private static final int REQUEST_SYSTEM_CAPTIONS = 200;
    public static final int CONTROLLER_TIMEOUT = 3500;
    private static final String ACTION_MEDIA_CONTROL = "media_control";
    private static final String EXTRA_CONTROL_TYPE = "control_type";
    private static final int REQUEST_PLAY = 1;
    private static final int REQUEST_PAUSE = 2;
    private static final int CONTROL_TYPE_PLAY = 1;
    private static final int CONTROL_TYPE_PAUSE = 2;

    private CoordinatorLayout coordinatorLayout;
    private TextView titleView;
    private ImageButton buttonOpen;
    private ImageButton buttonAudioTrack;
    private HorizontalScrollView audioTracksRow;
    private LinearLayout audioTracksContainer;
    private HorizontalScrollView modeRow;
    private LinearLayout modeContainer;
    private ImageButton buttonPiP;
    private ImageButton buttonAspectRatio;
    private ImageButton buttonRotation;
    private ImageButton exoSettings;
    private ImageButton exoPlayPause;
    private ProgressBar loadingProgressBar;
    private PlayerControlView controlView;
    private CustomDefaultTimeBar timeBar;
    /** Scratch rect: bounds of the time bar line, in the time bar's own coordinates. */
    private final Rect timelineBarBounds = new Rect();

    private boolean restoreOrientationLock;
    private boolean restorePlayState;
    private boolean restorePlayStateAllowed;
    private boolean play;
    private float subtitlesScale;
    private boolean isScrubbing;
    private boolean scrubbingNoticeable;
    private long scrubbingStart;
    public boolean frameRendered;
    private boolean alive;
    public static boolean focusPlay = false;
    private Uri nextUri;
    private static boolean isTvBox;
    public static boolean locked = false;
    private Thread nextUriThread;
    public Thread frameRateSwitchThread;

    public static boolean restoreControllerTimeout = false;
    public static boolean shortControllerTimeout = false;

    final Rational rationalLimitWide = new Rational(239, 100);
    final Rational rationalLimitTall = new Rational(100, 239);

    static final String API_POSITION = "position";
    static final String API_DURATION = "duration";
    static final String API_RETURN_RESULT = "return_result";
    static final String API_SUBS = "subs";
    static final String API_SUBS_ENABLE = "subs.enable";
    static final String API_SUBS_NAME = "subs.name";
    static final String API_TITLE = "title";
    static final String API_END_BY = "end_by";
    boolean apiAccess;
    boolean apiAccessPartial;
    String apiTitle;
    private final HashMap<String, String> httpHeaders = new HashMap<>();
    // Just+ playlist API (used by Lampa): items, current index, title and result callback.
    private ArrayList<Bundle> playlistItems;
    private int playlistIndex = 0;
    private String playlistTitle;
    private android.app.PendingIntent playlistResultCallback;
    private boolean playlistMode = false;
    private boolean playlistReportSent = false;
    private boolean switchRetryPending = false;
    private boolean delegatedToLampa = false;
    private boolean pausedReportSent = false;
    private boolean formatNoticeShown = false;
    private boolean retriedFromStart = false;
    private boolean pendingInitialPlayFocus = true;
    private int controlZone = -1;
    private boolean lastControllerVisible = false;
    private int audioZoneIndex = 0;
    private int modeZoneIndex = 0;
    /** Remembers the audio track ("озвучка") chosen for a film or series. */
    private TrackMemory trackMemory;
    /** The remembered audio track is applied once per media item, never over a manual choice. */
    private boolean audioMemoryChecked;
    /** A remembered audio track was restored for the current media item. */
    private boolean audioMemoryApplied;
    /** Download continues after the "allow unknown sources" settings screen. */
    private UpdateChecker.UpdateInfo pendingUpdate;
    private boolean updateDialogVisible;
    /** The update check is started once per player instance, after playback has actually begun. */
    private boolean updateCheckStarted;
    private static final long UPDATE_CHECK_DELAY_MS = 5000L;
    private int episodeZoneIndex = 1;
    private int timelineBarHeightDefault = -1;
    private static final long IDLE_HIDE_MS = 5000L;
    private String lampaEpisodeTitle;
    private int lampaSeason = -1;
    private int lampaEpisode = -1;
    private int lampaPositionSec = -1;
    private long pendingStartPositionMs = -1;
    private int lampaReportSize = 1;
    private final HashMap<String, String> lampaReportExtras = new HashMap<>();
    private TextView episodeLabelView;
    private ImageButton episodePrevButton;
    private ImageButton episodeNextButton;
    List<MediaItem.SubtitleConfiguration> apiSubs = new ArrayList<>();
    boolean intentReturnResult;
    boolean playbackFinished;

    DisplayManager displayManager;
    DisplayManager.DisplayListener displayListener;
    SubtitleFinder subtitleFinder;

    Runnable barsHider = () -> {
        if (playerView != null && !controllerVisible) {
            Utils.toggleSystemUi(PlayerActivity.this, playerView, false);
        }
    };

    @RequiresApi(api = Build.VERSION_CODES.O)
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Rotate ASAP, before super/inflating to avoid glitches with activity launch animation
        mPrefs = new Prefs(this);
        trackMemory = new TrackMemory(this);
        Utils.setOrientation(this, mPrefs.orientation);

        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT == 28 && Build.MANUFACTURER.equalsIgnoreCase("xiaomi") &&
                (Build.DEVICE.equalsIgnoreCase("oneday") || Build.DEVICE.equalsIgnoreCase("once"))) {
            setContentView(R.layout.activity_player_textureview);
        } else {
            setContentView(R.layout.activity_player);
        }

        if (Build.VERSION.SDK_INT >= 31) {
            Window window = getWindow();
            if (window != null) {
                window.setDecorFitsSystemWindows(false);
                WindowInsetsController windowInsetsController = window.getInsetsController();
                if (windowInsetsController != null) {
                    // On Android 12 BEHAVIOR_DEFAULT allows system gestures without visible system bars
                    windowInsetsController.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_DEFAULT);
                }
            }
        }

        isTvBox = Utils.isTvBox(this);

        if (isTvBox) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        }

        final Intent launchIntent = getIntent();
        final String action = launchIntent.getAction();
        try {
            android.util.Log.i("JustLampa", "action=" + action + " type=" + launchIntent.getType()
                    + " pkg=" + launchIntent.getPackage() + " flags=0x" + Integer.toHexString(launchIntent.getFlags())
                    + " data=" + launchIntent.getData());
            Bundle dbg = launchIntent.getExtras();
            if (dbg != null) {
                for (String k : dbg.keySet()) {
                    Object v = dbg.get(k);
                    android.util.Log.i("JustLampa", "extra [" + k + "] = " + (v instanceof Object[] ? java.util.Arrays.deepToString((Object[]) v) : String.valueOf(v)));
                }
            }
        } catch (Throwable ignored) { }

        // Debug helper: `adb shell am start ... --ez demo_playlist true` shows the episode row
        // with three synthetic items, so the playlist UI can be checked without Lampa.
        if (launchIntent.getBooleanExtra("demo_playlist", false) && launchIntent.getData() != null) {
            playlistItems = new ArrayList<>();
            for (int demoIndex = 1; demoIndex <= 3; demoIndex++) {
                Bundle demoItem = new Bundle();
                demoItem.putString("uri", launchIntent.getData().toString());
                demoItem.putString("episode_title", "Демо-серия " + demoIndex);
                demoItem.putInt("season", 1);
                demoItem.putInt("episode", demoIndex);
                playlistItems.add(demoItem);
            }
            playlistMode = true;
            playlistIndex = 0;
            if (launchIntent.hasExtra("demo_pos")) {
                pendingStartPositionMs = launchIntent.getIntExtra("demo_pos", 0) * 1000L;
            }
        }
        // Just+ playlist API (Lampa sends the whole season as a playlist bundle).
        Uri playlistStartUri = null;
        final Bundle playlistBundle = launchIntent.getBundleExtra("playlist");
        if (playlistBundle != null) {
            try {
                Parcelable[] items = playlistBundle.getParcelableArray("items");
                if (items != null && items.length > 0) {
                    playlistItems = new ArrayList<>();
                    for (Parcelable p : items) {
                        if (p instanceof Bundle) {
                            playlistItems.add((Bundle) p);
                        }
                    }
                    playlistMode = !playlistItems.isEmpty();
                    playlistTitle = playlistBundle.getString("title");
                    playlistIndex = playlistBundle.getInt("start_index", 0);
                    if (playlistIndex < 0 || playlistIndex >= playlistItems.size()) {
                        playlistIndex = 0;
                    }
                    playlistResultCallback = playlistBundle.getParcelable("result_callback");
                    try {
                        StringBuilder pkeys = new StringBuilder();
                        for (String pk : playlistBundle.keySet()) {
                            if (!"items".equals(pk)) {
                                pkeys.append(pk).append("=").append(playlistBundle.get(pk)).append("; ");
                            }
                        }
                        android.util.Log.i("JustLampa", "playlist keys: " + pkeys);
                    } catch (Throwable ignored) {
                    }
                    lampaReportSize = Math.max(1, playlistItems.size());
                    for (String reportKey : new String[]{"lampa_activity", "lampa_card"}) {
                        String reportValue = playlistBundle.getString(reportKey);
                        if (reportValue != null) {
                            lampaReportExtras.put(reportKey, reportValue);
                        }
                    }
                    String[] playlistHeaders = playlistBundle.getStringArray("headers");
                    if (playlistHeaders != null) {
                        for (int hi = 0; hi + 1 < playlistHeaders.length; hi += 2) {
                            if (playlistHeaders[hi] != null && playlistHeaders[hi + 1] != null) {
                                httpHeaders.put(playlistHeaders[hi], playlistHeaders[hi + 1]);
                            }
                        }
                    }
                    Bundle startItem = playlistItems.get(playlistIndex);
                    lampaEpisodeTitle = startItem.getString("episode_title");
                    lampaSeason = startItem.getInt("season", -1);
                    lampaEpisode = startItem.getInt("episode", -1);
                    lampaPositionSec = startItem.containsKey("position_sec")
                            ? startItem.getInt("position_sec", -1) : -1;
                    if (lampaPositionSec > 30) {
                        // Applied right before the player is prepared: updateMedia() below resets
                        // the stored position, so setting it here would be lost.
                        pendingStartPositionMs = lampaPositionSec * 1000L;
                    }
                    try {
                        StringBuilder keys = new StringBuilder();
                        for (String k : startItem.keySet()) {
                            keys.append(k).append("=").append(startItem.get(k)).append("; ");
                        }
                        android.util.Log.i("JustLampa", "item0: " + keys);
                    } catch (Throwable ignored) {
                    }
                    if (startItem.getString("uri") != null) {
                        playlistStartUri = Uri.parse(startItem.getString("uri"));
                    }
                    android.util.Log.i("JustLampa", "playlist items=" + playlistItems.size()
                            + " start=" + playlistIndex + " title=" + playlistTitle
                            + " callback=" + (playlistResultCallback != null));
                }
            } catch (Throwable t) {
                android.util.Log.w("JustLampa", "playlist parse failed", t);
            }
        }

        // Lampa often hands over a single torrent item for a whole season; rebuild the episode
        // list from the streaming server (file index + ETag name) in that case.
        if ((!playlistMode || playlistItems == null || playlistItems.size() <= 1)
                && launchIntent.getData() != null) {
            maybeScanEpisodes(launchIntent.getData());
        }
        final String type = launchIntent.getType();

        if ("com.brouken.player.action.SHORTCUT_VIDEOS".equals(action)) {
            openFile(Utils.getMoviesFolderUri());
        } else if (Intent.ACTION_SEND.equals(action) && "text/plain".equals(type)) {
            String text = launchIntent.getStringExtra(Intent.EXTRA_TEXT);
            if (text != null) {
                final Uri parsedUri = Uri.parse(text);
                if (parsedUri.isAbsolute()) {
                    mPrefs.updateMedia(this, parsedUri, null);
                    focusPlay = true;
                }
            }
        } else if (launchIntent.getData() != null || playlistStartUri != null) {
            resetApiAccess();
            final Uri uri = playlistStartUri != null ? playlistStartUri : launchIntent.getData();
            if (SubtitleUtils.isSubtitle(uri, type)) {
                handleSubtitles(uri);
            } else {
                Bundle bundle = launchIntent.getExtras();
                if (bundle != null) {
                    apiAccess = bundle.containsKey(API_POSITION) || bundle.containsKey(API_RETURN_RESULT)
                            || bundle.containsKey(API_SUBS) || bundle.containsKey(API_SUBS_ENABLE);
                    if (apiAccess) {
                        mPrefs.setPersistent(false);
                    } else if (bundle.containsKey(API_TITLE)) {
                        apiAccessPartial = true;
                    }
                    apiTitle = bundle.getString(API_TITLE);
                    try {
                        String[] hdr = bundle.getStringArray("headers");
                        if (hdr != null) {
                            for (int hi = 0; hi + 1 < hdr.length; hi += 2) {
                                if (hdr[hi] != null && hdr[hi + 1] != null) {
                                    httpHeaders.put(hdr[hi], hdr[hi + 1]);
                                }
                            }
                            android.util.Log.i("JustLampa", "applying " + httpHeaders.size() + " http header(s)");
                        }
                    } catch (Throwable ignored) {
                    }
                }

                mPrefs.updateMedia(this, uri, type);

                if (bundle != null) {
                    Uri defaultSub = null;
                    Parcelable[] subsEnable = bundle.getParcelableArray(API_SUBS_ENABLE);
                    if (subsEnable != null && subsEnable.length > 0) {
                        defaultSub = (Uri) subsEnable[0];
                    }

                    Parcelable[] subs = bundle.getParcelableArray(API_SUBS);
                    String[] subsName = bundle.getStringArray(API_SUBS_NAME);
                    if (subs != null && subs.length > 0) {
                        for (int i = 0; i < subs.length; i++) {
                            Uri sub = (Uri) subs[i];
                            String name = null;
                            if (subsName != null && subsName.length > i) {
                                name = subsName[i];
                            }
                            apiSubs.add(SubtitleUtils.buildSubtitle(this, sub, name, sub.equals(defaultSub)));
                        }
                    }
                }

                if (apiSubs.isEmpty()) {
                    searchSubtitles();
                }

                if (bundle != null) {
                    intentReturnResult = bundle.getBoolean(API_RETURN_RESULT);

                    if (bundle.containsKey(API_POSITION)) {
                        mPrefs.updatePosition((long) bundle.getInt(API_POSITION));
                    }
                }
            }
            focusPlay = true;
        }

        coordinatorLayout = findViewById(R.id.coordinatorLayout);
        mAudioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        playerView = findViewById(R.id.video_view);
        exoPlayPause = findViewById(R.id.exo_play_pause);
        loadingProgressBar = findViewById(R.id.loading);

        playerView.setShowNextButton(false);
        playerView.setShowPreviousButton(false);
        playerView.setShowFastForwardButton(false);
        playerView.setShowRewindButton(false);

        playerView.setRepeatToggleModes(Player.REPEAT_MODE_ONE);

        playerView.setControllerHideOnTouch(false);
        playerView.setControllerAutoShow(true);

        ((DoubleTapPlayerView)playerView).setDoubleTapEnabled(false);

        timeBar = playerView.findViewById(R.id.exo_progress);
        timeBar.addListener(new TimeBar.OnScrubListener() {
            @Override
            public void onScrubStart(TimeBar timeBar, long position) {
                if (player == null) {
                    return;
                }
                restorePlayState = player.isPlaying();
                if (restorePlayState) {
                    player.pause();
                }
                scrubbingNoticeable = false;
                isScrubbing = true;
                frameRendered = true;
                playerView.setControllerShowTimeoutMs(-1);
                scrubbingStart = player.getCurrentPosition();
                player.setSeekParameters(SeekParameters.CLOSEST_SYNC);
                reportScrubbing(position);
            }

            @Override
            public void onScrubMove(TimeBar timeBar, long position) {
                reportScrubbing(position);
            }

            @Override
            public void onScrubStop(TimeBar timeBar, long position, boolean canceled) {
                playerView.setCustomErrorMessage(null);
                isScrubbing = false;
                if (restorePlayState) {
                    restorePlayState = false;
                    playerView.setControllerShowTimeoutMs(PlayerActivity.CONTROLLER_TIMEOUT);
                    if (player != null) {
                        player.setPlayWhenReady(true);
                    }
                }
            }
        });

        buttonOpen = new ImageButton(this, null, 0, R.style.ExoStyledControls_Button_Bottom);
        buttonOpen.setImageResource(R.drawable.ic_folder_open_24dp);
        buttonOpen.setId(View.generateViewId());
        buttonOpen.setContentDescription(getString(R.string.button_open));

        buttonOpen.setOnClickListener(view -> openFile(mPrefs.mediaUri));

        buttonOpen.setOnLongClickListener(view -> {
            if (!isTvBox && mPrefs.askScope) {
                askForScope(true, false);
            } else {
                loadSubtitleFile(mPrefs.mediaUri);
            }
            return true;
        });

        if (Utils.isPiPSupported(this)) {
            // TODO: Android 12 improvements:
            // https://developer.android.com/about/versions/12/features/pip-improvements
            mPictureInPictureParamsBuilder = new PictureInPictureParams.Builder();
            boolean success = updatePictureInPictureActions(R.drawable.ic_play_arrow_24dp, R.string.exo_controls_play_description, CONTROL_TYPE_PLAY, REQUEST_PLAY);

            if (success) {
                buttonPiP = new ImageButton(this, null, 0, R.style.ExoStyledControls_Button_Bottom);
                buttonPiP.setContentDescription(getString(R.string.button_pip));
                buttonPiP.setImageResource(R.drawable.ic_picture_in_picture_alt_24dp);

                buttonPiP.setOnClickListener(view -> enterPiP());
            }
        }

        buttonAspectRatio = new ImageButton(this, null, 0, R.style.ExoStyledControls_Button_Bottom);
        buttonAspectRatio.setId(Integer.MAX_VALUE - 100);
        buttonAspectRatio.setContentDescription(getString(R.string.button_crop));
        updatebuttonAspectRatioIcon();
        buttonAspectRatio.setOnClickListener(view -> {
            playerView.setScale(1.f);
            if (playerView.getResizeMode() == AspectRatioFrameLayout.RESIZE_MODE_FIT) {
                playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
                Utils.showText(playerView, getString(R.string.video_resize_crop));
            } else {
                // Default mode
                playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
                Utils.showText(playerView, getString(R.string.video_resize_fit));
            }
            updatebuttonAspectRatioIcon();
            resetHideCallbacks();
        });
        if (isTvBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            buttonAspectRatio.setOnLongClickListener(v -> {
                scaleStart();
                updatebuttonAspectRatioIcon();
                return true;
            });
        }
        buttonRotation = new ImageButton(this, null, 0, R.style.ExoStyledControls_Button_Bottom);
        buttonRotation.setContentDescription(getString(R.string.button_rotate));
        updateButtonRotation();
        buttonRotation.setOnClickListener(view -> {
            mPrefs.orientation = Utils.getNextOrientation(mPrefs.orientation);
            Utils.setOrientation(PlayerActivity.this, mPrefs.orientation);
            updateButtonRotation();
            Utils.showText(playerView, getString(mPrefs.orientation.description), 2500);
            resetHideCallbacks();
        });

        final int titleViewPaddingHorizontal = Utils.dpToPx(14);
        final int titleViewPaddingVertical = getResources().getDimensionPixelOffset(R.dimen.exo_styled_bottom_bar_time_padding);
        FrameLayout centerView = playerView.findViewById(R.id.exo_controls_background);
        titleView = new TextView(this);
        titleView.setBackgroundResource(R.color.ui_controls_background);
        titleView.setTextColor(Color.WHITE);
        titleView.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        titleView.setPadding(titleViewPaddingHorizontal, titleViewPaddingVertical, titleViewPaddingHorizontal, titleViewPaddingVertical);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        titleView.setVisibility(View.GONE);
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setTextDirection(View.TEXT_DIRECTION_LOCALE);
        centerView.addView(titleView);

        titleView.setOnLongClickListener(view -> {
            // Prevent FileUriExposedException
            if (mPrefs.mediaUri != null && ContentResolver.SCHEME_FILE.equals(mPrefs.mediaUri.getScheme())) {
                return false;
            }

            final Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.putExtra(Intent.EXTRA_STREAM, mPrefs.mediaUri);
            if (mPrefs.mediaType == null)
                shareIntent.setType("video/*");
            else
                shareIntent.setType(mPrefs.mediaType);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            // Start without intent chooser to allow any target to be set as default
            startActivity(shareIntent);

            return true;
        });

        if (Build.VERSION.SDK_INT >= 35) {
            getWindow().setNavigationBarContrastEnforced(false);
        }

        controlView = playerView.findViewById(R.id.exo_controller);
        controlView.setOnApplyWindowInsetsListener((view, windowInsets) -> {
            if (windowInsets != null) {
                if (Build.VERSION.SDK_INT >= 31) {
                    boolean visibleBars = windowInsets.isVisible(WindowInsets.Type.statusBars());
                    if (visibleBars && !controllerVisible) {
                        playerView.postDelayed(barsHider, 2500);
                    } else {
                        playerView.removeCallbacks(barsHider);
                    }
                }

                int insetLeft = windowInsets.getSystemWindowInsetLeft();
                int insetRight = windowInsets.getSystemWindowInsetRight();

                int paddingLeft = 0;
                int marginLeft = insetLeft;

                int paddingRight = 0;
                int marginRight = insetRight;

                if (Build.VERSION.SDK_INT >= 28 && windowInsets.getDisplayCutout() != null) {
                    if (windowInsets.getDisplayCutout().getSafeInsetLeft() == insetLeft) {
                        paddingLeft = insetLeft;
                        marginLeft = 0;
                    }
                    if (windowInsets.getDisplayCutout().getSafeInsetRight() == insetRight) {
                        paddingRight = insetRight;
                        marginRight = 0;
                    }
                }

                int bottomBarPaddingBottom = 0;
                int progressBarMarginBottom = 0;

                if (Build.VERSION.SDK_INT >= 35) {
                    final int left = windowInsets.getInsets(WindowInsets.Type.navigationBars()).left;
                    final int right = windowInsets.getInsets(WindowInsets.Type.navigationBars()).right;

                    final View exoTop = findViewById(R.id.exo_top);
                    exoTop.getLayoutParams().height = windowInsets.getSystemWindowInsetTop();
                    Utils.setViewMargins(exoTop, left, 0, right, 0);

                    final FrameLayout exoBottomBar = findViewById(R.id.exo_bottom_bar);
                    ViewGroup.LayoutParams params = exoBottomBar.getLayoutParams();
                    params.height = getResources().getDimensionPixelSize(R.dimen.exo_styled_bottom_bar_height) + windowInsets.getSystemWindowInsetBottom();
                    exoBottomBar.setLayoutParams(params);

                    findViewById(R.id.exo_left).getLayoutParams().width = left;
                    findViewById(R.id.exo_right).getLayoutParams().width = right;

                    bottomBarPaddingBottom = windowInsets.getSystemWindowInsetBottom();
                    progressBarMarginBottom = windowInsets.getSystemWindowInsetBottom();
                } else {
                    view.setPadding(0, windowInsets.getSystemWindowInsetTop(),0, windowInsets.getSystemWindowInsetBottom());
                }

                Utils.setViewParams(titleView, paddingLeft + titleViewPaddingHorizontal, titleViewPaddingVertical, paddingRight + titleViewPaddingHorizontal, titleViewPaddingVertical,
                        marginLeft, windowInsets.getSystemWindowInsetTop(), marginRight, 0);

                Utils.setViewParams(findViewById(R.id.exo_bottom_bar), paddingLeft, 0, paddingRight, bottomBarPaddingBottom,
                        marginLeft, 0, marginRight, 0);

                Utils.setViewParams(findViewById(R.id.exo_progress), windowInsets.getSystemWindowInsetLeft(), 0, windowInsets.getSystemWindowInsetRight(), 0,
                        0, 0, 0, getResources().getDimensionPixelSize(R.dimen.exo_styled_progress_margin_bottom) + progressBarMarginBottom);

                Utils.setViewMargins(findViewById(R.id.exo_error_message), 0, windowInsets.getSystemWindowInsetTop() / 2, 0, getResources().getDimensionPixelSize(R.dimen.exo_error_message_margin_bottom) + windowInsets.getSystemWindowInsetBottom() / 2);

                windowInsets.consumeSystemWindowInsets();
            }
            return windowInsets;
        });
        timeBar.setAdMarkerColor(Color.argb(0x00, 0xFF, 0xFF, 0xFF));
        timeBar.setPlayedAdMarkerColor(Color.argb(0x98, 0xFF, 0xFF, 0xFF));

        try {
            CustomDefaultTrackNameProvider customDefaultTrackNameProvider = new CustomDefaultTrackNameProvider(getResources());
            final Field field = PlayerControlView.class.getDeclaredField("trackNameProvider");
            field.setAccessible(true);
            field.set(controlView, customDefaultTrackNameProvider);
        } catch (NoSuchFieldException | IllegalAccessException e) {
            e.printStackTrace();
        }


        exoPlayPause.setOnClickListener(view -> dispatchPlayPause());

        // Touch screens: tapping the timer toggles the audio-track list. Handled in
        // dispatchTouchEvent by hit-testing, because taps inside the controller are swallowed
        // by PlayerView before reaching the TextViews.

        // Touch screens: tapping the timeline seeks to that point (drag keeps working as before).
        if (timeBar != null) {
            timeBar.setOnTapSeekListener(fraction -> {
                if (player != null && player.getDuration() > 0) {
                    player.seekTo((long) (fraction * player.getDuration()));
                    playerView.showController();
                    resetIdleHide();
                }
            });
        }

        // Prevent double tap actions in controller
        findViewById(R.id.exo_bottom_bar).setOnTouchListener((v, event) -> true);
        //titleView.setOnTouchListener((v, event) -> true);

        // Small frame button (top-right): Fit -> Crop -> Stretch. The TV reaches the same modes
        // through the bottom list, so the corner button stays only on touch devices.
        final ImageButton frameButton = findViewById(R.id.button_frame);
        if (frameButton != null) {
            updateFrameButtonIcon(frameButton);
            frameButton.setVisibility(isTvBox ? View.GONE : View.VISIBLE);
            frameButton.setOnClickListener(v -> {
                cycleResizeMode();
                updateFrameButtonIcon(frameButton);
                resetIdleHide();
            });
        }

        playerListener = new PlayerListener();

        mBrightnessControl = new BrightnessControl(this);
        if (mPrefs.brightness >= 0) {
            mBrightnessControl.currentBrightnessLevel = mPrefs.brightness;
            mBrightnessControl.setScreenBrightness(mBrightnessControl.levelToBrightness(mBrightnessControl.currentBrightnessLevel));
        }
        playerView.setBrightnessControl(mBrightnessControl);

        final LinearLayout exoBasicControls = playerView.findViewById(R.id.exo_basic_controls);
        final ImageButton exoSubtitle = exoBasicControls.findViewById(R.id.exo_subtitle);
        exoBasicControls.removeView(exoSubtitle);

        exoSettings = exoBasicControls.findViewById(R.id.exo_settings);
        exoBasicControls.removeView(exoSettings);
        final ImageButton exoRepeat = exoBasicControls.findViewById(R.id.exo_repeat_toggle);
        exoBasicControls.removeView(exoRepeat);
        //exoBasicControls.setVisibility(View.GONE);

        exoSettings.setOnLongClickListener(view -> {
            //askForScope(false, false);
            Intent intent = new Intent(this, SettingsActivity.class);
            startActivityForResult(intent, REQUEST_SETTINGS);
            return true;
        });

        exoSubtitle.setOnLongClickListener(v -> {
            enableRotation();
            safelyStartActivityForResult(new Intent(Settings.ACTION_CAPTIONING_SETTINGS), REQUEST_SYSTEM_CAPTIONS);
            return true;
        });

        updateButtons(false);


        final HorizontalScrollView horizontalScrollView = (HorizontalScrollView) getLayoutInflater().inflate(R.layout.controls, null);
        final LinearLayout controls = horizontalScrollView.findViewById(R.id.controls);

        // folder/open button removed for Lampa integration
        // controls.addView(buttonOpen);

        // Permanent (while the controller is shown) horizontal audio track list.
        audioTracksRow = playerView.findViewById(R.id.audio_tracks_row);
        audioTracksContainer = playerView.findViewById(R.id.audio_tracks_container);

        // Frame mode list (fit / crop / stretch), one more "down" from the audio track list.
        modeRow = playerView.findViewById(R.id.mode_row);
        modeContainer = playerView.findViewById(R.id.mode_container);

        // Episode navigation row: shown only for a Just+ playlist (i.e. a Lampa series).
        episodeLabelView = playerView.findViewById(R.id.episode_label);
        episodePrevButton = playerView.findViewById(R.id.episode_prev);
        episodeNextButton = playerView.findViewById(R.id.episode_next);
        View episodeRow = playerView.findViewById(R.id.episode_row);
        if (episodePrevButton != null) {
            episodePrevButton.setOnClickListener(v -> switchEpisode(playlistIndex - 1));
        }
        if (episodeNextButton != null) {
            episodeNextButton.setOnClickListener(v -> switchEpisode(playlistIndex + 1));
        }
        if (episodeRow != null) {
            episodeRow.setVisibility(playlistMode && playlistItems != null && playlistItems.size() > 1
                    ? View.VISIBLE : View.GONE);
        }
        updateEpisodeUi();

        // controls.addView(exoSubtitle);
        // controls.addView(buttonAspectRatio);
        if (Utils.isPiPSupported(this) && buttonPiP != null) {
        // controls.addView(buttonPiP);
        }
        if (mPrefs.repeatToggle) {
        // controls.addView(exoRepeat);
        }
        if (!isTvBox) {
        // controls.addView(buttonRotation);
        }
        // controls.addView(exoSettings);

        exoBasicControls.addView(horizontalScrollView);

        if (Build.VERSION.SDK_INT > 23) {
            horizontalScrollView.setOnScrollChangeListener((view, i, i1, i2, i3) -> resetHideCallbacks());
        }

        playerView.setControllerVisibilityListener(new PlayerView.ControllerVisibilityListener() {
            @Override
            public void onVisibilityChanged(int visibility) {
                controllerVisible = visibility == View.VISIBLE;
                View dimView = playerView.findViewById(R.id.player_dim);
                if (dimView != null) {
                    dimView.setVisibility(visibility == View.VISIBLE ? View.VISIBLE : View.GONE);
                }
                if (visibility != View.VISIBLE && audioTracksRow != null) {
                    audioTracksRow.setVisibility(View.GONE);
                }
                if (visibility != View.VISIBLE && modeRow != null) {
                    modeRow.setVisibility(View.GONE);
                }
                if (visibility != View.VISIBLE) {
                    stopKnobFrames();
                    if (playerView != null) {
                        playerView.removeCallbacks(idleHide);
                    }
                }
                controllerVisibleFully = playerView.isControllerFullyVisible();

                if (PlayerActivity.restoreControllerTimeout) {
                    restoreControllerTimeout = false;
                    if (player == null || !player.isPlaying()) {
                        playerView.setControllerShowTimeoutMs(-1);
                    } else {
                        playerView.setControllerShowTimeoutMs(PlayerActivity.CONTROLLER_TIMEOUT);
                    }
                }

                // https://developer.android.com/training/system-ui/immersive
                Utils.toggleSystemUi(PlayerActivity.this, playerView, visibility == View.VISIBLE);
                final boolean becameVisible = visibility == View.VISIBLE && !lastControllerVisible;
                lastControllerVisible = visibility == View.VISIBLE;
                if (becameVisible) {
                    controlZone = 0;
                    // Always start on the episode row, never with the audio list left open.
                    if (audioTracksRow != null) {
                        audioTracksRow.setVisibility(View.GONE);
                    }
                    if (modeRow != null) {
                        modeRow.setVisibility(View.GONE);
                    }
                    View episodeRowReset = playerView.findViewById(R.id.episode_row);
                    if (episodeRowReset != null) {
                        episodeRowReset.setVisibility(View.GONE);
                    }
                    applyControlZone(playlistMode && playlistItems != null && playlistItems.size() > 1);
                    startKnobFrames();
                    resetIdleHide();
                    startKnobFrames();
                    // First stop of the focus walk is the play/pause button, then the timeline.
                    // While the player is still loading the button is GONE, so retry shortly after.
                    final View startFocusView = findViewById(R.id.exo_play_pause);
                    if (startFocusView != null) {
                        startFocusView.requestFocus();
                        for (int attempt = 0; attempt < 10; attempt++) {
                            playerView.postDelayed(() -> {
                                if (controllerVisible && controlZone == 0
                                        && startFocusView.getVisibility() == View.VISIBLE
                                        && playerView.findFocus() != startFocusView) {
                                    startFocusView.requestFocus();
                                }
                            }, 150L * attempt);
                        }
                    }
                }

                if (controllerVisible && playerView.isControllerFullyVisible()) {
                    if (mPrefs.firstRun) {
                        TapTargetView.showFor(PlayerActivity.this,
                                TapTarget.forView(buttonOpen, getString(R.string.onboarding_open_title), getString(R.string.onboarding_open_description))
                                        .outerCircleColor(R.color.green)
                                        .targetCircleColor(R.color.white)
                                        .titleTextSize(22)
                                        .titleTextColor(R.color.white)
                                        .descriptionTextSize(14)
                                        .cancelable(true),
                                new TapTargetView.Listener() {
                                    @Override
                                    public void onTargetClick(TapTargetView view) {
                                        super.onTargetClick(view);
                                        buttonOpen.performClick();
                                    }
                                });
                        // TODO: Explain gestures?
                        //  "Use vertical and horizontal gestures to change brightness, volume and seek in video"
                        mPrefs.markFirstRun();
                    }
                    if (errorToShow != null) {
                        showError(errorToShow);
                        errorToShow = null;
                    }
                }
            }
        });

        youTubeOverlay = findViewById(R.id.youtube_overlay);
        youTubeOverlay.performListener(new YouTubeOverlay.PerformListener() {
            @Override
            public void onAnimationStart() {
                youTubeOverlay.setAlpha(1.0f);
                youTubeOverlay.setVisibility(View.VISIBLE);
            }

            @Override
            public void onAnimationEnd() {
                youTubeOverlay.animate()
                        .alpha(0.0f)
                        .setDuration(300)
                        .setListener(new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                youTubeOverlay.setVisibility(View.GONE);
                                youTubeOverlay.setAlpha(1.0f);
                            }
                        });
            }
        });

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (useMediaStore()) {
                Utils.scanMediaStorage(this);
            }
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        alive = true;
        if (!(isTvBox && Build.VERSION.SDK_INT >= 31)) {
            updateSubtitleStyle(this);
        }
        if (Build.VERSION.SDK_INT >= 31) {
            playerView.removeCallbacks(barsHider);
            Utils.toggleSystemUi(this, playerView, true);
        }
        if (getIntent().getBooleanExtra("demo_end", false)) {
            // Debug: `--ez demo_end true` exercises the end-of-episode hand-over to Lampa.
            playerView.postDelayed(this::scheduleCompletion, 8000);
        }
        initializePlayer();
        updateButtonRotation();
        if (getIntent().getBooleanExtra("demo_update", false)) {
            getIntent().removeExtra("demo_update");
            playerView.post(this::showDemoUpdate);
        }
    }


    private boolean timerTouchDown = false;

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        // Touch screens: any interaction keeps the controls on screen.
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                || event.getActionMasked() == MotionEvent.ACTION_MOVE) {
            resetIdleHide();
        }
        if (controllerVisible && isInsideTimer(event)) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                timerTouchDown = true;
                return true;
            }
            if (event.getActionMasked() == MotionEvent.ACTION_UP && timerTouchDown) {
                timerTouchDown = false;
                toggleAudioTracksRowForTouch();
                return true;
            }
            if (event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                timerTouchDown = false;
            }
            return true;
        }
        timerTouchDown = false;
        return super.dispatchTouchEvent(event);
    }

    /** Hit area of the whole timer text ("05:03 / 57:15"), separator included. */
    private boolean isInsideTimer(MotionEvent event) {
        final View position = findViewById(R.id.exo_position);
        final View duration = findViewById(R.id.exo_duration);
        if (position == null || position.getVisibility() != View.VISIBLE || position.getWidth() == 0) {
            return false;
        }
        final int[] pos = new int[2];
        position.getLocationOnScreen(pos);
        int left = pos[0];
        int right = pos[0] + position.getWidth();
        int top = pos[1];
        int bottom = pos[1] + position.getHeight();
        if (duration != null && duration.getVisibility() == View.VISIBLE && duration.getWidth() > 0) {
            final int[] dur = new int[2];
            duration.getLocationOnScreen(dur);
            right = Math.max(right, dur[0] + duration.getWidth());
            top = Math.min(top, dur[1]);
            bottom = Math.max(bottom, dur[1] + duration.getHeight());
        }
        // A little padding makes the target comfortable on a touch panel.
        final int pad = (int) Utils.dpToPx(8);
        return event.getRawX() >= left - pad && event.getRawX() <= right + pad
                && event.getRawY() >= top - pad && event.getRawY() <= bottom + pad;
    }

    private void toggleAudioTracksRowForTouch() {
        if (audioTracksRow == null) {
            return;
        }
        if (audioTracksRow.getVisibility() == View.VISIBLE) {
            controlZone = 1;
        } else {
            controlZone = 2;
            audioZoneIndex = 0;
        }
        applyControlZone(playlistMode && playlistItems != null && playlistItems.size() > 1);
        resetIdleHide();
    }

    public void onResume() {
        super.onResume();
        pausedReportSent = false;
        restorePlayStateAllowed = true;
        if (isTvBox && Build.VERSION.SDK_INT >= 31) {
            updateSubtitleStyle(this);
        }
        if (pendingUpdate != null) {
            final UpdateChecker.UpdateInfo info = pendingUpdate;
            if (UpdateChecker.canInstall(this)) {
                pendingUpdate = null;
                startUpdateDownload(info);
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (!pausedReportSent && !delegatedToLampa) {
            pausedReportSent = true;
            sendPlaylistReport("user");
        }
        savePlayer();
    }

    @Override

    public void onStop() {
        super.onStop();
        alive = false;
        if (!delegatedToLampa && !pausedReportSent) {
            pausedReportSent = true;
            sendPlaylistReport("user");
        }
        if (Build.VERSION.SDK_INT >= 31) {
            playerView.removeCallbacks(barsHider);
        }
        playerView.setCustomErrorMessage(null);
        releasePlayer(false);
    }


    @SuppressLint("GestureBackNavigation")
    @Override
    public void onBackPressed() {
        restorePlayStateAllowed = false;
        super.onBackPressed();
    }

    @Override
    public void finish() {
        if (intentReturnResult) {
            Intent intent = new Intent("com.mxtech.intent.result.VIEW");
            intent.putExtra(API_END_BY, playbackFinished ? "playback_completion" : "user");
            if (!playbackFinished) {
                if (player != null) {
                    long duration = player.getDuration();
                    if (duration != C.TIME_UNSET) {
                        intent.putExtra(API_DURATION, (int) player.getDuration());
                    }
                    if (player.isCurrentMediaItemSeekable()) {
                        if (mPrefs.persistentMode) {
                            intent.putExtra(API_POSITION, (int) mPrefs.nonPersitentPosition);
                        } else {
                            intent.putExtra(API_POSITION, (int) player.getCurrentPosition());
                        }
                    }
                }
            }
            setResult(Activity.RESULT_OK, intent);
        }

        super.finish();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);

        if (intent != null) {
            final String action = intent.getAction();
            final String type = intent.getType();
            final Uri uri = intent.getData();

            if (Intent.ACTION_VIEW.equals(action) && uri != null) {
                if (SubtitleUtils.isSubtitle(uri, type)) {
                    handleSubtitles(uri);
                } else {
                    mPrefs.updateMedia(this, uri, type);
                    searchSubtitles();
                }
                focusPlay = true;
                if (getIntent().getBooleanExtra("demo_end", false)) {
            // Debug: `--ez demo_end true` exercises the end-of-episode hand-over to Lampa.
            playerView.postDelayed(this::scheduleCompletion, 8000);
        }
        initializePlayer();
            } else if (Intent.ACTION_SEND.equals(action) && "text/plain".equals(type)) {
                String text = intent.getStringExtra(Intent.EXTRA_TEXT);
                if (text != null) {
                    final Uri parsedUri = Uri.parse(text);
                    if (parsedUri.isAbsolute()) {
                        mPrefs.updateMedia(this, parsedUri, null);
                        focusPlay = true;
                        if (getIntent().getBooleanExtra("demo_end", false)) {
            // Debug: `--ez demo_end true` exercises the end-of-episode hand-over to Lampa.
            playerView.postDelayed(this::scheduleCompletion, 8000);
        }
        initializePlayer();
                    }
                }
            }
        }
    }

    @SuppressLint("GestureBackNavigation")
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_MEDIA_PLAY:
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_BUTTON_SELECT:
                if (player == null)
                    break;
                if (formatNoticeShown) {
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE) {
                    player.pause();
                } else if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY) {
                    player.play();
                } else if (player.isPlaying()) {
                    player.pause();
                } else {
                    player.play();
                }
                return true;
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_VOLUME_DOWN:
                Utils.adjustVolume(this, mAudioManager, playerView, keyCode == KeyEvent.KEYCODE_VOLUME_UP, event.getRepeatCount() == 0, true);
                return true;
            case KeyEvent.KEYCODE_BUTTON_START:
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_SPACE:
                if (player == null)
                    break;
                if (!controllerVisibleFully) {
                    if (player.isPlaying()) {
                        player.pause();
                    } else {
                        player.play();
                    }
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_BUTTON_L2:
            case KeyEvent.KEYCODE_MEDIA_REWIND:
                if (!controllerVisibleFully || keyCode == KeyEvent.KEYCODE_MEDIA_REWIND) {
                    if (player == null)
                        break;
                    playerView.removeCallbacks(playerView.textClearRunnable);
                    long pos = player.getCurrentPosition();
                    if (playerView.keySeekStart == -1) {
                        playerView.keySeekStart = pos;
                    }
                    long seekTo = pos - 10_000;
                    if (seekTo < 0)
                        seekTo = 0;
                    player.setSeekParameters(SeekParameters.PREVIOUS_SYNC);
                    player.seekTo(seekTo);
                    final String message = Utils.formatMilisSign(seekTo - playerView.keySeekStart) + "\n" + Utils.formatMilis(seekTo);
                    playerView.setCustomErrorMessage(message);
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_BUTTON_R2:
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                if (!controllerVisibleFully || keyCode == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD) {
                    if (player == null)
                        break;
                    playerView.removeCallbacks(playerView.textClearRunnable);
                    long pos = player.getCurrentPosition();
                    if (playerView.keySeekStart == -1) {
                        playerView.keySeekStart = pos;
                    }
                    long seekTo = pos + 10_000;
                    long seekMax = player.getDuration();
                    if (seekMax != C.TIME_UNSET && seekTo > seekMax)
                        seekTo = seekMax;
                    PlayerActivity.player.setSeekParameters(SeekParameters.NEXT_SYNC);
                    player.seekTo(seekTo);
                    final String message = Utils.formatMilisSign(seekTo - playerView.keySeekStart) + "\n" + Utils.formatMilis(seekTo);
                    playerView.setCustomErrorMessage(message);
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_BACK:
                if (isTvBox) {
                    if (controllerVisible && player != null && player.isPlaying()) {
                        playerView.hideController();
                        return true;
                    } else {
                        onBackPressed();
                    }
                }
                break;
            case KeyEvent.KEYCODE_UNKNOWN:
                return super.onKeyDown(keyCode, event);
            default:
                if (!controllerVisibleFully) {
                    playerView.showController();
                    return true;
                }
                break;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_VOLUME_DOWN:
                playerView.postDelayed(playerView.textClearRunnable, CustomPlayerView.MESSAGE_TIMEOUT_KEY);
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_BUTTON_L2:
            case KeyEvent.KEYCODE_MEDIA_REWIND:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_BUTTON_R2:
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                if (!isScrubbing) {
                    playerView.postDelayed(playerView.textClearRunnable, 1000);
                }
                break;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && !controllerVisible
                && (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_CENTER
                || event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
            // OK with hidden controls must open the UI, not toggle playback on a stale focus.
            playerView.showController();
            resetIdleHide();
            return true;
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN && controllerVisible) {
            final int audioKeyCode = event.getKeyCode();
            resetIdleHide();
            final View episodeRowView = playerView != null
                    ? playerView.findViewById(R.id.episode_row) : null;
            final boolean episodesExist = episodeRowView != null && playlistMode
                    && playlistItems != null && playlistItems.size() > 1;
            final boolean audioVisible = audioTracksRow != null
                    && audioTracksRow.getVisibility() == View.VISIBLE;
            android.util.Log.i("JustLampa", "dpad down: controller=" + controllerVisible
                    + " episodes=" + episodesExist + " focused=" + EpisodeRowFocused(episodeRowView, episodePrevButton, episodeNextButton)
                    + " audio=" + audioVisible);
            if (audioKeyCode == KeyEvent.KEYCODE_DPAD_CENTER || audioKeyCode == KeyEvent.KEYCODE_ENTER) {
                playZoneAction(episodesExist);
                return true;
            }
            if (audioKeyCode == KeyEvent.KEYCODE_DPAD_LEFT || audioKeyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                final boolean forward = audioKeyCode == KeyEvent.KEYCODE_DPAD_RIGHT;
                if (controlZone == 2 && audioTracksContainer != null) {
                    audioZoneIndex = Math.max(0, Math.min(audioZoneIndex + (forward ? 1 : -1),
                            audioTracksContainer.getChildCount() - 1));
                    highlightAudioChip(audioZoneIndex);
                    if (audioTracksContainer.getChildCount() > audioZoneIndex) {
                        audioTracksContainer.getChildAt(audioZoneIndex).requestFocus();
                    }
                    return true;
                }
                if (controlZone == 3 && modeContainer != null) {
                    modeZoneIndex = Math.max(0, Math.min(modeZoneIndex + (forward ? 1 : -1),
                            modeContainer.getChildCount() - 1));
                    highlightModeChip(modeZoneIndex);
                    if (modeContainer.getChildCount() > modeZoneIndex) {
                        modeContainer.getChildAt(modeZoneIndex).requestFocus();
                    }
                    return true;
                }
            }
            if ((audioKeyCode == KeyEvent.KEYCODE_DPAD_LEFT || audioKeyCode == KeyEvent.KEYCODE_DPAD_RIGHT)
                    && player != null && player.isCurrentMediaItemSeekable() && controlZone <= 1) {
                // Holding left/right scrubs: every key repeat moves the playhead.
                long stepMs = 5000L;
                long duration = player.getDuration();
                long target = player.getCurrentPosition()
                        + (audioKeyCode == KeyEvent.KEYCODE_DPAD_RIGHT ? stepMs : -stepMs);
                if (duration > 0) {
                    target = Math.min(target, duration - 1000);
                }
                player.seekTo(Math.max(0, target));
                // Keep the controls (and the timeline) on screen while scrubbing.
                playerView.showController();
                playerView.setControllerShowTimeoutMs(-1);
                for (long delay : new long[]{200L, 500L}) {
                    playerView.postDelayed(() -> {
                        if (playerView != null) {
                            playerView.showController();
                            playerView.setControllerShowTimeoutMs(-1);
                        }
                    }, delay);
                }
                return true;
            }
            if (audioKeyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                // Deterministic downward walk: play/pause -> timeline -> audio tracks -> frame mode.
                controlZone = Math.min(Math.max(controlZone, 0) + 1, 3);
                if (controlZone == 2) {
                    audioZoneIndex = 0;
                } else if (controlZone == 3) {
                    modeZoneIndex = currentResizeModeIndex();
                }
                applyControlZone(episodesExist);
                return true;
            } else if (audioKeyCode == KeyEvent.KEYCODE_DPAD_UP) {
                if (controlZone <= 0) {
                    controlZone = -1;
                    playerView.hideController();
                    return true;
                }
                controlZone--;
                applyControlZone(episodesExist);
                return true;            }
        }
        if (isScaling) {
            final int keyCode = event.getKeyCode();
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                switch (keyCode) {
                    case KeyEvent.KEYCODE_DPAD_UP:
                        scale(true);
                        break;
                    case KeyEvent.KEYCODE_DPAD_DOWN:
                        scale(false);
                        break;
                }
            } else if (event.getAction() == KeyEvent.ACTION_UP) {
                switch (keyCode) {
                    case KeyEvent.KEYCODE_DPAD_UP:
                    case KeyEvent.KEYCODE_DPAD_DOWN:
                        break;
                    default:
                        if (isScaleStarting) {
                            isScaleStarting = false;
                        } else {
                            scaleEnd();
                        }
                }
            }
            return true;
        }

        if (isTvBox && !controllerVisibleFully) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                onKeyDown(event.getKeyCode(), event);
            } else if (event.getAction() == KeyEvent.ACTION_UP) {
                onKeyUp(event.getKeyCode(), event);
            }
            return true;
        } else {
            return super.dispatchKeyEvent(event);
        }
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if (0 != (event.getSource() & InputDevice.SOURCE_CLASS_POINTER)) {
            switch (event.getAction()) {
                case MotionEvent.ACTION_SCROLL:
                    final float value = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
                    Utils.adjustVolume(this, mAudioManager, playerView, value > 0.0f, Math.abs(value) > 1.0f, true);
                    return true;
            }
        } else if ((event.getSource() & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK &&
                event.getAction() == MotionEvent.ACTION_MOVE) {
            // TODO: This somehow works, but it would use better filtering
            float value = event.getAxisValue(MotionEvent.AXIS_RZ);
            for (int i = 0; i < event.getHistorySize(); i++) {
                float historical = event.getHistoricalAxisValue(MotionEvent.AXIS_RZ, i);
                if (Math.abs(historical) > value) {
                    value = historical;
                }
            }
            if (Math.abs(value) == 1.0f) {
                Utils.adjustVolume(this, mAudioManager, playerView, value < 0, true, true);
            }
        }
        return super.onGenericMotionEvent(event);
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);

        if (isInPictureInPictureMode) {
            // On Android TV it is required to hide controller in this PIP change callback
            playerView.hideController();
            setSubtitleTextSizePiP();
            playerView.setScale(1.f);
            mReceiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (intent == null || !ACTION_MEDIA_CONTROL.equals(intent.getAction()) || player == null) {
                        return;
                    }

                    switch (intent.getIntExtra(EXTRA_CONTROL_TYPE, 0)) {
                        case CONTROL_TYPE_PLAY:
                            player.play();
                            break;
                        case CONTROL_TYPE_PAUSE:
                            player.pause();
                            break;
                    }
                }
            };
            ContextCompat.registerReceiver(this, mReceiver, new IntentFilter(ACTION_MEDIA_CONTROL), ContextCompat.RECEIVER_EXPORTED);
        } else {
            setSubtitleTextSize();
            if (mPrefs.resizeMode == AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
                playerView.setScale(mPrefs.scale);
            }
            if (mReceiver != null) {
                unregisterReceiver(mReceiver);
                mReceiver = null;
            }
            playerView.setControllerAutoShow(true);
            if (player != null) {
                if (player.isPlaying())
                    Utils.toggleSystemUi(this, playerView, false);
                else
                    playerView.showController();
            }
        }
    }

    void resetApiAccess() {
        apiAccess = false;
        apiAccessPartial = false;
        apiTitle = null;
        apiSubs.clear();
        mPrefs.setPersistent(true);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        try {
            if (restoreOrientationLock) {
                Settings.System.putInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0);
                restoreOrientationLock = false;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (resultCode == RESULT_OK && alive) {
            releasePlayer();
        }

        if (requestCode == REQUEST_CHOOSER_VIDEO || requestCode == REQUEST_CHOOSER_VIDEO_MEDIASTORE) {
            if (resultCode == RESULT_OK) {
                resetApiAccess();
                restorePlayState = false;

                final Uri uri = data.getData();

                if (requestCode == REQUEST_CHOOSER_VIDEO) {
                    boolean uriAlreadyTaken = false;

                    // https://commonsware.com/blog/2020/06/13/count-your-saf-uri-permission-grants.html
                    final ContentResolver contentResolver = getContentResolver();
                    for (UriPermission persistedUri : contentResolver.getPersistedUriPermissions()) {
                        if (persistedUri.getUri().equals(mPrefs.scopeUri)) {
                            continue;
                        } else if (persistedUri.getUri().equals(uri)) {
                            uriAlreadyTaken = true;
                        } else {
                            try {
                                contentResolver.releasePersistableUriPermission(persistedUri.getUri(), Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            } catch (SecurityException e) {
                                e.printStackTrace();
                            }
                        }
                    }

                    if (!uriAlreadyTaken && uri != null) {
                        try {
                            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        } catch (SecurityException e) {
                            e.printStackTrace();
                        }
                    }
                }

                mPrefs.setPersistent(true);
                mPrefs.updateMedia(this, uri, data.getType());

                if (requestCode == REQUEST_CHOOSER_VIDEO) {
                    searchSubtitles();
                }
            }
        } else if (requestCode == REQUEST_CHOOSER_SUBTITLE || requestCode == REQUEST_CHOOSER_SUBTITLE_MEDIASTORE) {
            if (resultCode == RESULT_OK) {
                Uri uri = data.getData();

                if (requestCode == REQUEST_CHOOSER_SUBTITLE) {
                    try {
                        getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (SecurityException e) {
                        e.printStackTrace();
                    }
                }

                handleSubtitles(uri);
            }
        } else if (requestCode == REQUEST_CHOOSER_SCOPE_DIR) {
            if (resultCode == RESULT_OK) {
                final Uri uri = data.getData();
                try {
                    getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                    mPrefs.updateScope(uri);
                    mPrefs.markScopeAsked();
                    searchSubtitles();
                } catch (SecurityException e) {
                    e.printStackTrace();
                }
            }
        } else if (requestCode == REQUEST_SETTINGS) {
            mPrefs.loadUserPreferences();
            updateSubtitleStyle(this);
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }

        // Init here because onStart won't follow when app was only paused when file chooser was shown
        // (for example pop-up file chooser on tablets)
        if (resultCode == RESULT_OK && alive) {
            if (getIntent().getBooleanExtra("demo_end", false)) {
            // Debug: `--ez demo_end true` exercises the end-of-episode hand-over to Lampa.
            playerView.postDelayed(this::scheduleCompletion, 8000);
        }
        initializePlayer();
        }
    }

    private void handleSubtitles(Uri uri) {
        // Convert subtitles to UTF-8 if necessary
        SubtitleUtils.clearCache(this);
        uri = Utils.convertToUTF(this, uri);
        mPrefs.updateSubtitle(uri);
    }

    public void initializePlayer() {
        audioMemoryChecked = false;
        audioMemoryApplied = false;
        if (pendingStartPositionMs > 0) {
            mPrefs.updatePosition(pendingStartPositionMs);
            pendingStartPositionMs = -1;
        }
        boolean isNetworkUri = Utils.isSupportedNetworkUri(mPrefs.mediaUri);
        haveMedia = mPrefs.mediaUri != null;

        if (player != null) {
            player.removeListener(playerListener);
            player.clearMediaItems();
            player.release();
            player = null;
        }

        trackSelector = new DefaultTrackSelector(this);
        trackSelector.setParameters(trackSelector.buildUponParameters()
                .setAllowInvalidateSelectionsOnRendererCapabilitiesChange(true));
        if (mPrefs.tunneling) {
            trackSelector.setParameters(trackSelector.buildUponParameters()
                    .setTunnelingEnabled(true)
            );
        }
        switch (mPrefs.languageAudio) {
            case Prefs.TRACK_DEFAULT:
                break;
            case Prefs.TRACK_DEVICE:
                trackSelector.setParameters(trackSelector.buildUponParameters()
                        .setPreferredAudioLanguages(Utils.getDeviceLanguages())
                );
                break;
            default:
                trackSelector.setParameters(trackSelector.buildUponParameters()
                        .setPreferredAudioLanguages(mPrefs.languageAudio)
                );
        }
        final CaptioningManager captioningManager = (CaptioningManager) getSystemService(Context.CAPTIONING_SERVICE);
        if (!captioningManager.isEnabled()) {
            trackSelector.setParameters(trackSelector.buildUponParameters()
                    .setIgnoredTextSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            );
        }
        Locale locale = captioningManager.getLocale();
        if (locale != null) {
            trackSelector.setParameters(trackSelector.buildUponParameters()
                    .setPreferredTextLanguage(locale.getISO3Language())
            );
        }
        // https://github.com/google/ExoPlayer/issues/8571
        DefaultExtractorsFactory extractorsFactory = new DefaultExtractorsFactory()
                .setTsExtractorFlags(DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS)
                .setTsExtractorTimestampSearchBytes(1500 * TsExtractor.TS_PACKET_SIZE);
        MediaCodecUtil.setMapDV7ToHevc(mPrefs.mapDV7ToHevc);
        @SuppressLint("WrongConstant") RenderersFactory renderersFactory = new DefaultRenderersFactory(this) {
            @Override
            protected AudioSink buildAudioSink(Context context, boolean enableFloatOutput, boolean enableAudioOutputPlaybackParams) {
                // PCM-only: never hand a compressed Dolby/DTS bitstream to the TV's DSP offload path.
                // The vendor audio HAL tears the DSP pipeline down/up on every seek and can wedge it
                // (Blocked in write, frozen A/V clock). Software decode + PCM avoids that path entirely.
                // PCM only: report compressed Dolby/DTS formats as unsupported so the renderer
                // decodes them itself. Passing the bitstream to the TV's DSP offload path wedges
                // the vendor audio HAL (Blocked in write, utils_out_write_data timeouts) and then
                // nothing plays at all until the TV is rebooted.
                AudioSink realSink = new DefaultAudioSink.Builder(context)
                        .setEnableFloatOutput(enableFloatOutput)
                        .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
                        .build();
                return new androidx.media3.exoplayer.audio.ForwardingAudioSink(realSink) {
                    private boolean isCompressed(String mime) {
                        return "audio/eac3".equals(mime) || "audio/ac3".equals(mime)
                                || "audio/eac3-joc".equals(mime) || "audio/vnd.dts".equals(mime)
                                || "audio/vnd.dts.hd".equals(mime) || "audio/true-hd".equals(mime)
                                || "audio/dts".equals(mime);
                    }
                    @Override
                    public boolean supportsFormat(androidx.media3.common.Format format) {
                        if (isCompressed(format.sampleMimeType)) {
                            return false;
                        }
                        return super.supportsFormat(format);
                    }
                    @Override
                    public int getFormatSupport(androidx.media3.common.Format format) {
                        if (isCompressed(format.sampleMimeType)) {
                            return androidx.media3.exoplayer.audio.AudioSink.SINK_FORMAT_UNSUPPORTED;
                        }
                        return super.getFormatSupport(format);
                    }
                };
            }

            @Override
            protected void buildVideoRenderers(Context context, int extensionRendererMode,
                    androidx.media3.exoplayer.mediacodec.MediaCodecSelector mediaCodecSelector,
                    boolean enableDecoderFallback, android.os.Handler eventHandler,
                    androidx.media3.exoplayer.video.VideoRendererEventListener eventListener,
                    long allowedVideoJoiningTimeMs,
                    java.util.ArrayList<androidx.media3.exoplayer.Renderer> out) {
                super.buildVideoRenderers(context, extensionRendererMode, mediaCodecSelector,
                        enableDecoderFallback, eventHandler, eventListener, allowedVideoJoiningTimeMs, out);
                // The TV's PQ engine mis-tracks the input frame rate after a seek and then drops
                // ~2/3 of frames ("PqLink frameRateControl ... Drop input index ... by factor").
                // Each Surface.setFrameRate() call reconfigures the display (frameRateOverride
                // flips on every seek), which is what appears to confuse it. Disable the calls.
                for (androidx.media3.exoplayer.Renderer r : out) {
                    if (r instanceof androidx.media3.exoplayer.video.MediaCodecVideoRenderer) {
                        try {
                            java.lang.reflect.Field f = androidx.media3.exoplayer.video.MediaCodecVideoRenderer.class
                                    .getDeclaredField("changeFrameRateStrategy");
                            f.setAccessible(true);
                            f.setInt(r, C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF);
                            android.util.Log.i("JustPCM", "Surface.setFrameRate disabled on "
                                    + r.getClass().getSimpleName());
                        } catch (Throwable t) {
                            android.util.Log.w("JustPCM", "frame-rate strategy patch failed", t);
                        }
                    }
                }
            }
        }.setExtensionRendererMode(mPrefs.decoderPriority);

        ExoPlayer.Builder playerBuilder = new ExoPlayer.Builder(this, renderersFactory)
                .setTrackSelector(trackSelector)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(this, extractorsFactory));

        if (haveMedia && isNetworkUri) {
            if (mPrefs.mediaUri.getScheme().toLowerCase().startsWith("http")) {
                HashMap<String, String> headers = new HashMap<>(httpHeaders);
                String userInfo = mPrefs.mediaUri.getUserInfo();
                if (userInfo != null && userInfo.length() > 0 && userInfo.contains(":")) {
                    headers.put("Authorization", "Basic " + Base64.encodeToString(userInfo.getBytes(), Base64.NO_WRAP));
                }
                // Shorter timeouts: a stuck CDN connection surfaces in seconds and reconnects
                // instead of freezing the picture for half a minute.
                DefaultHttpDataSource.Factory defaultHttpDataSourceFactory = new DefaultHttpDataSource.Factory()
                        .setConnectTimeoutMs(4000)
                        .setReadTimeoutMs(10000)
                        .setAllowCrossProtocolRedirects(true);
                if (!headers.isEmpty()) {
                    defaultHttpDataSourceFactory.setDefaultRequestProperties(headers);
                }
                playerBuilder.setMediaSourceFactory(new DefaultMediaSourceFactory(defaultHttpDataSourceFactory, extractorsFactory));
            }
        }

        player = playerBuilder.build();

        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build();
        player.setAudioAttributes(audioAttributes, true);

        if (mPrefs.skipSilence) {
            player.setSkipSilenceEnabled(true);
        }

        youTubeOverlay.player(player);
        playerView.setPlayer(player);

        if (mediaSession != null) {
            mediaSession.release();
        }

        if (player.canAdvertiseSession()) {
            try {
                mediaSession = new MediaSession.Builder(this, player).build();
            } catch (IllegalStateException e) {
                e.printStackTrace();
            }
        }

        playerView.setControllerShowTimeoutMs(-1);

        locked = false;

        if (haveMedia) {
            if (isNetworkUri) {
                timeBar.setBufferedColor(DefaultTimeBar.DEFAULT_BUFFERED_COLOR);
            } else {
                // https://github.com/google/ExoPlayer/issues/5765
                timeBar.setBufferedColor(0x33FFFFFF);
            }

            playerView.setResizeMode(mPrefs.resizeMode);

            if (mPrefs.resizeMode == AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
                playerView.setScale(mPrefs.scale);
            } else {
                playerView.setScale(1.f);
            }
            updatebuttonAspectRatioIcon();

            MediaItem.Builder mediaItemBuilder = new MediaItem.Builder()
                    .setUri(mPrefs.mediaUri)
                    .setMimeType(mPrefs.mediaType);
            String title;
            if (apiTitle != null) {
                title = apiTitle;
            } else {
                title = Utils.getFileName(PlayerActivity.this, mPrefs.mediaUri);
            }
            if (title != null) {
                final MediaMetadata mediaMetadata = new MediaMetadata.Builder()
                        .setTitle(title)
                        .setDisplayTitle(title)
                        .build();
                mediaItemBuilder.setMediaMetadata(mediaMetadata);
            }
            if (apiAccess && apiSubs.size() > 0) {
                mediaItemBuilder.setSubtitleConfigurations(apiSubs);
            } else if (mPrefs.subtitleUri != null && Utils.fileExists(this, mPrefs.subtitleUri)) {
                MediaItem.SubtitleConfiguration subtitle = SubtitleUtils.buildSubtitle(this, mPrefs.subtitleUri, null, true);
                mediaItemBuilder.setSubtitleConfigurations(Collections.singletonList(subtitle));
            }
            player.setMediaItem(mediaItemBuilder.build(), mPrefs.getPosition());

            try {
                if (loudnessEnhancer != null) {
                    loudnessEnhancer.release();
                }
                loudnessEnhancer = new LoudnessEnhancer(player.getAudioSessionId());
            } catch (Exception e) {
                e.printStackTrace();
            }

            notifyAudioSessionUpdate(true);

            videoLoading = true;

            updateLoading(true);

            if (mPrefs.getPosition() == 0L || apiAccess || apiAccessPartial || playlistMode) {
                // Launched by Lampa (playlist): always start playing, even when resuming.
                play = true;
            }

            if (playlistMode && playlistItems != null && playlistItems.size() > 0) {
                updateEpisodeUi();
            } else if (apiTitle != null) {
                titleView.setText(apiTitle);
            } else {
                titleView.setText(Utils.getFileName(this, mPrefs.mediaUri));
            }
            titleView.setVisibility(
                    titleView.getText() != null && titleView.getText().length() > 0
                            ? View.VISIBLE : View.GONE);

            updateButtons(true);

            ((DoubleTapPlayerView)playerView).setDoubleTapEnabled(true);

            if (!apiAccess) {
                if (nextUriThread != null) {
                    nextUriThread.interrupt();
                }
                nextUri = null;
                nextUriThread = new Thread(() -> {
                    Uri uri = findNext();
                    if (!Thread.currentThread().isInterrupted()) {
                        nextUri = uri;
                    }
                });
                nextUriThread.start();
            }

            player.setHandleAudioBecomingNoisy(!isTvBox);
//            mediaSession.setActive(true);
        } else {
            playerView.showController();
        }

        player.addListener(playerListener);
        player.prepare();

        if (restorePlayState) {
            restorePlayState = false;
            playerView.showController();
            playerView.setControllerShowTimeoutMs(PlayerActivity.CONTROLLER_TIMEOUT);
            player.setPlayWhenReady(true);
        }
    }

    // GitHub auto-update. The project publishes signed APKs as GitHub releases; the check runs in
    // the background a few seconds after the video has started, at most once a day, so it never
    // delays the beginning of an episode.

    private void checkForUpdates() {
        if (updateDialogVisible || isFinishing()) {
            return;
        }
        UpdateChecker.checkAsync(this, info -> {
            if (info == null || isFinishing()) {
                return;
            }
            if (!UpdateChecker.isNewer(info) || UpdateChecker.isSkipped(this, info)) {
                return;
            }
            showUpdateDialog(info, false);
        });
    }

    private void scheduleUpdateCheck() {
        if (updateCheckStarted || playerView == null || isFinishing()) {
            return;
        }
        updateCheckStarted = true;
        // Give the stream a few seconds to settle: the request must never compete with playback.
        playerView.postDelayed(() -> {
            if (!isFinishing()) {
                checkForUpdates();
            }
        }, UPDATE_CHECK_DELAY_MS);
    }

    private Dialog createPlayerDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_player);
        return dialog;
    }

    /**
     * Translucent panel in the player's own style: rounded dark background over the dimmed
     * video, white text and the same focus-ring buttons as the audio-track chips.
     */
    private void layoutPlayerDialog(final Dialog dialog) {
        final Window window = dialog.getWindow();
        if (window == null) {
            return;
        }
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(0.55f);
        window.setGravity(Gravity.CENTER);
        final DisplayMetrics metrics = getResources().getDisplayMetrics();
        final int width = Math.min((int) (metrics.widthPixels * 0.82f), Utils.dpToPx(760));
        window.setLayout(Math.max(width, Utils.dpToPx(320)), ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private Dialog showPlayerDialog(final String title, final CharSequence message,
                                    final String positiveText, final Runnable positiveAction,
                                    final String negativeText, final Runnable negativeAction,
                                    final boolean cancelable, final Runnable dismissAction,
                                    final Runnable cancelAction) {
        final Dialog dialog = createPlayerDialog();
        dialog.setCancelable(cancelable);
        final TextView titleView = dialog.findViewById(R.id.player_dialog_title);
        final TextView messageView = dialog.findViewById(R.id.player_dialog_message);
        final TextView positive = dialog.findViewById(R.id.player_dialog_positive);
        final TextView negative = dialog.findViewById(R.id.player_dialog_negative);
        titleView.setText(title);
        messageView.setText(message);
        final View.OnFocusChangeListener focusListener = (v, hasFocus) ->
                v.setBackgroundResource(hasFocus
                        ? R.drawable.bg_frame_active : R.drawable.bg_frame_idle);
        positive.setOnFocusChangeListener(focusListener);
        negative.setOnFocusChangeListener(focusListener);
        if (positiveText == null) {
            positive.setVisibility(View.GONE);
        } else {
            positive.setText(positiveText);
            positive.setOnClickListener(v -> {
                dialog.dismiss();
                if (positiveAction != null) {
                    positiveAction.run();
                }
            });
        }
        if (negativeText == null) {
            negative.setVisibility(View.GONE);
        } else {
            negative.setText(negativeText);
            negative.setOnClickListener(v -> {
                dialog.dismiss();
                if (negativeAction != null) {
                    negativeAction.run();
                }
            });
        }
        if (dismissAction != null) {
            dialog.setOnDismissListener(d -> dismissAction.run());
        }
        if (cancelAction != null) {
            dialog.setOnCancelListener(d -> cancelAction.run());
        }
        dialog.show();
        layoutPlayerDialog(dialog);
        if (positive.getVisibility() == View.VISIBLE) {
            positive.requestFocus();
        } else if (negative.getVisibility() == View.VISIBLE) {
            negative.requestFocus();
        }
        return dialog;
    }

    private Dialog showProgressDialog(final String title) {
        final Dialog dialog = createPlayerDialog();
        dialog.setCancelable(false);
        final TextView titleView = dialog.findViewById(R.id.player_dialog_title);
        final TextView messageView = dialog.findViewById(R.id.player_dialog_message);
        final ProgressBar progress = dialog.findViewById(R.id.player_dialog_progress);
        final View buttons = dialog.findViewById(R.id.player_dialog_buttons);
        titleView.setText(title);
        messageView.setText("Загрузка… 0 %");
        buttons.setVisibility(View.GONE);
        progress.setProgress(0);
        progress.setVisibility(View.VISIBLE);
        dialog.show();
        layoutPlayerDialog(dialog);
        return dialog;
    }

    private void showUpdateDialog(final UpdateChecker.UpdateInfo info, final boolean force) {
        if (updateDialogVisible || isFinishing()) {
            return;
        }
        updateDialogVisible = true;
        final StringBuilder message = new StringBuilder();
        message.append("Установлена версия ").append(UpdateChecker.installedVersion());
        message.append("\nДоступна версия ").append(info.versionLabel);
        if (info.notes != null && info.notes.length() > 0) {
            message.append("\n\n").append(info.notes);
        }
        showPlayerDialog("Доступно обновление", message,
                "Обновить", () -> startUpdateDownload(info),
                "Позже", () -> {
                    if (!force) {
                        UpdateChecker.skip(this, info);
                    }
                },
                true,
                () -> updateDialogVisible = false,
                () -> {
                    if (!force) {
                        UpdateChecker.skip(this, info);
                    }
                });
    }

    private void startUpdateDownload(final UpdateChecker.UpdateInfo info) {
        if (isFinishing()) {
            return;
        }
        if (!UpdateChecker.canInstall(this)) {
            // The system installer needs "install unknown apps" for this package; the download
            // continues automatically when the user comes back from the settings screen.
            pendingUpdate = info;
            showPlayerDialog("Нужно разрешение",
                    "Разрешите установку приложений из «Lampa Player», затем вернитесь "
                            + "в плеер — загрузка обновления начнётся автоматически.",
                    "Открыть настройки", () -> UpdateChecker.openUnknownSourcesSettings(this),
                    "Отмена", () -> pendingUpdate = null,
                    true, null, () -> pendingUpdate = null);
            return;
        }
        showDownloadProgress(info);
    }

    private void showDownloadProgress(final UpdateChecker.UpdateInfo info) {
        final Dialog dialog = showProgressDialog("Обновление до " + info.versionLabel);
        final TextView label = dialog.findViewById(R.id.player_dialog_message);
        final ProgressBar progress = dialog.findViewById(R.id.player_dialog_progress);

        final int[] lastPercent = {-1};
        new Thread(() -> {
            try {
                final File apk = UpdateChecker.download(this, info, (done, total) -> {
                    if (total <= 0) {
                        return;
                    }
                    final int percent = (int) (done * 100 / total);
                    if (percent == lastPercent[0]) {
                        return;
                    }
                    lastPercent[0] = percent;
                    runOnUiThread(() -> {
                        if (!isFinishing() && dialog.isShowing()) {
                            progress.setProgress(percent);
                            label.setText("Загрузка… " + percent + " %");
                        }
                    });
                });
                runOnUiThread(() -> {
                    dialog.dismiss();
                    launchInstaller(apk);
                });
            } catch (final Exception e) {
                runOnUiThread(() -> {
                    dialog.dismiss();
                    showUpdateError("Не удалось скачать обновление: " + e.getMessage());
                });
            }
        }, "update-download").start();
    }

    private void launchInstaller(final File apk) {
        if (isFinishing()) {
            return;
        }
        try {
            UpdateChecker.install(this, apk);
        } catch (Exception e) {
            showUpdateError("Не удалось запустить установку: " + e.getMessage());
        }
    }

    private void showUpdateError(final String text) {
        if (isFinishing()) {
            return;
        }
        showPlayerDialog("Обновление", text, "Закрыть", null, null, null,
                true, null, null);
    }

    /** Debug helper: `--ez demo_update true` opens the update dialog for the latest release. */
    private void showDemoUpdate() {
        UpdateChecker.checkAsync(this, info -> {
            if (info != null) {
                showUpdateDialog(info, true);
            } else if (playerView != null) {
                Utils.showText(playerView, "Релиз на GitHub не найден");
            }
        });
    }

    private void savePlayer() {
        if (player != null) {
            mPrefs.updateBrightness(mBrightnessControl.currentBrightnessLevel);
            mPrefs.updateOrientation();

            if (haveMedia) {
                // Prevent overwriting temporarily inaccessible media position
                if (player.isCurrentMediaItemSeekable()) {
                    mPrefs.updatePosition(player.getCurrentPosition());
                }
                mPrefs.updateMeta(getSelectedTrack(C.TRACK_TYPE_AUDIO),
                        getSelectedTrack(C.TRACK_TYPE_TEXT),
                        playerView.getResizeMode(),
                        playerView.getVideoSurfaceView().getScaleX(),
                        player.getPlaybackParameters().speed);
            }
        }
    }

    public void releasePlayer() {
        releasePlayer(true);
    }

    public void releasePlayer(boolean save) {
        if (save) {
            savePlayer();
        }

        if (player != null) {
            notifyAudioSessionUpdate(false);

//            mediaSession.setActive(false);
            if (mediaSession != null) {
                mediaSession.release();
            }

            if (player.isPlaying() && restorePlayStateAllowed) {
                restorePlayState = true;
            }
            player.removeListener(playerListener);
            player.clearMediaItems();
            player.release();
            player = null;
        }
        titleView.setVisibility(View.GONE);
        updateButtons(false);

    }

    private static final long LARGE_SEEK_MS = 30000;
    private View currentVideoSurfaceView;

    private final Runnable videoSurfaceRecreateRunnable = new Runnable() {
        @Override
        public void run() {
            recreateVideoSurface();
        }
    };

    private void scheduleVideoSurfaceRecreate() {
        playerView.removeCallbacks(videoSurfaceRecreateRunnable);
        playerView.postDelayed(videoSurfaceRecreateRunnable, 300);
    }

    // The TV's PQ engine gets stuck dropping ~2/3 of frames after a big seek and only recovers
    // when the video pipeline (surface) is recreated. Recreating the surface automatically gives
    // the same effect as restarting the video, without re-opening the stream.
    private void recreateVideoSurface() {
        try {
            if (currentVideoSurfaceView == null) {
                currentVideoSurfaceView = playerView.getVideoSurfaceView();
            }
            final View old = currentVideoSurfaceView;
            if (old == null || !(old.getParent() instanceof ViewGroup)) {
                return;
            }
            final ViewGroup parent = (ViewGroup) old.getParent();
            final int index = parent.indexOfChild(old);
            final ViewGroup.LayoutParams lp = old.getLayoutParams();
            if (player != null) {
                player.setVideoSurface(null);
            }
            parent.removeView(old);
            if (old instanceof android.view.TextureView) {
                final android.view.TextureView tv = new android.view.TextureView(this);
                tv.setLayoutParams(lp != null ? lp : new ViewGroup.LayoutParams(-1, -1));
                parent.addView(tv, Math.min(index, parent.getChildCount()));
                currentVideoSurfaceView = tv;
                tv.setSurfaceTextureListener(new android.view.TextureView.SurfaceTextureListener() {
                    @Override public void onSurfaceTextureAvailable(android.graphics.SurfaceTexture st, int w, int h) {
                        if (player != null) player.setVideoSurface(new android.view.Surface(st));
                        android.util.Log.i("JustPCM", "video surface re-created after large seek (texture)");
                    }
                    @Override public void onSurfaceTextureSizeChanged(android.graphics.SurfaceTexture st, int w, int h) {}
                    @Override public boolean onSurfaceTextureDestroyed(android.graphics.SurfaceTexture st) { return true; }
                    @Override public void onSurfaceTextureUpdated(android.graphics.SurfaceTexture st) {}
                });
            } else {
                final android.view.SurfaceView sv = new android.view.SurfaceView(this);
                sv.setLayoutParams(lp != null ? lp : new ViewGroup.LayoutParams(-1, -1));
                parent.addView(sv, Math.min(index, parent.getChildCount()));
                currentVideoSurfaceView = sv;
                sv.getHolder().addCallback(new android.view.SurfaceHolder.Callback() {
                    @Override public void surfaceCreated(android.view.SurfaceHolder holder) {
                        if (player != null) player.setVideoSurface(holder.getSurface());
                        android.util.Log.i("JustPCM", "video surface re-created after large seek");
                    }
                    @Override public void surfaceChanged(android.view.SurfaceHolder holder, int format, int width, int height) {}
                    @Override public void surfaceDestroyed(android.view.SurfaceHolder holder) {}
                });
            }
        } catch (Throwable t) {
            android.util.Log.w("JustPCM", "recreateVideoSurface failed", t);
        }
    }

    // The streaming server behind Lampa's torrent links exposes files as /stream?link=..&index=N.
    // A HEAD request answers with an ETag holding the hex-encoded file name, e.g.
    // ".../Severance.S01E01.Good.News.About.Hell...mkv", so the episode list can be rebuilt when
    // Lampa hands over a single item only.
    private volatile boolean episodeScanRunning = false;

    private static byte[] hexToBytes(String hex) {
        int len = hex.length();
        byte[] out = new byte[len / 2];
        for (int i = 0; i + 1 < len; i += 2) {
            out[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4)
                    + Character.digit(hex.charAt(i + 1), 16));
        }
        return out;
    }

    private void maybeScanEpisodes(final Uri dataUri) {
        if (dataUri == null || episodeScanRunning) {
            return;
        }
        final String url = dataUri.toString();
        if (!url.contains("/stream") || !url.contains("link=") || !url.contains("index=")) {
            return;
        }
        episodeScanRunning = true;
        new Thread(() -> {
            try {
                final java.util.regex.Matcher idx = java.util.regex.Pattern
                        .compile("([?&])index=(\\d+)").matcher(url);
                if (!idx.find()) {
                    return;
                }
                final String base = url.substring(0, idx.start(2)) + "%d" + url.substring(idx.end(2));
                final java.util.regex.Pattern namePattern = java.util.regex.Pattern
                        .compile("(?i)S(\\d{1,2})[ ._-]?E(\\d{1,3})");
                final ArrayList<Bundle> found = new ArrayList<>();
                int misses = 0;
                for (int i = 1; i <= 40 && misses < 5; i++) {
                    final String itemUrl = String.format(base, i);
                    long length = -1;
                    String etag = null;
                    java.net.HttpURLConnection connection = null;
                    try {
                        connection = (java.net.HttpURLConnection) new java.net.URL(itemUrl).openConnection();
                        connection.setRequestMethod("HEAD");
                        connection.setConnectTimeout(4000);
                        connection.setReadTimeout(4000);
                        connection.setRequestProperty("User-Agent", "LampaPlayer");
                        if (connection.getResponseCode() == 200) {
                            length = connection.getContentLengthLong();
                            etag = connection.getHeaderField("ETag");
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        if (connection != null) {
                            connection.disconnect();
                        }
                    }
                    if (length > 0 && etag != null) {
                        misses = 0;
                        Bundle item = new Bundle();
                        item.putString("uri", itemUrl);
                        try {
                            String name = new String(hexToBytes(etag.trim().replace("\"", "")),
                                    java.nio.charset.StandardCharsets.UTF_8);
                            java.util.regex.Matcher nameMatch = namePattern.matcher(name);
                            if (nameMatch.find()) {
                                item.putString("episode_title", "S" + nameMatch.group(1) + "E" + nameMatch.group(2));
                                item.putInt("season", Integer.parseInt(nameMatch.group(1)));
                                item.putInt("episode", Integer.parseInt(nameMatch.group(2)));
                            }
                        } catch (Throwable ignored) {
                        }
                        if (item.getString("episode_title") == null) {
                            item.putString("episode_title", "Серия " + i);
                        }
                        found.add(item);
                    } else {
                        misses++;
                    }
                }
                if (found.size() > 1) {
                    playerView.post(() -> {
                        playlistItems = found;
                        playlistMode = true;
                        playlistIndex = 0;
                        for (int i = 0; i < found.size(); i++) {
                            if (url.equals(found.get(i).getString("uri"))) {
                                playlistIndex = i;
                                break;
                            }
                        }
                        if (lampaEpisodeTitle != null && lampaSeason > 0 && lampaEpisode > 0) {
                            for (Bundle discovered : found) {
                                if (discovered.getInt("season", -1) == lampaSeason
                                        && discovered.getInt("episode", -1) == lampaEpisode) {
                                    discovered.putString("episode_title", lampaEpisodeTitle);
                                    break;
                                }
                            }
                        }
                        updateEpisodeUi();
                        android.util.Log.i("JustLampa", "episodes discovered: " + found.size());
                    });
                }
            } catch (Throwable t) {
                android.util.Log.w("JustLampa", "episode scan failed", t);
            } finally {
                episodeScanRunning = false;
            }
        }, "episode-scan").start();
    }

    private boolean EpisodeRowFocused(View episodeRowView, View prev, View next) {
        View focus = episodeRowView.findFocus();
        return focus != null && (focus == prev || focus == next);
    }
    private void resetIdleHide() {
        if (playerView == null) {
            return;
        }
        playerView.removeCallbacks(idleHide);
        playerView.postDelayed(idleHide, IDLE_HIDE_MS);
    }

    private final Runnable idleHide = new Runnable() {
        @Override
        public void run() {
            if (playerView != null && controllerVisible) {
                controlZone = -1;
                stopKnobFrames();
                playerView.hideController();
            }
        }
    };
    private void cycleResizeMode() {
        if (playerView == null) {
            return;
        }
        playerView.setScale(1.f);
        final int current = playerView.getResizeMode();
        final int next;
        final int textRes;
        if (current == AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
            next = AspectRatioFrameLayout.RESIZE_MODE_FILL;
            textRes = R.string.frame_stretch;
        } else if (current == AspectRatioFrameLayout.RESIZE_MODE_FILL) {
            next = AspectRatioFrameLayout.RESIZE_MODE_FIT;
            textRes = R.string.frame_fit;
        } else {
            next = AspectRatioFrameLayout.RESIZE_MODE_ZOOM;
            textRes = R.string.frame_crop;
        }
        playerView.setResizeMode(next);
        mPrefs.resizeMode = next;
        Utils.showText(playerView, getString(textRes));
    }

    private void updateFrameButtonIcon(ImageButton frameButton) {
        if (frameButton == null || playerView == null) {
            return;
        }
        final int mode = playerView.getResizeMode();
        if (mode == AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
            frameButton.setImageResource(R.drawable.ic_fit_screen_24dp);
        } else if (mode == AspectRatioFrameLayout.RESIZE_MODE_FILL) {
            frameButton.setImageResource(R.drawable.ic_stretch_24dp);
        } else {
            frameButton.setImageResource(R.drawable.ic_aspect_ratio_24dp);
        }
    }
    private void applyControlZone(boolean episodesExist) {
        playerView.setControllerShowTimeoutMs(-1);
        final View playPause = findViewById(R.id.exo_play_pause);
        final View timeline = playerView.findViewById(R.id.timeline_container);
        final View episodeRowView = playerView.findViewById(R.id.episode_row);
        if (episodeRowView != null) {
            episodeRowView.setVisibility(View.GONE);
        }
        if (playPause != null) {
            playPause.setBackgroundResource(controlZone == 0
                    ? R.drawable.bg_ring_active : R.drawable.bg_ring_idle);
        }
        if (timeline != null) {
            timeline.setBackground(null);
        }
        if (timeBar != null) {
            timeBar.setScrubberColor(android.graphics.Color.TRANSPARENT);
        }
        startKnobFrames();
        if (audioTracksRow != null) {
            if (controlZone == 2) {
                populateAudioTracksRow();
                audioTracksRow.setVisibility(View.VISIBLE);
                highlightAudioChip(audioZoneIndex);
            } else {
                audioTracksRow.setVisibility(View.GONE);
            }
        }
        if (modeRow != null) {
            if (controlZone == 3) {
                populateModeRow();
                modeRow.setVisibility(View.VISIBLE);
                modeZoneIndex = Math.max(0, Math.min(modeZoneIndex,
                        modeContainer != null ? modeContainer.getChildCount() - 1 : 0));
                highlightModeChip(modeZoneIndex);
            } else {
                modeRow.setVisibility(View.GONE);
            }
        }
        if (controlZone == 0 && playPause != null) {
            playPause.requestFocus();
        } else if (controlZone == 1 && timeline != null) {
            timeline.requestFocus();
        } else if (controlZone == 2 && audioTracksContainer != null
                && audioTracksContainer.getChildCount() > audioZoneIndex) {
            audioTracksContainer.getChildAt(audioZoneIndex).requestFocus();
        } else if (controlZone == 3 && modeContainer != null
                && modeContainer.getChildCount() > modeZoneIndex) {
            modeContainer.getChildAt(modeZoneIndex).requestFocus();
        }
    }
    private void startKnobFrames() {
        if (playerView != null) {
            playerView.removeCallbacks(knobFrame);
            playerView.post(knobFrame);
        }
    }

    private void stopKnobFrames() {
        if (playerView != null) {
            playerView.removeCallbacks(knobFrame);
        }
        hideKnob();
    }

    private void hideKnob() {
        if (playerView == null) {
            return;
        }
        View knob = playerView.findViewById(R.id.timeline_knob);
        if (knob != null && knob.getVisibility() == View.VISIBLE) {
            knob.animate().cancel();
            knob.setAlpha(1f);
            knob.setVisibility(View.INVISIBLE);
        }
        View marker = playerView.findViewById(R.id.timeline_marker);
        if (marker != null && marker.getVisibility() == View.VISIBLE) {
            marker.animate().cancel();
            marker.setAlpha(1f);
            marker.setVisibility(View.INVISIBLE);
        }
    }

    private final Runnable knobFrame = new Runnable() {
        @Override
        public void run() {
            if (playerView == null) {
                return;
            }
            if (!controllerVisible) {
                hideKnob();
                return;
            }
            if (!playerView.isControllerFullyVisible()) {
                // Fade-in is still running: keep the loop alive so the marker appears
                // as soon as the controls are fully on screen.
                hideKnob();
                playerView.postOnAnimation(this);
                return;
            }
            final View knob = playerView.findViewById(R.id.timeline_knob);
            final View marker = playerView.findViewById(R.id.timeline_marker);
            final View bar = playerView.findViewById(R.id.exo_progress);
            if (knob == null || marker == null || bar == null || timeBar == null) {
                return;
            }
            final long duration = player != null ? player.getDuration() : 0;
            final long position = player != null ? Math.max(0, player.getCurrentPosition()) : 0;
            // The marker must follow the line the time bar actually draws, not the raw padded
            // width: DefaultTimeBar insets its line by half the largest scrubber size (and draws
            // it with the configured bar gravity), so the two differ by ~10dp at both ends.
            timeBar.getBarBounds(timelineBarBounds);
            if (duration <= 0 || timelineBarBounds.width() <= 0) {
                knob.setVisibility(View.INVISIBLE);
                marker.setVisibility(View.INVISIBLE);
            } else {
                // Truncate exactly like DefaultTimeBar does for the played edge of the line.
                final long playedWidth =
                        (long) timelineBarBounds.width() * position / duration;
                final float x = bar.getLeft() + timelineBarBounds.left
                        + Math.min(playedWidth, timelineBarBounds.width());
                final float y = bar.getTop() + timelineBarBounds.centerY();
                knob.setX(x - knob.getWidth() / 2f);
                knob.setY(y - knob.getHeight() / 2f);
                marker.setX(x - marker.getWidth() / 2f);
                marker.setY(y - marker.getHeight() / 2f);

                // Selected: circle; otherwise the small rectangle.
                final View show = controlZone == 1 ? knob : marker;
                final View other = controlZone == 1 ? marker : knob;
                if (show.getVisibility() != View.VISIBLE) {
                    show.animate().cancel();
                    show.setAlpha(0f);
                    show.setVisibility(View.VISIBLE);
                    show.animate().alpha(1f).setDuration(180L).start();
                }
                if (other.getVisibility() == View.VISIBLE) {
                    other.setVisibility(View.INVISIBLE);
                }
            }
            playerView.postOnAnimation(this);
        }
    };
    private void highlightAudioChip(int index) {
        if (audioTracksContainer == null) {
            return;
        }
        for (int i = 0; i < audioTracksContainer.getChildCount(); i++) {
            audioTracksContainer.getChildAt(i).setBackgroundResource(i == index
                    ? R.drawable.bg_frame_active : R.drawable.bg_frame_idle);
        }
    }

    /** Horizontal frame mode list, reached with one more "down" after the audio track list. */
    private void populateModeRow() {
        if (modeContainer == null || playerView == null) {
            return;
        }
        modeContainer.removeAllViews();
        final float density = getResources().getDisplayMetrics().density;
        final int[] modes = {
                AspectRatioFrameLayout.RESIZE_MODE_FIT,
                AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                AspectRatioFrameLayout.RESIZE_MODE_FILL
        };
        final int[] labels = {R.string.frame_fit, R.string.frame_crop, R.string.frame_stretch};
        final int current = playerView.getResizeMode();
        for (int i = 0; i < modes.length; i++) {
            final int mode = modes[i];
            final int chipIndex = i;
            final TextView chip = new TextView(this);
            final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd((int) (8 * density));
            chip.setLayoutParams(lp);
            chip.setText(labels[i]);
            chip.setTextSize(15f);
            chip.setTextColor(0xFFFFFFFF);
            chip.setPadding((int) (12 * density), (int) (6 * density),
                    (int) (12 * density), (int) (6 * density));
            chip.setBackgroundResource(i == modeZoneIndex
                    ? R.drawable.bg_frame_active : R.drawable.bg_frame_idle);
            chip.setFocusable(true);
            if (mode == current) {
                chip.setTypeface(null, android.graphics.Typeface.BOLD);
                chip.setPaintFlags(chip.getPaintFlags()
                        | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            } else {
                chip.setTypeface(null, android.graphics.Typeface.NORMAL);
                chip.setPaintFlags(chip.getPaintFlags()
                        & ~android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            }
            chip.setOnFocusChangeListener((v, hasFocus) ->
                    v.setAlpha(hasFocus ? 1f : 0.85f));
            chip.setOnClickListener(v -> {
                modeZoneIndex = chipIndex;
                applyResizeMode(mode);
                populateModeRow();
                highlightModeChip(modeZoneIndex);
                if (modeContainer.getChildCount() > modeZoneIndex) {
                    modeContainer.getChildAt(modeZoneIndex).requestFocus();
                }
            });
            modeContainer.addView(chip);
        }
    }

    private void highlightModeChip(int index) {
        if (modeContainer == null) {
            return;
        }
        for (int i = 0; i < modeContainer.getChildCount(); i++) {
            modeContainer.getChildAt(i).setBackgroundResource(i == index
                    ? R.drawable.bg_frame_active : R.drawable.bg_frame_idle);
        }
    }

    /** Applies the frame mode picked in the list (the touch button cycles through the same modes). */
    private void applyResizeMode(final int mode) {
        if (playerView == null) {
            return;
        }
        playerView.setScale(1.f);
        playerView.setResizeMode(mode);
        mPrefs.resizeMode = mode;
        updateFrameButtonIcon(findViewById(R.id.button_frame));
        resetIdleHide();
    }

    private int currentResizeModeIndex() {
        final int mode = playerView != null ? playerView.getResizeMode() : mPrefs.resizeMode;
        if (mode == AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
            return 1;
        }
        if (mode == AspectRatioFrameLayout.RESIZE_MODE_FILL) {
            return 2;
        }
        return 0;
    }

    private void playZoneAction(boolean episodesExist) {
        if (controlZone == 0) {
            dispatchPlayPause();
        } else if (controlZone == 3 && modeContainer != null
                && modeContainer.getChildCount() > modeZoneIndex) {
            modeContainer.getChildAt(modeZoneIndex).performClick();
        } else if (controlZone == 2 && audioTracksContainer != null
                && audioTracksContainer.getChildCount() > audioZoneIndex) {
            audioTracksContainer.getChildAt(audioZoneIndex).performClick();
        }
    }
    private Bundle currentPlaylistItem() {
        if (playlistItems == null || playlistIndex < 0 || playlistIndex >= playlistItems.size()) {
            return null;
        }
        return playlistItems.get(playlistIndex);
    }

    private void updateEpisodeUi() {
        if (playerView != null) {
            View row = playerView.findViewById(R.id.episode_row);
            if (row != null) {
                // Episode switching was removed from the UI: never show that row again.
                row.setVisibility(View.GONE);
            }
        }
        if (episodeLabelView == null) {
            return;
        }
        if (!playlistMode || playlistItems == null) {
            episodeLabelView.setText("");
            return;
        }
        final Bundle item = currentPlaylistItem();
        String episodeName = null;
        String prefix = "";
        if (item != null) {
            final String episodeTitle = item.getString("episode_title");
            final String itemTitle = item.getString("title");
            // Lampa names an episode it has no real title for "Серия 1". That placeholder only
            // repeats the episode number, so it is never used as the displayed name.
            episodeName = (episodeTitle == null || isEpisodeNumberPlaceholder(episodeTitle))
                    ? itemTitle : episodeTitle;
            if (isEpisodeNumberPlaceholder(episodeName)
                    || (episodeName != null && playlistTitle != null
                    && episodeName.equalsIgnoreCase(playlistTitle))) {
                episodeName = null;
            }
            final int season = item.getInt("season", -1);
            final int episode = item.getInt("episode", -1);
            if (season > 0 && episode > 0) {
                prefix = String.format(java.util.Locale.getDefault(), "S%02dE%02d", season, episode);
            }
        }
        final String shortPrefix = prefix.trim();
        if (episodeName != null && episodeName.equalsIgnoreCase(shortPrefix)) {
            // The "name" is just the SxxEyy code again.
            episodeName = null;
        }
        final String rowText;
        if (episodeName == null || episodeName.length() == 0) {
            rowText = shortPrefix;
        } else if (shortPrefix.isEmpty()) {
            rowText = episodeName;
        } else {
            rowText = shortPrefix + "  ·  " + episodeName;
        }
        episodeLabelView.setText(rowText);
        if (titleView != null) {
            final StringBuilder header = new StringBuilder();
            if (playlistTitle != null && playlistTitle.length() > 0) {
                header.append(playlistTitle);
            }
            if (episodeName != null && episodeName.length() > 0) {
                if (header.length() > 0) {
                    header.append("  ·  ");
                }
                header.append(episodeName);
            }
            if (header.length() == 0) {
                header.append(shortPrefix);
            }
            titleView.setText(header);
            titleView.setVisibility(header.length() > 0 ? View.VISIBLE : View.GONE);
        }
        if (episodePrevButton != null) {
            episodePrevButton.setEnabled(playlistIndex > 0);
            episodePrevButton.setAlpha(playlistIndex > 0 ? 1f : 0.4f);
        }
        if (episodeNextButton != null) {
            boolean hasNext = playlistIndex < playlistItems.size() - 1;
            episodeNextButton.setEnabled(hasNext);
            episodeNextButton.setAlpha(hasNext ? 1f : 0.4f);
        }
    }

    /** Lampa's placeholder for an episode without a proper name: "Серия 5", "5 серия", "1-4 серия из 10". */
    private static final java.util.regex.Pattern EPISODE_NUMBER_NAME =
            java.util.regex.Pattern.compile(
                    "\\s*(?:(?:серия|эпизод|episode|series|seria)\\s*[№#]?\\s*\\d*"
                            + "(?:\\s*(?:из|of)\\s*\\d+)?"
                            + "|\\d+(?:\\s*[-—–]\\s*\\d+)?\\s*"
                            + "(?:серия|эпизод|episode|series|seria)(?:\\s*(?:из|of)\\s*\\d+)?"
                            + "|\\d+\\s*[xх]\\s*\\d+(?:\\s*[-—–]\\s*\\d+)?"
                            + "|s\\d+\\s*[-—–]?\\s*e\\d+)\\s*[.,:;!—–-]*\\s*",
                    java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.UNICODE_CASE);

    private static boolean isEpisodeNumberPlaceholder(String name) {
        return name != null && EPISODE_NUMBER_NAME.matcher(name).matches();
    }

    private void switchEpisode(int index) {
        if (!playlistMode || playlistItems == null || player == null) {
            return;
        }
        if (index < 0 || index >= playlistItems.size()) {
            return;
        }

        try {
            long position = player.getCurrentPosition();
            if (currentPlaylistItem() != null) {
                currentPlaylistItem().putInt("position_sec", (int) (position / 1000));
            }
            playlistIndex = index;
            Bundle item = currentPlaylistItem();
            String uriString = item != null ? item.getString("uri") : null;
            if (uriString == null) {
                return;
            }
            long startMs = item.containsKey("position_ms")
                    ? item.getLong("position_ms", 0)
                    : item.getInt("position_sec", 0) * 1000L;
            // Close the previous stream first: the streaming server tolerates one connection at a
            // time and otherwise answers the next request too late (SocketTimeoutException).
            player.stop();
            player.clearMediaItems();
            audioMemoryChecked = false;
            audioMemoryApplied = false;
            player.setMediaItem(MediaItem.fromUri(Uri.parse(uriString)));
            player.prepare();
            if (startMs > 0) {
                player.seekTo(startMs);
            }
            player.play();
            switchRetryPending = true;
            updateEpisodeUi();
            View playPause = playerView.findViewById(R.id.exo_play_pause);
            if (playPause != null) {
                playPause.requestFocus();
            }
            android.util.Log.i("JustLampa", "episode switched to index=" + index + " uri=" + uriString);
        } catch (Throwable t) {
            android.util.Log.w("JustLampa", "episode switch failed", t);
        }
    }

    private void reportCompletionToLampa() {
        try {
            long positionMs = player != null ? Math.max(0, player.getCurrentPosition()) : 0;
            long durationMs = player != null ? player.getDuration() : 0;
            final Intent result = new Intent();
            for (HashMap.Entry<String, String> e : lampaReportExtras.entrySet()) {
                result.putExtra(e.getKey(), e.getValue());
            }
            String uri = null;
            if (player != null && player.getCurrentMediaItem() != null
                    && player.getCurrentMediaItem().localConfiguration != null) {
                uri = String.valueOf(player.getCurrentMediaItem().localConfiguration.uri);
            }
            result.putExtra("uri", uri);
            result.putExtra("index", 0);
            result.putExtra("position_sec", (int) (positionMs / 1000));
            result.putExtra("duration_sec", durationMs > 0 ? (int) (durationMs / 1000) : 0);
            final int durationSec = durationMs > 0 ? (int) (durationMs / 1000) : 0;
            final int[] positions = new int[Math.max(1, lampaReportSize)];
            java.util.Arrays.fill(positions, -1);
            // "next / previous episode" means this one is done for Lampa: mark it watched,
            // otherwise it keeps "ended=false" and never advances.
            positions[0] = durationSec > 0 ? durationSec : (int) (positionMs / 1000);
            result.putExtra("positions_sec", positions);
            result.putExtra("end_by", "completion");
            setResult(RESULT_OK, result);
            playlistResultCallback.send(this, 0, result);
            delegatedToLampa = true;
            android.util.Log.i("JustLampa", "switch delegated to Lampa, pos=" + (positionMs / 1000) + "s");
        } catch (Throwable t) {
            android.util.Log.w("JustLampa", "delegate report failed", t);
        }
        finish();
    }
    private boolean completionHandled = false;

    /** End of the episode: tell Lampa it is finished and hand control back to it. */
    private void scheduleCompletion() {
        if (completionHandled || playerView == null) {
            return;
        }
        completionHandled = true;
        Utils.showText(playerView, getString(R.string.end_of_episode), 2500);
        playerView.postDelayed(() -> {
            sendPlaylistReport("completion");
            // The trailing "user" report from onPause/onStop must not overwrite the completion.
            pausedReportSent = true;
            if (player != null) {
                player.pause();
            }
            finish();
        }, 2500);
    }

    private void sendPlaylistReport(String endBy) {
        if (!playlistMode || playlistItems == null) {
            return;
        }
        try {
            final Intent result = new Intent();
            long position = 0;
            long duration = 0;
            String uri = null;
            if (player != null) {
                position = Math.max(0, player.getCurrentPosition());
                duration = player.getDuration();
                if (player.getCurrentMediaItem() != null
                        && player.getCurrentMediaItem().localConfiguration != null) {
                    uri = String.valueOf(player.getCurrentMediaItem().localConfiguration.uri);
                }
            }
            if (currentPlaylistItem() != null) {
                currentPlaylistItem().putInt("position_sec", (int) (position / 1000));
            }
            // Lampa's own playlist holds one item (the episode it launched), so the report must
            // carry exactly that many positions or Lampa drops it ("does not fit the playlist").
            final int reportSize = Math.max(1, lampaReportSize);
            final int[] positions = new int[reportSize];
            java.util.Arrays.fill(positions, -1);
            int launchedPositionSec = (int) (position / 1000);
            boolean stillOnLaunchedEpisode = true;
            if (playlistItems != null && currentPlaylistItem() != null) {
                final int curSeason = currentPlaylistItem().getInt("season", -1);
                final int curEpisode = currentPlaylistItem().getInt("episode", -1);
                stillOnLaunchedEpisode = (lampaSeason <= 0 || lampaEpisode <= 0)
                        || (curSeason == lampaSeason && curEpisode == lampaEpisode);
                if (!stillOnLaunchedEpisode) {
                    launchedPositionSec = -1;
                    for (Bundle candidate : playlistItems) {
                        if (candidate.getInt("season", -1) == lampaSeason
                                && candidate.getInt("episode", -1) == lampaEpisode) {
                            launchedPositionSec = candidate.getInt("position_sec", -1);
                            break;
                        }
                    }
                }
            }
            if ("completion".equals(endBy) && stillOnLaunchedEpisode && duration > 0) {
                // Completion must look like "watched to the end" to Lampa, otherwise it keeps
                // the item half-watched and never offers the next episode properly.
                launchedPositionSec = (int) (duration / 1000);
            }
            positions[0] = launchedPositionSec;
            for (HashMap.Entry<String, String> e : lampaReportExtras.entrySet()) {
                result.putExtra(e.getKey(), e.getValue());
            }
            result.putExtra("uri", uri);
            result.putExtra("index", 0);
            result.putExtra("position_sec", launchedPositionSec);
            result.putExtra("duration_sec",
                    stillOnLaunchedEpisode && duration > 0 ? (int) (duration / 1000) : 0);
            result.putExtra("positions_sec", positions);
            result.putExtra("end_by", endBy);
            setResult(RESULT_OK, result);
            if (playlistResultCallback != null) {
                playlistResultCallback.send(this, 0, result);
            }
            android.util.Log.i("JustLampa", "report end_by=" + endBy + " index=0 callback="
                    + (playlistResultCallback != null) + " size=" + reportSize
                    + " pos=" + launchedPositionSec + "s dur=" + result.getIntExtra("duration_sec", 0));
        } catch (Throwable t) {
            android.util.Log.w("JustLampa", "report failed", t);
        }
    }

    private void toggleAudioTracksRow() {
        if (audioTracksRow == null) {
            return;
        }
        if (audioTracksRow.getVisibility() == View.VISIBLE) {
            audioTracksRow.setVisibility(View.GONE);
            playerView.setControllerShowTimeoutMs(-1);
            return;
        }
        populateAudioTracksRow();
        audioTracksRow.setVisibility(View.VISIBLE);
        playerView.showController();
        playerView.setControllerShowTimeoutMs(-1);
        if (audioTracksContainer != null && audioTracksContainer.getChildCount() > 0) {
            audioTracksContainer.getChildAt(0).requestFocus();
        }
    }

    private void populateAudioTracksRow() {
        if (audioTracksContainer == null || player == null) {
            return;
        }
        audioTracksContainer.removeAllViews();
        final CustomDefaultTrackNameProvider nameProvider = new CustomDefaultTrackNameProvider(getResources());
        final float density = getResources().getDisplayMetrics().density;
        int added = 0;
        for (Tracks.Group group : player.getCurrentTracks().getGroups()) {
            if (group.getType() != C.TRACK_TYPE_AUDIO) {
                continue;
            }
            final TrackGroup trackGroup = group.getMediaTrackGroup();
            for (int i = 0; i < trackGroup.length; i++) {
                final Format format = trackGroup.getFormat(i);
                final int trackIndex = i;
                final int memoryIndex = added;
                final TextView chip = new TextView(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.setMarginEnd((int) (8 * density));
                chip.setLayoutParams(lp);
                chip.setText(nameProvider.getTrackName(format));
                chip.setTextSize(15f);
                chip.setTextColor(0xFFFFFFFF);
                chip.setPadding((int) (12 * density), (int) (6 * density),
                        (int) (12 * density), (int) (6 * density));
                chip.setBackgroundResource(R.drawable.bg_frame_idle);
                chip.setFocusable(true);
                final boolean trackSelected = group.isTrackSelected(trackIndex);
                if (trackSelected) {
                    chip.setTypeface(null, android.graphics.Typeface.BOLD);
                    chip.setPaintFlags(chip.getPaintFlags()
                            | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
                } else {
                    chip.setTypeface(null, android.graphics.Typeface.NORMAL);
                    chip.setPaintFlags(chip.getPaintFlags()
                            & ~android.graphics.Paint.UNDERLINE_TEXT_FLAG);
                }
                chip.setOnFocusChangeListener((v, hasFocus) ->
                        v.setAlpha(hasFocus ? 1f : 0.85f));
                chip.setOnClickListener(v -> {
                    if (trackSelector != null) {
                        trackSelector.setParameters(trackSelector.buildUponParameters()
                                .setOverrideForType(new TrackSelectionOverride(trackGroup, trackIndex)));
                    }
                    // Remember the choice for the next episode of this film/series.
                    rememberAudioChoice(format, memoryIndex);
                    playerView.postDelayed(this::populateAudioTracksRow, 200);
                });
                audioTracksContainer.addView(chip);
                added++;
            }
        }
        if (added == 0) {
            final TextView chip = new TextView(this);
            chip.setText("Нет других дорожек");
            chip.setTextSize(14f);
            chip.setTextColor(0xCCFFFFFF);
            chip.setPadding((int) (14 * density), (int) (8 * density),
                    (int) (14 * density), (int) (8 * density));
            audioTracksContainer.addView(chip);
        }
    }

    /**
     * Restores the audio track ("озвучка") that was picked for this film/series before. Lampa opens
     * every episode as a separate launch, so without this the default track is selected each time.
     * The stored choice is applied once per media item and never over a manual selection.
     */
    private void applyRememberedAudioTrack(final Tracks tracks) {
        if (audioMemoryChecked || player == null || trackSelector == null || trackMemory == null) {
            return;
        }
        final java.util.List<String> keys = audioMemoryKeys();
        TrackMemory.Choice choice = null;
        String matchedKey = null;
        for (String key : keys) {
            choice = trackMemory.recall(key);
            if (choice != null) {
                matchedKey = key;
                break;
            }
        }
        if (choice == null) {
            audioMemoryChecked = true;
            return;
        }
        int audioTracks = 0;
        for (Tracks.Group group : tracks.getGroups()) {
            if (group.getType() == C.TRACK_TYPE_AUDIO) {
                audioTracks += group.getMediaTrackGroup().length;
            }
        }
        if (audioTracks == 0) {
            // The track list is not ready yet: wait for the next onTracksChanged.
            return;
        }
        audioMemoryChecked = true;
        final AudioMatch match = findAudioMatch(tracks, choice);
        if (match == null) {
            android.util.Log.i("JustLampa", "remembered audio track is not in this file: " + choice);
            return;
        }
        // Already on the wanted voice-over: never re-set the override, the audio sink would be
        // reconfigured for nothing (and on this TV that costs a noticeable pause at start).
        audioMemoryApplied = true;
        if (match.selected) {
            android.util.Log.i("JustLampa", "audio track already selected: " + choice);
            return;
        }
        trackSelector.setParameters(trackSelector.buildUponParameters()
                .setOverrideForType(new TrackSelectionOverride(match.group, match.index)));
        android.util.Log.i("JustLampa", "audio track restored for " + matchedKey + ": " + choice);
    }

    private static final class AudioMatch {
        final TrackGroup group;
        final int index;
        final boolean selected;

        AudioMatch(TrackGroup group, int index, boolean selected) {
            this.group = group;
            this.index = index;
            this.selected = selected;
        }
    }

    /**
     * Finds the same озвучка in the current file: by label first (it names the voice-over),
     * then by track language/id, and only as a last resort by order.
     */
    private AudioMatch findAudioMatch(final Tracks tracks, final TrackMemory.Choice choice) {
        TrackGroup bestGroup = null;
        int bestTrackIndex = -1;
        boolean bestSelected = false;
        int bestScore = 0;
        int audioIndex = 0;
        for (Tracks.Group group : tracks.getGroups()) {
            if (group.getType() != C.TRACK_TYPE_AUDIO) {
                continue;
            }
            final TrackGroup trackGroup = group.getMediaTrackGroup();
            for (int i = 0; i < trackGroup.length; i++, audioIndex++) {
                final Format format = trackGroup.getFormat(i);
                final boolean sameLanguage = choice.language != null
                        && choice.language.equalsIgnoreCase(format.language);
                int score = 0;
                if (!isBlank(choice.label) && choice.label.equalsIgnoreCase(format.label)) {
                    score += 100 + (sameLanguage ? 20 : 0);
                } else if (!isBlank(choice.id) && choice.id.equals(format.id)) {
                    score += 40 + (sameLanguage ? 10 : 0);
                } else if (sameLanguage) {
                    score += 10;
                }
                if (choice.index == audioIndex) {
                    score += 5;
                }
                if (score > bestScore) {
                    bestScore = score;
                    bestGroup = trackGroup;
                    bestTrackIndex = i;
                    bestSelected = group.isTrackSelected(i);
                }
            }
        }
        if (bestGroup == null || bestScore <= 0) {
            return null;
        }
        return new AudioMatch(bestGroup, bestTrackIndex, bestSelected);
    }

    private void rememberAudioChoice(final Format format, final int index) {
        if (trackMemory == null) {
            return;
        }
        final java.util.List<String> keys = audioMemoryKeys();
        if (keys.isEmpty()) {
            return;
        }
        for (String key : keys) {
            trackMemory.remember(key, format, index);
        }
        audioMemoryChecked = true;
        android.util.Log.i("JustLampa", "audio track remembered for " + keys
                + ": label=" + format.label + " language=" + format.language + " index=" + index);
    }

    /**
     * Keys that identify a film/series across episodes and launches: the title Lampa sends, the
     * torrent <code>link</code>, or a normalized file name.
     */
    private java.util.List<String> audioMemoryKeys() {
        final java.util.ArrayList<String> keys = new java.util.ArrayList<>(3);
        addTitleKey(keys, playlistTitle);
        addTitleKey(keys, apiTitle);
        final Uri uri = mPrefs.mediaUri;
        if (uri != null) {
            try {
                final String link = uri.getQueryParameter("link");
                if (!isBlank(link)) {
                    keys.add("link:" + link);
                }
            } catch (Throwable ignored) {
            }
            if (keys.isEmpty()) {
                final String fileName = Utils.getFileName(this, uri);
                if (fileName != null) {
                    final String normalized = normalizeMediaName(fileName);
                    if (normalized.length() > 0) {
                        keys.add("file:" + normalized);
                    }
                }
            }
        }
        return keys;
    }

    private static void addTitleKey(final java.util.List<String> keys, final String title) {
        if (isBlank(title) || isEpisodeNumberPlaceholder(title)) {
            return;
        }
        final String key = "title:" + title.trim().toLowerCase(java.util.Locale.ROOT);
        if (!keys.contains(key)) {
            keys.add(key);
        }
    }

    /** Drops the episode number from a file name, so every episode maps to one series key. */
    private static String normalizeMediaName(final String name) {
        String normalized = name.toLowerCase(java.util.Locale.ROOT);
        normalized = normalized.replaceAll("\\.(mkv|mp4|m4v|avi|mov|ts|m2ts|webm|wmv)$", " ");
        normalized = normalized.replaceAll("(?iu)\\bs\\s*\\d{1,2}\\s*[-—–]?\\s*e\\s*\\d{1,3}\\b", " ");
        normalized = normalized.replaceAll("(?iu)\\b\\d{1,2}\\s*[xх]\\s*\\d{1,3}\\b", " ");
        normalized = normalized.replaceAll("(?iu)(серия|эпизод|episode)\\s*\\d+", " ");
        normalized = normalized.replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
        return normalized.replaceAll("\\s+", " ");
    }

    private static boolean isBlank(final String value) {
        return value == null || value.trim().length() == 0;
    }

    private class PlayerListener implements Player.Listener {
        private int sourceErrorRetries = 0;
        @Override
        public void onPositionDiscontinuity(Player.PositionInfo oldPosition, Player.PositionInfo newPosition, int reason) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK
                    && Math.abs(newPosition.positionMs - oldPosition.positionMs) > LARGE_SEEK_MS) {
                scheduleVideoSurfaceRecreate();
            }
        }

        @Override
        public void onTracksChanged(Tracks tracks) {
            applyRememberedAudioTrack(tracks);
            populateAudioTracksRow();
            checkUnsupportedVideoFormat(tracks);
        }

        /**
         * Some legacy formats (VC-1 on this TV, and other codecs the firmware cannot decode)
         * have no renderer at all. Instead of silently playing audio only, tell the user that the
         * format is no longer supported.
         */
        private void checkUnsupportedVideoFormat(Tracks tracks) {
            if (formatNoticeShown || player == null) {
                return;
            }
            boolean hasVideo = false;
            boolean unsupportedVideo = false;
            for (Tracks.Group group : tracks.getGroups()) {
                if (group.getType() != C.TRACK_TYPE_VIDEO) {
                    continue;
                }
                hasVideo = true;
                if (!group.isSupported()) {
                    unsupportedVideo = true;
                }
            }
            if (hasVideo && unsupportedVideo) {
                showUnsupportedFormatNotice();
            }
        }

        private void showUnsupportedFormatNotice() {
            if (formatNoticeShown || playerView == null) {
                return;
            }
            formatNoticeShown = true;
            android.util.Log.i("JustLampa", "unsupported video format, showing notice");
            silencePlayback();
            showOverlayNotice(getString(R.string.format_unsupported));
        }

        private void showPlaybackFailedNotice() {
            if (formatNoticeShown || playerView == null) {
                return;
            }
            formatNoticeShown = true;
            android.util.Log.i("JustLampa", "playback failed, showing notice");
            silencePlayback();
            showOverlayNotice(getString(R.string.playback_failed));
        }

        private void silencePlayback() {
            if (player != null) {
                // Mute as well as pause: the TV keeps a hardware audio pipeline alive for a
                // moment after pause, and a retry must not bring the audio back.
                player.setPlayWhenReady(false);
                player.pause();
                player.setVolume(0f);
            }
            if (playerView != null) {
                playerView.setCustomErrorMessage(null);
            }
        }

        private void showOverlayNotice(String text) {
            FrameLayout overlay = new FrameLayout(PlayerActivity.this);
            overlay.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            overlay.setFocusable(false);
            overlay.setClickable(false);
            TextView notice = new TextView(PlayerActivity.this);
            notice.setText(text);
            notice.setTextColor(0xFFFFFFFF);
            notice.setTextSize(24);
            notice.setGravity(android.view.Gravity.CENTER);
            notice.setPadding(48, 32, 48, 32);
            notice.setBackgroundResource(R.drawable.exo_rounded_rectangle);
            overlay.addView(notice, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    android.view.Gravity.CENTER));
            ViewGroup root = PlayerActivity.this.findViewById(R.id.coordinatorLayout);
            if (root != null) {
                root.addView(overlay);
            }
        }



        @Override
        public void onAudioSessionIdChanged(int audioSessionId) {
            try {
                if (loudnessEnhancer != null) {
                    loudnessEnhancer.release();
                }
                loudnessEnhancer = new LoudnessEnhancer(audioSessionId);
            } catch (Exception e) {
                e.printStackTrace();
            }
            notifyAudioSessionUpdate(true);
        }

        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            if (formatNoticeShown && isPlaying && player != null) {
                // Nothing may start playing again behind the unsupported-format notice.
                player.pause();
                player.setVolume(0f);
            }
            playerView.setKeepScreenOn(isPlaying);
            if (isPlaying) {
                switchRetryPending = false;
                sourceErrorRetries = 0;
                if (playerView != null) {
                    playerView.setCustomErrorMessage(null);
                }
                // Check for a new release only once the episode is actually playing.
                scheduleUpdateCheck();
            }


            if (Utils.isPiPSupported(PlayerActivity.this)) {
                if (isPlaying) {
                    updatePictureInPictureActions(R.drawable.ic_pause_24dp, R.string.exo_controls_pause_description, CONTROL_TYPE_PAUSE, REQUEST_PAUSE);
                } else {
                    updatePictureInPictureActions(R.drawable.ic_play_arrow_24dp, R.string.exo_controls_play_description, CONTROL_TYPE_PLAY, REQUEST_PLAY);
                }
            }

            if (!isScrubbing) {
                if (isPlaying) {
                    if (shortControllerTimeout) {
                        playerView.setControllerShowTimeoutMs(CONTROLLER_TIMEOUT / 3);
                        shortControllerTimeout = false;
                        restoreControllerTimeout = true;
                    } else {
                        playerView.setControllerShowTimeoutMs(CONTROLLER_TIMEOUT);
                    }
                } else {
                    playerView.setControllerShowTimeoutMs(-1);
                }
            }

            if (!isPlaying) {
                PlayerActivity.locked = false;
            }
        }

        @SuppressLint("SourceLockedOrientationActivity")
        @Override
        public void onPlaybackStateChanged(int state) {
            boolean isNearEnd = false;
            final long duration = player.getDuration();
            if (duration != C.TIME_UNSET) {
                final long position = player.getCurrentPosition();
                if (position + 4000 >= duration) {
                    isNearEnd = true;
                }
            }
            setEndControlsVisible(haveMedia && (state == Player.STATE_ENDED || isNearEnd));
            if (state == Player.STATE_ENDED && playlistMode) {
                // Auto-next is off on purpose: only the episode launched by Lampa is known to it,
                // so the next one must be started by Lampa to get a correct timecode.
                scheduleCompletion();
            }

            if (state == Player.STATE_READY) {
                frameRendered = true;

                if (videoLoading) {
                    videoLoading = false;

                    if (mPrefs.orientation == Utils.Orientation.UNSPECIFIED) {
                        mPrefs.orientation = Utils.getNextOrientation(mPrefs.orientation);
                        Utils.setOrientation(PlayerActivity.this, mPrefs.orientation);
                    }

                    final Format format = player.getVideoFormat();

                    if (format != null) {
                        if (!isTvBox && mPrefs.orientation == Utils.Orientation.VIDEO) {
                            if (Utils.isPortrait(format)) {
                                PlayerActivity.this.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
                            } else {
                                PlayerActivity.this.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                            }
                            updateButtonRotation();
                        }

                        updateSubtitleViewMargin(format);
                    }

                    if (duration != C.TIME_UNSET && duration > TimeUnit.MINUTES.toMillis(20)) {
                        timeBar.setKeyTimeIncrement(TimeUnit.MINUTES.toMillis(1));
                    } else {
                        timeBar.setKeyCountIncrement(20);
                    }

                    boolean switched = false;
                    if (mPrefs.frameRateMatching) {
                        if (play) {
                            if (displayManager == null) {
                                displayManager = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
                            }
                            if (displayListener == null) {
                                displayListener = new DisplayManager.DisplayListener() {
                                    @Override
                                    public void onDisplayAdded(int displayId) {

                                    }

                                    @Override
                                    public void onDisplayRemoved(int displayId) {

                                    }

                                    @Override
                                    public void onDisplayChanged(int displayId) {
                                        if (play) {
                                            play = false;
                                            displayManager.unregisterDisplayListener(this);
                                            if (player != null) {
                                                player.play();
                                            }
                                            if (playerView != null) {
                                                playerView.hideController();
                                            }
                                        }
                                    }
                                };
                            }
                            displayManager.registerDisplayListener(displayListener, null);
                        }
                        switched = Utils.switchFrameRate(PlayerActivity.this, mPrefs.mediaUri, play);
                    }
                    if (!switched) {
                        if (displayManager != null) {
                            displayManager.unregisterDisplayListener(displayListener);
                        }
                        if (play) {
                            play = false;
                            player.play();
                            playerView.hideController();
                        }
                    }

                    updateLoading(false);

                    if (mPrefs.speed <= 0.99f || mPrefs.speed >= 1.01f) {
                        player.setPlaybackSpeed(mPrefs.speed);
                    }
                    if (!apiAccess) {
                        // A per-title audio choice (if any) wins over the global "last track" pref.
                        setSelectedTracks(mPrefs.subtitleTrackId,
                                audioMemoryApplied ? null : mPrefs.audioTrackId);
                    }
                }
            } else if (state == Player.STATE_ENDED) {
                playbackFinished = true;
                if (apiAccess) {
                    finish();
                }
            }
        }

        @Override
        public void onPlayerError(PlaybackException error) {
            if (formatNoticeShown) {
                // The format notice is on screen; never retry or resume behind it.
                return;
            }
            if (error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED) {
                // The firmware advertises a codec that cannot be instantiated (VC-1 on this TV);
                // do not retry and do not fall back to audio only.
                showUnsupportedFormatNotice();
                return;
            }
            android.util.Log.e("JustLampa", "player error: " + error.getErrorCodeName()
                    + " / " + error.getMessage());
            if (switchRetryPending) {
                switchRetryPending = false;
                android.util.Log.w("JustLampa", "episode switch failed, retrying: " + error.getMessage());
                if (playerView != null) {
                    playerView.postDelayed(() -> {
                        if (player != null) {
                            player.prepare();
                            player.play();
                        }
                    }, 2500);
                }
                return;
            }
            if (error instanceof ExoPlaybackException) {
                final ExoPlaybackException exoPlaybackException = (ExoPlaybackException) error;
                if (exoPlaybackException.type == ExoPlaybackException.TYPE_SOURCE
                        && sourceErrorRetries < 5 && player != null) {
                    // Streaming sources hiccup (CDN timeouts): reconnect from the same position.
                    sourceErrorRetries++;
                    final long retryDelay = sourceErrorRetries == 1 ? 300L
                            : 1500L * (sourceErrorRetries - 1);
                    final MediaItem failedItem = player.getCurrentMediaItem();
                    long currentPosition = Math.max(0, player.getCurrentPosition());
                    if (currentPosition > 0 && !retriedFromStart) {
                        // A broken container often cannot be opened at a resume position (the
                        // seek reads past EOF); start over so the tracks can still be parsed.
                        retriedFromStart = true;
                        currentPosition = 0;
                    }
                    final long retryPosition = currentPosition;
                    android.util.Log.w("JustLampa", "source error, retry #" + sourceErrorRetries
                            + " in " + retryDelay + "ms at " + (retryPosition / 1000) + "s");
                    updateLoading(true);
                    if (playerView != null) {
                        playerView.setCustomErrorMessage("Переподключение…");
                    }
                    playerView.postDelayed(() -> {
                        if (player != null && failedItem != null) {
                            player.setMediaItem(failedItem, retryPosition);
                            player.prepare();
                            player.play();
                        }
                    }, retryDelay);
                    return;
                }
            }
            updateLoading(false);
            if (error instanceof ExoPlaybackException) {
                final ExoPlaybackException exoPlaybackException = (ExoPlaybackException) error;
                if (exoPlaybackException.type == ExoPlaybackException.TYPE_SOURCE) {
                    // Out of retries: keep the player on screen with a message instead of closing
                    // silently (the user can still go back).
                    retriedFromStart = false;
                    showPlaybackFailedNotice();
                    return;
                }
                if (controllerVisible && controllerVisibleFully) {
                    showError(exoPlaybackException);
                } else {
                    errorToShow = exoPlaybackException;
                }
            }
        }
    }

    private void enableRotation() {
        try {
            if (Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION) == 0) {
                Settings.System.putInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 1);
                restoreOrientationLock = true;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    boolean useMediaStore() {
        final int targetSdkVersion = getApplicationContext().getApplicationInfo().targetSdkVersion;
        return (isTvBox && Build.VERSION.SDK_INT >= 30 && targetSdkVersion >= 30 && mPrefs.fileAccess.equals("auto")) || mPrefs.fileAccess.equals("mediastore");
    }

    private void openFile(Uri pickerInitialUri) {
        if (useMediaStore()) {
            Intent intent = new Intent(this, MediaStoreChooserActivity.class);
            startActivityForResult(intent, REQUEST_CHOOSER_VIDEO_MEDIASTORE);
        } else if ((isTvBox && mPrefs.fileAccess.equals("auto")) || mPrefs.fileAccess.equals("legacy")) {
            Utils.alternativeChooser(this, pickerInitialUri, true);
        } else {
            enableRotation();

            if (pickerInitialUri == null || Utils.isSupportedNetworkUri(pickerInitialUri)) {
                pickerInitialUri = Utils.getMoviesFolderUri();
            }

            final Intent intent = createBaseFileIntent(Intent.ACTION_OPEN_DOCUMENT, pickerInitialUri);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("video/*");
            intent.putExtra(Intent.EXTRA_MIME_TYPES, Utils.supportedMimeTypesVideo);

            if (Build.VERSION.SDK_INT < 30) {
                final ComponentName systemComponentName = Utils.getSystemComponent(this, intent);
                if (systemComponentName != null) {
                    intent.setComponent(systemComponentName);
                }
            }

            safelyStartActivityForResult(intent, REQUEST_CHOOSER_VIDEO);
        }
    }

    private void loadSubtitleFile(Uri pickerInitialUri) {
        Toast.makeText(PlayerActivity.this, R.string.open_subtitles, Toast.LENGTH_SHORT).show();
        final int targetSdkVersion = getApplicationContext().getApplicationInfo().targetSdkVersion;
        if ((isTvBox && Build.VERSION.SDK_INT >= 30 && targetSdkVersion >= 30 && mPrefs.fileAccess.equals("auto")) || mPrefs.fileAccess.equals("mediastore")) {
            Intent intent = new Intent(this, MediaStoreChooserActivity.class);
            intent.putExtra(MediaStoreChooserActivity.SUBTITLES, true);
            startActivityForResult(intent, REQUEST_CHOOSER_SUBTITLE_MEDIASTORE);
        } else if ((isTvBox && mPrefs.fileAccess.equals("auto")) || mPrefs.fileAccess.equals("legacy")) {
            Utils.alternativeChooser(this, pickerInitialUri, false);
        } else {
            enableRotation();

            final Intent intent = createBaseFileIntent(Intent.ACTION_OPEN_DOCUMENT, pickerInitialUri);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");

            final String[] supportedMimeTypes = {
                    MimeTypes.APPLICATION_SUBRIP,
                    MimeTypes.TEXT_SSA,
                    MimeTypes.TEXT_VTT,
                    MimeTypes.APPLICATION_TTML,
                    "text/*",
                    "application/octet-stream"
            };
            intent.putExtra(Intent.EXTRA_MIME_TYPES, supportedMimeTypes);

            if (Build.VERSION.SDK_INT < 30) {
                final ComponentName systemComponentName = Utils.getSystemComponent(this, intent);
                if (systemComponentName != null) {
                    intent.setComponent(systemComponentName);
                }
            }

            safelyStartActivityForResult(intent, REQUEST_CHOOSER_SUBTITLE);
        }
    }

    private void requestDirectoryAccess() {
        enableRotation();
        final Intent intent = createBaseFileIntent(Intent.ACTION_OPEN_DOCUMENT_TREE, Utils.getMoviesFolderUri());
        safelyStartActivityForResult(intent, REQUEST_CHOOSER_SCOPE_DIR);
    }

    private Intent createBaseFileIntent(final String action, final Uri initialUri) {
        final Intent intent = new Intent(action);

        // http://stackoverflow.com/a/31334967/1615876
        intent.putExtra("android.content.extra.SHOW_ADVANCED", true);

        if (Build.VERSION.SDK_INT >= 26 && initialUri != null) {
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, initialUri);
        }

        return intent;
    }

    void safelyStartActivityForResult(final Intent intent, final int code) {
        if (intent.resolveActivity(getPackageManager()) == null)
            showSnack(getText(R.string.error_files_missing).toString(), intent.toString());
        else
            startActivityForResult(intent, code);
    }

    private TrackGroup getTrackGroupFromFormatId(int trackType, String id) {
        if ((id == null && trackType == C.TRACK_TYPE_AUDIO ) || player == null) {
            return null;
        }
        for (Tracks.Group group : player.getCurrentTracks().getGroups()) {
            if (group.getType() == trackType) {
                final TrackGroup trackGroup = group.getMediaTrackGroup();
                final Format format = trackGroup.getFormat(0);
                if (Objects.equals(id, format.id)) {
                    return trackGroup;
                }
            }
        }
        return null;
    }

    public void setSelectedTracks(final String subtitleId, final String audioId) {
        if ("#none".equals(subtitleId)) {
            if (trackSelector == null) {
                return;
            }
            trackSelector.setParameters(trackSelector.buildUponParameters().setDisabledTextTrackSelectionFlags(C.SELECTION_FLAG_DEFAULT | C.SELECTION_FLAG_FORCED));
        }

        TrackGroup subtitleGroup = getTrackGroupFromFormatId(C.TRACK_TYPE_TEXT, subtitleId);
        TrackGroup audioGroup = getTrackGroupFromFormatId(C.TRACK_TYPE_AUDIO, audioId);

        TrackSelectionParameters.Builder overridesBuilder = new TrackSelectionParameters.Builder(this);
        TrackSelectionOverride trackSelectionOverride = null;
        final List<Integer> tracks = new ArrayList<>(); tracks.add(0);
        if (subtitleGroup != null) {
            trackSelectionOverride = new TrackSelectionOverride(subtitleGroup, tracks);
            overridesBuilder.addOverride(trackSelectionOverride);
        }
        if (audioGroup != null) {
            trackSelectionOverride = new TrackSelectionOverride(audioGroup, tracks);
            overridesBuilder.addOverride(trackSelectionOverride);
        }

        if (player != null) {
            TrackSelectionParameters.Builder trackSelectionParametersBuilder = player.getTrackSelectionParameters().buildUpon();
            if (trackSelectionOverride != null) {
                trackSelectionParametersBuilder.setOverrideForType(trackSelectionOverride);
            }
            player.setTrackSelectionParameters(trackSelectionParametersBuilder.build());
        }
    }

    private boolean hasOverrideType(final int trackType) {
        TrackSelectionParameters trackSelectionParameters = player.getTrackSelectionParameters();
        for (TrackSelectionOverride override : trackSelectionParameters.overrides.values()) {
            if (override.getType() == trackType)
                return true;
        }
        return false;
    }

    public String getSelectedTrack(final int trackType) {
        if (player == null) {
            return null;
        }
        Tracks tracks = player.getCurrentTracks();

        // Disabled (e.g. selected subtitle "None" - different than default)
        if (!tracks.isTypeSelected(trackType)) {
            return "#none";
        }

        // Audio track set to "Auto"
        if (trackType == C.TRACK_TYPE_AUDIO) {
            if (!hasOverrideType(C.TRACK_TYPE_AUDIO)) {
                return null;
            }
        }

        for (Tracks.Group group : tracks.getGroups()) {
            if (group.isSelected() && group.getType() == trackType) {
                Format format = group.getMediaTrackGroup().getFormat(0);
                return format.id;
            }
        }

        return null;
    }

    void setSubtitleTextSize() {
        setSubtitleTextSize(getResources().getConfiguration().orientation);
    }

    void setSubtitleTextSize(final int orientation) {
        // Tweak text size as fraction size doesn't work well in portrait
        final SubtitleView subtitleView = playerView.getSubtitleView();
        if (subtitleView != null) {
            final float size;
            if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
                size = SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * subtitlesScale;
            } else {
                DisplayMetrics metrics = getResources().getDisplayMetrics();
                float ratio = ((float)metrics.heightPixels / (float)metrics.widthPixels);
                if (ratio < 1)
                    ratio = 1 / ratio;
                size = SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * subtitlesScale / ratio;
            }

            subtitleView.setFractionalTextSize(size);
        }
    }

    void updateSubtitleViewMargin() {
        if (player == null) {
            return;
        }

        updateSubtitleViewMargin(player.getVideoFormat());
    }

    // Set margins to fix PGS aspect as subtitle view is outside of content frame
    void updateSubtitleViewMargin(Format format) {
        if (format == null) {
            return;
        }

        final Rational aspectVideo = Utils.getRational(format);
        final DisplayMetrics metrics = getResources().getDisplayMetrics();
        final Rational aspectDisplay = new Rational(metrics.widthPixels, metrics.heightPixels);

        int marginHorizontal = 0;
        int marginVertical = 0;

        if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) {
            if (aspectDisplay.floatValue() > aspectVideo.floatValue()) {
                // Left & right bars
                int videoWidth = metrics.heightPixels / aspectVideo.getDenominator() * aspectVideo.getNumerator();
                marginHorizontal = (metrics.widthPixels - videoWidth) / 2;
            }
        }

        Utils.setViewParams(playerView.getSubtitleView(), 0, 0, 0, 0,
                marginHorizontal, marginVertical, marginHorizontal, marginVertical);
    }

    void setSubtitleTextSizePiP() {
        final SubtitleView subtitleView = playerView.getSubtitleView();
        if (subtitleView != null)
            subtitleView.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * 2);
    }

    @TargetApi(26)
    boolean updatePictureInPictureActions(final int iconId, final int resTitle, final int controlType, final int requestCode) {
        try {
            final ArrayList<RemoteAction> actions = new ArrayList<>();
            final PendingIntent intent = PendingIntent.getBroadcast(PlayerActivity.this, requestCode,
                    new Intent(ACTION_MEDIA_CONTROL).putExtra(EXTRA_CONTROL_TYPE, controlType), PendingIntent.FLAG_IMMUTABLE);
            final Icon icon = Icon.createWithResource(PlayerActivity.this, iconId);
            final String title = getString(resTitle);
            actions.add(new RemoteAction(icon, title, title, intent));
            ((PictureInPictureParams.Builder) mPictureInPictureParamsBuilder).setActions(actions);
            setPictureInPictureParams(((PictureInPictureParams.Builder) mPictureInPictureParamsBuilder).build());
            return true;
        } catch (IllegalStateException e) {
            // On Samsung devices with Talkback active:
            // Caused by: java.lang.IllegalStateException: setPictureInPictureParams: Device doesn't support picture-in-picture mode.
            e.printStackTrace();
        }
        return false;
    }

    @RequiresApi(api = Build.VERSION_CODES.N)
    private boolean isInPip() {
        if (!Utils.isPiPSupported(this))
            return false;
        return isInPictureInPictureMode();
    }

    @RequiresApi(api = Build.VERSION_CODES.N)
    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        if (!isInPip()) {
            setSubtitleTextSize(newConfig.orientation);
        }
        updateSubtitleViewMargin();

        updateButtonRotation();
    }

    void showError(ExoPlaybackException error) {
        final String errorGeneral = error.getLocalizedMessage();
        String errorDetailed;

        switch (error.type) {
            case ExoPlaybackException.TYPE_SOURCE:
                errorDetailed = error.getSourceException().getLocalizedMessage();
                break;
            case ExoPlaybackException.TYPE_RENDERER:
                errorDetailed = error.getRendererException().getLocalizedMessage();
                break;
            case ExoPlaybackException.TYPE_UNEXPECTED:
                errorDetailed = error.getUnexpectedException().getLocalizedMessage();
                break;
            case ExoPlaybackException.TYPE_REMOTE:
            default:
                errorDetailed = errorGeneral;
                break;
        }

        showSnack(errorGeneral, errorDetailed);
    }

    void showSnack(final String textPrimary, final String textSecondary) {
        snackbar = Snackbar.make(coordinatorLayout, textPrimary, Snackbar.LENGTH_LONG);
        if (textSecondary != null) {
            snackbar.setAction(R.string.error_details, v -> {
                final AlertDialog.Builder builder = new AlertDialog.Builder(PlayerActivity.this);
                builder.setMessage(textSecondary);
                builder.setPositiveButton(android.R.string.ok, (dialogInterface, i) -> dialogInterface.dismiss());
                final AlertDialog dialog = builder.create();
                dialog.show();
            });
        }
        snackbar.setAnchorView(R.id.exo_bottom_bar);
        snackbar.show();
    }

    void reportScrubbing(long position) {
        final long diff = position - scrubbingStart;
        if (Math.abs(diff) > 1000) {
            scrubbingNoticeable = true;
        }
        if (scrubbingNoticeable) {
            playerView.clearIcon();
            playerView.setCustomErrorMessage(Utils.formatMilisSign(diff));
        }
        if (frameRendered) {
            frameRendered = false;
            if (player != null) {
                player.seekTo(position);
            }
        }
    }

    void updateSubtitleStyle(final Context context) {
        final CaptioningManager captioningManager = (CaptioningManager) getSystemService(Context.CAPTIONING_SERVICE);
        final SubtitleView subtitleView = playerView.getSubtitleView();
        final boolean isTablet = Utils.isTablet(context);
        subtitlesScale = SubtitleUtils.normalizeFontScale(captioningManager.getFontScale(), isTvBox || isTablet);
        if (subtitleView != null) {
            final CaptioningManager.CaptionStyle userStyle = captioningManager.getUserStyle();
            final CaptionStyleCompat userStyleCompat = CaptionStyleCompat.createFromCaptionStyle(userStyle);
            final CaptionStyleCompat captionStyle = new CaptionStyleCompat(
                    userStyle.hasForegroundColor() ? userStyleCompat.foregroundColor : Color.WHITE,
                    userStyle.hasBackgroundColor() ? userStyleCompat.backgroundColor : Color.TRANSPARENT,
                    userStyle.hasWindowColor() ? userStyleCompat.windowColor : Color.TRANSPARENT,
                    userStyle.hasEdgeType() ? userStyleCompat.edgeType : CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                    userStyle.hasEdgeColor() ? userStyleCompat.edgeColor : Color.BLACK,
                    Typeface.create(userStyleCompat.typeface != null ? userStyleCompat.typeface : Typeface.DEFAULT,
                            mPrefs.subtitleStyleBold ? Typeface.BOLD : Typeface.NORMAL));
            subtitleView.setStyle(captionStyle);
            subtitleView.setApplyEmbeddedStyles(mPrefs.subtitleStyleEmbedded);
            subtitleView.setBottomPaddingFraction(SubtitleView.DEFAULT_BOTTOM_PADDING_FRACTION * 2f / 3f);
        }
        setSubtitleTextSize();
    }

    void searchSubtitles() {
        if (mPrefs.mediaUri == null)
            return;

        if (Utils.isSupportedNetworkUri(mPrefs.mediaUri) && Utils.isProgressiveContainerUri(mPrefs.mediaUri)) {
            SubtitleUtils.clearCache(this);
            if (SubtitleFinder.isUriCompatible(mPrefs.mediaUri)) {
                subtitleFinder = new SubtitleFinder(PlayerActivity.this, mPrefs.mediaUri);
                subtitleFinder.start();
            }
            return;
        }

        if (mPrefs.scopeUri != null || isTvBox) {
            DocumentFile video = null;
            File videoRaw = null;
            final String scheme = mPrefs.mediaUri.getScheme();

            if (mPrefs.scopeUri != null) {
                if ("com.android.externalstorage.documents".equals(mPrefs.mediaUri.getHost()) ||
                        "org.courville.nova.provider".equals(mPrefs.mediaUri.getHost())) {
                    // Fast search based on path in uri
                    video = SubtitleUtils.findUriInScope(this, mPrefs.scopeUri, mPrefs.mediaUri);
                } else {
                    // Slow search based on matching metadata, no path in uri
                    // Provider "com.android.providers.media.documents" when using "Videos" tab in file picker
                    DocumentFile fileScope = DocumentFile.fromTreeUri(this, mPrefs.scopeUri);
                    DocumentFile fileMedia = DocumentFile.fromSingleUri(this, mPrefs.mediaUri);
                    video = SubtitleUtils.findDocInScope(fileScope, fileMedia);
                }
            } else if (ContentResolver.SCHEME_FILE.equals(scheme)) {
                videoRaw = new File(mPrefs.mediaUri.getSchemeSpecificPart());
                video = DocumentFile.fromFile(videoRaw);
            }

            if (video != null) {
                DocumentFile subtitle = null;
                if (mPrefs.scopeUri != null) {
                    subtitle = SubtitleUtils.findSubtitle(video);
                } else if (ContentResolver.SCHEME_FILE.equals(scheme)) {
                    File parentRaw = videoRaw.getParentFile();
                    DocumentFile dir = DocumentFile.fromFile(parentRaw);
                    subtitle = SubtitleUtils.findSubtitle(video, dir);
                }

                if (subtitle != null) {
                    handleSubtitles(subtitle.getUri());
                }
            }
        }
    }

    Uri findNext() {
        // TODO: Unify with searchSubtitles()
        if (mPrefs.scopeUri != null || isTvBox) {
            DocumentFile video = null;
            File videoRaw = null;

            if (!isTvBox && mPrefs.scopeUri != null) {
                if ("com.android.externalstorage.documents".equals(mPrefs.mediaUri.getHost())) {
                    // Fast search based on path in uri
                    video = SubtitleUtils.findUriInScope(this, mPrefs.scopeUri, mPrefs.mediaUri);
                } else {
                    // Slow search based on matching metadata, no path in uri
                    // Provider "com.android.providers.media.documents" when using "Videos" tab in file picker
                    DocumentFile fileScope = DocumentFile.fromTreeUri(this, mPrefs.scopeUri);
                    DocumentFile fileMedia = DocumentFile.fromSingleUri(this, mPrefs.mediaUri);
                    video = SubtitleUtils.findDocInScope(fileScope, fileMedia);
                }
            } else if (isTvBox) {
                videoRaw = new File(mPrefs.mediaUri.getSchemeSpecificPart());
                video = DocumentFile.fromFile(videoRaw);
            }

            if (video != null) {
                DocumentFile next;
                if (!isTvBox) {
                    next = SubtitleUtils.findNext(video);
                } else {
                    File parentRaw = videoRaw.getParentFile();
                    DocumentFile dir = DocumentFile.fromFile(parentRaw);
                    next = SubtitleUtils.findNext(video, dir);
                }
                if (next != null) {
                    return next.getUri();
                }
            }
        }
        return null;
    }

    void askForScope(boolean loadSubtitlesOnCancel, boolean skipToNextOnCancel) {
        final AlertDialog.Builder builder = new AlertDialog.Builder(PlayerActivity.this);
        builder.setMessage(String.format(getString(R.string.request_scope), getString(R.string.app_name)));
        builder.setPositiveButton(android.R.string.ok, (dialogInterface, i) -> requestDirectoryAccess()
        );
        builder.setNegativeButton(android.R.string.cancel, (dialog, which) -> {
            mPrefs.markScopeAsked();
            if (loadSubtitlesOnCancel) {
                loadSubtitleFile(mPrefs.mediaUri);
            }
            if (skipToNextOnCancel) {
                nextUri = findNext();
                if (nextUri != null) {
                    skipToNext();
                }
            }
        });
        final AlertDialog dialog = builder.create();
        dialog.show();
    }

    void resetHideCallbacks() {
        if (haveMedia && player != null && player.isPlaying()) {
            // Keep controller UI visible - alternative to resetHideCallbacks()
            playerView.setControllerShowTimeoutMs(PlayerActivity.CONTROLLER_TIMEOUT);
        }
    }

    private void updateLoading(final boolean enableLoading) {
        if (enableLoading) {
            exoPlayPause.setVisibility(View.GONE);
            loadingProgressBar.setVisibility(View.VISIBLE);
        } else {
            loadingProgressBar.setVisibility(View.GONE);
            exoPlayPause.setVisibility(View.VISIBLE);
            if (controllerVisible && controlZone == 0) {
                pendingInitialPlayFocus = false;
                exoPlayPause.requestFocus();
            }
            if (focusPlay) {
                focusPlay = false;
                exoPlayPause.requestFocus();
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.O)
    @Override
    protected void onUserLeaveHint() {
        if (mPrefs!= null && mPrefs.autoPiP && player != null && player.isPlaying() && Utils.isPiPSupported(this))
            enterPiP();
        else
            super.onUserLeaveHint();
    }

    @RequiresApi(api = Build.VERSION_CODES.O)
    private void enterPiP() {
        final AppOpsManager appOpsManager = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
        if (AppOpsManager.MODE_ALLOWED != appOpsManager.checkOpNoThrow(AppOpsManager.OPSTR_PICTURE_IN_PICTURE, android.os.Process.myUid(), getPackageName())) {
            final Intent intent = new Intent("android.settings.PICTURE_IN_PICTURE_SETTINGS", Uri.fromParts("package", getPackageName(), null));
            if (intent.resolveActivity(getPackageManager()) != null) {
                startActivity(intent);
            }
            return;
        }

        if (player == null) {
            return;
        }

        playerView.setControllerAutoShow(false);
        playerView.hideController();

        final Format format = player.getVideoFormat();

        if (format != null) {
            // https://github.com/google/ExoPlayer/issues/8611
            // TODO: Test/disable on Android 11+
            final View videoSurfaceView = playerView.getVideoSurfaceView();
            if (videoSurfaceView instanceof SurfaceView) {
                ((SurfaceView)videoSurfaceView).getHolder().setFixedSize(format.width, format.height);
            }

            Rational rational = Utils.getRational(format);
            if (Build.VERSION.SDK_INT >= 33 &&
                    getPackageManager().hasSystemFeature(FEATURE_EXPANDED_PICTURE_IN_PICTURE) &&
                    (rational.floatValue() > rationalLimitWide.floatValue() || rational.floatValue() < rationalLimitTall.floatValue())) {
                ((PictureInPictureParams.Builder)mPictureInPictureParamsBuilder).setExpandedAspectRatio(rational);
            }
            if (rational.floatValue() > rationalLimitWide.floatValue())
                rational = rationalLimitWide;
            else if (rational.floatValue() < rationalLimitTall.floatValue())
                rational = rationalLimitTall;

            ((PictureInPictureParams.Builder)mPictureInPictureParamsBuilder).setAspectRatio(rational);
        }
        enterPictureInPictureMode(((PictureInPictureParams.Builder)mPictureInPictureParamsBuilder).build());
    }

    void setEndControlsVisible(boolean visible) {
        // The ending delete / next buttons were removed from the control layout together with
        // the old bottom bar; nothing to show there any more.
    }

    void askDeleteMedia() {
        final AlertDialog.Builder builder = new AlertDialog.Builder(PlayerActivity.this);
        builder.setMessage(getString(R.string.delete_query));
        builder.setPositiveButton(R.string.delete_confirmation, (dialogInterface, i) -> {
            releasePlayer();
            deleteMedia();
            if (nextUri == null) {
                haveMedia = false;
                setEndControlsVisible(false);
                playerView.setControllerShowTimeoutMs(-1);
            } else {
                skipToNext();
            }
        });
        builder.setNegativeButton(android.R.string.cancel, (dialog, which) -> {});
        final AlertDialog dialog = builder.create();
        dialog.show();
    }

    void deleteMedia() {
        try {
            if (ContentResolver.SCHEME_CONTENT.equals(mPrefs.mediaUri.getScheme())) {
                DocumentsContract.deleteDocument(getContentResolver(), mPrefs.mediaUri);
            } else if (ContentResolver.SCHEME_FILE.equals(mPrefs.mediaUri.getScheme())) {
                final File file = new File(mPrefs.mediaUri.getSchemeSpecificPart());
                if (file.canWrite()) {
                    file.delete();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void dispatchPlayPause() {
        if (player == null)
            return;

        @Player.State int state = player.getPlaybackState();
        if (state == Player.STATE_IDLE || state == Player.STATE_ENDED || !player.getPlayWhenReady()) {
            shortControllerTimeout = true;
            androidx.media3.common.util.Util.handlePlayButtonAction(player);
        } else {
            androidx.media3.common.util.Util.handlePauseButtonAction(player);
        }
        // After play/pause the focus belongs to the timeline, not to the episode arrows.
        if (playerView != null) {
            View progressView = playerView.findViewById(R.id.exo_progress);
            if (progressView != null) {
                progressView.requestFocus();
            }
            playerView.setControllerShowTimeoutMs(-1);
        }
    }

    void skipToNext() {
        if (nextUri != null) {
            releasePlayer();
            mPrefs.updateMedia(this, nextUri, null);
            searchSubtitles();
            if (getIntent().getBooleanExtra("demo_end", false)) {
            // Debug: `--ez demo_end true` exercises the end-of-episode hand-over to Lampa.
            playerView.postDelayed(this::scheduleCompletion, 8000);
        }
        initializePlayer();
        }
    }

    void notifyAudioSessionUpdate(final boolean active) {
        final Intent intent = new Intent(active ? AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION
                : AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION);
        intent.putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.getAudioSessionId());
        intent.putExtra(AudioEffect.EXTRA_PACKAGE_NAME, getPackageName());
        if (active) {
            intent.putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MOVIE);
        }
        try {
            sendBroadcast(intent);
        } catch (SecurityException e) {
            e.printStackTrace();
        }
    }

    void updateButtons(final boolean enable) {
        if (buttonPiP != null) {
            Utils.setButtonEnabled(this, buttonPiP, enable);
        }
        Utils.setButtonEnabled(this, buttonAspectRatio, enable);
        if (isTvBox) {
            Utils.setButtonEnabled(this, exoSettings, true);
        } else {
            Utils.setButtonEnabled(this, exoSettings, enable);
        }
    }

    private void scaleStart() {
        isScaling = true;
        if (playerView.getResizeMode() != AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
            playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
        }
        scaleFactor = playerView.getVideoSurfaceView().getScaleX();
        playerView.removeCallbacks(playerView.textClearRunnable);
        playerView.clearIcon();
        playerView.setCustomErrorMessage((int)(scaleFactor * 100) + "%");
        playerView.hideController();
        isScaleStarting = true;
    }

    private void scale(boolean up) {
        if (up) {
            scaleFactor += 0.01;
        } else {
            scaleFactor -= 0.01;
        }
        scaleFactor = Utils.normalizeScaleFactor(scaleFactor, playerView.getScaleFit());
        playerView.setScale(scaleFactor);
        playerView.setCustomErrorMessage((int)(scaleFactor * 100) + "%");
    }

    private void scaleEnd() {
        isScaling = false;
        playerView.postDelayed(playerView.textClearRunnable, 200);
        if (player != null && !player.isPlaying()) {
            playerView.showController();
        }
        if (Math.abs(playerView.getScaleFit() - scaleFactor) < 0.01 / 2) {
            playerView.setScale(1.f);
            playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        }
        updatebuttonAspectRatioIcon();
    }

    private void updatebuttonAspectRatioIcon() {
        if (playerView.getResizeMode() == AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
            buttonAspectRatio.setImageResource(R.drawable.ic_fit_screen_24dp);
        } else {
            buttonAspectRatio.setImageResource(R.drawable.ic_aspect_ratio_24dp);
        }
    }

    private void updateButtonRotation() {
        boolean portrait = getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;
        boolean auto = false;
        try {
            auto = Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION) == 1;
        } catch (Settings.SettingNotFoundException e) {
            e.printStackTrace();
        }

        if (mPrefs.orientation == Utils.Orientation.VIDEO) {
            if (auto) {
                buttonRotation.setImageResource(R.drawable.ic_screen_lock_rotation_24dp);
            } else if (portrait) {
                buttonRotation.setImageResource(R.drawable.ic_screen_lock_portrait_24dp);
            } else {
                buttonRotation.setImageResource(R.drawable.ic_screen_lock_landscape_24dp);
            }
        } else {
            if (auto) {
                buttonRotation.setImageResource(R.drawable.ic_screen_rotation_24dp);
            } else if (portrait) {
                buttonRotation.setImageResource(R.drawable.ic_screen_portrait_24dp);
            } else {
                buttonRotation.setImageResource(R.drawable.ic_screen_landscape_24dp);
            }
        }
    }
}
