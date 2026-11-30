package io.github.bubbagum88.questshell.settings;

import android.content.Context;
import android.widget.LinearLayout;

import java.util.Map;

/** The status LED, through QuestEnhancer's {@code questled} (spec 06). */
final class LedSection extends RootSection {
    @Override public String title() { return "Status LED"; }
    @Override String tool() { return "questled"; }
    @Override String missingToolText() {
        return "Needs QuestEnhancer fix 09 (the status LED module). Flash it in Magisk, restart, then open this again.";
    }
    @Override String statusCommand() { return "questled status"; }

    @Override
    void fill(Context context, LinearLayout box, Map<String, String> s) {
        box.addView(Ui.toggle(context, "LED effects", RootOptions.isOn(s, "enabled"),
                on -> run(on ? "questled on" : "questled off")));
        box.addView(Ui.text(context, "\nWhile worn"));
        box.addView(choice(context, "Effect", "effect", RootOptions.LED_EFFECTS, s.get("effect")));
        box.addView(choice(context, "Colour", "color", RootOptions.LED_COLOURS, s.get("color")));
        box.addView(choice(context, "Brightness", "bright", RootOptions.LED_BRIGHT, s.get("bright")));
        box.addView(choice(context, "Speed", "speed", RootOptions.LED_SPEED, s.get("speed")));
        box.addView(Ui.text(context, "\nCharging"));
        box.addView(choice(context, "Effect", "charge", RootOptions.LED_EFFECTS, s.get("charge")));
        box.addView(choice(context, "Colour", "chargecolor", RootOptions.LED_COLOURS, s.get("chargecolor")));
        if (!"running".equals(s.get("daemon"))) {
            box.addView(Ui.text(context, "\nThe LED service isn't running; changes apply after a restart."));
        }
    }

    private android.view.View choice(Context context, String label, String verb,
                                     RootOptions.Option[] options, String current) {
        return Ui.choice(context, label, options, RootOptions.indexOf(options, current),
                value -> run(RootOptions.ledCommand(verb, options, value)));
    }
}
