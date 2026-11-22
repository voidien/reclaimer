package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.SpinGravity;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The ring scene's numbers: the ring is one piece, its spin is normal gravity on its floor, and that is fast enough to be swept. */
class RingSceneTest {
    private static final int EDGE = RingScene.RADIUS + RingScene.THICK + 2;

    private static Set<Long> cells() {
        Set<Long> cells = new HashSet<>();
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int y = -RingScene.HALF - 1; y <= RingScene.HALF + 1; y++) {
                for (int z = -EDGE; z <= EDGE; z++) {
                    if (RingScene.wall(x, y, z)) {
                        cells.add(key(x, y, z));
                    }
                }
            }
        }
        return cells;
    }

    private static long key(int x, int y, int z) {
        return ((long) (x + 1000) << 40) | ((long) (y + 1000) << 20) | (z + 1000);
    }

    @Test
    void theRingIsOnePieceThatTheAssemblyGathersWhole() {
        Set<Long> cells = cells();
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> next = new ArrayDeque<>();
        next.add(new int[] {RingScene.RADIUS, 0, 0});
        seen.add(key(RingScene.RADIUS, 0, 0));
        int[][] faces = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        while (!next.isEmpty()) {
            int[] at = next.poll();
            for (int[] face : faces) {
                int x = at[0] + face[0];
                int y = at[1] + face[1];
                int z = at[2] + face[2];
                if (cells.contains(key(x, y, z)) && seen.add(key(x, y, z))) {
                    next.add(new int[] {x, y, z});
                }
            }
        }
        assertEquals(cells.size(), seen.size(), "every block of the wall touches the rest by a face, or the ring would be assembled in pieces");
        assertTrue(cells.size() > 2000, "a ring of " + cells.size() + " blocks is too small to be worth reading");
        assertTrue(cells.size() < 3900, "a ring of " + cells.size() + " blocks does not fit the 4000 the assembly gathers with the clamps and the vessels");
    }

    @Test
    void theClampsAndTheirVesselsStandOutsideTheWallAndNotInIt() {
        for (var side : RingScene.SIDES) {
            int clamp = RingScene.RADIUS + RingScene.THICK;
            assertFalse(RingScene.wall(side.getStepX() * clamp, 0, side.getStepZ() * clamp), "the clamp's place is free at " + side);
            assertTrue(RingScene.wall(side.getStepX() * (clamp - 1), 0, side.getStepZ() * (clamp - 1)), "the wall's outermost block is under it at " + side);
            for (int along = -2; along <= 2; along++) {
                int x = side.getStepX() * RingScene.KEEL + side.getStepZ() * along;
                int z = side.getStepZ() * RingScene.KEEL - side.getStepX() * along;
                assertFalse(RingScene.wall(x, 0, z), "the keel's block at " + x + ", " + z + " is outside the wall");
            }
        }
    }

    @Test
    void theSpinPullsNormalGravityOnTheFloorAndNotMore() {
        Vec3 pull = SpinGravity.pull(new Vec3(0.0, RingScene.SPIN, 0.0), Vec3.ZERO, new Vec3(RingScene.RADIUS, 0.0, 0.0), 0.0);
        assertEquals(GravityField.NORMAL, pull.length(), 1.0E-9, "the floor's pull at the spin: " + pull);
        assertTrue(pull.x > 0.0, "outward along the floor's own block: " + pull);
    }

    @Test
    void theFloorGoesPastAStepASafeShipMakesAtTwoStepsATick() {
        // Sable makes two physics steps a tick, so a step is 1/40 of a second.
        double step = RingScene.floorSpeed() / 40.0;
        assertTrue(step > com.voidreclaimer.ship.motion.ShipSpeedLimit.SAFE_STEP, "the floor goes " + step + " blocks a step, so the ring is not swept for its turn");
        // The wall's own outside does a little more, and not twice as much.
        double outside = RingScene.SPIN * (RingScene.RADIUS + RingScene.THICK) / 40.0;
        assertTrue(outside > step && outside < 2.0 * step);
    }

    @Test
    void aRingThatIsNotLoadedIsWaitedForAMinuteAndNoLonger() {
        assertEquals(1200, RingScene.MAX_AWAY, "a minute of ticks");
        assertFalse(RingScene.givenUp(500, 500), "the first look at a missing ring");
        assertFalse(RingScene.givenUp(500, 500 + RingScene.MAX_AWAY - 1), "one tick short of the minute");
        assertTrue(RingScene.givenUp(500, 500 + RingScene.MAX_AWAY), "the minute");
        assertTrue(RingScene.givenUp(500, 500 + RingScene.MAX_AWAY + 40), "later than that");
    }
}
