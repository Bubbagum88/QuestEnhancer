package io.github.bubbagum88.questshell.core;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.os.Process;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * When apps were last used, from Android's usage stats. Needs usage access,
 * a special permission the user grants (or over adb:
 * {@code appops set io.github.bubbagum88.questshell GET_USAGE_STATS allow}).
 */
public final class Usage {
    private static final long TWO_YEARS_MS = 2L * 365 * 24 * 60 * 60 * 1000;

    private Usage() {}

    public static boolean hasAccess(Context context) {
        AppOpsManager ops = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
        if (ops == null) return false;
        int mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(),
                context.getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    /** Package name to last-used time in ms; empty without usage access. */
    public static Map<String, Long> lastUsed(Context context) {
        Map<String, Long> out = new HashMap<>();
        if (!hasAccess(context)) return out;
        UsageStatsManager usm = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm == null) return out;
        long now = System.currentTimeMillis();
        Map<String, UsageStats> stats = usm.queryAndAggregateUsageStats(now - TWO_YEARS_MS, now);
        if (stats == null) return out;
        for (Map.Entry<String, UsageStats> e : stats.entrySet()) {
            long t = e.getValue().getLastTimeUsed();
            if (t > 0) out.put(e.getKey(), t);
        }
        return out;
    }

    /** Packages that came to the foreground since {@code sinceMs}, oldest first; empty without usage access. */
    public static List<String> foregroundSince(Context context, long sinceMs) {
        List<String> out = new ArrayList<>();
        if (!hasAccess(context)) return out;
        UsageStatsManager usm = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm == null) return out;
        UsageEvents events = usm.queryEvents(sinceMs, System.currentTimeMillis());
        if (events == null) return out;
        UsageEvents.Event event = new UsageEvents.Event();
        while (events.hasNextEvent()) {
            events.getNextEvent(event);
            if (event.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) out.add(event.getPackageName());
        }
        return out;
    }
}
