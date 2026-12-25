package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import net.minecraft.world.item.DyeColor;
import org.junit.jupiter.api.Test;

/** A window's tint: clear unless a dye was used on it, and saved by name. */
class GlassTintTest {
    @Test
    void everyDyeHasATintOfItsColourAndNoneIsClear() {
        assertEquals(DyeColor.values().length + 1, GlassTint.values().length);
        for (DyeColor dye : DyeColor.values()) {
            assertSame(dye, GlassTint.of(dye).dye());
            assertEquals(dye.getSerializedName(), GlassTint.of(dye).getSerializedName());
            assertEquals(dye.getTextureDiffuseColor() & 0xFFFFFF, GlassTint.of(dye).colour());
        }
        assertEquals(0xFFFFFF, GlassTint.CLEAR.colour());
    }

    /** The first value is what a window saved before there was a tint is read as. */
    @Test
    void clearComesFirstAndAnUnknownNameIsClear() {
        assertSame(GlassTint.CLEAR, GlassTint.TINT.getPossibleValues().iterator().next());
        for (GlassTint tint : GlassTint.values()) {
            assertSame(tint, GlassTint.byName(tint.getSerializedName()));
        }
        assertSame(GlassTint.CLEAR, GlassTint.byName("ultraviolet"));
    }
}
