package io.github.bubbagum88.questshell.dock;

import android.content.Context;
import android.view.View;

import java.util.List;

/**
 * One way of arranging the dock (spec 07). To add a layout: write a class
 * implementing this and add it to {@link DockLayouts#ALL}. Tiles arrive
 * already styled (size, names, badges), in order.
 */
interface DockLayout {
    /** Saved in preferences; never change it once released. */
    String id();

    /** Shown in the Customize dialog. */
    String label();

    /**
     * The dock's view. {@code recentHeading} is a small label to put before
     * the recents, or null when there are none.
     */
    View build(Context context, List<View> pins, List<View> recents, View recentHeading);
}
