package io.github.bubbagum88.questshell.core;

import java.util.ArrayList;
import java.util.List;

/** List rules for pins, kept apart from storage so they can be tested on a PC. */
final class PinOrder {
    private PinOrder() {}

    /** Adds at the end; a package already pinned stays where it is. */
    static List<String> add(List<String> pins, String pkg) {
        List<String> out = new ArrayList<>(pins);
        if (!out.contains(pkg)) out.add(pkg);
        return out;
    }

    static List<String> remove(List<String> pins, String pkg) {
        List<String> out = new ArrayList<>(pins);
        out.remove(pkg);
        return out;
    }

    /** Moves by one place; past either end, or for a package not pinned, nothing changes. */
    static List<String> move(List<String> pins, String pkg, int by) {
        List<String> out = new ArrayList<>(pins);
        int from = out.indexOf(pkg);
        int to = from + by;
        if (from < 0 || to < 0 || to >= out.size()) return out;
        out.remove(from);
        out.add(to, pkg);
        return out;
    }
}
