package io.github.bubbagum88.questshell.core;

/**
 * Window sizes a 2D app can be opened in. The sizes are Lightning
 * Launcher's (its chain-load activities; (c) Ethan Medeiros, GPL-3.0); each
 * size is the {@code <layout>} of one {@link WindowLaunch} activity in
 * core's manifest.
 */
public enum WindowSize {
    OWN("App's own window", null),
    PHONE("Phone (362 x 640)", WindowLaunch.Phone.class),
    SMALL("Small 4:3 (557 x 417)", WindowLaunch.Small.class),
    MEDIUM("Medium (1024 x 640)", WindowLaunch.Medium.class),
    LARGE("Large 16:9 (1392 x 783)", WindowLaunch.Large.class),
    HUGE("Huge 16:9 (1763 x 992)", WindowLaunch.Huge.class),
    PORTRAIT("Portrait (640 x 1044)", WindowLaunch.Portrait.class),
    WIDE("Wide 21:9 (1827 x 783)", WindowLaunch.Wide.class);

    public final String label;
    /** The activity whose window the app opens in, or null for the app's own window. */
    public final Class<? extends WindowLaunch> activity;

    WindowSize(String label, Class<? extends WindowLaunch> activity) {
        this.label = label;
        this.activity = activity;
    }

    /** The size saved under this name, or OWN for none or an unknown name. */
    public static WindowSize named(String name) {
        if (name == null) return OWN;
        for (WindowSize size : values()) if (size.name().equals(name)) return size;
        return OWN;
    }
}
