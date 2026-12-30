package app.voidhack.extension.applemusic.tablet;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Phone landscape player: spreads the title, seek bar and buttons up the right column, as on iOS,
 * instead of leaving them packed at the bottom. The lyrics preview keeps the space above the title.
 */
final class LandscapeSpread {
    /** Where the song title starts, as a share of the page height. */
    private static final float TITLE_TOP = 0.22f;
    private static final Map<View, Integer> BASE = new WeakHashMap<>();
    private static final Map<View, Integer> ADDED = new WeakHashMap<>();

    private LandscapeSpread() {}

    static void apply(View host) {
        if (!LandscapeLyricsPreview.isPhonePreview(host)) return;
        visit(host);
    }

    // Each player page is its own fragment view. Every page is handled once per pass.
    private static void visit(View view) {
        if (!(view instanceof ViewGroup group)) return;
        int preview = id(group, "voidhack_landscape_lyrics");
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            if (preview != 0 && child.getId() == preview) spread(group);
            else visit(child);
        }
    }

    private static void spread(ViewGroup page) {
        // Positions are stale until the margins set by an earlier pass have been laid out.
        if (page.isLayoutRequested()) return;
        View title = named(page, "title");
        View subtitle = named(page, "subtitle");
        if (title == null || subtitle == null || page.getHeight() == 0 || title.getHeight() == 0
                || page.getWidth() <= page.getHeight()) return;
        int[] titleAt = new int[2];
        int[] pageAt = new int[2];
        title.getLocationInWindow(titleAt);
        page.getLocationInWindow(pageAt);
        int previous = ADDED.getOrDefault(page, 0);
        int free = titleAt[1] - pageAt[1] - Math.round(page.getHeight() * TITLE_TOP);
        int extra = Math.max(0, Math.min(previous + free, Math.round(page.getHeight() * 0.35f)));
        if (Math.abs(extra - previous) <= 2) return;
        ADDED.put(page, extra);
        // Gaps: under the artist, above the transport buttons, above the bottom row.
        margin(subtitle, false, Math.round(extra * 0.25f));
        for (String id : new String[] {"play_pause", "previous_rewind", "next_fast_forward"}) {
            margin(named(page, id), true, Math.round(extra * 0.40f));
        }
        for (String id : new String[] {"player_lyrics", "media_route_button", "player_queue"}) {
            margin(named(page, id), true, Math.round(extra * 0.35f));
        }
    }

    private static void margin(View view, boolean top, int add) {
        if (view == null || !(view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams params)) return;
        Integer base = BASE.get(view);
        if (base == null) {
            base = top ? params.topMargin : params.bottomMargin;
            BASE.put(view, base);
        }
        if (top) params.topMargin = base + add;
        else params.bottomMargin = base + add;
        view.setLayoutParams(params);
    }

    private static View named(View root, String name) {
        int id = id(root, name);
        return id == 0 ? null : root.findViewById(id);
    }

    private static int id(View root, String name) {
        Context context = root.getContext();
        return context.getResources().getIdentifier(name, "id", context.getPackageName());
    }
}
