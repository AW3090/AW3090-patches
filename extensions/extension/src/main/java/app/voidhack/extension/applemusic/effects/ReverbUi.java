package app.voidhack.extension.applemusic.effects;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** Adds the reverb button to the player's bottom row. */
public final class ReverbUi implements Application.ActivityLifecycleCallbacks {
    private static final String CREDIT =
            "Reverb ported from apple-music-rust\nhttps://github.com/cheditx/apple-music-rust\nAuthor: cheditx and contributors\nDesign: after J. Stautner and M. Puckette\n\nMIT License\n\nCopyright (c) 2026 apple-music-rust contributors\n\nPermission is hereby granted, free of charge, to any person obtaining a copy\nof this software and associated documentation files (the \"Software\"), to deal\nin the Software without restriction, including without limitation the rights\nto use, copy, modify, merge, publish, distribute, sublicense, and/or sell\ncopies of the Software, and to permit persons to whom the Software is\nfurnished to do so, subject to the following conditions:\n\nThe above copyright notice and this permission notice shall be included in all\ncopies or substantial portions of the Software.\n\nTHE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR\nIMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,\nFITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE\nAUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER\nLIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,\nOUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE\nSOFTWARE.";
    private static final String TAG = "voidhack_reverb";

    public static void install(Application app) {
        ReverbPlayback.amount = preferences(app).getInt("amount", 0) / 100f;
        app.registerActivityLifecycleCallbacks(new ReverbUi());
    }

    private static SharedPreferences preferences(android.content.Context context) {
        return context.getSharedPreferences("voidhack_effects", 0);
    }

    @Override public void onActivityCreated(Activity activity, Bundle state) {
        View root = activity.getWindow().getDecorView();
        root.getViewTreeObserver().addOnGlobalLayoutListener(() -> place(activity, root));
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
        if (button == null) {
            button = new TextView(activity);
            button.setTag(TAG);
            button.setText("FX");
            button.setTextColor(Color.WHITE);
            button.setTextSize(15);
            button.setGravity(Gravity.CENTER);
            button.setContentDescription("Reverb");
            button.setOnClickListener(v -> open(activity));
            int size = Math.round(44 * activity.getResources().getDisplayMetrics().density);
            row.addView(button, new ViewGroup.LayoutParams(size, size));
            return;
        }
        // Halfway between the lyrics and cast buttons. Setters ignore unchanged values.
        float x = (lyrics.getLeft() + lyrics.getWidth() / 2f + cast.getLeft() + cast.getWidth() / 2f) / 2f;
        button.setX(x - button.getWidth() / 2f);
        button.setY(cast.getTop() + (cast.getHeight() - button.getHeight()) / 2f);
        int visibility = cast.getVisibility();
        if (button.getVisibility() != visibility) button.setVisibility(visibility);
        if (button.getAlpha() != cast.getAlpha()) button.setAlpha(cast.getAlpha());
    }

    private static void open(Activity activity) {
        boolean vi = "vi".equals(activity.getResources().getConfiguration().getLocales().get(0).getLanguage());
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);
        TextView value = new TextView(activity);
        SeekBar bar = new SeekBar(activity);
        bar.setMax(100);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seek, int progress, boolean user) {
                ReverbPlayback.amount = progress / 100f;
                value.setText("Reverb: " + progress + "%");
                preferences(activity).edit().putInt("amount", progress).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar seek) {}
            @Override public void onStopTrackingTouch(SeekBar seek) {}
        });
        value.setText("Reverb: 0%");
        bar.setProgress(Math.round(ReverbPlayback.amount * 100));
        box.addView(value);
        box.addView(bar);
        String[] names = vi ? new String[] {"Tắt", "Nhẹ 35%", "Sâu 50%"} : new String[] {"Off", "Light 35%", "Deep 50%"};
        int[] levels = {0, 35, 50};
        for (int i = 0; i < 3; i++) {
            int level = levels[i];
            TextView preset = new TextView(activity);
            preset.setText(names[i]);
            preset.setTextSize(17);
            preset.setPadding(0, pad / 2, 0, pad / 2);
            preset.setOnClickListener(v -> bar.setProgress(level));
            box.addView(preset);
        }
        TextView credit = new TextView(activity);
        credit.setText("Reverb: apple-music-rust © cheditx & contributors (MIT)");
        credit.setTextSize(12);
        credit.setOnClickListener(v -> new AlertDialog.Builder(activity).setMessage(CREDIT).show());
        box.addView(credit);
        new AlertDialog.Builder(activity).setTitle(vi ? "Hiệu ứng" : "Effects").setView(box).show();
    }

    @Override public void onActivityStarted(Activity activity) {}
    @Override public void onActivityResumed(Activity activity) {}
    @Override public void onActivityPaused(Activity activity) {}
    @Override public void onActivityStopped(Activity activity) {}
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) {}
    @Override public void onActivityDestroyed(Activity activity) {}
}
