package io.github.bubbagum88.questshell.core;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Recently used apps, newest first, kept in this app's own preferences (up
 * to 10). Filled from apps launched from the shell, and from Android's usage
 * events when usage access is granted.
 */
public final class Recents {
    private static final String FILE = "recents";
    private static final String KEY = "packages";
    private static final String KEY_SLOTS = "slots";
    private static final String KEY_SYNCED = "synced_until";
    public static final int DEFAULT_SLOTS = 4;
    private final SharedPreferences prefs;

    public Recents(Context context) {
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

    public void touch(String pkg) {
        save(RecentOrder.touch(list(), pkg));
    }

    public void remove(String pkg) {
        save(RecentOrder.remove(list(), pkg));
    }

    /** How many recent apps the dock shows; 0 hides them. */
    public int slots() {
        return prefs.getInt(KEY_SLOTS, DEFAULT_SLOTS);
    }

    public void setSlots(int slots) {
        prefs.edit().putInt(KEY_SLOTS, Math.max(0, slots)).apply();
    }

    public List<String> visible(List<String> pins, Set<String> installed) {
        return RecentOrder.visible(list(), pins, installed, slots());
    }

    /** Adds apps that came to the front since the last sync (needs usage access; else nothing). */
    public void syncFromUsage(Context context, String selfPackage) {
        long since = prefs.getLong(KEY_SYNCED, System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000);
        long now = System.currentTimeMillis();
        List<String> opened = Usage.foregroundSince(context, since);
        while (opened.remove(selfPackage)) { /* drop every entry of the shell itself */ }
        prefs.edit().putLong(KEY_SYNCED, now).apply();
        if (!opened.isEmpty()) save(RecentOrder.touchAll(list(), opened));
    }

    private void save(List<String> recents) {
        prefs.edit().putString(KEY, new JSONArray(recents).toString()).apply();
    }
}
