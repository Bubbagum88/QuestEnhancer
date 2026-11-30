package io.github.bubbagum88.questshell.core;

import android.content.Intent;
import android.graphics.drawable.Drawable;

/** One launchable app in the Library. */
public final class AppEntry {
    /** Installer package of apps from Meta's store. */
    public static final String STORE_INSTALLER = "com.oculus.ocms";

    public final String packageName;
    /** The app's own name, from Android. */
    public final String realLabel;
    /** The name shown: the user's name for it if renamed, else {@link #realLabel}. */
    public String label;
    /** Hidden by the user: only the Library's Hidden filter shows it. */
    public boolean hidden;
    public final Intent launchIntent;
    public final boolean vr;
    public final boolean system;
    public final Drawable icon;
    /** Package that installed it, or null (system images, adb on some builds). */
    public final String installer;
    public final String versionName;
    public final long versionCode;
    public final long apkBytes;
    public final long firstInstallTime;
    public final long lastUpdateTime;
    /** Last time used in ms, or 0 when unknown (never used, or no usage access). */
    public final long lastUsed;

    public AppEntry(String packageName, String label, Intent launchIntent, boolean vr, boolean system,
                    Drawable icon, String installer, String versionName, long versionCode, long apkBytes,
                    long firstInstallTime, long lastUpdateTime, long lastUsed) {
        this.packageName = packageName;
        this.realLabel = label;
        this.label = label;
        this.launchIntent = launchIntent;
        this.vr = vr;
        this.system = system;
        this.icon = icon;
        this.installer = installer;
        this.versionName = versionName;
        this.versionCode = versionCode;
        this.apkBytes = apkBytes;
        this.firstInstallTime = firstInstallTime;
        this.lastUpdateTime = lastUpdateTime;
        this.lastUsed = lastUsed;
    }

    public boolean fromStore() {
        return STORE_INSTALLER.equals(installer);
    }

    /** Installed by the user from outside Meta's store (Unknown Sources). */
    public boolean sideloaded() {
        return !system && !fromStore();
    }

    /** Recency used for sorting: last use if known, else the last install or update. */
    public long recency() {
        return lastUsed > 0 ? lastUsed : lastUpdateTime;
    }
}
