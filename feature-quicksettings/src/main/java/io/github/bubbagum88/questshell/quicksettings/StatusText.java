package io.github.bubbagum88.questshell.quicksettings;

/** The words quick settings shows; kept apart from Android so they can be tested. */
final class StatusText {
    private StatusText() {}

    /** Slider position (0..100) to a stream volume index (0..max), rounded. */
    static int volumeIndex(int percent, int max) {
        if (max <= 0) return 0;
        int p = Math.max(0, Math.min(100, percent));
        return Math.round(p * max / 100f);
    }

    /** Stream volume index (0..max) to a slider position (0..100), rounded. */
    static int volumePercent(int index, int max) {
        if (max <= 0) return 0;
        int i = Math.max(0, Math.min(max, index));
        return Math.round(i * 100f / max);
    }

    /** "Battery 80%", with "charging" or "full" when plugged in. */
    static String battery(int level, int scale, boolean plugged) {
        if (level < 0 || scale <= 0) return "Battery unknown";
        int percent = Math.round(level * 100f / scale);
        String text = "Battery " + percent + "%";
        if (plugged) text += percent >= 100 ? ", full" : ", charging";
        return text;
    }

    /** Wi-Fi state in words; the network's name needs location access, so it isn't shown. */
    static String wifi(boolean enabled, boolean connected) {
        if (!enabled) return "Wi-Fi off";
        return connected ? "Wi-Fi connected" : "Wi-Fi on, not connected";
    }

    /** Bluetooth state in words; null adapter means the device has none. */
    static String bluetooth(Boolean enabled) {
        if (enabled == null) return "No Bluetooth";
        return enabled ? "Bluetooth on" : "Bluetooth off";
    }
}
