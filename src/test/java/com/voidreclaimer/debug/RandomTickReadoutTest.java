package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The rule and the words of {@code debug randomtick}: vanilla's tests of a random tick, in its order. */
class RandomTickReadoutTest {
    /** Farmland in a world chunk with a player near and nothing frozen, at the default speed of 3. */
    private static RandomTickReadout.Facts near() {
        return new RandomTickReadout.Facts("minecraft:farmland", 20, 64, -3, "in the world", true, false, true, 3, false, true, true, true, true,
                true, "within 128 blocks across of the chunk's middle: Dev 12 blocks across", null, false, List.of(),
                List.of("player (level 28, 1 chunk away)"));
    }

    private static RandomTickReadout.Facts with(boolean blockTicks, int speed, boolean frozen, boolean ticking, boolean blockTicking,
            boolean spawningAllowed, boolean playerNear, String ship, boolean forced, boolean sectionTicks) {
        RandomTickReadout.Facts f = near();
        return new RandomTickReadout.Facts(f.block(), f.x(), f.y(), f.z(), f.where(), blockTicks, false, sectionTicks, speed, frozen, true, ticking,
                blockTicking, spawningAllowed, playerNear, f.near(), ship, forced, f.forcing(), f.keepers());
    }

    @Test
    void aBlockNearAPlayerRandomTicksAndSaysHowOften() {
        assertEquals(List.of(
                "minecraft:farmland at 20 64 -3, in the world",
                "  random ticks now: yes, about once every 68 seconds (randomTickSpeed 3 picks a tick among its section's 4,096 blocks)",
                "  the block: random ticks, its fluid: does not; randomTickSpeed 3",
                "  chunk 1 -1: ticking, in block-ticking range, its entities tick",
                "  a player near: yes, within 128 blocks across of the chunk's middle: Dev 12 blocks across",
                "  tickets forcing its ticks: none (a plain forced chunk, as /forceload makes, is loaded but not random ticked)",
                "  tickets keeping it ticking: player (level 28, 1 chunk away)"), RandomTickReadout.lines(near()));
        assertEquals("about once every 0.20 seconds", RandomTickReadout.howOften(1_024));
    }

    @Test
    void blockwearsLineSaysWhetherTheBlockRandomTicksAndWhyNot() {
        assertEquals("Weathering wears it only on a random tick; random ticks now: yes, about once every 68 seconds (randomTickSpeed 3 picks a tick"
                + " among its section's 4,096 blocks)", RandomTickReadout.wearLine(near()));
        assertEquals("Weathering wears it only on a random tick; random ticks now: no: no player within 128 blocks across of the chunk's middle,"
                + " and no ticket forces its ticks", RandomTickReadout.wearLine(with(true, 3, false, true, true, true, false, null, false, true)));
    }

    @Test
    void eachOfVanillasTestsStopsTheTickAndIsNamed() {
        assertTrue(RandomTickReadout.ticks(near()));
        assertEquals(List.of("the block does not random tick (neither its state nor its fluid)"),
                RandomTickReadout.whyNot(with(false, 3, false, true, true, true, true, null, false, true)));
        assertEquals(List.of("the game rule randomTickSpeed is 0"), RandomTickReadout.whyNot(with(true, 0, false, true, true, true, true, null, false, true)));
        assertEquals(List.of("the game's ticks are frozen (/tick freeze)"), RandomTickReadout.whyNot(with(true, 3, true, true, true, true, true, null, false, true)));
        assertEquals(List.of("its chunk is loaded but not in the ticking list"), RandomTickReadout.whyNot(with(true, 3, false, false, true, true, true, null, false, true)));
        assertEquals(List.of("no player within 128 blocks across of the chunk's middle, and no ticket forces its ticks"),
                RandomTickReadout.whyNot(with(true, 3, false, true, true, true, false, null, false, true)));
        assertEquals(List.of("no player tracks the vessel, and no ticket forces its ticks"),
                RandomTickReadout.whyNot(with(true, 3, false, true, true, true, false, "0 players track the vessel", false, true)));
        assertEquals(List.of("a player is near but its entities do not tick there, and no ticket forces its ticks"),
                RandomTickReadout.whyNot(with(true, 3, false, true, true, false, true, null, false, true)));
        assertEquals(List.of("its chunk is not in block-ticking range (no ticket brings it to level 32)"),
                RandomTickReadout.whyNot(with(true, 3, false, true, false, true, true, null, false, true)));
        assertEquals(List.of("its section counts no randomly ticking block, so the game skips it"),
                RandomTickReadout.whyNot(with(true, 3, false, true, true, true, true, null, false, false)));
    }

    @Test
    void aTicketThatForcesTicksStandsInForAPlayer() {
        assertTrue(RandomTickReadout.ticks(with(true, 3, false, true, true, true, false, null, true, true)));
        assertTrue(RandomTickReadout.ticks(with(true, 3, false, true, true, false, false, null, true, true)));
        assertFalse(RandomTickReadout.ticks(with(true, 3, false, true, true, true, false, null, false, true)));
    }

    @Test
    void anUnloadedChunkSaysOnlyThat() {
        RandomTickReadout.Facts gone = new RandomTickReadout.Facts("(not loaded)", 0, 64, 0, "in the world", false, false, false, 3, false, false,
                false, false, false, false, "", null, false, List.of(), List.of());
        assertEquals(List.of("(not loaded) at 0 64 0, in the world", "  random ticks now: no: its chunk is not loaded"), RandomTickReadout.lines(gone));
    }

    @Test
    void aTicketIsNamedByItsTypeLevelAndDistance() {
        assertEquals("forced (level 31, at this chunk)", RandomTickReadout.keeper("forced", 31, 0, false));
        assertEquals("player (level 28, 2 chunks away, forces ticks)", RandomTickReadout.keeper("player", 28, 2, true));
    }
}
