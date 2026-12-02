package app.privateserver.mobile;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Binder;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.DefaultMediaNotificationProvider;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

@OptIn(markerClass = UnstableApi.class)
public final class MediaPlaybackService extends MediaSessionService {
    private static volatile MediaPlaybackService running;
    private ExoPlayer player;
    private MediaSession mediaSession;
    private Context notificationContext;
    private final SharedPreferences.OnSharedPreferenceChangeListener languageChange = (prefs, key) -> {
        if (AppSettings.LANGUAGE.equals(key)) refreshNotificationLanguage();
    };
    private boolean backgroundAllowed;
    private final IBinder localBinder = new LocalBinder();

    final class LocalBinder extends Binder {
        MediaPlaybackService service() { return MediaPlaybackService.this; }
    }

    @Nullable static MediaPlaybackService current() { return running; }

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppSettings.localizedContext(base));
    }

    @Override public Resources getResources() {
        return notificationContext == null ? super.getResources() : notificationContext.getResources();
    }

    @Override public void onCreate() {
        super.onCreate();
        DeviceAuth.init(this);
        setMediaNotificationProvider(new DefaultMediaNotificationProvider.Builder(this)
            .setChannelName(R.string.media_notification_channel).build());
        AppSettings.prefs().registerOnSharedPreferenceChangeListener(languageChange);
        refreshNotificationLanguage();
        running = this;
        DefaultLoadControl buffer = new DefaultLoadControl.Builder()
            .setBufferDurationsMs(9_000, 30_000, 650, 2_000)
            .setTargetBufferBytes(24 * 1024 * 1024)
            .setBackBuffer(8_000, false)
            .build();
        AudioAttributes attrs = new AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build();
        player = new ExoPlayer.Builder(this)
            .setLoadControl(buffer)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build();
        player.setAudioAttributes(attrs, true);
        player.setHandleAudioBecomingNoisy(true);

        Intent openIntent = new Intent(this, MediaPlaybackActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent sessionActivity = PendingIntent.getActivity(
            this, 401, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        mediaSession = new MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build();
        // The player screen talks to the service through a local binder, not a MediaController,
        // so Media3 never learns about the session on its own. Without this call there is no
        // media notification (and no foreground service): audio could keep playing after the
        // app was closed with nothing on screen to stop it.
        addSession(mediaSession);
    }

    /** Tapping the notification reopens the player on the file that is playing. */
    void setSessionActivity(PendingIntent activity) {
        if (mediaSession != null) mediaSession.setSessionActivity(activity);
    }

    /** Stop playback for good: the notification goes away and the service ends once unbound. */
    void shutdown() {
        if (player != null) {
            player.pause();
            player.stop();
            player.clearMediaItems();
        }
        stopSelf();
    }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        refreshNotificationLanguage();
    }

    private void refreshNotificationLanguage() {
        notificationContext = AppSettings.localizedContext(getBaseContext());
        NotificationManager manager = getSystemService(NotificationManager.class);
        NotificationChannel channel = manager.getNotificationChannel(DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID);
        if (channel != null) {
            channel.setName(getString(R.string.media_notification_channel));
            manager.createNotificationChannel(channel);
        }
        if (mediaSession != null) triggerNotificationUpdate();
    }

    ExoPlayer getPlayer() { return player; }

    void setBackgroundAllowed(boolean allowed) { this.backgroundAllowed = allowed; }

    boolean isBackgroundAllowed() { return backgroundAllowed; }

    @Nullable @Override public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo) {
        return mediaSession;
    }

    @Nullable @Override public IBinder onBind(@Nullable Intent intent) {
        if (intent != null && "app.privateserver.mobile.LOCAL_PLAYER".equals(intent.getAction())) {
            return localBinder;
        }
        return super.onBind(intent);
    }

    @Override public void onTaskRemoved(@Nullable Intent rootIntent) {
        // Swiping the app away keeps only real background playback: a paused, finished or failed
        // player (getPlayWhenReady stays true after the end) is stopped with its notification.
        boolean ongoing = player != null && player.getPlayWhenReady()
            && player.getPlaybackState() != Player.STATE_ENDED
            && player.getPlaybackState() != Player.STATE_IDLE;
        if (!ongoing || !backgroundAllowed) shutdown();
    }

    @Override public void onDestroy() {
        AppSettings.prefs().unregisterOnSharedPreferenceChangeListener(languageChange);
        running = null;
        if (mediaSession != null) {
            mediaSession.release();
            mediaSession = null;
        }
        if (player != null) {
            player.release();
            player = null;
        }
        super.onDestroy();
    }
}
