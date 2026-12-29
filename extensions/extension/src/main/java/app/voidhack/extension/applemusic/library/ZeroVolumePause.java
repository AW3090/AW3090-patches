package app.voidhack.extension.applemusic.library;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import java.util.Locale;

/** Pauses when the media volume reaches zero and resumes when it is raised again. */
public final class ZeroVolumePause {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Context app;
    private static MediaController controller;
    /** This class paused playback and may resume it. */
    private static boolean pausedByMute;
    /** The player has confirmed our pause, so a later "playing" state is the user's choice. */
    private static boolean pauseConfirmed;
    /** The user pressed play again at zero volume: leave playback alone until the volume is raised. */
    private static boolean allowSilent;

    private ZeroVolumePause() {}

    /** Called right after the app creates a MediaSession. */
    public static void observe(Context context, MediaSession session) {
        MAIN.post(() -> {
            register(context.getApplicationContext());
            MediaController created = session.getController();
            created.registerCallback(new MediaController.Callback() {
                @Override public void onPlaybackStateChanged(PlaybackState state) {
                    onState(created, state);
                }
            }, MAIN);
            onState(created, created.getPlaybackState());
        });
    }

    private static void register(Context context) {
        if (app != null) return;
        app = context;
        IntentFilter filter = new IntentFilter("android.media.VOLUME_CHANGED_ACTION");
        filter.addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) {
                // Headphones went away: never resume out loud on another output.
                if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) pausedByMute = false;
                else apply();
            }
        };
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else app.registerReceiver(receiver, filter);
    }

    private static boolean playing(PlaybackState state) {
        return state != null && (state.getState() == PlaybackState.STATE_PLAYING
                || state.getState() == PlaybackState.STATE_BUFFERING);
    }

    private static void onState(MediaController source, PlaybackState state) {
        if (!playing(state)) {
            if (source == controller && pausedByMute) pauseConfirmed = true;
            return;
        }
        controller = source;
        if (pausedByMute && pauseConfirmed) {
            pausedByMute = false;
            if (muted()) allowSilent = true;
        }
        apply();
    }

    private static boolean muted() {
        AudioManager audio = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        return audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
                || audio.isStreamMute(AudioManager.STREAM_MUSIC);
    }

    private static void apply() {
        boolean muted = muted();
        if (!muted) allowSilent = false;
        if (!enabled(app)) {
            pausedByMute = false;
            return;
        }
        if (controller == null) return;
        // Casting has its own volume.
        MediaController.PlaybackInfo info = controller.getPlaybackInfo();
        if (info != null && info.getPlaybackType() == MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE) return;
        boolean playing = playing(controller.getPlaybackState());
        if (muted && playing && !allowSilent && !pausedByMute) {
            pausedByMute = true;
            pauseConfirmed = false;
            controller.getTransportControls().pause();
        } else if (!muted && pausedByMute) {
            pausedByMute = false;
            AudioManager audio = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
            // Another app may have started playing in the meantime.
            // A pause still in flight also needs play() to cancel it.
            if (playing || !audio.isMusicActive()) controller.getTransportControls().play();
        }
    }

    public static boolean enabled(Context c) {
        return c.getSharedPreferences("voidhack_zero_volume", Context.MODE_PRIVATE).getBoolean("enabled", true);
    }

    static void set(Context c, boolean on) {
        c.getSharedPreferences("voidhack_zero_volume", Context.MODE_PRIVATE).edit().putBoolean("enabled", on).apply();
    }

    static String title() {
        return "vi".equals(Locale.getDefault().getLanguage())
                ? "Tạm dừng khi âm lượng bằng 0" : "Pause at zero volume";
    }

    static String summary() {
        return "vi".equals(Locale.getDefault().getLanguage())
                ? "Tăng âm lượng để phát tiếp" : "Raise the volume to resume";
    }
}
