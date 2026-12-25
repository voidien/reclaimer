package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** What an Engine Bell glows by: the push its way, less the push against it, of what the vessel can give. */
class BellThrustTest {
    private static double[] of(Direction way, double push, Direction other, double against) {
        double[] out = new double[6];
        out[way.ordinal()] = push;
        out[other.ordinal()] += against;
        return out;
    }

    @Test
    void aBellGlowsAsHardAsTheVesselIsPushed() {
        double[] shares = BellThrust.shares(of(Direction.NORTH, 50, Direction.UP, 0), of(Direction.NORTH, 100, Direction.UP, 40));
        assertEquals(0.5, shares[Direction.NORTH.ordinal()], 1e-9);
        assertEquals(0, shares[Direction.SOUTH.ordinal()], 1e-9);
        assertEquals(0, shares[Direction.UP.ordinal()], 1e-9);
    }

    /** Jets that turn the vessel push as hard one way as the other. */
    @Test
    void aTurnLightsNoBell() {
        assertArrayEquals(new double[6], BellThrust.shares(of(Direction.EAST, 30, Direction.WEST, 30), of(Direction.EAST, 60, Direction.WEST, 60)), 1e-9);
        assertArrayEquals(new double[6], BellThrust.shares(of(Direction.EAST, 2, Direction.UP, 0), of(Direction.EAST, 60, Direction.UP, 0)), 1e-9, "a nudge is not seen");
        assertArrayEquals(new double[6], BellThrust.shares(new double[6], new double[6]), 1e-9, "no thrusters");
    }
}
