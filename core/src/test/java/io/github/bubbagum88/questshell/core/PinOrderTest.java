package io.github.bubbagum88.questshell.core;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class PinOrderTest {
    private static final List<String> ABC = Arrays.asList("a", "b", "c");

    @Test public void addAppendsAtTheEnd() {
        assertEquals(Arrays.asList("a", "b", "c", "d"), PinOrder.add(ABC, "d"));
    }

    @Test public void addingAPinnedAppKeepsItsPlace() {
        assertEquals(ABC, PinOrder.add(ABC, "a"));
    }

    @Test public void removeTakesOnlyThatApp() {
        assertEquals(Arrays.asList("a", "c"), PinOrder.remove(ABC, "b"));
    }

    @Test public void moveLeftAndRight() {
        assertEquals(Arrays.asList("b", "a", "c"), PinOrder.move(ABC, "b", -1));
        assertEquals(Arrays.asList("a", "c", "b"), PinOrder.move(ABC, "b", 1));
    }

    @Test public void movePastTheEndsOrUnknownChangesNothing() {
        assertEquals(ABC, PinOrder.move(ABC, "a", -1));
        assertEquals(ABC, PinOrder.move(ABC, "c", 1));
        assertEquals(ABC, PinOrder.move(ABC, "z", 1));
    }

    @Test public void theInputListIsNotChanged() {
        List<String> before = Arrays.asList("a", "b");
        PinOrder.move(before, "a", 1);
        assertEquals(Arrays.asList("a", "b"), before);
    }
}
