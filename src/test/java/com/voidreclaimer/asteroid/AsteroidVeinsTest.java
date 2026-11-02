package com.voidreclaimer.asteroid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.asteroid.AsteroidVein;
import com.voidreclaimer.dust.DustKinds;
import java.util.List;
import java.util.Random;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class AsteroidVeinsTest {
    private static final ResourceLocation ORE = ResourceLocation.fromNamespaceAndPath("test", "ore");

    private static AsteroidBody body(double radius, ResourceLocation kind) {
        return new AsteroidBody(new Vec3(1000.0, 200.0, 1000.0), radius, radius, radius, kind, 42L, AsteroidBody.Size.LARGE);
    }

    private static AsteroidVein vein(List<ResourceLocation> kinds, double minRadius, double share, double depth) {
        return new AsteroidVein(ORE, kinds, minRadius, share, 5.0, depth);
    }

    /** How much of a ball of half-width {@code radius} is {@code vein}, and whether it reached past {@code out}. */
    private static double share(AsteroidBody body, AsteroidVein vein, double out) {
        Random random = new Random(7L);
        int hits = 0;
        int samples = 60_000;
        List<AsteroidVein> veins = List.of(vein);
        for (int i = 0; i < samples; i++) {
            Vec3 at = body.center().add(new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5).normalize().scale(body.radius() * out * Math.cbrt(random.nextDouble())));
            if (AsteroidVeins.at(body, veins, at.x, at.y, at.z) != null) {
                hits++;
            }
        }
        return hits / (double) samples;
    }

    @Test
    void aVeinOnlyRunsThroughItsOwnRockAndSize() {
        AsteroidVein large = vein(List.of(DustKinds.ICE), 18.0, 0.05, 0.0);
        assertEquals(List.of(large), AsteroidVeins.of(body(20.0, DustKinds.ICE), List.of(large)));
        assertTrue(AsteroidVeins.of(body(20.0, DustKinds.CARBON), List.of(large)).isEmpty(), "the wrong rock");
        assertTrue(AsteroidVeins.of(body(10.0, DustKinds.ICE), List.of(large)).isEmpty(), "too small a rock");
        AsteroidVein any = vein(List.of(), 0.0, 0.05, 0.0);
        assertFalse(AsteroidVeins.of(body(10.0, DustKinds.CARBON), List.of(any)).isEmpty(), "no kinds should mean every kind");
    }

    @Test
    void theSameBlockIsAlwaysTheSameVein() {
        AsteroidBody body = body(40.0, DustKinds.ICE);
        List<AsteroidVein> veins = List.of(vein(List.of(), 0.0, 0.3, 0.0));
        for (int i = 0; i < 200; i++) {
            double x = 980.0 + i * 0.2;
            assertEquals(AsteroidVeins.at(body, veins, x, 205.0, 1003.0), AsteroidVeins.at(body, veins, x, 205.0, 1003.0));
        }
    }

    @Test
    void aVeinFillsAboutItsShare() {
        for (double wanted : new double[] {0.02, 0.06, 0.2}) {
            double got = share(body(120.0, DustKinds.ICE), vein(List.of(), 0.0, wanted, 0.0), 1.0);
            assertTrue(got > wanted * 0.6 && got < wanted * 1.5, "asked for " + wanted + " and got " + got);
        }
    }

    @Test
    void aDeepVeinNeverComesNearTheSurface() {
        AsteroidBody body = body(120.0, DustKinds.ICE);
        AsteroidVein deep = vein(List.of(), 0.0, 0.5, 0.6);
        List<AsteroidVein> veins = List.of(deep);
        Random random = new Random(3L);
        int found = 0;
        for (int i = 0; i < 20_000; i++) {
            Vec3 way = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5).normalize();
            Vec3 outer = body.center().add(way.scale(120.0 * (0.41 + random.nextDouble() * 0.59)));
            assertNull(AsteroidVeins.at(body, veins, outer.x, outer.y, outer.z), "a deep vein showed at " + outer);
            Vec3 inner = body.center().add(way.scale(120.0 * random.nextDouble() * 0.39));
            if (AsteroidVeins.at(body, veins, inner.x, inner.y, inner.z) != null) {
                found++;
            }
        }
        assertTrue(found > 1000, "a deep vein should still be there, deep down: " + found);
    }

    /** The surface noise pushes rock out past the smooth shape, and a vein with no depth goes all the way out with it. */
    @Test
    void aSurfaceVeinReachesTheRockThatBulgesOut() {
        AsteroidBody body = body(120.0, DustKinds.ICE);
        List<AsteroidVein> veins = List.of(vein(List.of(), 0.0, 0.5, 0.0));
        Random random = new Random(5L);
        int bulge = 0;
        int found = 0;
        for (int i = 0; i < 40_000; i++) {
            Vec3 way = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5).normalize();
            Vec3 at = body.center().add(way.scale(120.0 * (1.0 + random.nextDouble() * 0.3)));
            if (body.contains(at.x, at.y, at.z)) {
                bulge++;
                if (AsteroidVeins.at(body, veins, at.x, at.y, at.z) != null) {
                    found++;
                }
            }
        }
        assertTrue(bulge > 1000, "no rock past the smooth shape to try: " + bulge);
        assertTrue(found > bulge / 4, "a surface vein stopped short: " + found + " of " + bulge);
    }

    @Test
    void theShareCurveRunsFromNothingToEverything() {
        assertEquals(1.0, AsteroidVeins.noiseAbove(0.0), 1e-9);
        assertEquals(0.0, AsteroidVeins.noiseAbove(0.5), 1e-9);
        assertEquals(-1.0, AsteroidVeins.noiseAbove(1.0), 1e-9);
        assertTrue(AsteroidVeins.noiseAbove(0.015) < AsteroidVeins.noiseAbove(0.01));
        assertNotNull(DustKinds.ICE);
    }
}
