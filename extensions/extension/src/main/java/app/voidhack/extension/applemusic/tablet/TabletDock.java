package app.voidhack.extension.applemusic.tablet;

import java.util.WeakHashMap;
import java.util.Set;
import java.util.Collections;
import android.content.Context;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

/**
 * Tablet landscape with the lyrics or queue tab open, arranged like iPadOS: the output button at
 * the bottom of the left column and the tab buttons at the bottom right of the screen.
 */
public final class TabletDock {
    private static final String PROXY = "voidhack_dock_";

    private TabletDock() {}

    /** Cast buttons placed here; the music effect patch must leave them and FX alone. */
    private static final Set<View> DOCKED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<View> HIDDEN = Collections.newSetFromMap(new WeakHashMap<>());

    public static boolean isDocked(View cast) {
        return DOCKED.contains(cast);
    }

    /** left and right are the ends of the seek bar in window coordinates. */
    static void arrange(ViewGroup page, View controls, int left, int right) {
        View cast = named(controls, "media_route_button");
        View lyrics = named(controls, "player_lyrics");
        if (cast == null || lyrics == null || lyrics.getHeight() == 0 || page.getWidth() == 0) return;
        DOCKED.add(cast);
        float density = page.getResources().getDisplayMetrics().density;
        int[] origin = new int[2];
        page.getLocationInWindow(origin);
        float middle = y(lyrics) + lyrics.getHeight() / 2f;

        // Keep the title, times and buttons within the width of the artwork.
        View artwork = artwork(page);
        if (artwork != null) {
            int[] at = new int[2];
            artwork.getLocationInWindow(at);
            int width = Math.min(artwork.getWidth(), artwork.getHeight());
            int start = at[0] + (artwork.getWidth() - width) / 2;
            int padLeft = Math.max(0, controls.getPaddingLeft() + start - left);
            int padRight = Math.max(0, controls.getPaddingRight() + right - (start + width));
            if (Math.abs(padLeft - controls.getPaddingLeft()) > 1
                    || Math.abs(padRight - controls.getPaddingRight()) > 1) {
                controls.setPadding(padLeft, controls.getPaddingTop(), padRight, controls.getPaddingBottom());
                return; // The next layout pass places the buttons.
            }
        }

        // Bottom left: where the sound goes, then FX.
        float size = cast.getWidth() > 0 ? cast.getWidth() : 44 * density;
        if (cast.getWidth() > 0) cast.setTranslationX(left - (x(cast) + cast.getPaddingLeft()));
        if (cast.getParent() instanceof ViewGroup row) {
            int[] at = new int[2];
            row.getLocationInWindow(at);
            View ghost = row.findViewWithTag("voidhack_cast_ghost");
            if (ghost != null) {
                ghost.setX(left - at[0]);
                ghost.setY(middle - at[1] - ghost.getHeight() / 2f);
            }
            View effects = row.findViewWithTag("voidhack_reverb");
            if (effects != null) {
                effects.setX(left - at[0] + size + 12 * density);
                effects.setY(middle - at[1] - effects.getHeight() / 2f);
            }
        }

        // Bottom right, from the edge inwards: queue, lyrics, then the lyrics tab's extras.
        float edge = origin[0] + page.getWidth() - 24 * density;
        for (String name : new String[] {"player_queue", "player_lyrics"}) {
            View target = named(controls, name);
            if (target == null || target.getWidth() == 0) continue;
            edge -= target.getWidth();
            proxy(page, target, name, edge - origin[0], middle - origin[1] - target.getHeight() / 2f);
            edge -= 12 * density;
        }
        View list = named(page, "lyrics_main_content");
        boolean lyricsOpen = list != null && list.isShown();
        for (String name : new String[] {
                "voidhack_sing_slot", "vocal_ctrl", "translations_button", "voidhack_translations_button"}) {
            View extra = named(page, name);
            if (extra == null || extra.getWidth() == 0) continue;
            if (!lyricsOpen) {
                HIDDEN.add(extra);
                extra.setAlpha(0f);
                extra.setTranslationX(-2f * page.getWidth());
                continue;
            }
            if (HIDDEN.remove(extra)) extra.setAlpha(1f);
            if (extra.getVisibility() != View.VISIBLE) continue;
            // The Sing slot is tall to hold its slider; line up the button in its bottom corner.
            float wide = extra.getWidth(), centerY = extra.getHeight() / 2f, inset = 0;
            if (extra instanceof ViewGroup slot && name.equals("voidhack_sing_slot") && slot.getChildCount() > 0) {
                View knob = slot.getChildAt(0);
                float side = Math.min(knob.getWidth(), knob.getHeight());
                if (side > 0) {
                    inset = extra.getWidth() - knob.getRight();
                    wide = side;
                    centerY = knob.getBottom() - side / 2f;
                }
            }
            edge -= wide;
            extra.setTranslationX(edge + wide + inset - extra.getWidth() - x(extra));
            extra.setTranslationY(middle - (y(extra) + centerY));
            edge -= 12 * density;
        }

        // Keep the last rows of the list above the buttons.
        for (String name : new String[] {"queue_main_content", "lyrics_main_content"}) {
            View content = named(page, name);
            if (content != null && content.getLayoutParams() instanceof ViewGroup.MarginLayoutParams params) {
                int room = Math.round(72 * density);
                if (params.bottomMargin != room) {
                    params.bottomMargin = room;
                    content.setLayoutParams(params);
                }
            }
        }
    }

    /** The page spans both columns again. */
    static void release(View controls) {
        View cast = named(controls, "media_route_button");
        if (cast == null || !DOCKED.remove(cast)) return;
        controls.setPadding(0, controls.getPaddingTop(), 0, controls.getPaddingBottom());
    }

    private static View artwork(View page) {
        for (String name : new String[] {"fullplayerSongImage", "artwork_image", "artwork_container"}) {
            View view = named(page.getRootView(), name);
            if (view != null && view.isShown() && view.getWidth() > 0) return view;
        }
        return null;
    }

    /** The visible copy of a docked button, or null when the button is where the app put it. */
    public static View standIn(View button) {
        for (android.view.ViewParent parent = button.getParent(); parent instanceof ViewGroup group;
                parent = parent.getParent()) {
            View found = group.findViewWithTag(PROXY + "player_lyrics");
            if (found instanceof Proxy proxy && proxy.target == button) return proxy;
        }
        return null;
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
        private int badgeSeen;
        private final ViewTreeObserver.OnPreDrawListener follow = () -> {
            View badge = badge();
            int badgeNow = badge == null || badge.getVisibility() != View.VISIBLE ? 0 : badge.getWidth() + 1;
            if (badgeNow != badgeSeen || selected != target().isSelected() || enabled != target().isEnabled()) {
                badgeSeen = badgeNow;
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
            View badge = badge();
            if (badge == null || badge.getVisibility() != View.VISIBLE) return;
            // An empty clip hides the original; drawing it here ignores that clip.
            badge.setClipBounds(new android.graphics.Rect());
            canvas.save();
            canvas.translate(badge.getX() - target.getLeft(), badge.getY() - target.getTop());
            badge.draw(canvas);
            canvas.restore();
        }

        private View badge() {
            return target.getParent() instanceof ViewGroup row
                    ? row.findViewWithTag("voidhack_lrclib_badge") : null;
        }
    }
}
