package io.github.bubbagum88.questshell.dock;

import android.content.Context;
import android.content.SharedPreferences;

/** Stores the {@link DockStyle} in Quest Shell's own preferences (file {@code dock_style}). */
final class DockPrefs {
    private static final String FILE = "dock_style";
    private final SharedPreferences prefs;

    DockPrefs(Context context) {
        prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    DockStyle load() {
        DockStyle d = DockStyle.defaults();
        return DockStyle.from(
                prefs.getString("layout", d.layout),
                prefs.getString("size", d.size.name()),
                prefs.getBoolean("names", d.names),
                prefs.getBoolean("badges", d.badges),
                DockLayouts.ids());
    }

    void save(DockStyle style) {
        prefs.edit()
                .putString("layout", style.layout)
                .putString("size", style.size.name())
                .putBoolean("names", style.names)
                .putBoolean("badges", style.badges)
                .apply();
    }
}
