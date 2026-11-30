package io.github.bubbagum88.questshell.settings;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class SettingsTextTest {
    @Test public void brightnessEnds() {
        assertEquals(0, SettingsText.brightnessValue(0));
        assertEquals(255, SettingsText.brightnessValue(100));
        assertEquals(0, SettingsText.brightnessPercent(0));
        assertEquals(100, SettingsText.brightnessPercent(255));
    }

    @Test public void brightnessMiddleAndClamp() {
        assertEquals(128, SettingsText.brightnessValue(50));  // 127.5 -> 128
        assertEquals(50, SettingsText.brightnessPercent(128)); // 50.2 -> 50
        assertEquals(255, SettingsText.brightnessValue(130));
        assertEquals(0, SettingsText.brightnessValue(-3));
        assertEquals(100, SettingsText.brightnessPercent(400));
    }

    @Test public void biggestFirstTiesByName() {
        Map<String, Long> sizes = new HashMap<>();
        sizes.put("c", 5L);
        sizes.put("a", 9L);
        sizes.put("b", 9L);
        sizes.put("d", 1L);
        assertEquals(Arrays.asList("a", "b", "c"), SettingsText.biggest(sizes, 3));
        assertEquals(Arrays.asList("a", "b", "c", "d"), SettingsText.biggest(sizes, 10));
    }

    @Test public void percentOf() {
        assertEquals(25, SettingsText.percentOf(1, 4));
        assertEquals(0, SettingsText.percentOf(5, 0));
        assertEquals(100, SettingsText.percentOf(9, 4));
    }
}
