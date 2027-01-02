package app.voidhack.extension.applemusic.appearance;

import android.text.TextUtils;
import android.text.method.SingleLineTransformationMethod;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.TextView;

/**
 * Keeps song titles in track rows on up to three lines. The layout already asks for this, but some
 * rows are put back to one line while the app runs, so it is applied again when the row is shown.
 */
public final class SongTitleWrap {
    private static final int LINES = 3;
    private static final int MAX_FIXES = 3;

    // Chẩn đoán: trạng thái thật của các hàng có tiêu đề, xem trong Version information.
    private static final java.util.Map<String, String> SEEN = new java.util.LinkedHashMap<>();

    private SongTitleWrap() {}

    public static String report() {
        if (SEEN.isEmpty()) return "\nTrack rows: none cut\n";
        StringBuilder text = new StringBuilder("\nTrack rows\n");
        for (String row : SEEN.values()) text.append(row).append('\n');
        return text.toString();
    }

    private static void record(TextView text) {
        if (!text.isAttachedToWindow() || !(text.getParent() instanceof ViewGroup)
                || !"title".equals(name(text)) || text.getLayout() == null) return;
        ViewGroup row = (ViewGroup) text.getParent();
        StringBuilder siblings = new StringBuilder();
        for (int i = 0; i < row.getChildCount(); i++) siblings.append(name(row.getChildAt(i))).append(',');
        android.text.Layout layout = text.getLayout();
        int cut = layout.getEllipsisCount(layout.getLineCount() - 1);
        String value = text.getText().toString();
        // Chỉ quan tâm tiêu đề đang bị cắt.
        if (cut == 0 && !value.contains("…")) return;
        String key = row.getId() + ":" + siblings;
        SEEN.remove(key);
        SEEN.put(key, "- " + name(row) + " [" + siblings + "] max=" + text.getMaxLines()
                + " lines=" + text.getLineCount() + " cut=" + cut + " w=" + text.getWidth()
                + " h=" + text.getHeight() + " row=" + row.getHeight()
                + " single=" + (text.getTransformationMethod() instanceof SingleLineTransformationMethod)
                + " song=" + isSongTitle(text) + " \"" + value + "\"");
        if (SEEN.size() > 6) SEEN.remove(SEEN.keySet().iterator().next());
    }

    /** Called from the CustomTextView constructors. */
    public static void watch(TextView text) {
        text.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            private ViewTreeObserver.OnPreDrawListener check;

            @Override public void onViewAttachedToWindow(View view) {
                view.postDelayed(() -> record(text), 800);
                if (!isSongTitle(text)) return;
                apply(text);
                int[] fixes = {0};
                check = () -> {
                    // Bounded, so a view that is reset every frame can never stall drawing.
                    if (fixes[0] >= MAX_FIXES || !apply(text)) return true;
                    fixes[0]++;
                    return false;
                };
                view.getViewTreeObserver().addOnPreDrawListener(check);
            }

            @Override public void onViewDetachedFromWindow(View view) {
                if (check != null) view.getViewTreeObserver().removeOnPreDrawListener(check);
                check = null;
            }
        });
    }

    private static boolean isSongTitle(TextView text) {
        if (!(text.getParent() instanceof ViewGroup) || !"title".equals(name(text))) return false;
        ViewGroup row = (ViewGroup) text.getParent();
        for (int i = 0; i < row.getChildCount(); i++) {
            String sibling = name(row.getChildAt(i));
            if ("song_index".equals(sibling) || "chart_playlist_track_position".equals(sibling)) return true;
        }
        return false;
    }

    private static String name(View view) {
        int id = view.getId();
        // Generated ids have no resource package and cannot be looked up.
        if ((id >>> 24) == 0) return "";
        try {
            return view.getResources().getResourceEntryName(id);
        } catch (android.content.res.Resources.NotFoundException e) {
            return "";
        }
    }

    /** Returns true when something had to be changed. */
    private static boolean apply(TextView text) {
        boolean changed = false;
        if (text.getMaxLines() != LINES || text.getTransformationMethod() instanceof SingleLineTransformationMethod) {
            text.setSingleLine(false);
            text.setHorizontallyScrolling(false);
            text.setMaxLines(LINES);
            text.setEllipsize(TextUtils.TruncateAt.END);
            changed = true;
        }
        View row = (View) text.getParent();
        if (row == null) return changed;
        ViewGroup.LayoutParams size = row.getLayoutParams();
        if (size != null && size.height > 0) {
            row.setMinimumHeight(size.height);
            size.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            row.setLayoutParams(size);
            changed = true;
        }
        return changed;
    }
}
