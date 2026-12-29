package app.voidhack.extension.applemusic.library;

import android.content.Context;
import android.media.AudioTrack;
import android.media.VolumeShaper;
import android.os.Build;
import android.os.Looper;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/** Ramps the volume down before the player pauses its AudioTrack, and up when it plays again. */
public final class PlaybackFade {
    private static final int FADE_MS = 350;
    private static final Map<AudioTrack, VolumeShaper> SHAPERS = new WeakHashMap<>();
    private static Context app;
    /** The last pause faded out, so the next play fades in. */
    private static boolean faded;

    private PlaybackFade() {}

    /** Called at the start of Application.onCreate. */
    public static void init(Context context) {
        app = context;
    }

    /** Replaces AudioTrack.pause() in the player's audio sink. Runs on the playback thread. */
    public static void pause(AudioTrack track) {
        if (Build.VERSION.SDK_INT >= 26 && app != null && enabled(app)
                && Looper.myLooper() != Looper.getMainLooper()
                && track.getPlayState() == AudioTrack.PLAYSTATE_PLAYING
                && ramp(track, 1f, 0f)) {
            faded = true;
            try {
                Thread.sleep(FADE_MS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
        track.pause();
    }

    /** Replaces AudioTrack.play() in the player's audio sink. */
    public static void play(AudioTrack track) {
        if (Build.VERSION.SDK_INT >= 26 && app != null) {
            boolean shaped;
            synchronized (SHAPERS) {
                shaped = SHAPERS.containsKey(track);
            }
            if (faded || shaped) {
                faded = false;
                // Always replace a faded-out shaper, even if the option was just switched off.
                if (!enabled(app) || !ramp(track, 0f, 1f)) release(track);
            }
        }
        track.play();
    }

    private static boolean ramp(AudioTrack track, float from, float to) {
        try {
            VolumeShaper shaper = track.createVolumeShaper(new VolumeShaper.Configuration.Builder()
                    .setDuration(FADE_MS)
                    .setCurve(new float[] {0f, 1f}, new float[] {from, to})
                    .setInterpolatorType(VolumeShaper.Configuration.INTERPOLATOR_TYPE_LINEAR)
                    .build());
            shaper.apply(VolumeShaper.Operation.PLAY);
            VolumeShaper old;
            synchronized (SHAPERS) {
                old = SHAPERS.put(track, shaper);
            }
            // Closed after the new one applies, so the volume never jumps in between.
            if (old != null) old.close();
            return true;
        } catch (RuntimeException unsupported) {
            // Offloaded and direct outputs cannot be shaped.
            return false;
        }
    }

    private static void release(AudioTrack track) {
        VolumeShaper old;
        synchronized (SHAPERS) {
            old = SHAPERS.remove(track);
        }
        if (old != null) old.close();
    }

    public static boolean enabled(Context c) {
        return c.getSharedPreferences("voidhack_fade", Context.MODE_PRIVATE).getBoolean("enabled", true);
    }

    static void set(Context c, boolean on) {
        c.getSharedPreferences("voidhack_fade", Context.MODE_PRIVATE).edit().putBoolean("enabled", on).apply();
    }

    private static boolean vietnamese(Context c) {
        Locale locale = c.getResources().getConfiguration().getLocales().get(0);
        return "vi".equals(locale.getLanguage());
    }

    static String title(Context c) {
        return vietnamese(c) ? "Nhỏ dần khi dừng, to dần khi phát" : "Fade on pause and resume";
    }

    static String summary(Context c) {
        return vietnamese(c) ? "Âm lượng thay đổi mượt thay vì ngắt đột ngột" : "Smooth volume instead of a sudden stop";
    }
}
