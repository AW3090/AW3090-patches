package app.voidhack.extension.applemusic.library;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.TextView;

import app.voidhack.extension.applemusic.diagnostics.PatchLog;

import java.lang.ref.WeakReference;

/**
 * The search pill at the top of Apple Music's own Settings screen. It lives in the activity's
 * content view and follows the settings list, so the list's own layout is left alone.
 */
final class SettingsSearchBar {
    private static WeakReference<View> shown = new WeakReference<>(null);
    private static WeakReference<ViewGroup> list = new WeakReference<>(null);

    private SettingsSearchBar() {}

    /** True once the pill has been placed; the patch page then needs no field of its own. */
    static boolean available() {
        View bar = shown.get();
        return bar != null && bar.isAttachedToWindow();
    }

    static void install(Activity activity, Object fragment, Runnable open) {
        View decor = activity.getWindow().getDecorView();
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null) return;
        View old = shown.get();
        if (old != null && old.getParent() instanceof ViewGroup parent) parent.removeView(old);

        TextView bar = pill(activity, PatchSettings.label(activity, "search"));
        bar.setOnClickListener(v -> open.run());
        bar.setVisibility(View.GONE);
        content.addView(bar, new FrameLayout.LayoutParams(-1, dp(activity, 44), Gravity.TOP));
        shown = new WeakReference<>(bar);

        decor.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            private boolean seen;

            @Override public boolean onPreDraw() {
                try {
                    View root = (View) MusicReflection.call(fragment, "getView");
                    // The view does not exist yet right after onCreate.
                    if (root == null && !seen) return true;
                    if (root == null || !root.isAttachedToWindow() || shown.get() != bar) {
                        remove();
                        return true;
                    }
                    seen = true;
                    ViewGroup found = findList(root);
                    if (found == null || !root.isShown()) {
                        bar.setVisibility(View.GONE);
                        return true;
                    }
                    place(found);
                } catch (ReflectiveOperationException | RuntimeException error) {
                    PatchLog.w("SettingsSearch", "Could not place the search field", error);
                    remove();
                }
                return true;
            }

            private void place(ViewGroup found) throws ReflectiveOperationException {
                int room = dp(activity, 60);
                if (list.get() != found) {
                    list = new WeakReference<>(found);
                    found.setClipToPadding(false);
                    found.setPadding(found.getPaddingLeft(), found.getPaddingTop() + room,
                            found.getPaddingRight(), found.getPaddingBottom());
                    MusicReflection.call(found, "scrollToPosition", 0);
                    return;
                }
                int offset = (int) MusicReflection.call(found, "computeVerticalScrollOffset");
                int[] at = new int[2];
                int[] origin = new int[2];
                found.getLocationInWindow(at);
                content.getLocationInWindow(origin);
                float y = at[1] - origin[1] + found.getPaddingTop() - room + dp(activity, 8) - offset;
                float alpha = Math.max(0f, 1f - offset / (float) room);
                if (bar.getTranslationY() != y) bar.setTranslationY(y);
                if (bar.getAlpha() != alpha) bar.setAlpha(alpha);
                int visibility = alpha > 0.05f ? View.VISIBLE : View.GONE;
                if (bar.getVisibility() != visibility) bar.setVisibility(visibility);
                ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) bar.getLayoutParams();
                int side = at[0] - origin[0] + dp(activity, 20);
                int width = found.getWidth() - dp(activity, 40);
                if (params.leftMargin != side || params.width != width) {
                    params.leftMargin = side;
                    params.width = width;
                    bar.setLayoutParams(params);
                }
            }

            private void remove() {
                decor.getViewTreeObserver().removeOnPreDrawListener(this);
                if (bar.getParent() instanceof ViewGroup parent) parent.removeView(bar);
            }
        });
    }

    /** Scrolls Apple Music's list until a row with this text shows, then flashes it. */
    static void reveal(String title) {
        ViewGroup found = list.get();
        if (found == null) return;
        try {
            MusicReflection.call(found, "scrollToPosition", 0);
        } catch (ReflectiveOperationException | RuntimeException ignored) {}
        found.postDelayed(() -> step(found, title, 40), 100);
    }

    private static void step(ViewGroup found, String title, int left) {
        View match = findText(found, title);
        if (match != null) {
            View row = match.getParent() instanceof View parent ? parent : match;
            row.animate().alpha(0.3f).setDuration(200)
                    .withEndAction(() -> row.animate().alpha(1f).setDuration(400));
        } else if (left > 0 && found.canScrollVertically(1)) {
            found.scrollBy(0, found.getHeight() / 3);
            found.postDelayed(() -> step(found, title, left - 1), 16);
        }
    }

    private static View findText(View view, String title) {
        if (view instanceof TextView text && title.contentEquals(text.getText())) return view;
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findText(group.getChildAt(i), title);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static ViewGroup findList(View view) {
        if (view instanceof ViewGroup group) {
            for (Class<?> type = view.getClass(); type != null; type = type.getSuperclass()) {
                if (type.getName().endsWith("RecyclerView")) return group;
            }
            for (int i = 0; i < group.getChildCount(); i++) {
                ViewGroup found = findList(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    /** A rounded grey field with a magnifier, like the one over Apple Music's song search. */
    static TextView pill(Context context, String hint) {
        TextView view = new TextView(context);
        view.setHint(hint);
        style(view);
        return view;
    }

    static void style(TextView view) {
        Context context = view.getContext();
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(0x1F787880);
        shape.setCornerRadius(dp(context, 12));
        view.setBackground(shape);
        view.setTextSize(17);
        view.setHintTextColor(0xFF8E8E93);
        view.setSingleLine(true);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setPadding(dp(context, 12), 0, dp(context, 12), 0);
        Magnifier icon = new Magnifier(dp(context, 2));
        icon.setBounds(0, 0, dp(context, 18), dp(context, 18));
        view.setCompoundDrawablesRelative(icon, null, null, null);
        view.setCompoundDrawablePadding(dp(context, 8));
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static final class Magnifier extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Magnifier(float width) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(width);
            paint.setColor(0xFF8E8E93);
        }

        @Override public void draw(Canvas canvas) {
            float size = getBounds().width();
            canvas.drawCircle(size * 0.42f, size * 0.42f, size * 0.32f, paint);
            canvas.drawLine(size * 0.66f, size * 0.66f, size * 0.92f, size * 0.92f, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
