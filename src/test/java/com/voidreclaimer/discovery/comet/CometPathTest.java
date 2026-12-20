package com.voidreclaimer.discovery.comet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class CometPathTest {
    private static final Vec3 PLAYER = new Vec3(1200.5, 300, -800.5);

    private static CometPath plan(long seed) {
        return CometPath.plan(PLAYER, seed, 6.0, 600, 200, 600, 1000L);
    }

    @Test
    void aPassIsNearestToItsPlaceAtTheMiddleOfItsTimeWithinTheRange() {
        for (long seed = 0; seed < 200; seed++) {
            CometPath path = plan(seed);
            assertEquals(1000L + 12000L, path.endTick(), "600 seconds is 12,000 ticks");
            long middle = 1000L + 6000L;
            assertTrue(Math.abs(path.nearestTick(PLAYER) - middle) <= 1, "seed " + seed + ": nearest at " + path.nearestTick(PLAYER));
            double miss = path.nearestDistance(PLAYER);
            assertTrue(miss >= 200 - 1e-6 && miss <= 600 + 1e-6, "seed " + seed + ": passes " + miss + " blocks off");
            assertEquals(PLAYER.y, path.at(middle).y, 1e-6, "seed " + seed + ": the nearest point is level with the place");
        }
    }

    @Test
    void itKeepsItsSpeedAndStaysMostlyLevel() {
        for (long seed = 0; seed < 200; seed++) {
            CometPath path = plan(seed);
            assertEquals(6.0, path.speed(), 1e-9, "seed " + seed);
            Vec3 way = path.velocity().normalize();
            assertTrue(Math.abs(way.y) <= CometPath.MOST_CLIMB + 1e-9, "seed " + seed + " climbs " + way.y);
            assertEquals(6.0 * 600, path.at(path.endTick()).distanceTo(path.start()), 1e-6, "seed " + seed + ": the length is speed times time");
            // The head's place one second on is a second's travel along the way.
            Vec3 a = path.at(2000);
            Vec3 b = path.at(2020);
            assertEquals(6.0, a.distanceTo(b), 1e-9);
        }
    }

    @Test
    void theSameSeedGivesTheSamePassAndAnotherSeedAnother() {
        assertEquals(plan(42), plan(42));
        assertNotEquals(plan(42), plan(43));
    }

    @Test
    void itIsUnderWayOnlyBetweenItsStartAndItsEnd() {
        CometPath path = plan(7);
        assertFalse(path.during(999));
        assertTrue(path.during(1000));
        assertTrue(path.during(12999));
        assertFalse(path.during(13000));
    }

    @Test
    void theNearestTickStaysInsideThePass() {
        CometPath path = plan(9);
        Vec3 behind = path.start().subtract(path.velocity().scale(5000));
        Vec3 ahead = path.at(path.endTick() + 5000);
        assertEquals(path.startTick(), path.nearestTick(behind));
        assertEquals(path.endTick(), path.nearestTick(ahead));
    }

    @Test
    void aPassThatCannotBeIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> CometPath.plan(PLAYER, 1, 0, 600, 200, 600, 0));
        assertThrows(IllegalArgumentException.class, () -> CometPath.plan(PLAYER, 1, 6, 0, 200, 600, 0));
        assertThrows(IllegalArgumentException.class, () -> CometPath.plan(PLAYER, 1, 6, 600, 700, 600, 0));
    }
}
