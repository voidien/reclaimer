package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The pure parts of {@link ItemRest}: what counts as still, and the one tick in four a resting item moves on. */
class ItemRestTest {
    private static final double FLOOR = ItemRest.STILL_SPEED;

    @Test
    void anItemAtOrUnderTheFloorIsStillOnEveryAxis() {
        assertTrue(ItemRest.still(Vec3.ZERO));
        assertTrue(ItemRest.still(new Vec3(FLOOR, 0.0, 0.0)));
        assertTrue(ItemRest.still(new Vec3(0.0, -FLOOR * 0.9, 0.0)));
        assertTrue(ItemRest.still(new Vec3(0.0, 0.0, FLOOR * 0.5)));
    }

    @Test
    void anItemOverTheFloorIsNotStillWhicheverWayItGoes() {
        assertFalse(ItemRest.still(new Vec3(FLOOR * 1.01, 0.0, 0.0)));
        // Zero-G has no down: a speed straight up or down counts as one across.
        assertFalse(ItemRest.still(new Vec3(0.0, FLOOR * 2.0, 0.0)));
        assertFalse(ItemRest.still(new Vec3(0.0, 0.0, -FLOOR * 2.0)));
        // Each axis under the floor, the whole over it.
        assertFalse(ItemRest.still(new Vec3(FLOOR * 0.8, FLOOR * 0.8, 0.0)));
        assertFalse(ItemRest.still(new Vec3(0.01, 0.0, 0.0)));
    }

    @Test
    void aRestingItemMovesOnExactlyOneTickOfFourAsVanillaPicksIt() {
        assertEquals(4, ItemRest.EVERY, "vanilla moves an item lying still one tick in four");
        for (int id : new int[] {0, 1, 2, 3, 17, 1_000_003}) {
            int moves = 0;
            for (int tick = 0; tick < 40; tick++) {
                if (ItemRest.movesAnyway(tick, id)) {
                    moves++;
                    assertEquals(0, (tick + id) % 4, "vanilla's own tick, (tickCount + id) % 4 == 0");
                }
            }
            assertEquals(10, moves, "entity " + id + " moved on " + moves + " ticks of 40");
        }
    }
}
