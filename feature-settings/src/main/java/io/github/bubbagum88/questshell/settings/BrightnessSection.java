package io.github.bubbagum88.questshell.settings;

import android.content.ContentResolver;
import android.content.Context;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * A test (spec 05): does Android's own brightness setting change the Quest 1
 * panel? Meta's slider uses its VR runtime instead, so this may do nothing.
 */
final class BrightnessSection implements SettingsSection {
    @Override public String title() { return "Brightness (test)"; }

    @Override
    public View createView(Context context) {
        LinearLayout box = Ui.column(context);
        if (!Settings.System.canWrite(context)) {
            box.addView(Ui.text(context,
                    "Needs permission to change system settings. Grant it once over adb:\n\n"
                            + "adb shell appops set " + context.getPackageName() + " WRITE_SETTINGS allow\n\n"
                            + "Then open this again."));
            return box;
        }
        ContentResolver resolver = context.getContentResolver();
        int mode = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
        if (mode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC) {
            box.addView(Ui.text(context, "Brightness is set to automatic; the slider may be overridden."));
        }
        int value = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, SettingsText.BRIGHTNESS_MAX);
        TextView label = Ui.text(context, "");
        SeekBar slider = new SeekBar(context);
        slider.setMax(100);
        slider.setProgress(SettingsText.brightnessPercent(value));
        label.setText(SettingsText.brightnessPercent(value) + "%  (Android value " + value + ")");
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                int v = SettingsText.brightnessValue(progress);
                Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, v);
                label.setText(progress + "%  (Android value " + v + ")");
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        box.addView(label);
        box.addView(slider);
        box.addView(Ui.text(context,
                "If the panel doesn't change, Android's setting doesn't reach the Quest 1 display."));
        return box;
    }
}
