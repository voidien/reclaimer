package com.voidreclaimer.client.input;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** The Cloud Scanner key answers for the body it is pressed in: no Dust Sensor, no outlines to switch. */
class ScannerKeyTest {
    private static void press(boolean was, boolean sensor, boolean on, String said) {
        ScannerKey press = ScannerKey.press(was, sensor);
        assertEquals(on, press.on());
        assertEquals("message.void_reclaimer." + said, ((TranslatableContents) press.said().getContents()).getKey());
    }

    @Test
    void withASensorItSwitchesTheOutlinesAndSaysWhich() {
        press(true, true, false, "scanner_off");
        press(false, true, true, "scanner_on");
    }

    @Test
    void withNoSensorItSaysSoAndLeavesTheSetting() {
        press(true, false, true, "sensor_missing");
        press(false, false, false, "sensor_missing");
    }
}
