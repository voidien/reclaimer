package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.SpinGravity;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The ring scene's numbers: the ring is one piece, its spin is normal gravity on its floor, and that is fast enough to be swept. */
class RingSceneTest {
    private static Set<Long> cells() {
        return cells(RingScene.Size.RING);
    }

    private static Set<Long> cells(RingScene.Size size) {
        int edge = size.radius() + RingScene.THICK + 2;
        Set<Long> cells = new HashSet<>();
        for (int x = -edge; x <= edge; x++) {
            for (int y = -RingScene.HALF - 1; y <= RingScene.HALF + 1; y++) {
                for (int z = -edge; z <= edge; z++) {
                    if (RingScene.wall(size, x, y, z)) {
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
        assertEquals(cells.size(), reached(cells, RingScene.Size.RING), "every block of the wall touches the rest by a face, or the ring would be assembled in pieces");
        assertTrue(cells.size() > 2000, "a ring of " + cells.size() + " blocks is too small to be worth reading");
        assertTrue(cells.size() < 3900, "a ring of " + cells.size() + " blocks does not fit the 4000 the assembly gathers with the clamps and the vessels");
    }

    @Test
    void theBigRingIsOnePieceThatTheRaisedCapGathersWholeAndTheOldCapDoesNot() {
        Set<Long> cells = cells(RingScene.Size.BIG);
        assertEquals(cells.size(), reached(cells, RingScene.Size.BIG), "every block of the big ring's wall touches the rest by a face");
        assertTrue(cells.size() > RingScene.Size.RING.blocks(), "a big ring of " + cells.size() + " blocks fits the old cap of " + RingScene.Size.RING.blocks() + ": the cap needed no raising");
        assertTrue(cells.size() + RingScene.SIDES.length < RingScene.Size.BIG.blocks(), "the big ring's " + cells.size() + " blocks and its clamps do not fit the cap of " + RingScene.Size.BIG.blocks());
    }

    /** How many of {@code cells} are reached from the wall's block at the east, by faces. */
    private static int reached(Set<Long> cells, RingScene.Size size) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> next = new ArrayDeque<>();
        next.add(new int[] {size.radius(), 0, 0});
        seen.add(key(size.radius(), 0, 0));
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
        return seen.size();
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
    void theBigRingsClampsAndKeelsStandOutsideItsWall() {
        RingScene.Size size = RingScene.Size.BIG;
        for (var side : RingScene.SIDES) {
            int clamp = size.radius() + RingScene.THICK;
            assertFalse(RingScene.wall(size, side.getStepX() * clamp, 0, side.getStepZ() * clamp), "the clamp's place is free at " + side);
            assertTrue(RingScene.wall(size, side.getStepX() * (clamp - 1), 0, side.getStepZ() * (clamp - 1)), "the wall's outermost block is under it at " + side);
            for (int along = -2; along <= 2; along++) {
                int x = side.getStepX() * size.keel() + side.getStepZ() * along;
                int z = side.getStepZ() * size.keel() - side.getStepX() * along;
                assertFalse(RingScene.wall(size, x, 0, z), "the keel's block at " + x + ", " + z + " is outside the wall");
            }
        }
        assertEquals(RingScene.KEEL, RingScene.Size.RING.keel(), "the ring's own keel is the old constant");
    }

    @Test
    void theBigRingTurnsSlowerAndItsFloorGoesFasterAtNormalGravity() {
        RingScene.Size size = RingScene.Size.BIG;
        Vec3 pull = SpinGravity.pull(new Vec3(0.0, size.spin(), 0.0), Vec3.ZERO, new Vec3(size.radius(), 0.0, 0.0), 0.0);
        assertEquals(GravityField.NORMAL, pull.length(), 1.0E-9, "the big floor's pull at its spin: " + pull);
        assertTrue(size.spin() < RingScene.SPIN, "a bigger ring turns slower for the same gravity: " + size.spin() + " against " + RingScene.SPIN);
        assertTrue(size.floorSpeed() > RingScene.floorSpeed(), "its floor goes faster: " + size.floorSpeed() + " against " + RingScene.floorSpeed());
        assertEquals(RingScene.SPIN, RingScene.Size.RING.spin(), 1.0E-12, "the ring's own spin is the old constant");
        assertEquals(RingScene.floorSpeed(), RingScene.Size.RING.floorSpeed(), 1.0E-12);
    }

    @Test
    void theTwoSizesHaveTheirOwnSceneNamesAndSpots() {
        assertEquals("ring", RingScene.Size.RING.id());
        assertEquals("bigring", RingScene.Size.BIG.id());
        assertEquals(TestScenes.Scene.BIGRING.id(), RingScene.Size.BIG.id(), "the scene and the size say the same name");
        assertFalse(TestScenes.origin(TestScenes.Scene.RING).equals(TestScenes.origin(TestScenes.Scene.BIGRING)));
    }

    @Test
    void aRingThatIsNotLoadedIsWaitedForAMinuteAndNoLonger() {
        assertEquals(1200, RingScene.MAX_AWAY, "a minute of ticks");
        assertFalse(RingScene.givenUp(500, 500), "the first look at a missing ring");
        assertFalse(RingScene.givenUp(500, 500 + RingScene.MAX_AWAY - 1), "one tick short of the minute");
        assertTrue(RingScene.givenUp(500, 500 + RingScene.MAX_AWAY), "the minute");
        assertTrue(RingScene.givenUp(500, 500 + RingScene.MAX_AWAY + 40), "later than that");
    }

    /** The view of a tilted ring turns with it (idea n1208b-ring-tilt-view): it looks at the middle, from as far off its axis as the upright view. */
    @Test
    void aTiltedRingIsSeenAlongItsOwnAxisAsAnUprightOneIs() {
        BlockPos origin = new BlockPos(1000, 200, -3000);
        Vec3 middle = Vec3.atCenterOf(origin);
        TestScenes.View upright = RingScene.view(origin, RingScene.Size.RING, 0.0);
        assertEquals(middle.add(0, 90, 55), upright.at(), "the upright view is where it was");
        assertEquals(180f, upright.yaw());
        assertEquals(60f, upright.pitch());
        double uprightOff = upright.at().subtract(middle).normalize().dot(RingScene.axis(0.0));
        for (RingScene.Size size : new RingScene.Size[] {RingScene.Size.RING, RingScene.Size.BIG}) {
            for (double tilt : new double[] {RingScene.DEFAULT_TILT, 90.0, 135.0, RingScene.INVERTED, -45.0, -120.0}) {
                TestScenes.View view = RingScene.view(origin, size, tilt);
                Vec3 out = view.at().subtract(middle);
                assertEquals(RingScene.view(origin, size, 0.0).at().subtract(middle).length(), out.length(), 1e-6, "as far off at " + tilt);
                assertEquals(uprightOff, out.normalize().dot(RingScene.axis(tilt)), 1e-6, "as far off the axis at " + tilt);
                double yaw = Math.toRadians(view.yaw());
                double pitch = Math.toRadians(view.pitch());
                Vec3 look = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
                assertTrue(look.dot(out.normalize().reverse()) > 0.9999, "the view at " + tilt + " looks at the middle: " + look);
            }
        }
        assertTrue(RingScene.view(origin, RingScene.Size.RING, RingScene.INVERTED).at().y < middle.y, "an inverted ring is seen from below, along its own up");
    }
}
