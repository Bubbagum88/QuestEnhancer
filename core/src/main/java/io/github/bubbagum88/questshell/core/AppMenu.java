package io.github.bubbagum88.questshell.core;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.view.Menu;
import android.view.View;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.Toast;

/** The long-press menu every feature shows for an app. */
public final class AppMenu {
    private static final int DETAILS = 6;
    private static final int FORGET = 7;
    private static final int PIN = 1;
    private static final int LEFT = 2;
    private static final int RIGHT = 3;
    private static final int INFO = 4;
    private static final int UNINSTALL = 5;
    private static final int HIDE = 8;
    private static final int RENAME = 9;
    private static final int WINDOW = 10;

    private AppMenu() {}

    public static void show(ShellHost host, View anchor, AppEntry app) {
        Context context = host.context();
        Pins pins = host.pins();
        boolean pinned = pins.contains(app.packageName);
        PopupMenu popup = new PopupMenu(context, anchor);
        Menu menu = popup.getMenu();
        menu.add(Menu.NONE, DETAILS, Menu.NONE, "Details");
        menu.add(Menu.NONE, PIN, Menu.NONE, pinned ? "Unpin" : "Pin");
        if (pinned) {
            menu.add(Menu.NONE, LEFT, Menu.NONE, "Move left");
            menu.add(Menu.NONE, RIGHT, Menu.NONE, "Move right");
        }
        if (host.recents().contains(app.packageName)) {
            menu.add(Menu.NONE, FORGET, Menu.NONE, "Remove from recents");
        }
        if (!app.vr) menu.add(Menu.NONE, WINDOW, Menu.NONE, "Window size");
        menu.add(Menu.NONE, RENAME, Menu.NONE, "Rename");
        menu.add(Menu.NONE, HIDE, Menu.NONE, app.hidden ? "Unhide" : "Hide");
        menu.add(Menu.NONE, INFO, Menu.NONE, "App info");
        if (!app.system) menu.add(Menu.NONE, UNINSTALL, Menu.NONE, "Uninstall");
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case DETAILS:
                    AppDetails.show(host, app);
                    return true;
                case PIN:
                    if (pinned) pins.remove(app.packageName); else pins.add(app.packageName);
                    break;
                case FORGET:
                    host.recents().remove(app.packageName);
                    break;
                case LEFT:
                    pins.move(app.packageName, -1);
                    break;
                case RIGHT:
                    pins.move(app.packageName, 1);
                    break;
                case HIDE:
                    app.hidden = !app.hidden;
                    host.custom().setHidden(app.packageName, app.hidden);
                    if (app.hidden) {
                        Toast.makeText(context, app.label + " is hidden. The Library's Hidden filter shows it.",
                                Toast.LENGTH_LONG).show();
                    }
                    break;
                case RENAME:
                    showRename(host, app);
                    return true;
                case WINDOW:
                    showWindowSize(host, app);
                    return true;
                case INFO:
                    openAppInfo(context, app);
                    return true;
                case UNINSTALL:
                    openUninstall(context, app);
                    return true;
                default:
                    return false;
            }
            host.refresh();
            return true;
        });
        popup.show();
    }

    /** Picks the window size the 2D app opens in from now on; Open opens it right away. */
    private static void showWindowSize(ShellHost host, AppEntry app) {
        Context context = host.context();
        WindowSize[] sizes = WindowSize.values();
        String[] labels = new String[sizes.length];
        for (int i = 0; i < sizes.length; i++) labels[i] = sizes[i].label;
        int[] picked = { host.custom().windowSize(app.packageName).ordinal() };
        new AlertDialog.Builder(context)
                .setTitle("Open " + app.label + " in")
                .setSingleChoiceItems(labels, picked[0], (d, which) -> picked[0] = which)
                .setPositiveButton("Save", (d, w) -> host.custom().setWindowSize(app.packageName, sizes[picked[0]]))
                .setNeutralButton("Save and open", (d, w) -> {
                    host.custom().setWindowSize(app.packageName, sizes[picked[0]]);
                    host.launch(app);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Asks for a new name; an empty name or "Own name" goes back to the app's own. */
    private static void showRename(ShellHost host, AppEntry app) {
        Context context = host.context();
        EditText input = new EditText(context);
        input.setSingleLine(true);
        input.setText(app.label);
        input.setSelection(app.label.length());
        input.setHint(app.realLabel);
        new AlertDialog.Builder(context)
                .setTitle("Rename " + app.realLabel)
                .setView(input)
                .setPositiveButton("Save", (d, w) -> rename(host, app, input.getText().toString()))
                .setNeutralButton("Own name", (d, w) -> rename(host, app, null))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void rename(ShellHost host, AppEntry app, String name) {
        host.custom().rename(app.packageName, name);
        host.custom().apply(app);
        host.refresh();
    }

    public static void openAppInfo(Context context, AppEntry app) {
        open(context, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", app.packageName, null)));
    }

    public static void openUninstall(Context context, AppEntry app) {
        open(context, new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null)));
    }

    private static void open(Context context, Intent intent) {
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, "Not available on this device: " + intent.getAction(), Toast.LENGTH_LONG).show();
        }
    }
}
