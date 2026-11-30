package io.github.bubbagum88.questshell.core;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

/**
 * The user's own changes to apps: hidden apps, new names and window sizes. Kept in this
 * app's own preferences, so Android deletes them with Quest Shell.
 *
 * Hiding and renaming follow Lightning Launcher's design (its Hidden group
 * and rename in the app's settings, (c) Ethan Medeiros, GPL-3.0); the code
 * is our own.
 */
public final class AppCustom {
    private static final String FILE = "custom";
    private static final String KEY_HIDDEN = "hidden";
    private static final String KEY_NAMES = "names";
    private static final String KEY_SIZE = "size_";
    private final SharedPreferences prefs;

    public AppCustom(Context context) {
        prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public boolean isHidden(String pkg) {
        return hidden().contains(pkg);
    }

    public void setHidden(String pkg, boolean hide) {
        Set<String> set = hidden();
        if (hide) set.add(pkg); else set.remove(pkg);
        prefs.edit().putString(KEY_HIDDEN, new JSONArray(set).toString()).apply();
    }

    /** The user's name for the app, or null to use the app's own. */
    public String name(String pkg) {
        JSONObject names = names();
        String name = names.optString(pkg, "");
        return name.trim().isEmpty() ? null : name;
    }

    /** Sets a new name; null or blank goes back to the app's own name. */
    public void rename(String pkg, String name) {
        JSONObject names = names();
        try {
            if (name == null || name.trim().isEmpty()) names.remove(pkg);
            else names.put(pkg, name.trim());
        } catch (JSONException e) {
            return;   // only thrown for a null key
        }
        prefs.edit().putString(KEY_NAMES, names.toString()).apply();
    }

    /** The window size a 2D app opens in (OWN unless the user picked one). */
    public WindowSize windowSize(String pkg) {
        return WindowSize.named(prefs.getString(KEY_SIZE + pkg, null));
    }

    public void setWindowSize(String pkg, WindowSize size) {
        if (size == WindowSize.OWN) prefs.edit().remove(KEY_SIZE + pkg).apply();
        else prefs.edit().putString(KEY_SIZE + pkg, size.name()).apply();
    }

    /** Sets an app's shown name and hidden flag from the saved changes. */
    public void apply(AppEntry app) {
        String name = name(app.packageName);
        app.label = name == null ? app.realLabel : name;
        app.hidden = isHidden(app.packageName);
    }

    private Set<String> hidden() {
        Set<String> out = new HashSet<>();
        try {
            JSONArray array = new JSONArray(prefs.getString(KEY_HIDDEN, "[]"));
            for (int i = 0; i < array.length(); i++) out.add(array.getString(i));
        } catch (JSONException e) {
            // A broken list is treated as empty; the next save replaces it.
        }
        return out;
    }

    private JSONObject names() {
        try {
            return new JSONObject(prefs.getString(KEY_NAMES, "{}"));
        } catch (JSONException e) {
            return new JSONObject();
        }
    }
}
