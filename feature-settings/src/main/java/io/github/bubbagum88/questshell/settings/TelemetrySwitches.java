package io.github.bubbagum88.questshell.settings;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Meta's own telemetry switches (spec 10), in Meta's preferences store,
 * read and set with {@code oculuspreferences} as root. Commands are built
 * only from {@link #ALL}.
 */
final class TelemetrySwitches {
    private TelemetrySwitches() {}

    static final class Switch {
        final String label;
        final String key;
        final String offValue;
        final String onValue;
        /** Meta's value when the key isn't set. */
        final boolean defaultOn;
        final String note;

        Switch(String label, String key, String offValue, String onValue, boolean defaultOn, String note) {
            this.label = label;
            this.key = key;
            this.offValue = offValue;
            this.onValue = onValue;
            this.defaultOn = defaultOn;
            this.note = note;
        }

        String setCommand(boolean on) {
            return "oculuspreferences --setc " + key + " " + (on ? onValue : offValue);
        }

        /** True / false for a stored value, or null if it is neither. */
        Boolean isOn(String stored) {
            if (stored == null) return null;
            if (stored.equalsIgnoreCase(onValue)) return true;
            if (stored.equalsIgnoreCase(offValue)) return false;
            return null;
        }
    }

    static final Switch[] ALL = {
            new Switch("Telemetry (managed-device switch)", "telemetry_state", "off", "on", true,
                    "Meta's switch for business headsets. With it off, Meta's code keeps only a short list "
                            + "of events (OS updates, device info, SDK logging). What else it stops isn't confirmed."),
            new Switch("Share additional data", "non_essential_data_opted_in_value", "false", "true", false,
                    "Meta's consent switch. Sent to Meta when an account is signed in."),
            new Switch("Browser analytics", "browser_analytics_opted_in_value", "false", "true", false, null),
            new Switch("Crash reports", "crash_reports_enabled", "false", "true", false, null),
    };

    static String statusCommand() {
        StringBuilder command = new StringBuilder("oculuspreferences --getc");
        for (Switch s : ALL) command.append(' ').append(s.key);
        return command.toString();
    }

    private static final Pattern LINE = Pattern.compile("^\\[(\\S+) : (.*)\\] retrieved successfully$");

    /**
     * Reads {@code oculuspreferences --getc} output: lines like
     * {@code [telemetry_state : "on"] retrieved successfully}. Quotes around
     * a string value are removed; other lines are skipped.
     */
    static Map<String, String> parse(String output) {
        Map<String, String> out = new LinkedHashMap<>();
        if (output == null) return out;
        for (String raw : output.split("\n")) {
            Matcher m = LINE.matcher(raw.trim());
            if (!m.matches()) continue;
            String value = m.group(2).trim();
            if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
                value = value.substring(1, value.length() - 1);
            }
            out.put(m.group(1), value);
        }
        return out;
    }
}
