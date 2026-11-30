/*
 * Adapted from Lightning Launcher's ChainLoadActivity
 * (https://github.com/threethan/LightningLauncher, commit db16663,
 * Launcher/App/src/main/java/com/threethan/launcher/activity/chainload/),
 * Copyright Ethan Medeiros, GPL-3.0. Changes: takes the app's launch
 * intent instead of its ApplicationInfo, keeps only the Quest 1 (old
 * vrOS) path, and runs in its own task affinity so Quest Shell's window
 * stays open.
 */
package io.github.bubbagum88.questshell.core;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

/**
 * Opens a 2D app in a window of a set size. VrShell sizes a task's window
 * from the {@code <layout>} of the task's first activity, so this activity
 * (one subclass per size, each with its own layout in the manifest) starts
 * a new task, opens the app inside that same task, and closes itself; the
 * app keeps the window. Apps that force their own size may ignore it.
 */
public class WindowLaunch extends Activity {
    private static final String EXTRA_APP = "app_intent";

    /** Opens the app with this launch intent in a window of the given size. */
    public static void open(Context context, WindowSize size, Intent appIntent) {
        Intent intent = new Intent(context, size.activity)
                .putExtra(EXTRA_APP, appIntent)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                        | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent app = getIntent().getParcelableExtra(EXTRA_APP);
        if (app != null) {
            Intent inThisTask = new Intent(app);
            inThisTask.setFlags(0);   // no NEW_TASK: the app must open in this task, in this window
            try {
                startActivityFromChild(this, inThisTask, 0);
            } catch (ActivityNotFoundException | SecurityException e) {
                Toast.makeText(this, "Couldn't open the app: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
        finish();
    }

    public static final class Phone extends WindowLaunch {}
    public static final class Small extends WindowLaunch {}
    public static final class Medium extends WindowLaunch {}
    public static final class Large extends WindowLaunch {}
    public static final class Huge extends WindowLaunch {}
    public static final class Portrait extends WindowLaunch {}
    public static final class Wide extends WindowLaunch {}
}
