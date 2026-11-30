package io.github.bubbagum88.questshell.core;

import android.app.AlertDialog;
import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.content.Context;
import android.os.Process;
import android.os.storage.StorageManager;
import android.text.format.DateFormat;
import android.text.format.Formatter;

import java.util.Date;

/** Our own details page for an app (spec 01): facts from Android, three actions. */
public final class AppDetails {
    private AppDetails() {}

    public static void show(ShellHost host, AppEntry app) {
        Context context = host.context();
        StringBuilder text = new StringBuilder();
        line(text, "Package", app.packageName);
        line(text, "Version", (app.versionName == null ? "?" : app.versionName) + " (" + app.versionCode + ")");
        line(text, "Type", app.vr ? "VR" : "2D");
        line(text, "Source", app.system ? "System" : app.fromStore() ? "Meta store"
                : "Sideloaded" + (app.installer == null ? "" : " (" + app.installer + ")"));
        line(text, "APK size", Formatter.formatShortFileSize(context, app.apkBytes));
        long total = totalBytes(context, app.packageName);
        line(text, "Total size", total < 0 ? "needs usage access" : Formatter.formatShortFileSize(context, total));
        line(text, "Installed", date(context, app.firstInstallTime));
        line(text, "Updated", date(context, app.lastUpdateTime));
        line(text, "Last used", app.lastUsed > 0 ? date(context, app.lastUsed)
                : Usage.hasAccess(context) ? "not used" : "needs usage access");
        long played = Usage.timeInFront(context, app.packageName);
        line(text, "Time used", played < 0 ? "needs usage access" : Usage.duration(played));

        AlertDialog.Builder builder = new AlertDialog.Builder(context)
                .setTitle(app.label)
                .setMessage(text.toString().trim())
                .setPositiveButton("Open", (d, w) -> host.launch(app))
                .setNeutralButton("App info", (d, w) -> AppMenu.openAppInfo(context, app));
        if (!app.system) builder.setNegativeButton("Uninstall", (d, w) -> AppMenu.openUninstall(context, app));
        builder.show();
    }

    private static void line(StringBuilder text, String name, String value) {
        text.append(name).append(": ").append(value).append('\n');
    }

    private static String date(Context context, long ms) {
        if (ms <= 0) return "?";
        Date d = new Date(ms);
        return DateFormat.getMediumDateFormat(context).format(d) + " " + DateFormat.getTimeFormat(context).format(d);
    }

    /** App, data and cache bytes, or -1 without usage access. */
    public static long totalBytes(Context context, String pkg) {
        if (!Usage.hasAccess(context)) return -1;
        try {
            StorageStatsManager ssm = (StorageStatsManager) context.getSystemService(Context.STORAGE_STATS_SERVICE);
            StorageStats s = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, pkg, Process.myUserHandle());
            return s.getAppBytes() + s.getDataBytes() + s.getCacheBytes();
        } catch (Exception e) {
            return -1;
        }
    }
}
