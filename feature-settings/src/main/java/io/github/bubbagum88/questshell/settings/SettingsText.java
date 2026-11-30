package io.github.bubbagum88.questshell.settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Pure rules for the settings sections, kept apart from Android so they can be tested. */
final class SettingsText {
    private SettingsText() {}

    static final int BRIGHTNESS_MAX = 255;

    /** Slider percent (0..100) to Android's brightness (0..255). */
    static int brightnessValue(int percent) {
        int p = Math.max(0, Math.min(100, percent));
        return Math.round(p * BRIGHTNESS_MAX / 100f);
    }

    /** Android's brightness (0..255) to slider percent (0..100). */
    static int brightnessPercent(int value) {
        int v = Math.max(0, Math.min(BRIGHTNESS_MAX, value));
        return Math.round(v * 100f / BRIGHTNESS_MAX);
    }

    /** Package names of the {@code count} biggest entries, biggest first; ties by name. */
    static List<String> biggest(Map<String, Long> sizes, int count) {
        List<Map.Entry<String, Long>> entries = new ArrayList<>(sizes.entrySet());
        Collections.sort(entries, (a, b) -> {
            int bySize = Long.compare(b.getValue(), a.getValue());
            return bySize != 0 ? bySize : a.getKey().compareTo(b.getKey());
        });
        List<String> out = new ArrayList<>();
        for (int i = 0; i < entries.size() && i < count; i++) out.add(entries.get(i).getKey());
        return out;
    }

    /** "12% free" style share, 0..100, rounded; 0 when the total is unknown. */
    static int percentOf(long part, long total) {
        if (total <= 0) return 0;
        return (int) Math.round(Math.max(0, Math.min(part, total)) * 100.0 / total);
    }
}
