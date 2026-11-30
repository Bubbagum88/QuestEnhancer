package io.github.bubbagum88.questshell.library;

import io.github.bubbagum88.questshell.core.AppEntry;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Filter, search and sort rules of the Library (spec 01), with no Android UI in them. */
final class LibraryQuery {
    enum Sort {
        RECENT("Most recent"), LEAST_RECENT("Least recent"), A_TO_Z("Name A to Z"), Z_TO_A("Name Z to A");

        final String label;
        Sort(String label) { this.label = label; }
    }

    enum Filter {
        ALL("All apps"), VR("VR"), FLAT("2D"), SIDELOADED("Sideloaded"), STORE("Store apps"), SYSTEM("System"), HIDDEN("Hidden");

        final String label;
        Filter(String label) { this.label = label; }
    }

    private LibraryQuery() {}

    /** Hidden apps show only under the Hidden filter, and nothing else does. */
    static boolean matches(AppEntry app, Filter filter) {
        if (filter == Filter.HIDDEN) return app.hidden;
        if (app.hidden) return false;
        switch (filter) {
            case VR: return !app.system && app.vr;
            case FLAT: return !app.system && !app.vr;
            case SIDELOADED: return app.sideloaded();
            case STORE: return app.fromStore();
            case SYSTEM: return app.system;
            case ALL:
            default: return !app.system;
        }
    }

    /**
     * Shown name or the app's own name contains the text, ignoring case in
     * the device language and in plain English.
     */
    static boolean matchesSearch(AppEntry app, String text) {
        if (text == null || text.trim().isEmpty()) return true;
        String t = text.trim();
        return contains(app.label, t) || (app.realLabel != null && contains(app.realLabel, t));
    }

    private static boolean contains(String name, String t) {
        return name.toLowerCase(Locale.getDefault()).contains(t.toLowerCase(Locale.getDefault()))
                || name.toLowerCase(Locale.US).contains(t.toLowerCase(Locale.US));
    }

    /** Apps to show: filtered, searched, sorted. A search always sorts most recent first. */
    static List<AppEntry> apply(List<AppEntry> apps, Filter filter, Sort sort, String search) {
        boolean searching = search != null && !search.trim().isEmpty();
        List<AppEntry> out = new ArrayList<>();
        for (AppEntry app : apps) {
            if (matches(app, filter) && matchesSearch(app, search)) out.add(app);
        }
        out.sort(comparator(searching ? Sort.RECENT : sort));
        return out;
    }

    static Comparator<AppEntry> comparator(Sort sort) {
        Collator collator = Collator.getInstance();
        collator.setStrength(Collator.SECONDARY);   // ignore case
        Comparator<AppEntry> byName = (a, b) -> collator.compare(a.label, b.label);
        // Never used (0) sorts last for "most recent" and first for "least recent".
        Comparator<AppEntry> byRecency = (a, b) -> Long.compare(b.recency(), a.recency());
        switch (sort) {
            case LEAST_RECENT: return byRecency.reversed().thenComparing(byName);
            case A_TO_Z: return byName;
            case Z_TO_A: return byName.reversed();
            case RECENT:
            default: return byRecency.thenComparing(byName);
        }
    }
}
