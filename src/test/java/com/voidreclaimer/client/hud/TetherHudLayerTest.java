package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import org.junit.jupiter.api.Test;

/** The tether's row in the warning band ({@link TetherHudLayer}): taut from nine tenths of the leash, and then marked ▲. */
class TetherHudLayerTest {
    @Test
    void theLeashIsTautFromNineTenthsOfItsLength() {
        assertFalse(TetherHudLayer.taut(14.3, 16.0));
        assertTrue(TetherHudLayer.taut(14.4, 16.0), "nine tenths of 16 b");
        assertTrue(TetherHudLayer.taut(16.0, 16.0));
    }

    @Test
    void aTautLeashIsMarkedSoItReadsWithoutItsColour() {
        Component words = Component.translatable("hud.void_reclaimer.tether.length", 15, 16);
        Component taut = TetherHudLayer.marked(true, words);
        assertEquals("▲ ", ((PlainTextContents) taut.getContents()).text(), "taut: the caution shape first");
        assertEquals(words, taut.getSiblings().get(0), "then the words");
        assertEquals(words, TetherHudLayer.marked(false, words), "slack: the words alone");
    }
}
