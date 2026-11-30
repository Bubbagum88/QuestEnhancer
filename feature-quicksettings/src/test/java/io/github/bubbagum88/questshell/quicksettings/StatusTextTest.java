package io.github.bubbagum88.questshell.quicksettings;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class StatusTextTest {
    @Test public void volumeRoundTripsAtTheEnds() {
        assertEquals(0, StatusText.volumeIndex(0, 15));
        assertEquals(15, StatusText.volumeIndex(100, 15));
        assertEquals(0, StatusText.volumePercent(0, 15));
        assertEquals(100, StatusText.volumePercent(15, 15));
    }

    @Test public void volumeRoundsToTheNearestStep() {
        assertEquals(8, StatusText.volumeIndex(50, 15));   // 7.5 -> 8
        assertEquals(53, StatusText.volumePercent(8, 15)); // 53.3 -> 53
        assertEquals(8, StatusText.volumeIndex(53, 15));   // and back
    }

    @Test public void volumeClampsAndSurvivesNoStream() {
        assertEquals(15, StatusText.volumeIndex(140, 15));
        assertEquals(0, StatusText.volumeIndex(-5, 15));
        assertEquals(0, StatusText.volumeIndex(50, 0));
        assertEquals(0, StatusText.volumePercent(3, 0));
    }

    @Test public void batteryWords() {
        assertEquals("Battery 80%", StatusText.battery(80, 100, false));
        assertEquals("Battery 50%, charging", StatusText.battery(1, 2, true));
        assertEquals("Battery 100%, full", StatusText.battery(100, 100, true));
        assertEquals("Battery unknown", StatusText.battery(-1, 100, false));
    }

    @Test public void radioWords() {
        assertEquals("Wi-Fi off", StatusText.wifi(false, true));
        assertEquals("Wi-Fi connected", StatusText.wifi(true, true));
        assertEquals("Wi-Fi on, not connected", StatusText.wifi(true, false));
        assertEquals("No Bluetooth", StatusText.bluetooth(null));
        assertEquals("Bluetooth on", StatusText.bluetooth(true));
        assertEquals("Bluetooth off", StatusText.bluetooth(false));
    }
}
