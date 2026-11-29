package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Each black hole's own disk plane: the same for one middle, square axes, a tilt of 2 to 20 degrees, and yaws and spins of every kind. */
class BlackHoleDiskTest {
    private static double dot(double ax, double ay, double az, double bx, double by, double bz) {
        return ax * bx + ay * by + az * bz;
    }

    @Test
    void oneMiddleAlwaysGivesTheSameDisk() {
        BlackHoleDisk a = BlackHoleDisk.of(123_456L, 150L, -98_765L), b = BlackHoleDisk.of(123_456L, 150L, -98_765L);
        assertEquals(a.yaw(), b.yaw());
        assertEquals(a.spin(), b.spin());
        assertEquals(a.tilt(), b.tilt());
        // A middle anywhere inside the same block is that block's.
        BlackHoleDisk c = BlackHoleDisk.of(123_456.9, 150.2, -98_764.5);
        assertEquals(a.yaw(), c.yaw());
        assertEquals(a.spin(), c.spin());
        assertEquals(a.tilt(), c.tilt());
    }

    @Test
    void theAxesAreUnitAndSquareAndTheNormalIsTheirCross() {
        for (int i = 0; i < 500; i++) {
            BlackHoleDisk d = BlackHoleDisk.of(i * 20_011L - 3_000_000L, (i * 37L) % 300, i * -19_993L + 777L);
            assertEquals(1, dot(d.ux(), d.uy(), d.uz(), d.ux(), d.uy(), d.uz()), 1e-12);
            assertEquals(1, dot(d.vx(), d.vy(), d.vz(), d.vx(), d.vy(), d.vz()), 1e-12);
            assertEquals(0, dot(d.ux(), d.uy(), d.uz(), d.vx(), d.vy(), d.vz()), 1e-12);
            assertEquals(1, dot(d.nx(), d.ny(), d.nz(), d.nx(), d.ny(), d.nz()), 1e-12);
            assertEquals(0, dot(d.nx(), d.ny(), d.nz(), d.ux(), d.uy(), d.uz()), 1e-12);
            assertEquals(0, dot(d.nx(), d.ny(), d.nz(), d.vx(), d.vy(), d.vz()), 1e-12);
        }
    }

    /** The owner's answer of 2026-11-28 ({@code n1128q-bh4-tilt}): each disk's own tilt, seeded, from 2 to 20 degrees. */
    @Test
    void everyDiskTiltsTwoToTwentyDegreesAndHasAYawInRange() {
        double least = 90, most = 0;
        int low = 0, high = 0;
        for (int i = 0; i < 500; i++) {
            BlackHoleDisk d = BlackHoleDisk.of(i * 40_009L, 64L + i % 100, -i * 40_013L);
            assertTrue(d.tilt() >= 2 && d.tilt() <= 20, "tilt " + d.tilt());
            assertTrue(d.yaw() >= 0 && d.yaw() < 360, "yaw " + d.yaw());
            // The disk's face tips up by the tilt: v rises out of the level by sin(tilt), whichever way it turns.
            assertEquals(Math.sin(Math.toRadians(d.tilt())), Math.abs(d.vy()), 1e-12);
            assertEquals(0, d.uy(), 0);
            least = Math.min(least, d.tilt());
            most = Math.max(most, d.tilt());
            low += d.tilt() < 11 ? 1 : 0;
            high += d.tilt() >= 11 ? 1 : 0;
        }
        // Spread over the whole range, not bunched at one end.
        assertTrue(least < 3 && most > 19, "tilts from " + least + " to " + most);
        assertTrue(low > 180 && high > 180, low + " under 11 degrees and " + high + " over");
        assertEquals(90, new BlackHoleDisk(10, 130, 1).tilt());
        assertEquals(0, new BlackHoleDisk(10, -5, 1).tilt());
        assertEquals(350, new BlackHoleDisk(-10, 4, 1).yaw(), 1e-9);
    }

    @Test
    void noYawTiltOrSpinIsTheSpikesPlane() {
        BlackHoleDisk d = new BlackHoleDisk(0, 4, 1);
        double t = Math.toRadians(4);
        assertEquals(1, d.ux(), 1e-12);
        assertEquals(0, d.uz(), 1e-12);
        assertEquals(0, d.vx(), 1e-12);
        assertEquals(Math.sin(t), d.vy(), 1e-12);
        assertEquals(Math.cos(t), d.vz(), 1e-12);
        // A turn the other way lies in the same plane: v turned round, the normal with it.
        BlackHoleDisk back = new BlackHoleDisk(0, 4, -1);
        assertEquals(-d.vz(), back.vz(), 1e-12);
        assertEquals(-d.ny(), back.ny(), 1e-12);
        // A quarter yaw turns u from east to north (-z).
        BlackHoleDisk quarter = new BlackHoleDisk(90, 4, 1);
        assertEquals(0, quarter.ux(), 1e-12);
        assertEquals(-1, quarter.uz(), 1e-12);
    }

    @Test
    void manyBlackHolesFaceEveryWayAndTurnBothWays() {
        int[] sectors = new int[8];
        int clockwise = 0, total = 10_000;
        for (int i = 0; i < total; i++) {
            // Middles one to a 20,000-block region, a little inside each, as the field places them.
            long x = (i % 100 - 50) * 20_000L + 1_234 + (i * 7L) % 5_000, z = (i / 100 - 50) * 20_000L + 4_321 + (i * 13L) % 5_000;
            BlackHoleDisk d = BlackHoleDisk.of(x, 64 + i % 200, z);
            sectors[(int) (d.yaw() / 45)]++;
            if (d.spin() == 1) {
                clockwise++;
            }
        }
        for (int s = 0; s < 8; s++) {
            assertTrue(sectors[s] > total / 8 * 0.8, "sector " + s + " has " + sectors[s]);
        }
        assertTrue(clockwise > total * 0.45 && clockwise < total * 0.55, clockwise + " of " + total + " turn clockwise");
    }

    @Test
    void neighbouringRegionsDisksDiffer() {
        BlackHoleDisk here = BlackHoleDisk.of(21_500L, 100L, 21_500L);
        assertNotEquals(here.yaw(), BlackHoleDisk.of(41_500L, 100L, 21_500L).yaw());
        assertNotEquals(here.yaw(), BlackHoleDisk.of(21_500L, 100L, 41_500L).yaw());
        assertNotEquals(here.yaw(), BlackHoleDisk.of(21_500L, 101L, 21_500L).yaw());
        // A hole and its mirror image across the origin are not tied.
        assertNotEquals(here.yaw(), BlackHoleDisk.of(-21_500L, 100L, -21_500L).yaw());
    }
}
