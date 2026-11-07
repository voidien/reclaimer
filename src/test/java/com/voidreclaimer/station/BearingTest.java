package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class BearingTest {
    @Test
    void facingSouthTheWaysAreThePlayersOwn() {
        // Yaw 0 faces +z; the right hand is then -x.
        assertEquals(Bearing.Way.AHEAD, Bearing.of(new Vec3(0, 0, 5), 0).way());
        assertEquals(Bearing.Way.BEHIND, Bearing.of(new Vec3(0, 0, -5), 0).way());
        assertEquals(Bearing.Way.RIGHT, Bearing.of(new Vec3(-5, 0, 0), 0).way());
        assertEquals(Bearing.Way.LEFT, Bearing.of(new Vec3(5, 0, 0), 0).way());
    }

    @Test
    void turningTurnsTheWays() {
        // Yaw 90 faces -x: what lies at -x is ahead, at -z is to the right.
        assertEquals(Bearing.Way.AHEAD, Bearing.of(new Vec3(-5, 0, 0), 90).way());
        assertEquals(Bearing.Way.RIGHT, Bearing.of(new Vec3(0, 0, -5), 90).way());
    }

    @Test
    void upAndDownWinWhenTheyAreTheMost() {
        assertEquals(Bearing.Way.BELOW, Bearing.of(new Vec3(1, -4, 2), 0).way());
        assertEquals(Bearing.Way.ABOVE, Bearing.of(new Vec3(3, 3, 0), 0).way(), "a tie goes up");
    }

    @Test
    void theDistanceIsWholeBlocksAndAtLeastOne() {
        assertEquals(4, Bearing.of(new Vec3(0, -4, 0), 0).distance());
        assertEquals(5, Bearing.of(new Vec3(3, 0, 4), 0).distance());
        assertEquals(1, Bearing.of(new Vec3(0, 0.2, 0), 0).distance(), "never 0 blocks away");
    }
}
