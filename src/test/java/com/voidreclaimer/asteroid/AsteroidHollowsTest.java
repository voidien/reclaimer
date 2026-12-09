package com.voidreclaimer.asteroid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.dust.DustKinds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** {@link AsteroidHollows}: which giants are hollow, and the cavern and crack each carves, from the body's seed alone. */
class AsteroidHollowsTest {
    private static AsteroidBody giant(long seed, ResourceLocation kind) {
        return new AsteroidBody(new Vec3(5000.0, 100.0, -3000.0), 120.0, 100.0, 140.0, kind, seed, AsteroidBody.Size.GIANT);
    }

    @Test
    void onlyGiantsAreHollow() {
        for (AsteroidBody.Size size : new AsteroidBody.Size[] {AsteroidBody.Size.SMALL, AsteroidBody.Size.LARGE}) {
            assertNull(AsteroidHollows.of(new AsteroidBody(Vec3.ZERO, 30, 30, 30, DustKinds.SILICATE, 7L, size), 1.0), size.name());
        }
        assertNotNull(AsteroidHollows.of(giant(7L, DustKinds.SILICATE), 1.0));
    }

    @Test
    void theShareOfHollowGiants() {
        int hollow = 0;
        for (long seed = 0; seed < 4000; seed++) {
            if (AsteroidHollows.of(giant(seed * 7919L, DustKinds.SILICATE), 0.25) != null) {
                hollow++;
            }
            assertNull(AsteroidHollows.of(giant(seed * 7919L, DustKinds.SILICATE), 0.0));
        }
        assertEquals(1000, hollow, 100, "a quarter of 4000 giants");
    }

    @Test
    void theSameSeedTheSameHollowAndAnIceGiantsIsACave() {
        AsteroidHollows.Hollow one = AsteroidHollows.of(giant(99L, DustKinds.ICE), 1.0);
        assertEquals(one, AsteroidHollows.of(giant(99L, DustKinds.ICE), 1.0));
        assertTrue(one.iceCave());
        assertFalse(AsteroidHollows.of(giant(99L, DustKinds.CARBON), 1.0).iceCave());
        assertTrue(one.crystalShare() < AsteroidHollows.of(giant(99L, DustKinds.CARBON), 1.0).crystalShare(), "a geode's walls are richer");
        assertEquals(1.0, Math.sqrt(one.dx() * one.dx() + one.dy() * one.dy() + one.dz() * one.dz()), 1e-9, "a unit direction");
    }

    @Test
    void theCavernAndTheCrackAreCarvedAndTheMiddleIsNot() {
        for (long seed = 1; seed < 50; seed++) {
            AsteroidBody body = giant(seed, DustKinds.METALLIC);
            AsteroidHollows.Hollow hollow = AsteroidHollows.of(body, 1.0);
            assertFalse(hollow.carves(body, body.center().x, body.center().y, body.center().z), "the middle, where a Dense Core sits");
            assertTrue(carves(body, hollow, at(body, hollow, AsteroidHollows.OFFSET, 0)), "the cavern's middle");
            assertTrue(carves(body, hollow, at(body, hollow, 0.66, 0)), "the crack under the surface");
            assertTrue(carves(body, hollow, at(body, hollow, 1.2, 2.5)), "the crack's mouth, 2.5 blocks off its line");
            assertFalse(carves(body, hollow, at(body, hollow, 0.66, 4.0)), "beside the crack, 4 blocks off its line");
            assertFalse(carves(body, hollow, at(body, hollow, -0.66, 0)), "the other side of the giant");
            // The cavern stays inside the smooth shape's inner limit, so only the crack opens it.
            assertTrue(AsteroidHollows.OFFSET + AsteroidHollows.CAVERN < 1.0 - 0.22 - 0.10, "the cavern is enclosed");
        }
    }

    /**
     * An ice cave's cache (cave-cache-place, row n1209c-cache-place): one cell, the same for the same seed, in the giant's rock and not
     * carved, with the cell in front of its open face carved; and the far wall the first cache stood in is still found the same way.
     */
    @Test
    void anIceCavesCacheLiesInItsWallFacingTheCavern() {
        for (long seed = 1; seed < 50; seed++) {
            AsteroidBody body = giant(seed * 31L, DustKinds.ICE);
            AsteroidHollows.Hollow hollow = AsteroidHollows.of(body, 1.0);
            for (AsteroidHollows.Cache cache : new AsteroidHollows.Cache[] {hollow.cacheAt(body), hollow.farWall(body)}) {
                assertNotNull(cache, "seed " + seed);
                net.minecraft.core.BlockPos at = cache.at();
                assertTrue(body.contains(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5), "in the giant");
                assertFalse(hollow.carves(body, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5), "set into rock, not open space");
                net.minecraft.core.BlockPos front = at.relative(cache.open());
                assertTrue(hollow.carves(body, front.getX() + 0.5, front.getY() + 0.5, front.getZ() + 0.5), "its face is open to the cavern");
            }
            assertEquals(hollow.cacheAt(body), hollow.cacheAt(body), "the same cell every time");
            assertTrue(towardCrack(body, hollow, hollow.farWall(body).at()) < AsteroidHollows.OFFSET, "the far wall is on the far side of the cavern's middle from the crack");
        }
    }

    /**
     * The cache's spot is drawn round the whole cave wall (row n1209c-cache-place, "At a random spot on the cave wall"), not always the far
     * wall: of 200 ice caves, between a quarter and three quarters have it on the crack's side of the cavern's middle, its face looks back
     * into the cavern (toward the cavern's middle more than away), and few are the far wall's cell.
     */
    @Test
    void anIceCavesCacheIsAtARandomSpotOnItsWall() {
        int nearSide = 0;
        int farWall = 0;
        for (long seed = 1; seed <= 200; seed++) {
            AsteroidBody body = giant(seed * 7919L, DustKinds.ICE);
            AsteroidHollows.Hollow hollow = AsteroidHollows.of(body, 1.0);
            AsteroidHollows.Cache cache = hollow.cacheAt(body);
            assertNotNull(cache, "seed " + seed);
            nearSide += towardCrack(body, hollow, cache.at()) >= AsteroidHollows.OFFSET ? 1 : 0;
            farWall += cache.equals(hollow.farWall(body)) ? 1 : 0;
            net.minecraft.world.phys.Vec3 back = hollow.cavern(body).subtract(cache.at().getCenter());
            assertTrue(back.x * cache.open().getStepX() + back.y * cache.open().getStepY() + back.z * cache.open().getStepZ() > 0,
                    "seed " + seed + ": the cache's face looks away from the cavern");
        }
        assertTrue(nearSide >= 50 && nearSide <= 150, nearSide + " of 200 caches on the crack's side of the cavern, not about half");
        assertTrue(farWall < 20, farWall + " of 200 caches in the far wall's cell");
    }

    private static double towardCrack(AsteroidBody body, AsteroidHollows.Hollow hollow, net.minecraft.core.BlockPos at) {
        return (at.getX() + 0.5 - body.center().x) / body.rx() * hollow.dx() + (at.getY() + 0.5 - body.center().y) / body.ry() * hollow.dy()
                + (at.getZ() + 0.5 - body.center().z) / body.rz() * hollow.dz();
    }

    @Test
    void theShareOfCavesWithACache() {
        int held = 0;
        for (long seed = 0; seed < 4000; seed++) {
            AsteroidBody body = giant(seed * 7919L, DustKinds.ICE);
            if (AsteroidHollows.holdsCache(body, 0.5)) {
                held++;
            }
            assertTrue(AsteroidHollows.holdsCache(body, 1.0), "every cave at a share of 1");
            assertFalse(AsteroidHollows.holdsCache(body, 0.0), "none at 0");
        }
        assertEquals(2000, held, 150, "half of 4000 caves at 0.5");
    }

    /** The block middle {@code share} of the way out along the hollow's direction (in the body's scaled space), {@code off} blocks to one side. */
    private static double[] at(AsteroidBody body, AsteroidHollows.Hollow hollow, double share, double off) {
        Vec3 along = new Vec3(hollow.dx() * body.rx(), hollow.dy() * body.ry(), hollow.dz() * body.rz());
        Vec3 side = along.cross(new Vec3(0, 1, 0)).lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : along.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 point = body.center().add(along.scale(share)).add(side.scale(off));
        return new double[] {point.x, point.y, point.z};
    }

    private static boolean carves(AsteroidBody body, AsteroidHollows.Hollow hollow, double[] at) {
        return hollow.carves(body, at[0], at[1], at[2]);
    }

    @Test
    void aWreckHidesInTheNearestCavernInsideItsBox() {
        AsteroidBody near = new AsteroidBody(new Vec3(500.0, 0.0, 500.0), 120.0, 110.0, 130.0, DustKinds.SILICATE, 11L, AsteroidBody.Size.GIANT);
        AsteroidBody far = new AsteroidBody(new Vec3(1500.0, 0.0, 1500.0), 120.0, 110.0, 130.0, DustKinds.ICE, 12L, AsteroidBody.Size.GIANT);
        AsteroidBody large = new AsteroidBody(new Vec3(300.0, 0.0, 300.0), 30.0, 30.0, 30.0, DustKinds.SILICATE, 13L, AsteroidBody.Size.LARGE);
        java.util.List<AsteroidBody> bodies = java.util.List.of(far, large, near);
        net.minecraft.core.BlockPos spot = new net.minecraft.core.BlockPos(400, 0, 400);
        net.minecraft.core.BlockPos hidden = AsteroidHollows.hideaway(bodies, 1.0, spot, 0, 1999, 0, 1999, -2000, 2000);
        AsteroidHollows.Hollow hollow = AsteroidHollows.of(near, 1.0);
        assertEquals(net.minecraft.core.BlockPos.containing(hollow.cavern(near)), hidden, "not the nearer giant's cavern");
        assertTrue(hollow.carves(near, hidden.getX() + 0.5, hidden.getY() + 0.5, hidden.getZ() + 0.5), "the hiding place is not carved out");
        // Out of the box, or not hollow, it stays where it is.
        assertNull(AsteroidHollows.hideaway(bodies, 1.0, spot, 0, 300, 0, 300, -2000, 2000), "hid outside its box");
        assertNull(AsteroidHollows.hideaway(bodies, 1.0, spot, 0, 300, 0, 1999, -2000, 2000), "hid east of its box");
        assertNull(AsteroidHollows.hideaway(bodies, 1.0, spot, 0, 1999, 0, 300, -2000, 2000), "hid south of its box");
        assertNull(AsteroidHollows.hideaway(bodies, 1.0, spot, 1600, 1999, 0, 1999, -2000, 2000), "hid west of its box");
        assertNull(AsteroidHollows.hideaway(bodies, 0.0, spot, 0, 1999, 0, 1999, -2000, 2000), "hid with no hollow giant");
        assertNull(AsteroidHollows.hideaway(java.util.List.of(large), 1.0, spot, 0, 1999, 0, 1999, -2000, 2000), "hid in a large body");
        assertNull(AsteroidHollows.hideaway(bodies, 1.0, spot, 0, 1999, 0, 1999, 1000, 2000), "hid below the floor");
    }
}
