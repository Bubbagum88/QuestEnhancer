package io.github.bubbagum88.questshell.core;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.view.Menu;
import android.view.View;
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
