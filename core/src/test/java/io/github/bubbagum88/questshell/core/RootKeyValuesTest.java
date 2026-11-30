package io.github.bubbagum88.questshell.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Map;
import org.junit.Test;

public class RootKeyValuesTest {
    @Test public void parsesStatusLines() {
        Map<String, String> m = Root.keyValues("enabled=1\neffect=rainbow\ncolor=#00A0FF\ndaemon=running\n");
        assertEquals("1", m.get("enabled"));
        assertEquals("rainbow", m.get("effect"));
        assertEquals("#00A0FF", m.get("color"));
        assertEquals(4, m.size());
    }

    @Test public void skipsLinesWithoutAKey() {
        Map<String, String> m = Root.keyValues("questled: no config yet\n=x\nvalue=127\r\n");
        assertEquals(1, m.size());
        assertEquals("127", m.get("value"));
    }

    @Test public void emptyAndNull() {
        assertTrue(Root.keyValues("").isEmpty());
        assertTrue(Root.keyValues(null).isEmpty());
    }

    @Test public void valueMayHoldEquals() {
        assertEquals("a=b", Root.keyValues("k=a=b").get("k"));
    }
}
