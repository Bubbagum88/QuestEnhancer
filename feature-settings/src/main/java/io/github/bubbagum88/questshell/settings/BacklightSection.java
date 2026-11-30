package io.github.bubbagum88.questshell.settings;

import android.content.Context;
import android.widget.LinearLayout;

import java.util.Map;

/** Holding the display backlight, through QuestEnhancer's {@code qebacklight} (spec 06). */
final class BacklightSection extends RootSection {
    @Override public String title() { return "Backlight"; }
    @Override String tool() { return "qebacklight"; }
    @Override String missingToolText() {
        return "Needs QuestEnhancer fix 12 (the backlight module). Flash it in Magisk, restart, then open this again.";
    }
    @Override String statusCommand() { return "qebacklight status"; }

    @Override
    void fill(Context context, LinearLayout box, Map<String, String> s) {
        box.addView(Ui.toggle(context, "Hold brightness", RootOptions.isOn(s, "pin"),
                on -> run(on ? "qebacklight pin on" : "qebacklight pin off")));
        box.addView(Ui.choice(context, "Value", RootOptions.BACKLIGHT_VALUES,
                RootOptions.indexOf(RootOptions.BACKLIGHT_VALUES, s.get("value")),
                value -> run(RootOptions.backlightValueCommand(value))));
        box.addView(Ui.text(context, "\nNow " + s.get("now") + " of " + s.get("max")
                + ". A change applies within 2 s."));
    }
}
