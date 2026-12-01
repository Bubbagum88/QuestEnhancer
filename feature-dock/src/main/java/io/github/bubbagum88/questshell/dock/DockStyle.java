package io.github.bubbagum88.questshell.dock;

import java.util.Arrays;
import java.util.List;

/**
 * How the dock looks (spec 07): layout, tile size, names and badges. A plain
 * value; {@link DockPrefs} stores it. Unknown saved values fall back to the
 * default for that setting.
 */
final class DockStyle {
    static final String DEFAULT_LAYOUT = "row";

    /** Tile sizes: label, icon size and tile width in dp. */
    enum Size {
        SMALL("Small", 40, 88),
        MEDIUM("Medium", 64, 120),
        LARGE("Large", 96, 160);

        final String label;
        final int iconDp;
        final int widthDp;

        Size(String label, int iconDp, int widthDp) {
            this.label = label;
            this.iconDp = iconDp;
            this.widthDp = widthDp;
        }

        static Size parse(String name) {
            for (Size size : values()) if (size.name().equalsIgnoreCase(name)) return size;
            return MEDIUM;
        }
    }

    final String layout;
    final Size size;
    final boolean names;
    final boolean badges;

    DockStyle(String layout, Size size, boolean names, boolean badges) {
        this.layout = layout;
        this.size = size;
        this.names = names;
        this.badges = badges;
    }

    static DockStyle defaults() {
        return new DockStyle(DEFAULT_LAYOUT, Size.MEDIUM, true, true);
    }

    /** A style from saved values; a layout not in {@code known} becomes the default. */
    static DockStyle from(String layout, String size, boolean names, boolean badges, List<String> known) {
        String chosen = layout != null && known.contains(layout) ? layout : DEFAULT_LAYOUT;
        return new DockStyle(chosen, Size.parse(size), names, badges);
    }

    DockStyle withLayout(String layout) { return new DockStyle(layout, size, names, badges); }
    DockStyle withSize(Size size) { return new DockStyle(layout, size, names, badges); }
    DockStyle withNames(boolean names) { return new DockStyle(layout, size, names, badges); }
    DockStyle withBadges(boolean badges) { return new DockStyle(layout, size, names, badges); }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof DockStyle)) return false;
        DockStyle other = (DockStyle) o;
        return layout.equals(other.layout) && size == other.size
                && names == other.names && badges == other.badges;
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(new Object[] {layout, size, names, badges});
    }
}
