package io.github.bubbagum88.questshell.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

public class RootOptionsTest {
    @Test
    public void ledCommandQuotesColours() {
        assertEquals("questled color '#FF6000'",
                RootOptions.ledCommand("color", RootOptions.LED_COLOURS, "#FF6000"));
        assertEquals("questled effect breathe",
                RootOptions.ledCommand("effect", RootOptions.LED_EFFECTS, "breathe"));
    }

    @Test
    public void ledCommandRefusesValuesNotOffered() {
        assertNull(RootOptions.ledCommand("effect", RootOptions.LED_EFFECTS, "rainbow; reboot"));
        assertNull(RootOptions.ledCommand("color", RootOptions.LED_COLOURS, "#123456"));
        assertNull(RootOptions.ledCommand("bright", RootOptions.LED_BRIGHT, null));
        assertNull(RootOptions.backlightValueCommand("1"));
        assertEquals("qebacklight value 127", RootOptions.backlightValueCommand("127"));
    }

    @Test
    public void indexOfMatchesColoursInAnyCase() {
        assertEquals(0, RootOptions.indexOf(RootOptions.LED_COLOURS, "#00a0ff"));
        assertEquals(-1, RootOptions.indexOf(RootOptions.LED_SPEED, "3"));
    }

    @Test
    public void pairCommandPicksTheHand() {
        assertTrue(RootOptions.pairCommand(true).startsWith("pairing_ctl start -r 0 -t 15"));
        assertTrue(RootOptions.pairCommand(false).startsWith("pairing_ctl start -l 0 -t 15"));
    }

    @Test
    public void readsSwitchesFromStatus() {
        Map<String, String> status = new HashMap<>();
        status.put("enabled", "1");
        status.put("pin", "0");
        status.put("port", "");
        assertTrue(RootOptions.isOn(status, "enabled"));
        assertFalse(RootOptions.isOn(status, "pin"));
        assertFalse(RootOptions.isOn(status, "missing"));
        assertFalse(RootOptions.adbPortSet(status));
        status.put("port", "5555");
        assertTrue(RootOptions.adbPortSet(status));
    }
}
