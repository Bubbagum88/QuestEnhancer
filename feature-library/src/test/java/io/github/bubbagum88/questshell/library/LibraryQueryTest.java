package io.github.bubbagum88.questshell.library;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import io.github.bubbagum88.questshell.core.AppEntry;
import io.github.bubbagum88.questshell.library.LibraryQuery.Filter;
import io.github.bubbagum88.questshell.library.LibraryQuery.Sort;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class LibraryQueryTest {
    private static AppEntry app(String label, boolean vr, boolean system, String installer, long updated, long used) {
        return new AppEntry("pkg." + label, label, null, vr, system, null, installer, "1", 1, 0, updated, updated, used);
    }

    private final AppEntry beat = app("Beat Saber", true, false, AppEntry.STORE_INSTALLER, 100, 5000);
    private final AppEntry files = app("files", false, false, "com.android.shell", 200, 0);
    private final AppEntry oot = app("Ocarina VR", true, false, null, 300, 9000);
    private final AppEntry browser = app("Browser", false, true, null, 50, 7000);
    private final List<AppEntry> all = Arrays.asList(beat, files, oot, browser);

    private static List<String> labels(List<AppEntry> apps) {
        List<String> out = new ArrayList<>();
        for (AppEntry a : apps) out.add(a.label);
        return out;
    }

    @Test public void allHidesSystemApps() {
        assertEquals(Arrays.asList("Beat Saber", "files", "Ocarina VR"),
                labels(LibraryQuery.apply(all, Filter.ALL, Sort.A_TO_Z, "")));
    }

    @Test public void filters() {
        assertEquals(Arrays.asList("Beat Saber", "Ocarina VR"), labels(LibraryQuery.apply(all, Filter.VR, Sort.A_TO_Z, null)));
        assertEquals(Arrays.asList("files"), labels(LibraryQuery.apply(all, Filter.FLAT, Sort.A_TO_Z, null)));
        assertEquals(Arrays.asList("files", "Ocarina VR"), labels(LibraryQuery.apply(all, Filter.SIDELOADED, Sort.A_TO_Z, null)));
        assertEquals(Arrays.asList("Beat Saber"), labels(LibraryQuery.apply(all, Filter.STORE, Sort.A_TO_Z, null)));
        assertEquals(Arrays.asList("Browser"), labels(LibraryQuery.apply(all, Filter.SYSTEM, Sort.A_TO_Z, null)));
    }

    @Test public void nameSortIgnoresCase() {
        assertEquals(Arrays.asList("Ocarina VR", "files", "Beat Saber"),
                labels(LibraryQuery.apply(all, Filter.ALL, Sort.Z_TO_A, null)));
    }

    @Test public void recencyUsesLastUseElseLastUpdate() {
        // oot used 9000, beat used 5000, files never used: falls back to update time 200.
        assertEquals(Arrays.asList("Ocarina VR", "Beat Saber", "files"),
                labels(LibraryQuery.apply(all, Filter.ALL, Sort.RECENT, null)));
        assertEquals(Arrays.asList("files", "Beat Saber", "Ocarina VR"),
                labels(LibraryQuery.apply(all, Filter.ALL, Sort.LEAST_RECENT, null)));
    }

    @Test public void searchIsCaseInsensitiveAndSortsByRecency() {
        assertEquals(Arrays.asList("Ocarina VR", "Beat Saber"),
                labels(LibraryQuery.apply(all, Filter.ALL, Sort.A_TO_Z, "a")));
        assertTrue(LibraryQuery.matchesSearch(beat, "SABER"));
        assertFalse(LibraryQuery.matchesSearch(beat, "zzz"));
        assertTrue(LibraryQuery.apply(all, Filter.ALL, Sort.A_TO_Z, "zzz").isEmpty());
    }

    @Test public void hiddenAppsOnlyUnderHidden() {
        AppEntry hidden = app("Hidden Game", true, false, null, 400, 0);
        hidden.hidden = true;
        List<AppEntry> withHidden = Arrays.asList(beat, files, hidden);
        assertEquals(Arrays.asList("Beat Saber", "files"), labels(LibraryQuery.apply(withHidden, Filter.ALL, Sort.A_TO_Z, null)));
        assertEquals(Arrays.asList("Beat Saber"), labels(LibraryQuery.apply(withHidden, Filter.VR, Sort.A_TO_Z, null)));
        assertEquals(Arrays.asList(), labels(LibraryQuery.apply(withHidden, Filter.ALL, Sort.A_TO_Z, "hidden")));
        assertEquals(Arrays.asList("Hidden Game"), labels(LibraryQuery.apply(withHidden, Filter.HIDDEN, Sort.A_TO_Z, null)));
    }

    @Test public void searchFindsRenamedAppByEitherName() {
        AppEntry renamed = app("Ocarina VR", true, false, null, 300, 0);
        renamed.label = "Zelda";
        List<AppEntry> list = Arrays.asList(beat, renamed);
        assertEquals(Arrays.asList("Zelda"), labels(LibraryQuery.apply(list, Filter.ALL, Sort.A_TO_Z, "zel")));
        assertEquals(Arrays.asList("Zelda"), labels(LibraryQuery.apply(list, Filter.ALL, Sort.A_TO_Z, "ocarina")));
    }
}
