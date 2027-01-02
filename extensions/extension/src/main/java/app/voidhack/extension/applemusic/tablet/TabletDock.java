package app.voidhack.extension.applemusic.tablet;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

/**
 * Tablet landscape with the lyrics or queue tab open, arranged like iPadOS: the output button at
 * the bottom of the left column and the tab buttons at the bottom right of the screen.
 */
final class TabletDock {
    private static final String PROXY = "voidhack_dock_";

    private TabletDock() {}

    /** left and right are the ends of the seek bar in window coordinates. */
    static void arrange(ViewGroup page, View controls, int left, int right) {
        View cast = named(controls, "media_route_button");
        if (cast == null || cast.getWidth() == 0 || page.getWidth() == 0) return;
        float density = page.getResources().getDisplayMetrics().density;
        int[] origin = new int[2];
        page.getLocationInWindow(origin);
        float middle = y(cast) + cast.getHeight() / 2f;

        // Bottom left: where the sound goes.
        cast.setTranslationX(left - (x(cast) + cast.getPaddingLeft()));

        // Bottom right, from the edge inwards: queue, lyrics, then the extras that are showing.
        float edge = origin[0] + page.getWidth() - 24 * density;
        for (String name : new String[] {"player_queue", "player_lyrics"}) {
            View target = named(controls, name);
            if (target == null || target.getWidth() == 0) continue;
            edge -= target.getWidth();
            proxy(page, target, name, edge - origin[0], middle - origin[1] - target.getHeight() / 2f);
            edge -= 12 * density;
        }
        for (String name : new String[] {"voidhack_sing_slot", "vocal_ctrl", "translations_button"}) {
            View extra = named(page, name);
            if (extra == null || extra.getVisibility() != View.VISIBLE || extra.getWidth() == 0) continue;
            edge -= extra.getWidth();
            extra.setTranslationX(edge - x(extra));
            extra.setTranslationY(middle - (y(extra) + extra.getHeight() / 2f));
            edge -= 12 * density;
        }

        // Keep the last rows of the list above the buttons.
        for (String name : new String[] {"queue_main_content", "lyrics_main_content"}) {
            View list = named(page, name);
            if (list != null && list.getLayoutParams() instanceof ViewGroup.MarginLayoutParams params) {
                int room = Math.round(72 * density);
                if (params.bottomMargin != room) {
                    params.bottomMargin = room;
                    list.setLayoutParams(params);
                }
            }
        }
    }

    /** A button outside its parent gets no touches, so a copy on the page stands in for it. */
    private static void proxy(ViewGroup page, View target, String name, float x, float y) {
        View found = page.findViewWithTag(PROXY + name);
        Proxy proxy = found instanceof Proxy made ? made : null;
        if (proxy == null) {
            proxy = new Proxy(page.getContext(), target);
            proxy.setTag(PROXY + name);
            proxy.setContentDescription(target.getContentDescription());
            page.addView(proxy, new ViewGroup.LayoutParams(target.getWidth(), target.getHeight()));
        }
        proxy.setTranslationX(x - proxy.getLeft());
        proxy.setTranslationY(y - proxy.getTop());
        // Out of reach but still clickable from code.
        target.setAlpha(0f);
        target.setTranslationX(-2f * page.getWidth());
    }

    private static View named(View root, String name) {
        int id = root.getResources().getIdentifier(name, "id", root.getContext().getPackageName());
        return id == 0 ? null : root.findViewById(id);
    }

    // Positions in the window before this class moved anything.
    private static float x(View view) {
        int[] at = new int[2];
        view.getLocationInWindow(at);
        return at[0] - view.getTranslationX();
    }

    private static float y(View view) {
        int[] at = new int[2];
        view.getLocationInWindow(at);
        return at[1] - view.getTranslationY();
    }

    /** Draws another button and passes taps on to it. */
    private static final class Proxy extends View {
        private final View target;
        private boolean selected, enabled = true;
        private final ViewTreeObserver.OnPreDrawListener follow = () -> {
            if (selected != target().isSelected() || enabled != target().isEnabled()) {
                selected = target().isSelected();
                enabled = target().isEnabled();
                invalidate();
            }
            return true;
        };

        Proxy(Context context, View target) {
            super(context);
            this.target = target;
            setClickable(true);
            setOnClickListener(v -> {
                target.performClick();
                invalidate();
            });
        }

        private View target() { return target; }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            getViewTreeObserver().addOnPreDrawListener(follow);
        }

        @Override protected void onDetachedFromWindow() {
            getViewTreeObserver().removeOnPreDrawListener(follow);
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas canvas) {
            target.draw(canvas);
        }
    }
}
