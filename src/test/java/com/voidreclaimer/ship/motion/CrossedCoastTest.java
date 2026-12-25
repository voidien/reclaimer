package com.voidreclaimer.ship.motion;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** When a passenger's coast after a portal crossing ends early ({@link RejoinPlace#parted}). */
class CrossedCoastTest {
    private static final Vec3 COAST = new Vec3(0, -1.2, 7.2);

    /** While the hull keeps its speed the coast goes on, however old it is. */
    @Test
    void aSteadyHullKeepsTheCoast() {
        for (int age = 0; age <= 60; age++) {
            assertFalse(RejoinPlace.parted(age, COAST, COAST.add(0, 0.5, -0.5)), "at " + age);
        }
    }

    /** A hull that stopped ends it, but not before a client's copy of the hull has settled. */
    @Test
    void aStoppedHullEndsItOnceTheCopyHasSettled() {
        assertFalse(RejoinPlace.parted(RejoinPlace.CROSSED_SETTLES - 1, COAST, Vec3.ZERO));
        assertTrue(RejoinPlace.parted(RejoinPlace.CROSSED_SETTLES, COAST, Vec3.ZERO));
    }

    /** It ends well before the two part by a speed that harms a body in a hit. */
    @Test
    void itEndsBeforeAHitHarms() {
        assertTrue(RejoinPlace.PARTED < 5.0 / 2, "a hit harms from 5 b/s");
        assertTrue(RejoinPlace.parted(20, COAST, COAST.add(0, 0, -1.5)));
    }
}
