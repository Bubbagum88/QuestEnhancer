package io.github.bubbagum88.questshell.core;

import android.content.Context;
import android.view.View;

/** What the shell window offers to features. */
public interface ShellHost {
    Context context();

    Pins pins();

    Recents recents();

    /** Hidden apps and the user's names for apps. */
    AppCustom custom();

    /** Opens the app, or shows why it couldn't. */
    void launch(AppEntry app);

    /** The shared long-press menu: pin, move, app info, uninstall. */
    void showAppMenu(View anchor, AppEntry app);

    /** Asks every feature to redraw (after a pin change, say). */
    void refresh();
}
