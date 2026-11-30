package io.github.bubbagum88.questshell.core;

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
public final class Pins {
    private static final String FILE = "pins";
    private static final String KEY = "packages";
    private final SharedPreferences prefs;

    public Pins(Context context) {
        prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public List<String> list() {
        List<String> out = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs.getString(KEY, "[]"));
            for (int i = 0; i < array.length(); i++) out.add(array.getString(i));
        } catch (JSONException e) {
            // A broken list is treated as empty; the next save replaces it.
        }
        return out;
    }

    public boolean contains(String pkg) {
        return list().contains(pkg);
    }

    public void add(String pkg) {
        save(PinOrder.add(list(), pkg));
    }

    public void remove(String pkg) {
        save(PinOrder.remove(list(), pkg));
    }

    /** Moves a pin one place left (-1) or right (+1). */
    public void move(String pkg, int by) {
        save(PinOrder.move(list(), pkg, by));
    }

    private void save(List<String> pins) {
        prefs.edit().putString(KEY, new JSONArray(pins).toString()).apply();
    }
}
