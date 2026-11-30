package io.github.bubbagum88.questshell.core;

import java.util.ArrayList;
import java.util.List;

/** List rules for recent apps (spec 02), kept apart from storage so they can be tested on a PC. */
final class RecentOrder {
    static final int KEEP = 10;

    private RecentOrder() {}

    /** Moves the package to the front (adding it if new) and keeps at most {@link #KEEP}. */
    static List<String> touch(List<String> recents, String pkg) {
        List<String> out = new ArrayList<>(recents);
        out.remove(pkg);
        out.add(0, pkg);
        while (out.size() > KEEP) out.remove(out.size() - 1);
        return out;
    }

    /** Touches each package in order, oldest first, so the newest ends up in front. */
    static List<String> touchAll(List<String> recents, List<String> oldestFirst) {
        List<String> out = recents;
        for (String pkg : oldestFirst) out = touch(out, pkg);
        return out;
    }

    static List<String> remove(List<String> recents, String pkg) {
        List<String> out = new ArrayList<>(recents);
        out.remove(pkg);
        return out;
    }

    /**
     * What the dock shows: recent packages that are installed and not pinned,
     * newest first, at most {@code slots}.
     */
    static List<String> visible(List<String> recents, List<String> pins, java.util.Set<String> installed, int slots) {
        List<String> out = new ArrayList<>();
        for (String pkg : recents) {
            if (out.size() >= slots) break;
            if (installed.contains(pkg) && !pins.contains(pkg)) out.add(pkg);
        }
        return out;
    }
}
