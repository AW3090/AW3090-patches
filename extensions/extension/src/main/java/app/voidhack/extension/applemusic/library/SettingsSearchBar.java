package app.voidhack.extension.applemusic.library;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.TextView;

/** The look of the search field: a rounded grey pill with a magnifier. */
final class SettingsSearchBar {
    private SettingsSearchBar() {}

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
