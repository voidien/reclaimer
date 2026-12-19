package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** The collision warning's row in the warning band (crash damage PR 4b): its level, colour, seconds and forms. */
class ClosingHudLineTest {
    @Test
    void amberFromTenSecondsRedOnceTheAlarmSounds() {
        assertEquals(GForceWarning.CAUTION, ClosingHudLine.level(10.0));
        assertEquals(GForceWarning.CAUTION, ClosingHudLine.level(3.0), "the alarm starts under three seconds, so does the red");
        assertEquals(GForceWarning.CRITICAL, ClosingHudLine.level(2.99));
        assertEquals(GForceWarning.CRITICAL, ClosingHudLine.level(0.0));
        assertEquals(GForceHudLine.CAUTION_COLOR, GForceHudLine.colour(ClosingHudLine.level(5.0)));
        assertEquals(GForceHudLine.CRITICAL_COLOR, GForceHudLine.colour(ClosingHudLine.level(1.0)));
    }

    @Test
    void theSecondsShowWithOneDecimal() {
        assertEquals("4.2", ClosingHudLine.seconds(4.24));
        assertEquals("10.0", ClosingHudLine.seconds(10.0));
        assertEquals("0.0", ClosingHudLine.seconds(-0.01), "never a negative time");
    }

    @Test
    void theFormsGoLongestFirstEachWithItsMark() {
        Component[] amber = ClosingHudLine.forms(4.2);
        assertEquals(3, amber.length);
        assertTrue(amber[0].getString().startsWith("▲ "), amber[0].getString());
        assertTrue(amber[1].getString().startsWith("▲ "), amber[1].getString());
        assertKey("hud.void_reclaimer.closing", "4.2", amber[0]);
        assertKey("hud.void_reclaimer.closing.short", "4.2", amber[1]);
        assertKey("hud.void_reclaimer.closing.tiny", "4.2", amber[2]);
        assertTrue(amber[2].getString().startsWith("▲ "), amber[2].getString());
        Component[] red = ClosingHudLine.forms(1.5);
        assertTrue(red[0].getString().startsWith("■ "), red[0].getString());
        assertTrue(red[1].getString().startsWith("■ "), red[1].getString());
        assertTrue(red[2].getString().startsWith("■ "), red[2].getString());
    }

    private static void assertKey(String key, String seconds, Component form) {
        TranslatableContents text = (TranslatableContents) form.getSiblings().get(0).getContents();
        assertEquals(key, text.getKey());
        assertArrayEquals(new Object[] {seconds}, text.getArgs());
    }
}
