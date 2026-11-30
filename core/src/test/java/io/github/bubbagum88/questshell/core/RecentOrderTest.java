package io.github.bubbagum88.questshell.core;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

public class RecentOrderTest {
    @Test public void touchMovesToFrontWithoutDuplicates() {
        assertEquals(Arrays.asList("c", "a", "b"), RecentOrder.touch(Arrays.asList("a", "b", "c"), "c"));
        assertEquals(Arrays.asList("d", "a"), RecentOrder.touch(Arrays.asList("a"), "d"));
    }

    @Test public void keepsAtMostTen() {
        List<String> list = new ArrayList<>();
        for (int i = 0; i < 15; i++) list = RecentOrder.touch(list, "p" + i);
        assertEquals(10, list.size());
        assertEquals("p14", list.get(0));
        assertEquals("p5", list.get(9));
    }

    @Test public void touchAllPutsTheNewestFirst() {
        assertEquals(Arrays.asList("z", "y", "a"),
                RecentOrder.touchAll(Arrays.asList("a", "y"), Arrays.asList("y", "z")));
    }

    @Test public void visibleSkipsPinnedAndUninstalledAndHonoursSlots() {
        List<String> recents = Arrays.asList("a", "b", "gone", "c", "d");
        Set<String> installed = new HashSet<>(Arrays.asList("a", "b", "c", "d"));
        assertEquals(Arrays.asList("a", "c"), RecentOrder.visible(recents, Arrays.asList("b"), installed, 2));
        assertEquals(Arrays.asList(), RecentOrder.visible(recents, Arrays.asList(), installed, 0));
    }

    @Test public void removeTakesOnlyThatApp() {
        assertEquals(Arrays.asList("a", "c"), RecentOrder.remove(Arrays.asList("a", "b", "c"), "b"));
    }
}
