package io.github.bubbagum88.questshell;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

/**
 * The pinned apps, in order, kept in this app's own preferences. No limit
 * on the count and no account or server flag involved. Android deletes the
 * file when the app is uninstalled, so nothing is left behind.
 */
final class Pins {
    private static final String FILE = "pins";
    private static final String KEY = "packages";
    private final SharedPreferences prefs;

    Pins(Context context) {
        prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    List<String> list() {
        List<String> out = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs.getString(KEY, "[]"));
            for (int i = 0; i < array.length(); i++) out.add(array.getString(i));
        } catch (JSONException e) {
            // A broken list is treated as empty; the next save replaces it.
        }
        return out;
    }

    boolean contains(String pkg) {
        return list().contains(pkg);
    }

    void add(String pkg) {
        List<String> pins = list();
        if (!pins.contains(pkg)) pins.add(pkg);
        save(pins);
    }

    void remove(String pkg) {
        List<String> pins = list();
        pins.remove(pkg);
        save(pins);
    }

    /** Moves a pin one place left (-1) or right (+1). */
    void move(String pkg, int by) {
        List<String> pins = list();
        int from = pins.indexOf(pkg);
        int to = from + by;
        if (from < 0 || to < 0 || to >= pins.size()) return;
        pins.remove(from);
        pins.add(to, pkg);
        save(pins);
    }

    private void save(List<String> pins) {
        prefs.edit().putString(KEY, new JSONArray(pins).toString()).apply();
    }
}
