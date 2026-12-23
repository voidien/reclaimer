package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The paint layer of a whole model: its colour laid over the model's texture ({@link BodyLook#paintOver}), and which painted skins are kept. */
class BodyPaintTest {
    @Test
    void paintCoversWhereTheLayerIsSolidAndNowhereElse() {
        int[] base = {0xFF102030, 0xFF102030, 0xFF102030, 0xFF102030};
        int[] paint = {0xFFFFFFFF, 0x00FFFFFF, 0xFF808080, 0x80FFFFFF};
        int[] out = BodyLook.paintOver(base, 4, paint, 4, 0xFFC08040);
        assertEquals(0xFFC08040, out[0], "white paint is the colour itself");
        assertEquals(0xFF102030, out[1], "bare metal where the layer is clear");
        assertEquals(0xFF604020, out[2], "a darker grey is a darker shade of the colour");
        assertEquals(0xFF685038, out[3], "half see-through paint lets half the metal through");
        assertEquals(0xFF102030, base[0], "the input must not change");
    }

    @Test
    void paintNeverAddsToTheModelsShape() {
        assertEquals(0, BodyLook.paintOver(new int[] {0}, 1, new int[] {0xFFFFFFFF}, 1, 0xFFFFFFFF)[0] >>> 24, "a hole in the texture stays a hole");
    }

    @Test
    void aLayerOfAnotherSizeIsSampledToFit() {
        int[] base = new int[16];
        java.util.Arrays.fill(base, 0xFF000000);
        int[] out = BodyLook.paintOver(base, 4, new int[] {0, 0xFFFFFFFF, 0xFF010101, 0}, 2, 0xFFFFFFFF);
        assertArrayEquals(new int[] {0xFF000000, 0xFF000000, 0xFFFFFFFF, 0xFFFFFFFF}, java.util.Arrays.copyOfRange(out, 0, 4));
        assertArrayEquals(new int[] {0xFF010101, 0xFF010101, 0xFF000000, 0xFF000000}, java.util.Arrays.copyOfRange(out, 12, 16));
        assertArrayEquals(base, BodyLook.paintOver(base, 4, new int[0], 0, 0xFFFFFFFF), "an unusable layer leaves the texture alone");
    }

    @Test
    void theSkinSeenLongestAgoGivesUpItsSlot() {
        PaintSlots<String> slots = new PaintSlots<>(2);
        assertEquals(-1, slots.find("red"));
        assertEquals(0, slots.take("red"));
        assertEquals(1, slots.take("blue"));
        assertEquals(0, slots.find("red"), "seen again, so blue is the oldest");
        assertEquals(1, slots.take("green"));
        assertEquals(-1, slots.find("blue"));
        assertEquals(0, slots.find("red"));
        assertEquals(2, slots.count(), "never more than there are slots");
        slots.clear();
        assertEquals(0, slots.take("blue"));
    }
}
