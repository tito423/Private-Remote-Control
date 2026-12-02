package app.privateserver.mobile;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.BidiFormatter;
import android.text.TextUtils;
import android.util.Base64;
import android.util.Rational;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.Tracks;
import androidx.media3.common.VideoSize;
import androidx.media3.common.text.Cue;
import androidx.media3.common.text.CueGroup;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.mediacodec.MediaCodecRenderer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.extractor.DefaultExtractorsFactory;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.CaptionStyleCompat;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.SubtitleView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;

import static app.privateserver.mobile.Design.*;

public final class MediaPlaybackActivity extends LocalizedActivity implements Player.Listener {
    private static final int SCALE = 1000;
    private static final long SKIP_MS = 10_000;
    private static final int[] ASPECT_MODES = {
        AspectRatioFrameLayout.RESIZE_MODE_FIT,
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
        AspectRatioFrameLayout.RESIZE_MODE_FILL,
        AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH,
        AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT,
    };
    private static final int[] ASPECT_LABELS = {R.string.aspect_fit, R.string.aspect_fill, R.string.aspect_stretch,
        R.string.aspect_full_width, R.string.aspect_original};
    private static final float[] SPEEDS = {0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f};

    private static final OkHttpClient HTTP = new OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS)
        .proxy(java.net.Proxy.NO_PROXY).followRedirects(false).followSslRedirects(false)
        .addInterceptor(MediaPlaybackActivity::signWithDeviceKey).build();

    /** Every player request (range reads included) carries its own device-key signature. */
    private static okhttp3.Response signWithDeviceKey(okhttp3.Interceptor.Chain chain) throws java.io.IOException {
        okhttp3.Request request = chain.request();
        okhttp3.HttpUrl url = request.url();
        String base = url.scheme() + "://" + url.host()
            + (url.port() != okhttp3.HttpUrl.defaultPort(url.scheme()) ? ":" + url.port() : "");
        String query = url.encodedQuery();
        String pathWithQuery = url.encodedPath() + (query == null ? "" : "?" + query);
        okhttp3.Request.Builder signed = request.newBuilder();
        for (java.util.Map.Entry<String, String> h : DeviceAuth.headers(base, request.method(), pathWithQuery).entrySet()) {
            signed.header(h.getKey(), h.getValue());
        }
        okhttp3.Response response = chain.proceed(signed.build());
        DeviceAuth.harvest(base, response.header("X-Auth-Next-Nonce"));
        return response;
    }

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService workers = Executors.newFixedThreadPool(2);
    private final Runnable tick = this::refresh;
    private final Runnable hideControls = () -> showControls(false);
    private final Runnable hideHud = this::clearHud;
    private final Runnable hideUnlock = this::clearUnlock;
    private final Runnable sleepTick = this::onSleepTriggered;

    private void clearHud() { if (gestureHud != null) gestureHud.setVisibility(View.GONE); }
    private void clearUnlock() { if (unlockPill != null) unlockPill.setVisibility(View.GONE); }

    private MediaPlaybackService service;
    private boolean bound;
    private ExoPlayer player;
    private Remote remote;
    private JSONObject item;
    private String url, bookmark;
    private boolean video, fullscreen, fullPortrait, scrubbing, resumePlaying = true;
    private boolean controlsLocked, backgroundAudio, inPip, transcodeReady, transcoding;
    private boolean stopped, pipClosed;
    private long leftPipAt; // when PiP ended while still visible (some phones send the close in that order)
    private boolean closePending;
    private final Runnable closePip = () -> { closePending = false; if (stopped && !inPip) closeFromPip(); };
    private long resumePosition, transcodeOffsetMs, knownDurationMs = C.TIME_UNSET;
    private long repeatA = C.TIME_UNSET, repeatB = C.TIME_UNSET;
    private long sleepDeadlineMs;
    private boolean sleepAtEnd;
    private float speed = 1f;
    private int repeatMode = Player.REPEAT_MODE_OFF; // OFF, ONE, ALL
    private int aspectIndex = 0;
    private int orientationMode = 0; // 0=auto, 1=landscape, 2=portrait
    private int transcodeAudioIndex = -1;
    private int videoWidth = 16, videoHeight = 9;
    private int subSizeIndex = 1, subColorIndex = 0, subBgIndex = 1;
    private long subOffsetMs = 0;

    private final List<JSONObject> playlist = new ArrayList<>();
    private final List<JSONObject> externalSubtitles = new ArrayList<>();
    private int playlistIndex = 0;

    private FrameLayout root, stage, gestureLayer, artworkLayer;
    private PlayerView videoView;
    private SubtitleView subtitleOverlay;
    private final List<Runnable> pendingSubTasks = new ArrayList<>();
    private LinearLayout titleBar, transport, timeline, actions, message, errorActions, badgeBar;
    private TextView titleText, subtitleInfo, elapsed, total, playButton, backButton, forwardButton;
    private TextView prevButton, nextButton, showFullscreen, messageText, gestureHud, unlockPill, seekBubble;
    private TextView speedChip, aspectChip, abChip, sleepBadge, transcodeBadge;
    private ProgressBar spinner;
    private SeekBar seek;
    private PlaybackException error;
    private AudioManager audioManager;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ((MediaPlaybackService.LocalBinder) binder).service();
            player = service.getPlayer();
            service.setBackgroundAllowed(!video || backgroundAudio);
            updateSessionActivity();
            attachPlayer();
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            service = null;
            player = null;
        }
    };

    static Intent intent(Context context, Remote remote, JSONObject item) {
        return new Intent(context, MediaPlaybackActivity.class)
            .putExtra("server", remote.base)
            .putExtra("item", item.toString());
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        DeviceAuth.init(this);
        Design.applyTheme(this);
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        loadSubtitlePrefs();
        if (!loadIntentItem(getIntent())) {
            finish();
            return;
        }
        if (state != null) {
            resumePosition = state.getLong("position", resumePosition);
            resumePlaying = state.getBoolean("playing", true);
            speed = state.getFloat("speed", 1f);
            repeatMode = state.getInt("repeat", Player.REPEAT_MODE_OFF);
            fullPortrait = state.getBoolean("full");
            aspectIndex = state.getInt("aspect", 0);
            orientationMode = state.getInt("orientation", 0);
            backgroundAudio = state.getBoolean("bgAudio", !video || AppSettings.videoInBackground());
            repeatA = state.getLong("repeatA", C.TIME_UNSET);
            repeatB = state.getLong("repeatB", C.TIME_UNSET);
        }
        createScreen();
        applyOrientation();
        applyLayout();
        Intent svc = new Intent(this, MediaPlaybackService.class);
        startService(svc);
        Intent bindIntent = new Intent(this, MediaPlaybackService.class)
            .setAction("app.privateserver.mobile.LOCAL_PLAYER");
        bound = bindService(bindIntent, connection, Context.BIND_AUTO_CREATE);
        fetchMediaContext();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (isSameItem(intent)) return; // e.g. the media notification: keep playing where it is
        if (intent.hasExtra("item") && loadIntentItem(intent)) {
            if (titleText != null) titleText.setText(BidiFormatter.getInstance(getResources().getConfiguration().getLocales().get(0)).unicodeWrap(item.optString("name")));
            updateMediaModeViews();
            fetchMediaContext();
            if (player != null) prepareCurrentSource(resumePosition, false);
            updateSessionActivity();
        }
    }

    private boolean isSameItem(Intent intent) {
        if (item == null || remote == null) return false;
        try {
            String raw = intent.getStringExtra("item");
            if (raw == null || !remote.base.equals(intent.getStringExtra("server"))) return false;
            return MediaQueue.key(item).equals(MediaQueue.key(new JSONObject(raw)));
        } catch (Exception invalid) {
            return false;
        }
    }

    /** The notification and the lock screen controls reopen this file, even after the app was closed. */
    private void updateSessionActivity() {
        if (service == null || remote == null || item == null) return;
        Intent open = intent(this, remote, item)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        service.setSessionActivity(PendingIntent.getActivity(this, 401, open,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    /** Next/previous file of the same kind from the folder the player was opened from. */
    private void switchTo(int delta) {
        java.util.List<JSONObject> queue = MediaQueue.items;
        int next = MediaQueue.index + delta;
        if (queue == null || next < 0 || next >= queue.size()) {
            showHud(delta > 0 ? getString(R.string.last_file) : getString(R.string.first_file));
            return;
        }
        MediaQueue.index = next;
        if (!setupCurrentItem(queue.get(next))) return;
        if (titleText != null) titleText.setText(BidiFormatter.getInstance(getResources().getConfiguration().getLocales().get(0)).unicodeWrap(item.optString("name")));
        updateMediaModeViews();
        fetchMediaContext();
        if (player != null) prepareCurrentSource(resumePosition, false);
        updateSessionActivity();
        showHud(getString(R.string.queue_position, next + 1, queue.size()));
    }

    private boolean loadIntentItem(Intent intent) {
        try {
            String srv = intent.getStringExtra("server");
            String raw = intent.getStringExtra("item");
            if (srv == null || raw == null) return false;
            remote = new Remote(srv);
            item = new JSONObject(raw);
            MediaQueue.validate(item);
            return setupCurrentItem(item);
        } catch (Exception invalid) {
            return false;
        }
    }

    private boolean setupCurrentItem(JSONObject target) {
        try {
            item = target;
            String kind = item.optString("kind");
            video = "video".equals(kind);
            if (!video && !"audio".equals(kind)) return false;
            if (!video || AppSettings.videoInBackground()) backgroundAudio = true;
            url = remote.media(item.getString("root"), item.getString("path"));
            byte[] identity = MessageDigest.getInstance("SHA-256")
                .digest((url + "\n" + item.optString("version")).getBytes(StandardCharsets.UTF_8));
            bookmark = Base64.encodeToString(identity, Base64.NO_WRAP);
            resumePosition = bookmarks().getLong(bookmark, 0L);
            transcoding = false;
            transcodeOffsetMs = 0;
            transcodeAudioIndex = -1;
            knownDurationMs = C.TIME_UNSET;
            repeatA = C.TIME_UNSET;
            repeatB = C.TIME_UNSET;
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void fetchMediaContext() {
        final String r = item.optString("root"), p = item.optString("path");
        workers.execute(() -> {
            try {
                JSONObject ctx = remote.mediaContext(r, p);
                JSONArray subs = ctx.optJSONArray("subtitles");
                JSONArray list = ctx.optJSONArray("playlist");
                int idx = ctx.optInt("index", 0);
                boolean canTranscode = ctx.optBoolean("transcodeReady", false);
                List<JSONObject> nextSubs = new ArrayList<>();
                if (subs != null) for (int i = 0; i < subs.length(); i++) {
                    JSONObject s = subs.optJSONObject(i);
                    if (s != null) nextSubs.add(s);
                }
                List<JSONObject> nextPlaylist = new ArrayList<>();
                if (list != null) for (int i = 0; i < list.length(); i++) {
                    JSONObject m = list.optJSONObject(i);
                    if (m != null) nextPlaylist.add(m);
                }
                ui.post(() -> {
                    if (isDestroyed() || isFinishing()) return;
                    if (!p.equals(item.optString("path"))) return;
                    transcodeReady = canTranscode;
                    externalSubtitles.clear();
                    externalSubtitles.addAll(nextSubs);
                    playlist.clear();
                    playlist.addAll(nextPlaylist);
                    playlistIndex = Math.max(0, Math.min(idx, Math.max(0, playlist.size() - 1)));
                    updatePlaylistUi();
                    // Re-attach external subtitles if found and playback hasn't advanced far yet
                    if (!externalSubtitles.isEmpty() && player != null && !transcoding) {
                        long pos = Math.max(resumePosition, player.getCurrentPosition());
                        boolean playing = player.getPlayWhenReady();
                        prepareCurrentSource(pos, false);
                        player.setPlayWhenReady(playing);
                    }
                });
            } catch (Exception ignored) {}
        });
    }

    private void attachPlayer() {
        if (player == null) return;
        player.removeListener(this);
        player.addListener(this);
        player.setPlaybackSpeed(speed);
        player.setRepeatMode(repeatMode == Player.REPEAT_MODE_ONE ? Player.REPEAT_MODE_ONE : Player.REPEAT_MODE_OFF);
        if (videoView != null) {
            videoView.setPlayer(video ? player : null);
            applyAspectMode();
            applySubtitleStyle();
        }
        MediaItem current = player.getCurrentMediaItem();
        boolean same = current != null && current.mediaId.equals(bookmark);
        if (!same) {
            prepareCurrentSource(resumePosition, false);
        }
        refresh();
    }

    private void prepareCurrentSource(long startPositionMs, boolean useTranscode) {
        if (player == null) return;
        transcoding = useTranscode;
        transcodeOffsetMs = useTranscode ? Math.max(0L, startPositionMs) : 0L;
        error = null;
        if (transcodeBadge != null) {
            transcodeBadge.setVisibility(transcoding ? View.VISIBLE : View.GONE);
        }

        String certificatePin = DeviceAuth.certificatePin(remote.base);
        if (certificatePin.isEmpty()) {
            error = new PlaybackException(getString(R.string.server_identity_mismatch), null, PlaybackException.ERROR_CODE_IO_UNSPECIFIED);
            refresh();
            return;
        }
        String host = Uri.parse(remote.base).getHost();
        OkHttpClient mediaHttp = HTTP.newBuilder().certificatePinner(new okhttp3.CertificatePinner.Builder()
            .add(host, "sha256/" + certificatePin).build()).build();
        OkHttpDataSource.Factory dataFactory = new OkHttpDataSource.Factory(mediaHttp);
        dataFactory.setDefaultRequestProperties(Collections.singletonMap("X-Private-Remote-Control", "1"));
        DefaultExtractorsFactory extractors = new DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true);
        DefaultMediaSourceFactory sourceFactory = new DefaultMediaSourceFactory(dataFactory, extractors);

        String targetUrl = useTranscode
            ? remote.transcode(item.optString("root"), item.optString("path"), startPositionMs / 1000.0, transcodeAudioIndex)
            : url;

        MediaItem.Builder itemBuilder = new MediaItem.Builder()
            .setMediaId(bookmark)
            .setUri(targetUrl)
            .setMediaMetadata(new MediaMetadata.Builder()
                .setTitle(item.optString("name"))
                .setArtist(getString(R.string.app_brand))
                .build());

        if (video && !externalSubtitles.isEmpty()) {
            List<MediaItem.SubtitleConfiguration> subConfigs = new ArrayList<>();
            for (JSONObject sub : externalSubtitles) {
                String ext = sub.optString("extension").toLowerCase(Locale.ROOT);
                String mime = "vtt".equals(ext) ? MimeTypes.TEXT_VTT
                    : ("ass".equals(ext) || "ssa".equals(ext)) ? MimeTypes.TEXT_SSA
                    : MimeTypes.APPLICATION_SUBRIP;
                String subUrl = remote.media(sub.optString("root"), sub.optString("path"));
                subConfigs.add(new MediaItem.SubtitleConfiguration.Builder(Uri.parse(subUrl))
                    .setMimeType(mime)
                    .setLanguage("ar")
                    .setLabel(sub.optString("name"))
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build());
            }
            itemBuilder.setSubtitleConfigurations(subConfigs);
        }

        MediaSource source = sourceFactory.createMediaSource(itemBuilder.build());
        player.setMediaSource(source, useTranscode ? 0L : Math.max(0L, startPositionMs));
        player.setPlayWhenReady(resumePlaying);
        player.prepare();
        refresh();
    }

    @Override protected void onPause() {
        if (player != null) rememberPosition();
        super.onPause();
    }

    @Override protected void onStop() {
        stopped = true;
        if (leftPipAt != 0 && SystemClock.uptimeMillis() - leftPipAt < 1500) {
            leftPipAt = 0;
            closeFromPip();
            super.onStop();
            return;
        }
        ui.removeCallbacks(tick);
        ui.removeCallbacks(hideControls);
        if (player != null) {
            rememberPosition();
            if (!isInPictureInPictureMode() && (!backgroundAudio && video)) {
                player.pause();
            }
            if (videoView != null) videoView.setPlayer(null);
            player.removeListener(this);
        }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        super.onStop();
    }

    @Override protected void onStart() {
        super.onStart();
        stopped = false;
        closePending = false;
        ui.removeCallbacks(closePip); // PiP was expanded (e.g. from the lock screen), not closed
        if (player != null) attachPlayer();
    }

    @Override protected void onDestroy() {
        // Some phones destroy a closed PiP window directly; a recreation or memory reclaim is not a close.
        if ((inPip || closePending) && !pipClosed && isFinishing() && !isChangingConfigurations()) stopPlayback();
        ui.removeCallbacksAndMessages(null);
        workers.shutdownNow();
        if (bound) {
            unbindService(connection);
            bound = false;
        }
        super.onDestroy();
    }

    @Override protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (video && !controlsLocked && player != null && player.isPlaying()
                && Build.VERSION.SDK_INT >= 26) {
            enterPip();
        }
    }

    private void enterPip() {
        if (Build.VERSION.SDK_INT < 26) {
            toast(getString(R.string.pip_minimum_android));
            return;
        }
        try {
            Rational aspect = new Rational(Math.max(1, videoWidth), Math.max(1, videoHeight));
            if (aspect.floatValue() < 0.42f) aspect = new Rational(1, 2);
            if (aspect.floatValue() > 2.38f) aspect = new Rational(238, 100);
            PictureInPictureParams params = new PictureInPictureParams.Builder()
                .setAspectRatio(aspect)
                .build();
            layoutForPip();
            if (!enterPictureInPictureMode(params)) restoreFromPip();
        } catch (Exception e) {
            restoreFromPip();
            toast(getString(R.string.cannot_open_pip));
        }
    }

    /**
     * The small window is shorter than the 62dp title bar plus the 148dp controls that frame the
     * video in portrait, so those margins left the video zero pixels tall: a black PiP window.
     * In PiP the video gets the whole window and every control is hidden.
     */
    private void layoutForPip() {
        if (stage == null) return;
        FrameLayout.LayoutParams bounds = (FrameLayout.LayoutParams) stage.getLayoutParams();
        bounds.topMargin = 0;
        bounds.bottomMargin = 0;
        bounds.setMarginEnd(0);
        stage.setLayoutParams(bounds);
        ui.removeCallbacks(hideControls);
        for (View chrome : new View[]{titleBar, transport, badgeBar, unlockPill, seekBubble, gestureHud}) {
            if (chrome != null) chrome.setVisibility(View.GONE);
        }
    }

    private void restoreFromPip() {
        if (titleBar != null) titleBar.setVisibility(View.VISIBLE);
        if (transport != null) transport.setVisibility(View.VISIBLE);
        if (badgeBar != null) badgeBar.setVisibility(View.VISIBLE);
        if (stage != null) applyLayout();
    }

    @Override public void onPictureInPictureModeChanged(boolean isInPip, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPip, newConfig);
        inPip = isInPip;
        if (isInPip) {
            layoutForPip();
            return;
        }
        if (stopped) {
            // Leaving PiP while not visible usually means the window was closed (its X, or dragged
            // away). But after the screen was off, a tap on the notification also leaves PiP before
            // onStart: wait for the lifecycle to settle, and onStart cancels the close.
            closePending = true;
            ui.postDelayed(closePip, 700);
            return;
        }
        leftPipAt = SystemClock.uptimeMillis();
        restoreFromPip();
    }

    @Override protected void onResume() {
        super.onResume();
        leftPipAt = 0; // PiP was expanded back to full screen
    }

    /** The PiP window was closed: stop the video instead of leaving its sound playing unseen. */
    private void closeFromPip() {
        if (pipClosed) return;
        stopPlayback();
        finishAndRemoveTask();
    }

    private void stopPlayback() {
        pipClosed = true;
        if (player != null) rememberPosition();
        if (service != null) service.shutdown();
        else if (player != null) player.pause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        if (player != null) rememberPosition();
        state.putLong("position", resumePosition);
        state.putBoolean("playing", resumePlaying);
        state.putFloat("speed", speed);
        state.putInt("repeat", repeatMode);
        state.putBoolean("full", fullPortrait);
        state.putInt("aspect", aspectIndex);
        state.putInt("orientation", orientationMode);
        state.putBoolean("bgAudio", backgroundAudio);
        state.putLong("repeatA", repeatA);
        state.putLong("repeatB", repeatB);
        super.onSaveInstanceState(state);
    }

    private SharedPreferences bookmarks() { return getSharedPreferences("playback-positions", MODE_PRIVATE); }
    private SharedPreferences subPrefs() { return getSharedPreferences("subtitle-prefs", MODE_PRIVATE); }

    private void loadSubtitlePrefs() {
        SharedPreferences p = subPrefs();
        subSizeIndex = p.getInt("size", 1);
        subColorIndex = p.getInt("color", 0);
        subBgIndex = p.getInt("bg", 1);
    }

    private long effectivePosition() {
        if (player == null) return resumePosition;
        return Math.max(0L, player.getCurrentPosition() + (transcoding ? transcodeOffsetMs : 0L));
    }

    private long effectiveDuration() {
        if (player == null) return knownDurationMs;
        long d = player.getDuration();
        if (d > 0 && d != C.TIME_UNSET) {
            knownDurationMs = transcoding ? Math.max(knownDurationMs, d + transcodeOffsetMs) : d;
            return knownDurationMs;
        }
        return knownDurationMs;
    }

    private void rememberPosition() {
        long duration = effectiveDuration(), position = effectivePosition();
        boolean ended = player.getPlaybackState() == Player.STATE_ENDED;
        resumePosition = ended || (duration > 0 && duration - position < 1500) ? 0 : position;
        resumePlaying = !ended && player.getPlayWhenReady();
        SharedPreferences.Editor save = bookmarks().edit();
        if (resumePosition < 1500) save.remove(bookmark);
        else save.putLong(bookmark, resumePosition);
        save.apply();
    }

    private void createScreen() {
        root = new FrameLayout(this);
        root.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        root.setBackgroundColor(BG);

        stage = new FrameLayout(this);
        stage.setBackgroundColor(video ? Color.BLACK : SURFACE);
        root.addView(stage, new FrameLayout.LayoutParams(-1, -1));

        videoView = new PlayerView(this);
        videoView.setUseController(false);
        videoView.setKeepScreenOn(false);
        if (videoView.getSubtitleView() != null) videoView.getSubtitleView().setVisibility(View.GONE);
        stage.addView(videoView, new FrameLayout.LayoutParams(-1, -1));

        subtitleOverlay = new SubtitleView(this);
        subtitleOverlay.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        stage.addView(subtitleOverlay, new FrameLayout.LayoutParams(-1, -1));

        artworkLayer = new FrameLayout(this);
        artworkLayer.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xff2e3f32, 0xff18261e, 0xff283324}));
        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(shape(this, RAISED, 34, LINE));
        badge.addView(new Icon(this, "audio", LIME), new FrameLayout.LayoutParams(d(58), d(58), Gravity.CENTER));
        artworkLayer.addView(badge, new FrameLayout.LayoutParams(d(114), d(114), Gravity.CENTER));
        stage.addView(artworkLayer, new FrameLayout.LayoutParams(-1, -1));

        gestureLayer = new FrameLayout(this);
        setupGestures(gestureLayer);
        stage.addView(gestureLayer, new FrameLayout.LayoutParams(-1, -1));

        // Translucent center gesture HUD (brightness / volume / seek / aspect / double-tap)
        gestureHud = new TextView(this);
        gestureHud.setTextColor(INK);
        gestureHud.setTextSize(16);
        gestureHud.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        gestureHud.setGravity(Gravity.CENTER);
        gestureHud.setPadding(d(18), d(10), d(18), d(10));
        gestureHud.setBackground(shape(this, 0xd8101813, 18, LINE));
        gestureHud.setVisibility(View.GONE);
        stage.addView(gestureHud, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        // Floating time bubble above seek bar
        seekBubble = new TextView(this);
        seekBubble.setTextColor(DARK);
        seekBubble.setTextSize(14);
        seekBubble.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        seekBubble.setPadding(d(14), d(6), d(14), d(6));
        seekBubble.setBackground(shape(this, LIME, 12, 0));
        seekBubble.setVisibility(View.GONE);
        FrameLayout.LayoutParams sbParams = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        sbParams.bottomMargin = d(136);
        root.addView(seekBubble, sbParams);

        // Top Title Bar
        titleBar = row();
        titleBar.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        titleBar.setPadding(d(10), d(6), d(10), d(6));
        titleBar.addView(iconBtn("back", getString(R.string.back), this::finish), new LinearLayout.LayoutParams(d(44), d(44)));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setPadding(d(10), 0, d(10), 0);
        titleText = text(BidiFormatter.getInstance(getResources().getConfiguration().getLocales().get(0)).unicodeWrap(item.optString("name")), 16, INK);
        titleText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleText.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        titleText.setSingleLine(true);
        titleText.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        titleCol.addView(titleText, -1, -2);
        subtitleInfo = text("", 11, MUTED);
        subtitleInfo.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        subtitleInfo.setSingleLine(true);
        titleCol.addView(subtitleInfo, -1, -2);
        titleBar.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1));

        if (video) {
            titleBar.addView(iconBtn("pip", getString(R.string.picture_in_picture), this::enterPip), marginEnd(d(42), d(42), d(4)));
            titleBar.addView(iconBtn("rotate", getString(R.string.rotate_screen), this::cycleOrientation), marginEnd(d(42), d(42), d(4)));
        }
        titleBar.addView(iconBtn("share", getString(R.string.share), () -> SharedPreview.share(this, remote, item)), marginEnd(d(42), d(42), d(4)));
        titleBar.addView(iconBtn("lock", getString(R.string.lock_controls), () -> setControlsLocked(true)), marginEnd(d(42), d(42), d(4)));
        titleBar.addView(iconBtn("settings", getString(R.string.settings), this::settings), new LinearLayout.LayoutParams(d(42), d(42)));
        root.addView(titleBar, new FrameLayout.LayoutParams(-1, d(62), Gravity.TOP));

        // Status badges strip under top bar (Sleep timer / A-B repeat / Transcode)
        badgeBar = row();
        badgeBar.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        badgeBar.setPadding(d(12), d(2), d(12), d(2));
        sleepBadge = pillBadge("", () -> showSleepDialog());
        abChip = pillBadge("", this::cycleAbRepeat);
        transcodeBadge = pillBadge(getString(R.string.aac_conversion), () -> toast(getString(R.string.aac_conversion_hint)));
        sleepBadge.setVisibility(View.GONE);
        abChip.setVisibility(View.GONE);
        transcodeBadge.setVisibility(View.GONE);
        badgeBar.addView(sleepBadge, marginEnd(-2, d(28), d(6)));
        badgeBar.addView(abChip, marginEnd(-2, d(28), d(6)));
        badgeBar.addView(transcodeBadge, new LinearLayout.LayoutParams(-2, d(28)));
        FrameLayout.LayoutParams badgeP = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        badgeP.topMargin = d(64);
        root.addView(badgeBar, badgeP);

        // Unlock pill shown only when controls are locked
        unlockPill = control(getString(R.string.controls_locked), true, () -> setControlsLocked(false));
        unlockPill.setPadding(d(18), d(8), d(18), d(8));
        unlockPill.setVisibility(View.GONE);
        FrameLayout.LayoutParams unlockP = new FrameLayout.LayoutParams(-2, d(46), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        unlockP.bottomMargin = d(28);
        root.addView(unlockPill, unlockP);

        // Bottom Transport Bar
        transport = new LinearLayout(this);
        transport.setOrientation(LinearLayout.VERTICAL);
        transport.setPadding(d(12), d(4), d(12), d(10));
        buildTransport();
        root.addView(transport, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        createMessage();
        updateMediaModeViews();
        setContentView(root);
    }

    private void updateMediaModeViews() {
        if (stage != null) stage.setBackgroundColor(video ? Color.BLACK : SURFACE);
        if (videoView != null) videoView.setVisibility(video ? View.VISIBLE : View.GONE);
        if (artworkLayer != null) artworkLayer.setVisibility(video ? View.GONE : View.VISIBLE);
        if (showFullscreen != null) showFullscreen.setVisibility(video ? View.VISIBLE : View.GONE);
        if (aspectChip != null) aspectChip.setVisibility(video ? View.VISIBLE : View.GONE);
    }

    private LinearLayout.LayoutParams marginEnd(int w, int h, int endPx) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMarginEnd(endPx);
        return p;
    }

    private TextView pillBadge(String label, Runnable tap) {
        TextView v = text(label, 11, DARK);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        v.setPadding(d(10), d(3), d(10), d(3));
        v.setBackground(shape(this, LIME, 12, 0));
        v.setOnClickListener(view -> tap.run());
        return v;
    }

    private FrameLayout iconBtn(String icon, String desc, Runnable tap) {
        FrameLayout f = new FrameLayout(this);
        button(f, RAISED, 13, LINE);
        f.addView(new Icon(this, icon, INK), new FrameLayout.LayoutParams(d(20), d(20), Gravity.CENTER));
        f.setContentDescription(desc);
        f.setFocusable(true);
        f.setOnClickListener(v -> { tap.run(); scheduleHide(); });
        return f;
    }

    private void buildTransport() {
        timeline = row();
        timeline.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        elapsed = text("0:00", 12, INK);
        total = text("—", 12, MUTED);
        elapsed.setFontFeatureSettings("tnum");
        total.setFontFeatureSettings("tnum");
        timeline.addView(elapsed, new LinearLayout.LayoutParams(d(52), -1));

        seek = new SeekBar(this);
        seek.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        seek.setContentDescription(getString(R.string.playback_position));
        seek.setMax(SCALE);
        seek.setProgressTintList(ColorStateList.valueOf(LIME));
        seek.setThumbTintList(ColorStateList.valueOf(LIME));
        seek.setSecondaryProgressTintList(ColorStateList.valueOf(0xff647f5a));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar bar) {
                scrubbing = true;
                ui.removeCallbacks(hideControls);
                if (seekBubble != null) seekBubble.setVisibility(View.VISIBLE);
            }
            @Override public void onProgressChanged(SeekBar bar, int value, boolean user) {
                long dur = effectiveDuration();
                if (user && dur > 0) {
                    long target = dur * value / SCALE;
                    String formatted = time(target);
                    elapsed.setText(formatted);
                    if (seekBubble != null) seekBubble.setText(formatted);
                    if (!scrubbing) commitSeek();
                }
            }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                scrubbing = false;
                if (seekBubble != null) seekBubble.setVisibility(View.GONE);
                commitSeek();
            }
        });
        timeline.addView(seek, new LinearLayout.LayoutParams(0, -1, 1));
        timeline.addView(total, new LinearLayout.LayoutParams(d(52), -1));
        transport.addView(timeline, new LinearLayout.LayoutParams(-1, d(40)));

        // Main transport buttons row (LTR so prev / -10 / play / +10 / next follow media conventions)
        actions = row();
        actions.setGravity(Gravity.CENTER);
        actions.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        prevButton = control("⏮", false, () -> playRelative(-1));
        prevButton.setContentDescription(getString(R.string.previous_file));
        backButton = control(getString(R.string.seek_back_button), false, () -> seekDelta(-SKIP_MS));
        backButton.setContentDescription(getString(R.string.seek_back_ten_seconds));
        playButton = control(getString(R.string.pause), true, this::togglePlayback);
        forwardButton = control(getString(R.string.seek_forward_button), false, () -> seekDelta(SKIP_MS));
        forwardButton.setContentDescription(getString(R.string.seek_forward_ten_seconds));
        nextButton = control("⏭", false, () -> playRelative(1));
        nextButton.setContentDescription(getString(R.string.next_file));

        actions.addView(prevButton, marginEnd(d(44), d(46), d(5)));
        actions.addView(backButton, marginEnd(d(48), d(46), d(6)));
        LinearLayout.LayoutParams center = new LinearLayout.LayoutParams(0, d(48), 1);
        center.setMarginEnd(d(6));
        actions.addView(playButton, center);
        actions.addView(forwardButton, marginEnd(d(48), d(46), d(5)));
        actions.addView(nextButton, new LinearLayout.LayoutParams(d(44), d(46)));
        transport.addView(actions, new LinearLayout.LayoutParams(-1, d(52)));

        // Quick pro controls bar (Speed, Aspect, Subtitles, A-B, Fullscreen)
        LinearLayout quick = row();
        quick.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        quick.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(-1, d(38));
        qp.topMargin = d(4);

        speedChip = quickBtn(formatSpeed(1f), getString(R.string.playback_speed), this::speeds);
        aspectChip = quickBtn(getString(ASPECT_LABELS[aspectIndex]), getString(R.string.aspect_ratio), this::cycleAspect);
        TextView subBtn = quickBtn(getString(R.string.subtitles), getString(R.string.subtitles_and_audio), this::tracksDialog);
        TextView abBtn = quickBtn(getString(R.string.ab_repeat_short), getString(R.string.ab_repeat), this::cycleAbRepeat);
        showFullscreen = quickBtn(getString(R.string.aspect_fill), getString(R.string.fullscreen), this::toggleFullscreen);

        quick.addView(speedChip, weightedParams(d(5)));
        quick.addView(aspectChip, weightedParams(d(5)));
        quick.addView(subBtn, weightedParams(d(5)));
        quick.addView(abBtn, weightedParams(d(5)));
        quick.addView(showFullscreen, weightedParams(0));
        transport.addView(quick, qp);
    }

    private LinearLayout.LayoutParams weightedParams(int endPx) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, d(36), 1);
        p.setMarginEnd(endPx);
        return p;
    }

    private TextView quickBtn(String label, String desc, Runnable tap) {
        TextView v = text(label, 12, INK);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setSingleLine(true);
        v.setContentDescription(desc);
        button(v, RAISED, 11, LINE);
        v.setOnClickListener(view -> { tap.run(); scheduleHide(); });
        return v;
    }

    private void setupGestures(View target) {
        ScaleGestureDetector pinch = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            private float acc = 1f;
            @Override public boolean onScaleBegin(ScaleGestureDetector d) { acc = 1f; return video && !controlsLocked; }
            @Override public boolean onScale(ScaleGestureDetector d) {
                acc *= d.getScaleFactor();
                if (acc > 1.22f && aspectIndex != 1) {
                    aspectIndex = 1; // Fill/Zoom
                    applyAspectMode();
                    showHud(getString(R.string.player_display, getString(ASPECT_LABELS[aspectIndex])));
                    acc = 1f;
                } else if (acc < 0.82f && aspectIndex != 0) {
                    aspectIndex = 0; // Fit
                    applyAspectMode();
                    showHud(getString(R.string.player_display, getString(ASPECT_LABELS[aspectIndex])));
                    acc = 1f;
                }
                return true;
            }
        });

        GestureDetector taps = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (controlsLocked) {
                    unlockPill.setVisibility(View.VISIBLE);
                    ui.removeCallbacks(hideUnlock);
                    ui.postDelayed(hideUnlock, 2800);
                } else {
                    toggleControls();
                }
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (controlsLocked) return true;
                float x = e.getX(), w = target.getWidth();
                if (x < w * 0.35f) {
                    seekDelta(-SKIP_MS);
                    showHud(getString(R.string.seek_back_short));
                } else if (x > w * 0.65f) {
                    seekDelta(SKIP_MS);
                    showHud(getString(R.string.seek_forward_short));
                } else {
                    togglePlayback();
                }
                return true;
            }
        });

        target.setOnTouchListener(new View.OnTouchListener() {
            private static final int MODE_NONE = 0, MODE_SEEK = 1, MODE_BRIGHT = 2, MODE_VOL = 3;
            private int mode = MODE_NONE;
            private float startX, startY, startBright;
            private int startVol, maxVol;
            private long startPos, targetPos;
            private final int slop = d(14);

            @Override public boolean onTouch(View v, MotionEvent event) {
                pinch.onTouchEvent(event);
                taps.onTouchEvent(event);
                if (controlsLocked || event.getPointerCount() > 1) {
                    mode = MODE_NONE;
                    return true;
                }
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        mode = MODE_NONE;
                        startX = event.getX();
                        startY = event.getY();
                        WindowManager.LayoutParams lp = getWindow().getAttributes();
                        startBright = lp.screenBrightness < 0 ? 0.5f : lp.screenBrightness;
                        maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                        startVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
                        startPos = effectivePosition();
                        targetPos = startPos;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getX() - startX;
                        float dy = startY - event.getY();
                        if (mode == MODE_NONE) {
                            if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.4f) {
                                mode = MODE_SEEK;
                            } else if (Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx) * 1.4f) {
                                mode = startX < v.getWidth() * 0.5f ? MODE_BRIGHT : MODE_VOL;
                            }
                        }
                        if (mode == MODE_SEEK && effectiveDuration() > 0) {
                            long deltaMs = (long) ((dx / Math.max(1f, v.getWidth())) * 90_000L);
                            targetPos = Math.max(0, Math.min(effectiveDuration(), startPos + deltaMs));
                            long diffSec = (targetPos - startPos) / 1000;
                            String sign = diffSec >= 0 ? "+" : "−";
                            showHud(getString(R.string.seek_gesture_position, time(targetPos), sign, time(Math.abs(targetPos - startPos))));
                        } else if (mode == MODE_BRIGHT) {
                            float next = Math.max(0.02f, Math.min(1f, startBright + dy / Math.max(1f, v.getHeight() * 0.7f)));
                            WindowManager.LayoutParams attrs = getWindow().getAttributes();
                            attrs.screenBrightness = next;
                            getWindow().setAttributes(attrs);
                            showHud(getString(R.string.brightness_percent, Math.round(next * 100)));
                        } else if (mode == MODE_VOL && maxVol > 0) {
                            float ratio = (startVol / (float) maxVol) + dy / Math.max(1f, v.getHeight() * 0.7f);
                            int nextVol = Math.max(0, Math.min(maxVol, Math.round(ratio * maxVol)));
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0);
                            showHud(getString(R.string.volume_percent, Math.round(nextVol * 100f / maxVol)));
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (mode == MODE_SEEK && event.getActionMasked() == MotionEvent.ACTION_UP) {
                            float swipeDx = event.getX() - startX;
                            long held = event.getEventTime() - event.getDownTime();
                            // A quick, long flick switches file; a slower drag stays a seek.
                            if (held < 280 && Math.abs(swipeDx) > v.getWidth() * 0.25f) switchTo(swipeDx > 0 ? 1 : -1);
                            else seekAbsolute(targetPos);
                        }
                        mode = MODE_NONE;
                        return true;
                }
                return true;
            }
        });
    }

    private void showHud(String text) {
        if (gestureHud == null) return;
        gestureHud.setText(text);
        gestureHud.setVisibility(View.VISIBLE);
        ui.removeCallbacks(hideHud);
        ui.postDelayed(hideHud, 1200);
    }

    private void setControlsLocked(boolean locked) {
        controlsLocked = locked;
        if (locked) {
            showControls(false);
            unlockPill.setVisibility(View.VISIBLE);
            ui.removeCallbacks(hideUnlock);
            ui.postDelayed(hideUnlock, 2200);
        } else {
            unlockPill.setVisibility(View.GONE);
            showControls(true);
        }
    }

    private void cycleAspect() {
        aspectIndex = (aspectIndex + 1) % ASPECT_MODES.length;
        applyAspectMode();
        showHud(getString(R.string.selected_aspect_ratio, getString(ASPECT_LABELS[aspectIndex])));
    }

    private void applyAspectMode() {
        if (videoView != null) videoView.setResizeMode(ASPECT_MODES[aspectIndex]);
        if (aspectChip != null) aspectChip.setText(getString(ASPECT_LABELS[aspectIndex]));
    }

    private void cycleOrientation() {
        orientationMode = (orientationMode + 1) % 3;
        applyOrientation();
        String[] labels = {getString(R.string.automatic), getString(R.string.landscape), getString(R.string.portrait)};
        showHud(getString(R.string.selected_orientation, labels[orientationMode]));
    }

    private void applyOrientation() {
        int req = orientationMode == 1 ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            : orientationMode == 2 ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            : ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
        setRequestedOrientation(req);
    }

    private void cycleAbRepeat() {
        long now = effectivePosition();
        if (repeatA == C.TIME_UNSET) {
            repeatA = now;
            repeatB = C.TIME_UNSET;
            abChip.setText(getString(R.string.repeat_a_point, time(repeatA)));
            abChip.setVisibility(View.VISIBLE);
            showHud(getString(R.string.repeat_a_set, time(repeatA)));
        } else if (repeatB == C.TIME_UNSET) {
            if (now <= repeatA + 1000) {
                toast(getString(R.string.pick_point_b_after_a));
                return;
            }
            repeatB = now;
            abChip.setText(getString(R.string.repeat_a_b_points, time(repeatA), time(repeatB)));
            abChip.setVisibility(View.VISIBLE);
            seekAbsolute(repeatA);
            showHud(getString(R.string.ab_repeat_enabled));
        } else {
            repeatA = C.TIME_UNSET;
            repeatB = C.TIME_UNSET;
            abChip.setVisibility(View.GONE);
            showHud(getString(R.string.ab_repeat_disabled));
        }
    }

    private void showSleepDialog() {
        int[] mins = {0, 10, 15, 30, 45, 60, -1};
        String[] labels = new String[mins.length];
        labels[0] = getString(R.string.stop_timer);
        labels[1] = getString(R.string.ten_minutes);
        for (int index = 2; index < mins.length - 1; index++) {
            labels[index] = getString(R.string.minutes, mins[index]);
        }
        labels[mins.length - 1] = getString(R.string.end_of_current_file);
        new AlertDialog.Builder(this).setTitle(getString(R.string.sleep_timer)).setItems(labels, (d, which) -> {
            ui.removeCallbacks(sleepTick);
            sleepAtEnd = false;
            sleepDeadlineMs = 0;
            if (mins[which] == 0) {
                sleepBadge.setVisibility(View.GONE);
                showHud(getString(R.string.sleep_timer_off));
            } else if (mins[which] == -1) {
                sleepAtEnd = true;
                sleepBadge.setText(getString(R.string.sleep_at_end));
                sleepBadge.setVisibility(View.VISIBLE);
                showHud(getString(R.string.playback_stops_at_end));
            } else {
                sleepDeadlineMs = System.currentTimeMillis() + mins[which] * 60_000L;
                ui.postDelayed(sleepTick, mins[which] * 60_000L);
                updateSleepBadge();
                showHud(getString(R.string.sleep_timer_minutes, mins[which]));
            }
        }).show();
    }

    private void updateSleepBadge() {
        if (sleepAtEnd) {
            sleepBadge.setText(getString(R.string.sleep_at_end));
            sleepBadge.setVisibility(View.VISIBLE);
        } else if (sleepDeadlineMs > System.currentTimeMillis()) {
            long remMin = Math.max(1, (sleepDeadlineMs - System.currentTimeMillis() + 59_999) / 60_000);
            sleepBadge.setText(getString(R.string.sleep_badge_minutes, remMin));
            sleepBadge.setVisibility(View.VISIBLE);
        } else {
            sleepBadge.setVisibility(View.GONE);
        }
    }

    private void onSleepTriggered() {
        sleepDeadlineMs = 0;
        sleepAtEnd = false;
        if (sleepBadge != null) sleepBadge.setVisibility(View.GONE);
        if (player != null) player.pause();
        showHud(getString(R.string.sleep_timer_ended));
    }

    private void updatePlaylistUi() {
        boolean hasList = playlist.size() > 1;
        if (prevButton != null) prevButton.setEnabled(hasList && playlistIndex > 0);
        if (nextButton != null) nextButton.setEnabled(hasList && playlistIndex < playlist.size() - 1);
        if (subtitleInfo != null) {
            subtitleInfo.setText(hasList ? getString(R.string.playlist_position, playlistIndex + 1, playlist.size()) : "");
        }
    }

    private void playRelative(int delta) {
        if (playlist.isEmpty()) return;
        int next = playlistIndex + delta;
        if (next < 0 || next >= playlist.size()) {
            if (repeatMode == Player.REPEAT_MODE_ALL && !playlist.isEmpty()) {
                next = (next + playlist.size()) % playlist.size();
            } else {
                toast(delta > 0 ? getString(R.string.last_file_in_folder) : getString(R.string.first_file_in_folder));
                return;
            }
        }
        if (player != null) rememberPosition();
        playlistIndex = next;
        JSONObject nextItem = playlist.get(playlistIndex);
        if (setupCurrentItem(nextItem)) {
            resumePlaying = true;
            if (titleText != null) titleText.setText(BidiFormatter.getInstance(getResources().getConfiguration().getLocales().get(0)).unicodeWrap(item.optString("name")));
            if (abChip != null) abChip.setVisibility(View.GONE);
            updateMediaModeViews();
            updatePlaylistUi();
            externalSubtitles.clear();
            prepareCurrentSource(resumePosition, false);
            updateSessionActivity();
            fetchMediaContext();
        }
    }

    private void seekDelta(long deltaMs) {
        if (player == null) return;
        long dur = effectiveDuration();
        long target = Math.max(0L, effectivePosition() + deltaMs);
        if (dur > 0) target = Math.min(dur, target);
        seekAbsolute(target);
    }

    private void seekAbsolute(long targetMs) {
        if (player == null) return;
        clearPendingSubtitles();
        if (transcoding) {
            prepareCurrentSource(targetMs, true);
        } else if (player.isCurrentMediaItemSeekable()) {
            player.seekTo(targetMs);
        }
        refresh();
    }

    private void clearPendingSubtitles() {
        for (Runnable r : pendingSubTasks) ui.removeCallbacks(r);
        pendingSubTasks.clear();
        if (subtitleOverlay != null) subtitleOverlay.setCues(Collections.emptyList());
    }

    @Override public void onCues(CueGroup cueGroup) {
        if (subtitleOverlay == null) return;
        List<Cue> formatted = new ArrayList<>(cueGroup.cues.size());
        for (Cue cue : cueGroup.cues) {
            if (cue.text != null) {
                String raw = cue.text.toString();
                boolean hasArabic = raw.matches("(?s).*[\\u0600-\\u06FF].*");
                CharSequence nextText = hasArabic ? ("\u200F" + raw.replace("\n", "\n\u200F")) : cue.text;
                formatted.add(cue.buildUpon().setText(nextText).build());
            } else {
                formatted.add(cue);
            }
        }
        if (subOffsetMs <= 0) {
            subtitleOverlay.setCues(formatted);
        } else {
            Runnable apply = () -> {
                if (subtitleOverlay != null) subtitleOverlay.setCues(formatted);
            };
            pendingSubTasks.add(apply);
            ui.postDelayed(apply, subOffsetMs);
        }
    }

    private void createMessage() {
        message = new LinearLayout(this);
        message.setGravity(Gravity.CENTER);
        message.setOrientation(LinearLayout.VERTICAL);
        message.setPadding(d(18), d(14), d(18), d(14));
        message.setBackground(shape(this, 0xec202b23, 16, LINE));
        spinner = new ProgressBar(this);
        spinner.setIndeterminateTintList(ColorStateList.valueOf(LIME));
        message.addView(spinner, new LinearLayout.LayoutParams(d(30), d(30)));
        messageText = text(getString(R.string.preparing_playback), 14, INK);
        messageText.setPadding(0, d(8), 0, d(8));
        message.addView(messageText, new LinearLayout.LayoutParams(-1, -2));
        errorActions = row();
        TextView retry = control(getString(R.string.retry), true, this::retry);
        TextView external = control(getString(R.string.open_with), false, this::openExternal);
        errorActions.addView(retry, new LinearLayout.LayoutParams(0, d(46), 1));
        LinearLayout.LayoutParams alternate = new LinearLayout.LayoutParams(0, d(46), 1);
        alternate.setMarginStart(d(6));
        errorActions.addView(external, alternate);
        message.addView(errorActions, new LinearLayout.LayoutParams(-1, d(46)));
        message.setVisibility(View.GONE);
        stage.addView(message, new FrameLayout.LayoutParams(d(280), -2, Gravity.CENTER));
    }

    private int d(float value) { return dp(this, value); }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private TextView text(String value, int size, int tint) {
        TextView label = new TextView(this);
        label.setGravity(Gravity.CENTER);
        label.setTextColor(tint);
        label.setTextSize(size);
        label.setText(value);
        return label;
    }

    private TextView control(String value, boolean primary, Runnable action) {
        TextView control = text(value, 14, primary ? DARK : INK);
        control.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        control.setFocusable(true);
        control.setOnClickListener(view -> action.run());
        button(control, primary ? LIME : RAISED, 14, primary ? 0 : LINE);
        return control;
    }

    private void togglePlayback() {
        if (player == null) return;
        if (error != null) { retry(); return; }
        if (player.getPlaybackState() == Player.STATE_ENDED) {
            seekAbsolute(0);
            player.play();
        } else if (player.getPlayWhenReady()) player.pause();
        else player.play();
        showControls(true);
    }

    private void commitSeek() {
        long dur = effectiveDuration();
        if (player != null && dur > 0) seekAbsolute(dur * seek.getProgress() / SCALE);
        scheduleHide();
    }

    private void retry() {
        if (player == null) return;
        error = null;
        if (transcoding) prepareCurrentSource(effectivePosition(), true);
        else {
            player.prepare();
            player.play();
        }
    }

    private void refresh() {
        ui.removeCallbacks(tick);
        if (player == null) return;
        long position = effectivePosition(), duration = effectiveDuration();
        if (repeatA != C.TIME_UNSET && repeatB != C.TIME_UNSET && position >= repeatB && player.isPlaying()) {
            seekAbsolute(repeatA);
            position = repeatA;
        }
        if (!scrubbing) {
            elapsed.setText(time(position));
            seek.setProgress(duration > 0 ? (int) (SCALE * Math.min(position, duration) / duration) : 0);
        }
        long buffered = player.getBufferedPosition() + (transcoding ? transcodeOffsetMs : 0L);
        seek.setSecondaryProgress(duration > 0 ? (int) (SCALE * Math.min(buffered, duration) / duration) : 0);
        total.setText(duration > 0 ? time(duration) : "—");
        boolean canSeek = duration > 0 && (transcoding || player.isCurrentMediaItemSeekable());
        seek.setEnabled(canSeek);
        backButton.setEnabled(canSeek);
        forwardButton.setEnabled(canSeek);
        updateSleepBadge();
        ui.postDelayed(tick, 350);
    }

    private String time(long milliseconds) {
        long seconds = Math.max(0, milliseconds / 1000);
        return seconds >= 3600
            ? String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
            : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    @Override public void onVideoSizeChanged(VideoSize size) {
        if (size.width > 0 && size.height > 0) {
            videoWidth = size.width;
            videoHeight = size.height;
        }
    }

    @Override public void onTracksChanged(Tracks tracks) {
        if (player == null || transcoding || !transcodeReady) return;
        // Detect files where audio exists in the container (e.g. DTS / AC3 / E-AC3)
        // but NO audio track is decodable by MediaCodec on this phone -> auto-transcode audio only!
        boolean hasAudioGroup = false;
        boolean hasSupportedAudio = false;
        String unsupportedCodec = null;
        for (Tracks.Group group : tracks.getGroups()) {
            if (group.getType() != C.TRACK_TYPE_AUDIO) continue;
            hasAudioGroup = true;
            for (int i = 0; i < group.length; i++) {
                if (group.isTrackSupported(i)) hasSupportedAudio = true;
                else if (unsupportedCodec == null) unsupportedCodec = friendlyCodec(group.getTrackFormat(i));
            }
        }
        if (hasAudioGroup && !hasSupportedAudio) {
            long pos = Math.max(resumePosition, player.getCurrentPosition());
            showHud(getString(R.string.audio_codec_to_aac, unsupportedCodec != null ? unsupportedCodec : getString(R.string.unsupported)));
            prepareCurrentSource(pos, true);
        }
    }

    @Override public void onPlaybackStateChanged(int state) {
        if (state == Player.STATE_ENDED) {
            if (sleepAtEnd) {
                onSleepTriggered();
                return;
            }
            if (repeatMode != Player.REPEAT_MODE_ONE && playlist.size() > 1
                    && (playlistIndex + 1 < playlist.size() || repeatMode == Player.REPEAT_MODE_ALL)) {
                playRelative(1);
            }
        }
    }

    @Override public void onEvents(Player source, Player.Events events) {
        if (player == null) return;
        int state = player.getPlaybackState();
        boolean buffering = error == null && state == Player.STATE_BUFFERING;
        playButton.setText(state == Player.STATE_ENDED ? getString(R.string.replay)
            : player.getPlayWhenReady() && error == null ? getString(R.string.pause) : getString(R.string.play));
        message.setVisibility(buffering || error != null ? View.VISIBLE : View.GONE);
        spinner.setVisibility(buffering ? View.VISIBLE : View.GONE);
        errorActions.setVisibility(error != null ? View.VISIBLE : View.GONE);
        if (buffering) messageText.setText(effectivePosition() < 1000 ? getString(R.string.preparing_playback) : getString(R.string.loading_segment));
        if (video && player.isPlaying()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (error != null || state == Player.STATE_ENDED) showControls(true);
        else scheduleHide();
        refresh();
    }

    @Override public void onPlayerError(PlaybackException failure) {
        // Automatic fallback to server-side audio transcoding on audio decoder failure
        if (!transcoding && transcodeReady && isAudioDecoderError(failure)) {
            long pos = Math.max(resumePosition, effectivePosition());
            showHud(getString(R.string.converting_audio_to_aac));
            prepareCurrentSource(pos, true);
            return;
        }
        error = failure;
        String notice = describeError(failure);
        messageText.setText(notice);
    }

    private boolean isAudioDecoderError(PlaybackException failure) {
        if (failure.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED
                || failure.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED) return true;
        if (failure.getCause() instanceof MediaCodecRenderer.DecoderInitializationException) {
            String mime = ((MediaCodecRenderer.DecoderInitializationException) failure.getCause()).mimeType;
            return mime != null && mime.startsWith("audio/");
        }
        return false;
    }

    private String describeError(PlaybackException failure) {
        if (failure.getCause() instanceof HttpDataSource.InvalidResponseCodeException) {
            int code = ((HttpDataSource.InvalidResponseCodeException) failure.getCause()).responseCode;
            return code == 403 ? getString(R.string.connect_same_tailscale_account)
                : code == 404 ? getString(R.string.file_moved)
                : getString(R.string.media_http_error, code);
        }
        if (failure.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
                || failure.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT) {
            return getString(R.string.computer_connection_stopped);
        }
        if (failure.getCause() instanceof MediaCodecRenderer.DecoderInitializationException) {
            String mime = ((MediaCodecRenderer.DecoderInitializationException) failure.getCause()).mimeType;
            return getString(R.string.media_codec_unsupported, friendlyMime(mime));
        }
        String codecHint = detectUnsupportedCodecFromTracks();
        if (codecHint != null) {
            return getString(R.string.media_codec_unsupported, codecHint);
        }
        return getString(R.string.media_format_error, failure.getErrorCodeName());
    }

    private String detectUnsupportedCodecFromTracks() {
        if (player == null) return null;
        for (Tracks.Group group : player.getCurrentTracks().getGroups()) {
            for (int i = 0; i < group.length; i++) {
                if (!group.isTrackSupported(i)) return friendlyCodec(group.getTrackFormat(i));
            }
        }
        return null;
    }

    private String friendlyCodec(Format format) {
        if (format == null) return getString(R.string.unknown);
        if (format.sampleMimeType != null) return friendlyMime(format.sampleMimeType);
        return format.codecs != null ? format.codecs : getString(R.string.unknown);
    }

    private String friendlyMime(String mime) {
        if (mime == null) return getString(R.string.unknown);
        switch (mime) {
            case MimeTypes.AUDIO_AC3: return getString(R.string.codec_ac3);
            case MimeTypes.AUDIO_E_AC3: return getString(R.string.codec_eac3);
            case MimeTypes.AUDIO_E_AC3_JOC: return getString(R.string.codec_dolby_atmos);
            case MimeTypes.AUDIO_DTS: return getString(R.string.codec_dts);
            case MimeTypes.AUDIO_DTS_HD: return getString(R.string.codec_dts_hd);
            case MimeTypes.AUDIO_TRUEHD: return getString(R.string.codec_truehd);
            case MimeTypes.AUDIO_OPUS: return getString(R.string.codec_opus);
            case MimeTypes.AUDIO_AAC: return getString(R.string.codec_aac);
            case MimeTypes.VIDEO_H265: return getString(R.string.codec_hevc);
            case MimeTypes.VIDEO_H264: return getString(R.string.codec_h264);
            case MimeTypes.VIDEO_AV1: return getString(R.string.codec_av1);
            case MimeTypes.VIDEO_VP9: return getString(R.string.codec_vp9);
            default: return mime;
        }
    }

    private void settings() {
        if (player == null) return;
        ui.removeCallbacks(hideControls);
        ArrayList<String> names = new ArrayList<>();
        ArrayList<Runnable> actionsList = new ArrayList<>();
        names.add(getString(R.string.playback_speed_setting, formatSpeed(speed))); actionsList.add(this::speeds);
        names.add(getString(R.string.repeat_setting, repeatLabel())); actionsList.add(this::chooseRepeat);
        names.add(getString(R.string.sleep_timer)); actionsList.add(this::showSleepDialog);
        names.add(getString(R.string.ab_repeat)); actionsList.add(this::cycleAbRepeat);
        if (player.getCurrentTracks().containsType(C.TRACK_TYPE_AUDIO)) {
            names.add(getString(R.string.audio_track)); actionsList.add(() -> tracks(C.TRACK_TYPE_AUDIO));
        }
        if (video) {
            names.add(getString(R.string.subtitle_tracks)); actionsList.add(() -> tracks(C.TRACK_TYPE_TEXT));
            names.add(getString(R.string.subtitle_style_and_timing)); actionsList.add(this::subtitleStyleMenu);
            names.add(getString(R.string.aspect_ratio_setting, getString(ASPECT_LABELS[aspectIndex]))); actionsList.add(this::cycleAspect);
            names.add(backgroundAudio ? getString(R.string.disable_background_playback) : getString(R.string.play_audio_in_background));
            actionsList.add(() -> {
                backgroundAudio = !backgroundAudio;
                if (service != null) service.setBackgroundAllowed(!video || backgroundAudio);
                showHud(backgroundAudio ? getString(R.string.background_audio_on) : getString(R.string.background_audio_off));
            });
        }
        names.add(getString(R.string.share)); actionsList.add(() -> SharedPreview.share(this, remote, item));
        names.add(getString(R.string.open_with)); actionsList.add(this::openExternal);
        new AlertDialog.Builder(this).setTitle(getString(R.string.player_settings))
            .setItems(names.toArray(new String[0]), (dialog, index) -> actionsList.get(index).run()).show();
    }

    private void tracksDialog() {
        if (player == null) return;
        new AlertDialog.Builder(this).setTitle(getString(R.string.audio_and_subtitles))
            .setItems(new String[]{getString(R.string.audio_track), getString(R.string.choose_subtitles), getString(R.string.subtitle_style_and_timing)}, (d, which) -> {
                if (which == 0) tracks(C.TRACK_TYPE_AUDIO);
                else if (which == 1) tracks(C.TRACK_TYPE_TEXT);
                else subtitleStyleMenu();
            }).show();
    }

    private String repeatLabel() {
        if (repeatMode == Player.REPEAT_MODE_ONE) return getString(R.string.repeat_file);
        if (repeatMode == Player.REPEAT_MODE_ALL) return getString(R.string.repeat_folder);
        return getString(R.string.off);
    }

    private void chooseRepeat() {
        String[] labels = {getString(R.string.repeat_off), getString(R.string.repeat_current_file), getString(R.string.repeat_all_in_folder)};
        int[] modes = {Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ONE, Player.REPEAT_MODE_ALL};
        int cur = repeatMode == Player.REPEAT_MODE_ONE ? 1 : repeatMode == Player.REPEAT_MODE_ALL ? 2 : 0;
        new AlertDialog.Builder(this).setTitle(getString(R.string.repeat)).setSingleChoiceItems(labels, cur, (d, which) -> {
            repeatMode = modes[which];
            if (player != null) {
                player.setRepeatMode(repeatMode == Player.REPEAT_MODE_ONE ? Player.REPEAT_MODE_ONE : Player.REPEAT_MODE_OFF);
            }
            d.dismiss();
            showHud(getString(R.string.selected_repeat, repeatLabel()));
        }).show();
    }

    private void openExternal() {
        if (player != null) player.pause();
        SharedPreview.open(this, remote, item);
    }

    private String formatSpeed(float speed) {
        return getString(R.string.speed_multiplier, speed == (int) speed ? Integer.toString((int) speed) : Float.toString(speed));
    }

    private void speeds() {
        String[] names = new String[SPEEDS.length];
        int selected = 3;
        for (int i = 0; i < SPEEDS.length; i++) {
            names[i] = formatSpeed(SPEEDS[i]);
            if (Math.abs(SPEEDS[i] - speed) < 0.01f) selected = i;
        }
        new AlertDialog.Builder(this).setTitle(getString(R.string.playback_speed)).setSingleChoiceItems(names, selected, (dialog, index) -> {
            speed = SPEEDS[index];
            if (player != null) player.setPlaybackSpeed(speed);
            if (speedChip != null) speedChip.setText(formatSpeed(speed));
            dialog.dismiss();
            showHud(getString(R.string.selected_speed, formatSpeed(speed)));
            scheduleHide();
        }).show();
    }

    private void tracks(int type) {
        if (player == null) return;
        boolean subtitles = type == C.TRACK_TYPE_TEXT;
        ArrayList<String> names = new ArrayList<>();
        ArrayList<TrackSelectionOverride> choices = new ArrayList<>();
        ArrayList<Integer> audioStreamIndices = new ArrayList<>();
        ArrayList<Boolean> needsTranscode = new ArrayList<>();
        names.add(getString(R.string.automatic)); choices.add(null); audioStreamIndices.add(-1); needsTranscode.add(false);
        if (subtitles) {
            names.add(getString(R.string.subtitles_off)); choices.add(null); audioStreamIndices.add(-1); needsTranscode.add(false);
        }
        TrackSelectionParameters current = player.getTrackSelectionParameters();
        int selected = subtitles && current.disabledTrackTypes.contains(type) ? 1 : 0;
        int audioCounter = 0;
        for (Tracks.Group group : player.getCurrentTracks().getGroups()) {
            if (group.getType() != type) continue;
            for (int index = 0; index < group.length; index++) {
                boolean supported = group.isTrackSupported(index);
                Format format = group.getTrackFormat(index);
                int streamIdx = type == C.TRACK_TYPE_AUDIO ? audioCounter++ : -1;
                if (!supported && !(type == C.TRACK_TYPE_AUDIO && transcodeReady)) continue;
                String language = format.language == null || "und".equals(format.language) ? ""
                    : Locale.forLanguageTag(format.language).getDisplayLanguage(getResources().getConfiguration().getLocales().get(0));
                String label = format.label;
                String base = (label != null && !label.isEmpty()) ? label
                    : !language.isEmpty() ? language : getString(R.string.track_number, choices.size());
                if (type == C.TRACK_TYPE_AUDIO) {
                    String codec = friendlyCodec(format);
                    base = getString(supported ? R.string.audio_track_with_codec : R.string.audio_track_with_conversion, base, codec);
                }
                names.add(base);
                TrackSelectionOverride choice = new TrackSelectionOverride(group.getMediaTrackGroup(), index);
                if (supported && choice.equals(current.overrides.get(group.getMediaTrackGroup()))) selected = choices.size();
                choices.add(choice);
                audioStreamIndices.add(streamIdx);
                needsTranscode.add(!supported);
            }
        }
        new AlertDialog.Builder(this).setTitle(subtitles ? getString(R.string.subtitles) : getString(R.string.audio_track))
            .setSingleChoiceItems(names.toArray(new String[0]), selected, (dialog, index) -> {
                dialog.dismiss();
                if (type == C.TRACK_TYPE_AUDIO && needsTranscode.get(index)) {
                    transcodeAudioIndex = audioStreamIndices.get(index);
                    prepareCurrentSource(effectivePosition(), true);
                    showHud(getString(R.string.converting_selected_track_to_aac));
                    return;
                }
                TrackSelectionParameters.Builder change = player.getTrackSelectionParameters().buildUpon()
                    .clearOverridesOfType(type).setTrackTypeDisabled(type, subtitles && index == 1);
                TrackSelectionOverride pick = choices.get(index);
                if (pick != null) change.addOverride(pick);
                player.setTrackSelectionParameters(change.build());
                scheduleHide();
            }).show();
    }

    private void subtitleStyleMenu() {
        String[] sizeNames = {getString(R.string.subtitle_size_small), getString(R.string.subtitle_size_normal), getString(R.string.subtitle_size_large), getString(R.string.subtitle_size_extra_large)};
        String[] colorNames = {getString(R.string.white), getString(R.string.yellow), getString(R.string.light_green), getString(R.string.cyan)};
        String[] bgNames = {getString(R.string.transparent_with_outline), getString(R.string.dark_background), getString(R.string.black_background), getString(R.string.no_background)};
        String[] options = {
            getString(R.string.subtitle_font_size_setting, sizeNames[subSizeIndex]),
            getString(R.string.subtitle_text_color_setting, colorNames[subColorIndex]),
            getString(R.string.subtitle_background_setting, bgNames[subBgIndex]),
            getString(R.string.subtitle_timing_setting, subOffsetMs / 1000.0),
        };
        new AlertDialog.Builder(this).setTitle(getString(R.string.subtitle_style_and_timing)).setItems(options, (d, which) -> {
            if (which == 0) {
                new AlertDialog.Builder(this).setTitle(getString(R.string.subtitle_font_size)).setSingleChoiceItems(sizeNames, subSizeIndex, (d2, i) -> {
                    subSizeIndex = i; saveSubtitlePrefs(); applySubtitleStyle(); d2.dismiss();
                }).show();
            } else if (which == 1) {
                new AlertDialog.Builder(this).setTitle(getString(R.string.subtitle_text_color)).setSingleChoiceItems(colorNames, subColorIndex, (d2, i) -> {
                    subColorIndex = i; saveSubtitlePrefs(); applySubtitleStyle(); d2.dismiss();
                }).show();
            } else if (which == 2) {
                new AlertDialog.Builder(this).setTitle(getString(R.string.subtitle_background)).setSingleChoiceItems(bgNames, subBgIndex, (d2, i) -> {
                    subBgIndex = i; saveSubtitlePrefs(); applySubtitleStyle(); d2.dismiss();
                }).show();
            } else {
                String[] values = {"−2.0", "−1.0", "−0.5", "−0.25", "", "+0.25", "+0.5", "+1.0", "+2.0"};
                String[] offsets = new String[values.length];
                for (int index = 0; index < values.length; index++) {
                    offsets[index] = values[index].isEmpty() ? getString(R.string.subtitle_offset_original)
                        : getString(R.string.subtitle_offset_seconds, values[index]);
                }
                long[] vals = {-2000, -1000, -500, -250, 0, 250, 500, 1000, 2000};
                new AlertDialog.Builder(this).setTitle(getString(R.string.subtitle_timing)).setItems(offsets, (d2, i) -> {
                    subOffsetMs = vals[i];
                    showHud(getString(R.string.selected_subtitle_timing, offsets[i]));
                }).show();
            }
        }).show();
    }

    private void saveSubtitlePrefs() {
        subPrefs().edit().putInt("size", subSizeIndex).putInt("color", subColorIndex).putInt("bg", subBgIndex).apply();
    }

    private void applySubtitleStyle() {
        SubtitleView sub = subtitleOverlay != null ? subtitleOverlay : (videoView != null ? videoView.getSubtitleView() : null);
        if (sub == null) return;
        sub.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        sub.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        float[] scales = {0.032f, 0.042f, 0.056f, 0.072f};
        int[] colors = {Color.WHITE, 0xFFFFE57F, LIME, SKY};
        int[] bgs = {Color.TRANSPARENT, 0xAA0C130E, 0xE6000000, Color.TRANSPARENT};
        int[] edges = {CaptionStyleCompat.EDGE_TYPE_OUTLINE, CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
            CaptionStyleCompat.EDGE_TYPE_NONE, CaptionStyleCompat.EDGE_TYPE_OUTLINE};
        sub.setFractionalTextSize(scales[Math.max(0, Math.min(scales.length - 1, subSizeIndex))]);
        sub.setApplyEmbeddedStyles(false);
        sub.setApplyEmbeddedFontSizes(false);
        sub.setStyle(new CaptionStyleCompat(
            colors[Math.max(0, Math.min(colors.length - 1, subColorIndex))],
            bgs[Math.max(0, Math.min(bgs.length - 1, subBgIndex))],
            Color.TRANSPARENT,
            edges[Math.max(0, Math.min(edges.length - 1, subBgIndex))],
            Color.BLACK,
            Typeface.create("sans-serif-medium", Typeface.NORMAL)));
    }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        if (stage != null && !inPip) applyLayout();
    }

    private boolean landscape() { return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE; }

    private void toggleFullscreen() {
        if (!video) return;
        if (landscape()) {
            fullscreen = !fullscreen;
            updateLayout();
        } else {
            fullPortrait = !fullPortrait;
            applyLayout();
        }
    }

    private void applyLayout() {
        fullscreen = video && (landscape() || fullPortrait);
        updateLayout();
    }

    private void updateLayout() {
        boolean wideAudio = !video && landscape();
        int sideWidth = d(getResources().getConfiguration().screenWidthDp * .58f);
        FrameLayout.LayoutParams bounds = (FrameLayout.LayoutParams) stage.getLayoutParams();
        bounds.topMargin = fullscreen ? 0 : d(62);
        bounds.bottomMargin = fullscreen || wideAudio ? 0 : d(148);
        bounds.setMarginEnd(wideAudio ? sideWidth : 0);
        stage.setLayoutParams(bounds);
        titleBar.setBackground(fullscreen ? scrim(GradientDrawable.Orientation.TOP_BOTTOM) : shape(this, BG, 0, 0));
        transport.setBackground(fullscreen ? scrim(GradientDrawable.Orientation.BOTTOM_TOP) : shape(this, SURFACE, 0, 0));
        FrameLayout.LayoutParams tools = new FrameLayout.LayoutParams(wideAudio ? sideWidth : -1, -2,
            wideAudio ? Gravity.END | Gravity.CENTER_VERTICAL : Gravity.BOTTOM);
        if (wideAudio) tools.topMargin = d(62);
        transport.setLayoutParams(tools);
        if (showFullscreen != null) {
            showFullscreen.setText(fullscreen ? getString(R.string.exit_fullscreen_short) : getString(R.string.aspect_fill));
            showFullscreen.setContentDescription(fullscreen ? getString(R.string.exit_fullscreen) : getString(R.string.fullscreen));
        }
        applyInsets();
        if (!controlsLocked) showControls(true);
    }

    private GradientDrawable scrim(GradientDrawable.Orientation direction) {
        return new GradientDrawable(direction, new int[]{0xf0101612, 0xaa101612, 0x13101612});
    }

    private void applyInsets() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController insets = getWindow().getInsetsController();
            if (insets == null) return;
            insets.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            if (fullscreen) insets.hide(WindowInsets.Type.systemBars()); else insets.show(WindowInsets.Type.systemBars());
        } else {
            getWindow().getDecorView().setSystemUiVisibility(fullscreen ? View.SYSTEM_UI_FLAG_FULLSCREEN |
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0);
        }
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && !inPip) applyInsets();
    }

    @Override public void onBackPressed() {
        if (controlsLocked) {
            unlockPill.setVisibility(View.VISIBLE);
            ui.removeCallbacks(hideUnlock);
            ui.postDelayed(hideUnlock, 2500);
        } else if (fullscreen && !landscape()) {
            toggleFullscreen();
        } else {
            finish();
        }
    }

    private void toggleControls() {
        if (fullscreen) showControls(titleBar.getVisibility() != View.VISIBLE);
    }

    private void showControls(boolean visible) {
        if (inPip) return;
        boolean show = !controlsLocked && (visible || !fullscreen);
        titleBar.setVisibility(show ? View.VISIBLE : View.GONE);
        transport.setVisibility(show ? View.VISIBLE : View.GONE);
        scheduleHide();
    }

    private void scheduleHide() {
        ui.removeCallbacks(hideControls);
        if (fullscreen && !controlsLocked && !scrubbing && player != null && player.isPlaying()
                && titleBar.getVisibility() == View.VISIBLE) {
            ui.postDelayed(hideControls, 3800);
        }
    }

    private void toast(String value) {
        if (!isFinishing()) Toast.makeText(this, value, Toast.LENGTH_SHORT).show();
    }
}
