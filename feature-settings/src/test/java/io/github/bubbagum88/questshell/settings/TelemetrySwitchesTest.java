package io.github.bubbagum88.questshell.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Map;

import org.junit.Test;

public class TelemetrySwitchesTest {
    /** As printed on a Quest 1 (2026-12-01). */
    private static final String HEADSET =
            "[non_essential_data_opted_in_value : false] retrieved successfully\n"
            + "[browser_analytics_opted_in_value : true] retrieved successfully\n"
            + "[crash_reports_enabled : false] retrieved successfully\n"
            + "[telemetry_state : \"on\"] retrieved successfully\n";

    @Test
    public void parsesTheHeadsetOutput() {
        Map<String, String> values = TelemetrySwitches.parse(HEADSET);
        assertEquals("on", values.get("telemetry_state"));
        assertEquals("false", values.get("non_essential_data_opted_in_value"));
        assertEquals("true", values.get("browser_analytics_opted_in_value"));
        assertEquals(4, values.size());
    }

    @Test
    public void skipsOtherLines() {
        Map<String, String> values = TelemetrySwitches.parse("oops\n\n[bad] retrieved successfully\n");
        assertTrue(values.isEmpty());
        assertTrue(TelemetrySwitches.parse(null).isEmpty());
    }

    @Test
    public void readsOnAndOff() {
        TelemetrySwitches.Switch telemetry = TelemetrySwitches.ALL[0];
        assertTrue(telemetry.isOn("on"));
        assertFalse(telemetry.isOn("off"));
        assertNull(telemetry.isOn("maybe"));
        assertNull(telemetry.isOn(null));
    }

    @Test
    public void commandsUseOnlyFixedKeysAndValues() {
        assertEquals("oculuspreferences --setc telemetry_state off", TelemetrySwitches.ALL[0].setCommand(false));
        assertEquals("oculuspreferences --setc crash_reports_enabled true", TelemetrySwitches.ALL[3].setCommand(true));
        assertEquals("oculuspreferences --getc telemetry_state non_essential_data_opted_in_value "
                + "browser_analytics_opted_in_value crash_reports_enabled", TelemetrySwitches.statusCommand());
    }
}
