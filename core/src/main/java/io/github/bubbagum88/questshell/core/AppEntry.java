package io.github.bubbagum88.questshell.core;

import android.content.Intent;
import android.graphics.drawable.Drawable;

/** One launchable app in the Library. */
public final class AppEntry {
    public final String packageName;
    public final String label;
    public final Intent launchIntent;
    public final boolean vr;
    public final boolean system;
    public final Drawable icon;

    AppEntry(String packageName, String label, Intent launchIntent, boolean vr, boolean system, Drawable icon) {
        this.packageName = packageName;
        this.label = label;
        this.launchIntent = launchIntent;
        this.vr = vr;
        this.system = system;
        this.icon = icon;
    }
}
