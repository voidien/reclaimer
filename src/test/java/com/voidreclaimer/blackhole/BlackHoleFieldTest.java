package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Where black holes lie: from the seed alone, one a region well inside it, none near spawn, kinds by weight ({@link BlackHoleField}). */
class BlackHoleFieldTest {
    private static final ResourceLocation SMALL = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "small");
    private static final ResourceLocation MEDIUM = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "medium");
    private static final ResourceLocation LARGE = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "large");
    private static final ResourceLocation NEVER = ResourceLocation.fromNamespaceAndPath("a_pack", "never");
    private static final List<BlackHoleField.Weighted> KINDS = List.of(new BlackHoleField.Weighted(SMALL, 70),
            new BlackHoleField.Weighted(MEDIUM, 25), new BlackHoleField.Weighted(LARGE, 5), new BlackHoleField.Weighted(NEVER, 0));
    private static final Vec3 SPAWN = new Vec3(0.5, 0, 0.5);

    private static BlackHoleField field(long seed, List<BlackHoleField.Weighted> kinds) {
        return new BlackHoleField(seed, SPAWN, 5_000, 20_000, 2_000, 200, kinds);
    }

    @Test
    void theSameSeedPutsThemInTheSamePlacesWhateverOrderTheKindsCameIn() {
        BlackHoleField one = field(42L, KINDS);
        BlackHoleField two = field(42L, List.of(KINDS.get(3), KINDS.get(2), KINDS.get(0), KINDS.get(1)));
        BlackHoleField other = field(43L, KINDS);
        int differ = 0;
        for (int rx = -5; rx <= 5; rx++) {
            for (int rz = -5; rz <= 5; rz++) {
                assertEquals(one.in(rx, rz), two.in(rx, rz));
                differ += java.util.Objects.equals(one.in(rx, rz), other.in(rx, rz)) ? 0 : 1;
            }
        }
        assertTrue(differ > 100, "another seed moved only " + differ + " of 121");
    }

    @Test
    void eachLiesWellInsideItsRegionAndNoneNearSpawn() {
        BlackHoleField field = field(7L, KINDS);
        for (int rx = -20; rx <= 20; rx++) {
            for (int rz = -20; rz <= 20; rz++) {
                BlackHoleField.Spot spot = field.in(rx, rz);
                if (spot == null) {
                    continue;
                }
                double inX = spot.centre().x - rx * 20_000.0;
                double inZ = spot.centre().z - rz * 20_000.0;
                assertTrue(inX >= 2_000 && inX <= 18_000 && inZ >= 2_000 && inZ <= 18_000, spot + " is near its region's edge");
                assertTrue(Math.abs(spot.centre().y - SPAWN.y) <= 201, spot + " is too high or low");
                assertTrue(Math.hypot(spot.centre().x - SPAWN.x, spot.centre().z - SPAWN.z) >= 5_000, spot + " is near spawn");
                assertEquals(rx, field.regionOf(spot.centre().x));
                assertEquals(rz, field.regionOf(spot.centre().z));
            }
        }
        // Spawn's own region keeps its hole only when it lies far enough off: a field with a clearance past the region has none there.
        assertNull(new BlackHoleField(7L, SPAWN, 40_000, 20_000, 2_000, 200, KINDS).in(0, 0));
    }

    @Test
    void kindsComeByWeightAndAWeightOfNothingIsNeverPlaced() {
        BlackHoleField field = field(99L, KINDS);
        Map<ResourceLocation, Integer> counts = new HashMap<>();
        for (int rx = -40; rx < 40; rx++) {
            for (int rz = -40; rz < 40; rz++) {
                BlackHoleField.Spot spot = field.in(rx, rz);
                if (spot != null) {
                    counts.merge(spot.kind(), 1, Integer::sum);
                }
            }
        }
        int all = counts.values().stream().mapToInt(Integer::intValue).sum();
        assertNull(counts.get(NEVER));
        double small = counts.getOrDefault(SMALL, 0) / (double) all;
        double large = counts.getOrDefault(LARGE, 0) / (double) all;
        assertTrue(small > 0.65 && small < 0.75, "small came " + small);
        assertTrue(large > 0.03 && large < 0.07, "large came " + large);
        assertNull(field(99L, List.of(new BlackHoleField.Weighted(NEVER, 0))).in(3, 3), "a field with nothing to place placed something");
    }

    @Test
    void theNearestIsTheNearestOfAll() {
        BlackHoleField field = field(5L, KINDS);
        // A grid across many regions, so points near a region's edge or corner, where the nearest lies in the next ring, are among them.
        for (double x = -61_000; x <= 61_000; x += 3_917) {
            for (double z = -61_000; z <= 61_000; z += 4_211) {
                BlackHoleField.Spot nearest = field.nearest(x, z, 6);
                assertNotNull(nearest);
                BlackHoleField.Spot best = field.near(x, z, 120_000).get(0);
                assertEquals(best, nearest, "from " + x + ", " + z);
            }
        }
    }

    @Test
    void aCacheOfTheRegionsFindsTheSameNearestAskingEachRegionOnce() {
        BlackHoleField field = field(5L, KINDS);
        Map<Long, BlackHoleField.Spot> cache = new HashMap<>();
        Map<Long, Integer> asked = new HashMap<>();
        BlackHoleField.Regions cached = (rx, rz) -> {
            long key = BlackHoleField.key(rx, rz);
            asked.merge(key, 1, Integer::sum);
            return cache.computeIfAbsent(key, k -> field.in(rx, rz));
        };
        for (double x = -41_000; x <= 41_000; x += 2_917) {
            for (double z = -41_000; z <= 41_000; z += 3_211) {
                asked.clear();
                assertEquals(field.nearest(x, z, 1), field.nearest(x, z, 1, cached), "from " + x + ", " + z);
                assertTrue(asked.size() <= 9 && asked.values().stream().allMatch(times -> times == 1), "from " + x + ", " + z + ": " + asked);
            }
        }
    }

    /** The pull's lookup ({@code BlackHolePull}): the nine round a region, kept for a tick, find what the ring search finds, anywhere. */
    @Test
    void theNineRoundARegionFindTheSameNearestAsTheRingSearch() {
        java.util.Random random = new java.util.Random(20261201L);
        for (long seed = 1; seed <= 12; seed++) {
            // A wide clearance too, so some regions hold none and the nearest can lie in the ring.
            for (BlackHoleField field : List.of(field(seed, KINDS), new BlackHoleField(seed, SPAWN, 45_000, 20_000, 2_000, 200, KINDS))) {
                for (int i = 0; i < 600; i++) {
                    double x = (random.nextDouble() - 0.5) * 200_000;
                    double z = (random.nextDouble() - 0.5) * 200_000;
                    if (i % 4 == 1) {
                        // On a region's edge or corner.
                        x = Math.round(x / 20_000) * 20_000.0;
                    }
                    if (i % 4 == 2) {
                        z = Math.round(z / 20_000) * 20_000.0;
                    }
                    assertSameNearest(field, field::in, x, z);
                }
            }
        }
    }

    /** Two the same distance off, or nearly: the first the ring search meets wins, as there; none at all is none. */
    @Test
    void aTieGoesToTheOneTheRingSearchMeetsFirst() {
        BlackHoleField field = field(5L, KINDS);
        // In the ring round region (0, 0), which holds none: the region west comes before the region east.
        BlackHoleField.Spot west = new BlackHoleField.Spot(-1, 0, new Vec3(-4_000.5, 0, 9_000.0), SMALL);
        BlackHoleField.Spot east = new BlackHoleField.Spot(1, 0, new Vec3(24_000.5, 0, 9_000.0), MEDIUM);
        BlackHoleField.Spot nearer = new BlackHoleField.Spot(1, 0, new Vec3(24_000.5 - 1.0E-9, 0, 9_000.0), MEDIUM);
        assertSameNearest(field, (rx, rz) -> rx == -1 && rz == 0 ? west : rx == 1 && rz == 0 ? east : null, 10_000.0, 9_000.0);
        assertEquals(west, pick(field, (rx, rz) -> rx == -1 && rz == 0 ? west : rx == 1 && rz == 0 ? east : null, 10_000.0, 9_000.0));
        assertSameNearest(field, (rx, rz) -> rx == -1 && rz == 0 ? west : rx == 1 && rz == 0 ? nearer : null, 10_000.0, 9_000.0);
        assertSameNearest(field, (rx, rz) -> null, 10_000.0, 9_000.0);
        assertNull(pick(field, (rx, rz) -> null, 10_000.0, 9_000.0));
    }

    private static void assertSameNearest(BlackHoleField field, BlackHoleField.Regions regions, double x, double z) {
        assertEquals(field.nearest(x, z, 1, regions), pick(field, regions, x, z), "from " + x + ", " + z);
    }

    private static BlackHoleField.Spot pick(BlackHoleField field, BlackHoleField.Regions regions, double x, double z) {
        BlackHoleField.Spot[] around = field.around(field.regionOf(x), field.regionOf(z), regions);
        int best = BlackHoleField.nearestOf(around, x, z);
        return best < 0 ? null : around[best];
    }

    @Test
    void aLineLooksAtEveryBlackHoleItPassesNearAndNoOtherTwice() {
        BlackHoleField field = field(42L, KINDS);
        for (int rx = -6; rx <= 6; rx++) {
            for (int rz = -6; rz <= 6; rz++) {
                BlackHoleField.Spot spot = field.in(rx, rz);
                if (spot == null) {
                    continue;
                }
                // A long shot from far west of each one to far east of it, slanting, a region off its middle at most.
                Vec3 from = spot.centre().add(-90_000, 50, -30_000);
                Vec3 to = spot.centre().add(90_000, -50, 30_000);
                List<BlackHoleField.Spot> along = field.along(from, to);
                assertTrue(along.contains(spot), "a line straight through " + spot + " looks at it");
                assertEquals(along.size(), new java.util.HashSet<>(along).size(), "each once");
                assertTrue(along.size() < 13 * 13, "a strip, not the whole square: " + along.size());
                // A short line wholly in the region north of it, along their shared side: it still looks at the one next door.
                double side = (double) rz * 20_000 - 1;
                assertTrue(field.along(new Vec3(spot.centre().x - 100, 0, side), new Vec3(spot.centre().x + 100, 0, side)).contains(spot),
                        "a line in the next region looks at " + spot);
            }
        }
        Vec3 middle = new Vec3(70_000, 0, 50_000);
        assertTrue(field.along(middle.add(-100, 0, 0), middle.add(100, 0, 0)).size() <= 9, "a short line looks no further than the regions round it");
    }
}
