package io.github.bubbagum88.questshell.dock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class DockStyleTest {
    private static final List<String> KNOWN = Arrays.asList("row", "wrap", "two_rows");

    @Test
    public void defaultsMatchTheOldDock() {
        DockStyle d = DockStyle.defaults();
        assertEquals("row", d.layout);
        assertEquals(DockStyle.Size.MEDIUM, d.size);
        assertEquals(64, d.size.iconDp);
        assertEquals(120, d.size.widthDp);
    }

    @Test
    public void unknownSavedValuesFallBackOneSettingAtATime() {
        DockStyle s = DockStyle.from("carousel", "huge", false, true, KNOWN);
        assertEquals("row", s.layout);
        assertEquals(DockStyle.Size.MEDIUM, s.size);
        assertFalse(s.names);
    }

    @Test
    public void knownValuesAreKept() {
        DockStyle s = DockStyle.from("two_rows", "large", true, false, KNOWN);
        assertEquals("two_rows", s.layout);
        assertEquals(DockStyle.Size.LARGE, s.size);
        assertFalse(s.badges);
    }

    @Test
    public void withersChangeOneThing() {
        DockStyle d = DockStyle.defaults();
        assertEquals(d, d.withLayout("row"));
        assertNotEquals(d, d.withSize(DockStyle.Size.SMALL));
        assertEquals(DockStyle.Size.SMALL, d.withSize(DockStyle.Size.SMALL).withNames(false).size);
    }
}
