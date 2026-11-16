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

    /** Richer veins far out: 1 near spawn, 2 at the doubling distance, on in a straight line to the most. */
    @Test
    void veinsGrowRicherFromTheirStartToTheirMost() {
        assertEquals(1.0, AsteroidVeins.richness(0.0, 2000.0, 12_000.0, 2.0), 1e-9, "at spawn");
        assertEquals(1.0, AsteroidVeins.richness(2000.0, 2000.0, 12_000.0, 2.0), 1e-9, "at the start");
        assertEquals(1.5, AsteroidVeins.richness(7000.0, 2000.0, 12_000.0, 2.0), 1e-9, "half way to double");
        assertEquals(2.0, AsteroidVeins.richness(12_000.0, 2000.0, 12_000.0, 2.0), 1e-9, "double");
        assertEquals(2.0, AsteroidVeins.richness(1_000_000.0, 2000.0, 12_000.0, 2.0), 1e-9, "no more than the most");
        assertEquals(3.0, AsteroidVeins.richness(22_000.0, 2000.0, 12_000.0, 4.0), 1e-9, "past double while the most allows");
        assertEquals(1.0, AsteroidVeins.richness(50_000.0, 2000.0, 2000.0, 2.0), 1e-9, "a doubling no further than the start turns it off");
        assertEquals(1.0, AsteroidVeins.richness(Double.NaN, 2000.0, 12_000.0, 2.0), 1e-9);
    }

    /** The config's defaults: as before within 2,000 blocks, twice at 12,000, three times at most (the owner's answer, n1116v-amount) from 22,000. */
    @Test
    void theDefaultsGrowToThreeTimesAtMost() {
        double from = com.voidreclaimer.Config.VEIN_RICHER_FROM.getDefault();
        double doubleAt = com.voidreclaimer.Config.VEIN_RICHER_DOUBLE_AT.getDefault();
        double most = com.voidreclaimer.Config.VEIN_RICHER_MOST.getDefault();
        assertEquals(1.0, AsteroidVeins.richness(2000.0, from, doubleAt, most), 1e-9, "as before at 2,000");
        assertEquals(2.0, AsteroidVeins.richness(12_000.0, from, doubleAt, most), 1e-9, "twice at 12,000");
        assertEquals(3.0, AsteroidVeins.richness(22_000.0, from, doubleAt, most), 1e-9, "three times at 22,000");
        assertEquals(3.0, AsteroidVeins.richness(1_000_000.0, from, doubleAt, most), 1e-9, "no more than three times");
    }

    /** A vein's own richer_far scales how much richer it grows, and no vein fills more than all the rock. */
    @Test
    void aVeinsRicherFarSaysHowMuchRicherItGrows() {
        AsteroidVein ore = vein(List.of(), 0.0, 0.05, 0.0);
        assertEquals(0.05, AsteroidVeins.share(ore, 1.0), 1e-9, "near spawn");
        assertEquals(0.10, AsteroidVeins.share(ore, 2.0), 1e-9, "twice as rich");
        AsteroidVein stone = new AsteroidVein(ORE, List.of(), 0.0, 0.05, 5.0, 0.0, 0.0);
        assertEquals(0.05, AsteroidVeins.share(stone, 2.0), 1e-9, "richer_far 0 fills the same everywhere");
        AsteroidVein fast = new AsteroidVein(ORE, List.of(), 0.0, 0.05, 5.0, 0.0, 2.0);
        assertEquals(0.15, AsteroidVeins.share(fast, 2.0), 1e-9, "richer_far 2 grows twice as fast");
        assertEquals(1.0, AsteroidVeins.share(vein(List.of(), 0.0, 0.6, 0.0), 2.0), 1e-9, "all the rock at most");
        assertEquals(0.05, AsteroidVeins.share(ore, 0.5), 1e-9, "never poorer than near spawn");
        assertEquals(1.0, ore.richerFar(), 1e-9, "the old six-part form follows the config");
    }

    /** In a body twice as rich, an ore vein fills about twice the rock, every block of it near spawn still ore, and a stone the same. */
    @Test
    void aRicherBodyHasMoreOreWhereThePoorerOneHadIt() {
        AsteroidBody body = body(40.0, DustKinds.METALLIC);
        AsteroidVein ore = vein(List.of(), 0.0, 0.05, 0.0);
        AsteroidVein stone = new AsteroidVein(ResourceLocation.fromNamespaceAndPath("test", "stone"), List.of(), 0.0, 0.05, 5.0, 0.0, 0.0);
        Random random = new Random(11L);
        int near = 0;
        int far = 0;
        int samples = 40_000;
        for (int i = 0; i < samples; i++) {
            Vec3 at = body.center().add(new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5).normalize().scale(40.0 * 0.9 * Math.cbrt(random.nextDouble())));
            boolean poor = AsteroidVeins.at(body, List.of(ore), 1.0, at.x, at.y, at.z) != null;
            boolean rich = AsteroidVeins.at(body, List.of(ore), 2.0, at.x, at.y, at.z) != null;
            assertTrue(!poor || rich, "ore near spawn was plain rock in the richer body at " + at);
            assertEquals(AsteroidVeins.at(body, List.of(stone), 1.0, at.x, at.y, at.z), AsteroidVeins.at(body, List.of(stone), 2.0, at.x, at.y, at.z),
                    "a stone moved at " + at);
            near += poor ? 1 : 0;
            far += rich ? 1 : 0;
        }
        double ratio = far / (double) near;
        assertTrue(near > samples / 50, "too little ore near spawn to measure: " + near);
        assertTrue(ratio > 1.6 && ratio < 2.4, "twice as rich gave " + ratio + " times the ore (" + near + " to " + far + ")");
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
