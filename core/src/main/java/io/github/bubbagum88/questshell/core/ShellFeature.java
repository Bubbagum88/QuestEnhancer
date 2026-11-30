package io.github.bubbagum88.questshell.core;

import android.view.View;
import android.view.ViewGroup;

import java.util.List;

/**
 * One part of the shell (Library, dock, a settings page...). Each lives in
 * its own Gradle module and uses only this core, never another feature, so
 * any feature can be left out of the build without breaking the others.
 */
public interface ShellFeature {
    /** Heading shown above the feature's view. */
    String title();

    /** True if the view should take the leftover height (a scrolling grid, say). */
    boolean fillsSpace();

    /** Builds the feature's view once. */
    View createView(ShellHost host, ViewGroup parent);

    /** Called with the full app list, and again whenever apps or pins change. */
    void onAppsChanged(List<AppEntry> apps);

    /** The window is in front: start listening for live changes. */
    default void onShow() {}

    /** The window left the front: stop listening. */
    default void onHide() {}
}
