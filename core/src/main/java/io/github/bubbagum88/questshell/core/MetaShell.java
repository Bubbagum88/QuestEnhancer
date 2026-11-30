package io.github.bubbagum88.questshell.core;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/**
 * Adapter for Meta's firmware (stock Quest only): opens one of Meta's own
 * shell pages, such as its Library, by handing a {@code systemux://} link to
 * VrShell. On any other Android there is no VrShell and {@link #available}
 * is false.
 *
 * VrShell routes {@code systemux://} links to its panels (read in VrShell's
 * decompile); handing the link to VrShell's launcher activity is the way
 * Lightning Launcher (GPL-3.0, threethan) opens them. Not tried on a Quest 1.
 */
public final class MetaShell {
    public static final String LIBRARY = "systemux://library";

    private static final String VRSHELL = "com.oculus.vrshell";

    private MetaShell() {}

    public static boolean available(Context context) {
        return context.getPackageManager().getLaunchIntentForPackage(VRSHELL) != null;
    }

    /** Opens the page, or returns false if this device can't. */
    public static boolean open(Context context, String route) {
        Intent intent = context.getPackageManager().getLaunchIntentForPackage(VRSHELL);
        if (intent == null) return false;
        intent.setData(Uri.parse(route));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }
}
