package app.voidhack.extension.applemusic.effects;

import android.app.Activity;
import android.view.Window;
import android.view.MotionEvent;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.Typeface;
import android.graphics.RectF;
import android.graphics.Path;
import android.graphics.Paint;
import android.graphics.Canvas;
import android.content.Context;
import android.app.Dialog;
import android.app.AlertDialog;
import android.app.Application;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;
import java.util.function.IntConsumer;

/** Adds the effects button to the player's bottom row. */
public final class ReverbUi implements Application.ActivityLifecycleCallbacks {
    private static final String CREDIT =
            "Reverb ported from apple-music-rust\nhttps://github.com/cheditx/apple-music-rust\nAuthor: cheditx and contributors\nDesign: after J. Stautner and M. Puckette\n\nMIT License\n\nCopyright (c) 2026 apple-music-rust contributors\n\nPermission is hereby granted, free of charge, to any person obtaining a copy\nof this software and associated documentation files (the \"Software\"), to deal\nin the Software without restriction, including without limitation the rights\nto use, copy, modify, merge, publish, distribute, sublicense, and/or sell\ncopies of the Software, and to permit persons to whom the Software is\nfurnished to do so, subject to the following conditions:\n\nThe above copyright notice and this permission notice shall be included in all\ncopies or substantial portions of the Software.\n\nTHE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR\nIMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,\nFITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE\nAUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER\nLIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,\nOUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE\nSOFTWARE.";
    private static final String GHOST = "voidhack_cast_ghost";
    private static final String TAG = "voidhack_reverb";

    public static void install(Application app) {
        ReverbPlayback.amount = preferences(app).getInt("amount", 0) / 100f;
        FxSpeed.speed = preferences(app).getInt("speed", 100) / 100f;
        app.registerActivityLifecycleCallbacks(new ReverbUi());
    }

    private static SharedPreferences preferences(android.content.Context context) {
        return context.getSharedPreferences("voidhack_effects", 0);
    }

    @Override public void onActivityCreated(Activity activity, Bundle state) {
        View root = activity.getWindow().getDecorView();
        root.getViewTreeObserver().addOnPreDrawListener(() -> {
            place(activity, root);
            return true;
        });
    }

    private static View named(Activity activity, View root, String name) {
        int id = activity.getResources().getIdentifier(name, "id", activity.getPackageName());
        return id == 0 ? null : root.findViewById(id);
    }

    private static void place(Activity activity, View root) {
        View cast = named(activity, root, "media_route_button");
        if (cast == null || !(cast.getParent() instanceof ViewGroup)) return;
        ViewGroup row = (ViewGroup) cast.getParent();
        // Only the player's ConstraintLayout tolerates an unconstrained child.
        if (!row.getClass().getName().endsWith("ConstraintLayout")) return;
        View lyrics = named(activity, row, "player_lyrics");
        if (lyrics == null || lyrics.getParent() != row) return;
        TextView button = (TextView) row.findViewWithTag(TAG);
        View queue = named(activity, row, "player_queue");
        if (queue == null || queue.getParent() != row) return;
        float density = activity.getResources().getDisplayMetrics().density;
        int size = Math.round(44 * density);
        View ghost = row.findViewWithTag(GHOST);
        if (button == null) {
            button = new TextView(activity);
            button.setTag(TAG);
            button.setText("FX");
            button.setTextColor(Color.WHITE);
            button.setTextSize(16);
            button.setGravity(Gravity.CENTER);
            button.setContentDescription("Effects");
            button.setOnClickListener(v -> open(activity));
            row.addView(button, new ViewGroup.LayoutParams(size, size));
            View placeholder = new CastIcon(activity);
            placeholder.setTag(GHOST);
            row.addView(placeholder, new ViewGroup.LayoutParams(size, size));
            return;
        }
        if (ghost == null) return;
        // Four equal steps: lyrics, FX, cast, queue. Lyrics and queue stay put.
        float first = lyrics.getLeft() + lyrics.getWidth() / 2f;
        float step = (queue.getLeft() + queue.getWidth() / 2f - first) / 3;
        float middle = lyrics.getTop() + lyrics.getHeight() / 2f;
        button.setX(first + step - button.getWidth() / 2f);
        button.setY(middle - button.getHeight() / 2f);
        boolean castShown = cast.getVisibility() == View.VISIBLE && cast.getWidth() > 0;
        if (castShown) cast.setTranslationX(first + 2 * step - cast.getLeft() - cast.getWidth() / 2f);
        ghost.setX(first + 2 * step - ghost.getWidth() / 2f);
        ghost.setY(middle - ghost.getHeight() / 2f);
        int wanted = castShown ? View.INVISIBLE : View.VISIBLE;
        if (ghost.getVisibility() != wanted) ghost.setVisibility(wanted);
        // Follow the row's fade, which the lyrics button shares.
        if (button.getAlpha() != lyrics.getAlpha()) button.setAlpha(lyrics.getAlpha());
        float grey = lyrics.getAlpha() * 0.35f;
        if (ghost.getAlpha() != grey) ghost.setAlpha(grey);
    }

    /** Greyed stand-in shown while the app hides its cast button. */
    private static final class CastIcon extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        CastIcon(Context context) {
            super(context);
            paint.setColor(Color.WHITE);
            paint.setStyle(Paint.Style.STROKE);
            setContentDescription("Cast unavailable");
        }

        @Override protected void onDraw(Canvas canvas) {
            float u = getWidth() / 44f;
            paint.setStrokeWidth(2 * u);
            Path screen = new Path();
            screen.moveTo(12 * u, 18 * u);
            screen.lineTo(12 * u, 14 * u);
            screen.lineTo(32 * u, 14 * u);
            screen.lineTo(32 * u, 30 * u);
            screen.lineTo(25 * u, 30 * u);
            canvas.drawPath(screen, paint);
            for (int r = 2; r <= 10; r += 4) {
                canvas.drawArc(new RectF((12 - r) * u, (30 - r) * u, (12 + r) * u, (30 + r) * u),
                        270, 90, false, paint);
            }
        }
    }

    /** Thick capsule bar like the player's progress bar. */
    private static final class Capsule extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final IntConsumer changed;
        private final int max;
        private int value;

        Capsule(Context context, int max, int value, IntConsumer changed) {
            super(context);
            this.max = max;
            this.changed = changed;
            set(value);
        }

        void set(int next) {
            value = Math.max(0, Math.min(max, next));
            changed.accept(value);
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float height = 8 * getResources().getDisplayMetrics().density;
            float top = (getHeight() - height) / 2, radius = height / 2;
            RectF track = new RectF(0, top, getWidth(), top + height);
            paint.setColor(0x40FFFFFF);
            canvas.drawRoundRect(track, radius, radius, paint);
            canvas.save();
            canvas.clipRect(0, 0, getWidth() * value / (float) max, getHeight());
            paint.setColor(0xEEFFFFFF);
            canvas.drawRoundRect(track, radius, radius, paint);
            canvas.restore();
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            getParent().requestDisallowInterceptTouchEvent(true);
            if (event.getAction() != MotionEvent.ACTION_CANCEL) set(Math.round(event.getX() / getWidth() * max));
            return true;
        }
    }

    private static TextView label(Activity activity, String text, int sp, int color) {
        TextView view = new TextView(activity);
        view.setText(text);
        view.setTextSize(sp);
        view.setTextColor(color);
        return view;
    }

    private static void open(Activity activity) {
        boolean vi = "vi".equals(activity.getResources().getConfiguration().getLocales().get(0).getLanguage());
        float density = activity.getResources().getDisplayMetrics().density;
        int pad = Math.round(24 * density), bar = Math.round(44 * density);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, pad);
        GradientDrawable sheet = new GradientDrawable();
        sheet.setColor(0xF21C1C1E);
        sheet.setCornerRadius(28 * density);
        box.setBackground(sheet);
        TextView title = label(activity, vi ? "Hiệu ứng" : "Effects", 20, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(title);

        // Speed runs from 0.50x to 1.50x; tap its label to return to normal.
        TextView speedText = label(activity, "", 15, 0xFFAEAEB2);
        speedText.setPadding(0, pad, 0, 0);
        box.addView(speedText);
        Capsule speed = new Capsule(activity, 100, Math.round(FxSpeed.speed * 100) - 50, value -> {
            int percent = value + 50;
            FxSpeed.speed = percent / 100f;
            speedText.setText(String.format(Locale.ROOT, "%s  %.2f×", vi ? "Tốc độ" : "Speed", percent / 100f));
            preferences(activity).edit().putInt("speed", percent).apply();
        });
        speedText.setOnClickListener(v -> speed.set(50));
        box.addView(speed, -1, bar);

        TextView reverbText = label(activity, "", 15, 0xFFAEAEB2);
        reverbText.setPadding(0, pad / 2, 0, 0);
        box.addView(reverbText);
        box.addView(new Capsule(activity, 100, Math.round(ReverbPlayback.amount * 100), value -> {
            ReverbPlayback.amount = value / 100f;
            reverbText.setText("Reverb  " + value + "%");
            preferences(activity).edit().putInt("amount", value).apply();
        }), -1, bar);

        TextView credit = label(activity, "Reverb: apple-music-rust © cheditx & contributors (MIT)", 11, 0xFF8E8E93);
        credit.setPadding(0, pad / 2, 0, 0);
        credit.setOnClickListener(v -> new AlertDialog.Builder(activity).setMessage(CREDIT).show());
        box.addView(credit);

        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(box);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.BOTTOM);
        dialog.show();
        window.setLayout(-1, -2);
    }

    @Override public void onActivityStarted(Activity activity) {}
    @Override public void onActivityResumed(Activity activity) {}
    @Override public void onActivityPaused(Activity activity) {}
    @Override public void onActivityStopped(Activity activity) {}
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) {}
    @Override public void onActivityDestroyed(Activity activity) {}
}
