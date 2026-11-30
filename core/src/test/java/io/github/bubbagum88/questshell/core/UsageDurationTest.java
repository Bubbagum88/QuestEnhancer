package io.github.bubbagum88.questshell.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class UsageDurationTest {
    @Test public void formats() {
        assertEquals("not used", Usage.duration(0));
        assertEquals("under a minute", Usage.duration(59_000));
        assertEquals("12 min", Usage.duration(12 * 60_000 + 30_000));
        assertEquals("1 h", Usage.duration(60 * 60_000));
        assertEquals("2 h 5 min", Usage.duration((125) * 60_000));
    }
}
