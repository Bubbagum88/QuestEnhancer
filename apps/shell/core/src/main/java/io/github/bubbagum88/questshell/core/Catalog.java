package io.github.bubbagum88.questshell.core;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds the Library from Android's package manager alone: no store, no
 * account. An app is listed when it has something to launch: a normal
 * launcher activity, or a VR activity (category com.oculus.intent.category.VR),
 * which many Quest apps declare instead of the launcher category.
 */
public final class Catalog {
    public static final String CATEGORY_VR = "com.oculus.intent.category.VR";
    private static final String GEAR_VR_MODE = "com.samsung.android.vr.application.mode";

    private Catalog() {}

    public static List<AppEntry> load(Context context) {
        PackageManager pm = context.getPackageManager();
        String self = context.getPackageName();
        List<AppEntry> apps = new ArrayList<>();
        for (ApplicationInfo info : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
            if (info.packageName.equals(self) || !info.enabled) continue;
            ActivityInfo vrActivity = findActivity(pm, info.packageName, CATEGORY_VR);
            Intent launch = pm.getLaunchIntentForPackage(info.packageName);
            if (launch == null && vrActivity != null) {
                launch = new Intent(Intent.ACTION_MAIN)
                        .addCategory(CATEGORY_VR)
                        .setClassName(vrActivity.packageName, vrActivity.name);
            }
            if (launch == null) continue;
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            boolean system = (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                    && (info.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0;
            apps.add(new AppEntry(info.packageName, pm.getApplicationLabel(info).toString(),
                    launch, vrActivity != null || isGearVrApp(info.metaData), system, info.loadIcon(pm)));
        }
        Collator collator = Collator.getInstance();
        apps.sort((a, b) -> collator.compare(a.label, b.label));
        return apps;
    }

    private static ActivityInfo findActivity(PackageManager pm, String pkg, String category) {
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category).setPackage(pkg);
        List<ResolveInfo> found = pm.queryIntentActivities(query, 0);
        return found.isEmpty() ? null : found.get(0).activityInfo;
    }

    /** Older Quest/Go apps mark VR with the Gear VR application mode. */
    private static boolean isGearVrApp(Bundle metaData) {
        if (metaData == null) return false;
        String mode = metaData.getString(GEAR_VR_MODE);
        return "vr_only".equals(mode) || "dual".equals(mode);
    }
}
