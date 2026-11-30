package io.github.bubbagum88.questshell.settings;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Environment;
import android.os.StatFs;
import android.text.format.Formatter;
import android.view.View;
import android.widget.LinearLayout;

import io.github.bubbagum88.questshell.core.AppDetails;
import io.github.bubbagum88.questshell.core.Usage;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/** Free and used space, and the biggest apps (spec 05). */
final class StorageSection implements SettingsSection {
    private static final int SHOWN = 10;

    @Override public String title() { return "Storage"; }

    @Override
    public View createView(Context context) {
        LinearLayout box = Ui.column(context);
        StatFs stat = new StatFs(Environment.getDataDirectory().getPath());
        long total = stat.getTotalBytes();
        long free = stat.getAvailableBytes();
        box.addView(Ui.text(context, Formatter.formatShortFileSize(context, free) + " free of "
                + Formatter.formatShortFileSize(context, total)
                + " (" + SettingsText.percentOf(free, total) + "% free)"));

        // Per-app sizes take a query each: count them off the main thread.
        android.widget.TextView list = Ui.text(context, "Counting app sizes...");
        box.addView(list);
        Context app = context.getApplicationContext();
        new Thread(() -> {
            String text = biggestApps(app);
            list.post(() -> list.setText(text));
        }, "storage").start();
        return box;
    }

    private static String biggestApps(Context context) {
        boolean usage = Usage.hasAccess(context);
        PackageManager pm = context.getPackageManager();
        Map<String, Long> sizes = new HashMap<>();
        Map<String, String> labels = new HashMap<>();
        for (ApplicationInfo info : pm.getInstalledApplications(0)) {
            long bytes = usage ? AppDetails.totalBytes(context, info.packageName) : -1;
            if (bytes < 0) bytes = new File(info.sourceDir).length();
            sizes.put(info.packageName, bytes);
            labels.put(info.packageName, String.valueOf(info.loadLabel(pm)));
        }
        StringBuilder list = new StringBuilder(usage
                ? "Biggest apps (app, data and cache):\n"
                : "Biggest apps by APK size (app data needs usage access):\n");
        for (String pkg : SettingsText.biggest(sizes, SHOWN)) {
            list.append("\n").append(labels.get(pkg)).append("  ")
                    .append(Formatter.formatShortFileSize(context, sizes.get(pkg)));
        }
        return list.toString();
    }
}
