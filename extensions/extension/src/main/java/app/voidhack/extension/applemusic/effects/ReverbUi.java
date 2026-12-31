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
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Adds the effects button to the player's bottom row. */
public final class ReverbUi implements Application.ActivityLifecycleCallbacks {
    private static final String GHOST = "voidhack_cast_ghost";
    private static final String TAG = "voidhack_reverb";

    public static void install(Application app) {
        FxSettings.load(app);
        app.registerActivityLifecycleCallbacks(new ReverbUi());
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
        int id = activity.getResources().getIdentifier("media_route_button", "id", activity.getPackageName());
        if (id != 0) placeAll(activity, root, id);
    }

    private static void placeAll(Activity activity, View view, int id) {
        if (view.getId() == id) {
            placeRow(activity, view);
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) placeAll(activity, group.getChildAt(i), id);
        }
    }

    private static void placeRow(Activity activity, View cast) {
        if (!(cast.getParent() instanceof ViewGroup)) return;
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
            button.setTextColor(0x99FFFFFF);
            button.setTextSize(16);
            button.setGravity(Gravity.CENTER);
            button.setContentDescription("Effects");
            button.setOnClickListener(v -> open(activity));
            matchFont(activity, button);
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

        private final int ink;

        Capsule(Context context, int ink, int max, int value, IntConsumer changed) {
            super(context);
            this.ink = ink & 0x00FFFFFF;
            this.max = max;
            this.changed = changed;
            this.value = Math.max(0, Math.min(max, value));
        }

        /** Moves the bar without saving. */
        void show(int next) {
            value = Math.max(0, Math.min(max, next));
            invalidate();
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
            paint.setColor(0x26000000 | ink);
            canvas.drawRoundRect(track, radius, radius, paint);
            canvas.save();
            canvas.clipRect(0, 0, getWidth() * value / (float) max, getHeight());
            paint.setColor(0xCC000000 | ink);
            canvas.drawRoundRect(track, radius, radius, paint);
            canvas.restore();
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            getParent().requestDisallowInterceptTouchEvent(true);
            if (event.getAction() != MotionEvent.ACTION_CANCEL) set(Math.round(event.getX() / getWidth() * max));
            return true;
        }
    }

    private static View header(Activity activity, TextView title, String reset, Runnable action) {
        float density = activity.getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Math.round(16 * density), 0, 0);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView button = label(activity, reset, 13, 0xFFFA2D48);
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(0x26808080);
        pill.setCornerRadius(20 * density);
        button.setBackground(pill);
        int x = Math.round(14 * density), y = Math.round(6 * density);
        button.setPadding(x, y, x, y);
        button.setOnClickListener(v -> action.run());
        row.addView(button);
        return row;
    }

    /** iOS-style switch. */
    private static final class Toggle extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean on;

        Toggle(Context context, boolean initial, Consumer<Boolean> changed) {
            super(context);
            on = initial;
            setContentDescription("Only for this song");
            setOnClickListener(v -> {
                on = !on;
                invalidate();
                changed.accept(on);
            });
        }

        @Override protected void onDraw(Canvas canvas) {
            float radius = getHeight() / 2f;
            paint.setColor(on ? 0xFFFA2D48 : 0xFF48484A);
            canvas.drawRoundRect(new RectF(0, 0, getWidth(), getHeight()), radius, radius, paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(on ? getWidth() - radius : radius, radius, radius * 0.86f, paint);
        }
    }

    /** Copies the typeface and letter spacing of the artist line, so custom fonts apply too. */
    private static void matchFont(Activity activity, View target) {
        TextView source = firstText(named(activity, activity.getWindow().getDecorView(), "subtitle"));
        if (source != null) copyFont(source, target);
    }

    private static TextView firstText(View view) {
        if (view instanceof TextView) return (TextView) view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = firstText(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void copyFont(TextView source, View target) {
        if (target instanceof TextView) {
            TextView text = (TextView) target;
            text.setTypeface(source.getTypeface());
            text.setLetterSpacing(source.getLetterSpacing());
        } else if (target instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) target;
            for (int i = 0; i < group.getChildCount(); i++) copyFont(source, group.getChildAt(i));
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
        // 32 is UI_MODE_NIGHT_YES.
        boolean dark = (activity.getResources().getConfiguration().uiMode & 48) == 32;
        int primary = dark ? Color.WHITE : Color.BLACK;
        int secondary = dark ? 0xFFAEAEB2 : 0xFF6C6C70;
        int pad = Math.round(24 * density), bar = Math.round(44 * density);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, pad);
        GradientDrawable sheet = new GradientDrawable();
        sheet.setColor(dark ? 0xF21C1C1E : 0xF2FFFFFF);
        sheet.setCornerRadius(28 * density);
        box.setBackground(sheet);
        TextView title = label(activity, vi ? "Hiệu ứng" : "Effects", 20, primary);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(title);

        // Speed runs from 0.50x to 1.50x.
        TextView speedText = label(activity, "", 15, secondary);
        TextView reverbText = label(activity, "", 15, secondary);
        Capsule[] bars = new Capsule[2];
        Runnable show = () -> {
            speedText.setText(String.format(Locale.ROOT, "%s  %.2f×", vi ? "Tốc độ và cao độ" : "Speed and pitch", FxSettings.speed() / 100f));
            reverbText.setText("Reverb  " + FxSettings.reverb() + "%");
        };
        bars[0] = new Capsule(activity, primary, 100, FxSettings.speed() - 50, value -> {
            FxSettings.set(value + 50, FxSettings.reverb());
            show.run();
        });
        bars[1] = new Capsule(activity, primary, 100, FxSettings.reverb(), value -> {
            FxSettings.set(FxSettings.speed(), value);
            show.run();
        });
        String reset = vi ? "Đặt lại" : "Reset";
        box.addView(header(activity, speedText, reset, () -> bars[0].set(50)), -1, -2);
        box.addView(bars[0], -1, bar);
        box.addView(header(activity, reverbText, reset, () -> bars[1].set(0)), -1, -2);
        box.addView(bars[1], -1, bar);

        if (FxSettings.knowsSong()) {
            LinearLayout only = new LinearLayout(activity);
            only.setGravity(Gravity.CENTER_VERTICAL);
            only.setPadding(0, pad / 2, 0, 0);
            only.addView(label(activity, vi ? "Chỉ cho bài này" : "Only for this song", 17, primary),
                    new LinearLayout.LayoutParams(0, -2, 1));
            only.addView(new Toggle(activity, FxSettings.onlyThisSong(), on -> {
                FxSettings.setOnlyThisSong(on);
                // Turning it off brings back the shared values.
                bars[0].show(FxSettings.speed() - 50);
                bars[1].show(FxSettings.reverb());
                show.run();
            }), Math.round(51 * density), Math.round(31 * density));
            box.addView(only, -1, -2);
        }
        show.run();

        matchFont(activity, box);
        title.setTypeface(title.getTypeface(), Typeface.BOLD);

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
