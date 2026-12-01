package io.github.bubbagum88.questshell.settings;

import android.content.Context;
import android.widget.LinearLayout;

import java.util.Map;

/** Meta's own telemetry switches, through root (spec 10). */
final class TelemetrySection extends RootSection {
    /** The switch last changed and the value asked for, to check it was kept. */
    private TelemetrySwitches.Switch asked;
    private boolean askedOn;

    @Override public String title() { return "Telemetry"; }
    @Override String tool() { return "oculuspreferences"; }
    @Override String missingToolText() {
        return "This firmware has no oculuspreferences, so Meta's telemetry switches can't be read here.";
    }
    @Override String statusCommand() { return TelemetrySwitches.statusCommand(); }
    @Override Map<String, String> parse(String output) { return TelemetrySwitches.parse(output); }

    @Override
    void fill(Context context, LinearLayout box, Map<String, String> status) {
        box.addView(Ui.text(context, "Meta's own switches, read from Meta's preferences store."));
        for (TelemetrySwitches.Switch s : TelemetrySwitches.ALL) {
            String stored = status.get(s.key);
            Boolean on = s.isOn(stored);
            String label = s.label;
            if (stored == null) label += " (default)";
            else if (on == null) label += " (stored: " + stored + ")";
            boolean shown = on != null ? on : s.defaultOn;
            box.addView(Ui.toggle(context, label, shown, checked -> {
                asked = s;
                askedOn = checked;
                run(s.setCommand(checked));
            }));
            if (asked == s && !Boolean.valueOf(askedOn).equals(on)) {
                box.addView(Ui.text(context, "Meta's store didn't keep this change."));
            }
            if (s.note != null) box.addView(Ui.text(context, s.note));
        }
        asked = null;
        box.addView(Ui.text(context, "\nMeta's apps may only notice a change after a restart. "
                + "These are Meta's settings: they stay if Quest Shell is uninstalled."));
    }
}
