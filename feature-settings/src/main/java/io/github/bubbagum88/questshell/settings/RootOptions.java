package io.github.bubbagum88.questshell.settings;

import java.util.Map;

/**
 * Fixed choices for the root sections (spec 06) and the commands built from
 * them. Commands are made only from these tables; no typed text reaches a
 * shell.
 */
final class RootOptions {
    private RootOptions() {}

    /** One choice: what the user reads, and the value the tool takes. */
    static final class Option {
        final String label;
        final String value;
        Option(String label, String value) { this.label = label; this.value = value; }
        @Override public String toString() { return label; }
    }

    static final Option[] LED_EFFECTS = {
            new Option("Rainbow", "rainbow"),
            new Option("Battery level", "battery"),
            new Option("Solid", "solid"),
            new Option("Breathe", "breathe"),
            new Option("Police", "police"),
            new Option("Off", "off"),
    };

    /** QuestEnhancer's colour presets. */
    static final Option[] LED_COLOURS = {
            new Option("Blue", "#00A0FF"),
            new Option("White", "#FFFFFF"),
            new Option("Red", "#FF0000"),
            new Option("Orange", "#FF6000"),
            new Option("Yellow", "#FFD000"),
            new Option("Green", "#00FF40"),
            new Option("Purple", "#A000FF"),
            new Option("Pink", "#FF2080"),
    };

    static final Option[] LED_BRIGHT = {
            new Option("Low", "40"),
            new Option("Medium", "120"),
            new Option("High", "255"),
    };

    static final Option[] LED_SPEED = {
            new Option("2", "2"),
            new Option("4", "4"),
            new Option("8", "8"),
            new Option("16", "16"),
    };

    static final Option[] BACKLIGHT_VALUES = {
            new Option("Low", "60"),
            new Option("Half", "127"),
            new Option("High", "200"),
            new Option("Max", "255"),
    };

    static final String ADB_PORT = "5555";
    static final String ADB_STATUS = "echo \"port=$(getprop persist.adb.tcp.port)\"";
    static final String ADB_ON = "setprop persist.adb.tcp.port " + ADB_PORT;
    static final String ADB_OFF = "resetprop -p --delete persist.adb.tcp.port";

    static String pairCommand(boolean right) {
        return "pairing_ctl start " + (right ? "-r" : "-l") + " 0 -t 15 2>&1; echo \"done (exit $?)\"";
    }

    /**
     * {@code questled <verb> <value>} for a value from {@code options}, or
     * null if the value isn't one of them. Colours are single-quoted: an
     * unquoted {@code #} starts a shell comment.
     */
    static String ledCommand(String verb, Option[] options, String value) {
        if (indexOf(options, value) < 0) return null;
        String arg = value.startsWith("#") ? "'" + value + "'" : value;
        return "questled " + verb + " " + arg;
    }

    static String backlightValueCommand(String value) {
        return indexOf(BACKLIGHT_VALUES, value) < 0 ? null : "qebacklight value " + value;
    }

    /** Index of the option with this value (colours ignore case), or -1. */
    static int indexOf(Option[] options, String value) {
        if (value == null) return -1;
        for (int i = 0; i < options.length; i++) {
            if (options[i].value.equalsIgnoreCase(value.trim())) return i;
        }
        return -1;
    }

    /** "1" or "on" in a status map. */
    static boolean isOn(Map<String, String> status, String key) {
        String v = status.get(key);
        return "1".equals(v) || "on".equals(v);
    }

    /** Whether {@code getprop persist.adb.tcp.port} holds a port. */
    static boolean adbPortSet(Map<String, String> status) {
        String v = status.get("port");
        return v != null && !v.isEmpty();
    }
}
