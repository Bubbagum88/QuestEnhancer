package io.github.bubbagum88.questshell;

import android.content.Intent;
import android.graphics.drawable.Drawable;

/** One launchable app in the Library. */
final class AppEntry {
    final String packageName;
    final String label;
    final Intent launchIntent;
    final boolean vr;
    final boolean system;
    final Drawable icon;

    AppEntry(String packageName, String label, Intent launchIntent, boolean vr, boolean system, Drawable icon) {
        this.packageName = packageName;
        this.label = label;
        this.launchIntent = launchIntent;
        this.vr = vr;
        this.system = system;
        this.icon = icon;
    }
}
