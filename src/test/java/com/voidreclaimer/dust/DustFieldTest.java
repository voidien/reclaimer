package com.voidreclaimer.dust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.dust.DustKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class DustFieldTest {
    private static final DustField FIELD = new DustField(1234L);

    @Test
    void generationIsDeterministicPerSeed() {
        DustField again = new DustField(1234L);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                assertEquals(FIELD.cloudInCell(x, 0, z), again.cloudInCell(x, 0, z));
            }
        }
        // A different seed gives a different layout.
        DustField other = new DustField(99L);
        boolean anyDifferent = false;
        for (int x = -3; x <= 3 && !anyDifferent; x++) {
            anyDifferent = !FIELD.cloudInCell(x, 0, 0).equals(other.cloudInCell(x, 0, 0));
        }
        assertTrue(anyDifferent);
    }

    /** A cell's cloud is worked out once and kept: what is kept is what working it out again gives, near and far, and after the keep fills. */
    @Test
    void aCellsCloudKeptIsTheCloudWorkedOutAgain() {
        DustField field = new DustField(777L);
        java.util.Random random = new java.util.Random(20261201L);
        int clouds = 0;
        for (int i = 0; i < DustField.CELLS_KEPT; i++) {
            int cx = random.nextInt(4_000) - 2_000;
            int cz = random.nextInt(4_000) - 2_000;
            // Cells one above another, so a key that lost a coordinate would hand one cell another's cloud.
            for (int cy = -2; cy <= 2; cy++) {
                Optional<DustCloud> made = field.cloudMadeIn(cx, cy, cz);
                assertEquals(made, field.cloudInCell(cx, cy, cz), "cell " + cx + " " + cy + " " + cz);
                assertEquals(made, field.cloudInCell(cx, cy, cz), "cell " + cx + " " + cy + " " + cz + ", asked again");
                clouds += made.isPresent() ? 1 : 0;
            }
        }
        assertTrue(clouds > 1_000, "too few clouds to tell: " + clouds);
        for (int far : new int[] {0x10_0000, -0x10_0001, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            assertEquals(field.cloudMadeIn(far, 1, -far), field.cloudInCell(far, 1, -far));
            assertEquals(field.cloudMadeIn(3, far, 5), field.cloudInCell(3, far, 5));
        }
    }

    @Test
    void cloudsAreLargeRareAndInsideTheirCell() {
        int cells = 0;
        int clouds = 0;
        for (int x = -10; x < 10; x++) {
            for (int y = -2; y < 2; y++) {
                for (int z = -10; z < 10; z++) {
                    cells++;
                    Optional<DustCloud> cloud = FIELD.cloudInCell(x, y, z);
                    if (cloud.isPresent()) {
                        clouds++;
                        DustCloud c = cloud.get();
                        assertTrue(c.radius() >= DustField.MIN_RADIUS && c.radius() <= DustField.MAX_RADIUS);
                        assertEquals(x, Math.floorDiv((int) Math.floor(c.center().x), DustField.CELL));
                        assertEquals(z, Math.floorDiv((int) Math.floor(c.center().z), DustField.CELL));
                    }
                }
            }
        }
        double rate = clouds / (double) cells;
        assertTrue(Math.abs(rate - DustField.CLOUD_CHANCE) < 0.05, "cloud rate " + rate);
    }

    @Test
    void densityIsZeroOutsideAndHighestTowardTheCore() {
        DustCloud cloud = anyCloud();
        Vec3 c = cloud.center();
        assertEquals(0.0, FIELD.density(cloud, c.add(cloud.radius() + 1, 0, 0)));
        assertEquals(0.0, FIELD.density(cloud, c.add(0, 0, cloud.radius())));
        double core = FIELD.density(cloud, c);
        double mid = FIELD.density(cloud, c.add(cloud.radius() * 0.5, 0, 0));
        double rim = FIELD.density(cloud, c.add(cloud.radius() * 0.95, 0, 0));
        assertTrue(core > 0.15, "core density " + core);
        assertTrue(core > rim, "core " + core + " should exceed rim " + rim);
        assertTrue(mid > rim, "mid " + mid + " should exceed rim " + rim);
        assertTrue(core <= 1.0);
    }

    @Test
    void sampleFindsTheCloudAndNothingFarAway() {
        DustCloud cloud = anyCloud();
        DustField.Sample inside = FIELD.sample(cloud.center());
        assertTrue(inside.inCloud());
        assertEquals(cloud, inside.cloud());
        assertFalse(FIELD.sample(farFromClouds()).inCloud());
    }

    @Test
    void nearestFindsTheClosestSurfaceAndCanSkipTheContainingCloud() {
        DustCloud cloud = anyCloud();
        Vec3 outside = cloud.center().add(cloud.radius() + 50, 0, 0);
        Optional<DustCloud> nearest = FIELD.nearest(outside, 60, false);
        assertTrue(nearest.isPresent());
        assertTrue(nearest.get().surfaceDistance(outside) <= 60);
        assertTrue(FIELD.nearest(outside, 10, false).map(c -> c.surfaceDistance(outside) <= 10).orElse(true));

        Optional<DustCloud> fromInside = FIELD.nearest(cloud.center(), 5000, true);
        fromInside.ifPresent(other -> assertNotEquals(cloud, other));
    }

    @Test
    void echoPointsRoughlyAtTheCloudAndWeakensWithDistance() {
        DustCloud cloud = anyCloud();
        RandomSource random = RandomSource.create(7);
        Vec3 near = cloud.center().add(cloud.radius() + 100, 0, 0);
        Vec3 far = cloud.center().add(cloud.radius() + 1800, 0, 0);
        for (int i = 0; i < 50; i++) {
            SensorPulse.Echo echo = SensorPulse.computeEcho(FIELD, near, 2048, random);
            if (echo.strength() == SensorPulse.Strength.NONE) {
                continue;
            }
            Vec3 exact = FIELD.nearest(near, 2048, true).orElseThrow().center().subtract(near).normalize();
            double angle = Math.toDegrees(Math.acos(Math.min(1.0, echo.direction().dot(exact))));
            assertTrue(angle <= 30.0 + 1e-6, "echo error " + angle);
            assertEquals(1.0, echo.direction().length(), 1e-6);
        }
        assertEquals(SensorPulse.Strength.STRONG, SensorPulse.Strength.forDistance(100, 2048));
        assertEquals(SensorPulse.Strength.MODERATE, SensorPulse.Strength.forDistance(1000, 2048));
        assertEquals(SensorPulse.Strength.FAINT, SensorPulse.Strength.forDistance(1800, 2048));
        assertTrue(SensorPulse.delayFor(1800) > SensorPulse.delayFor(100));
        assertTrue(SensorPulse.computeEcho(FIELD, far, 2048, random).delayTicks() >= SensorPulse.delayFor(0));
    }

    @Test
    void scarcestIsEveryKindTheReserveHoldsLeastOfAmongTheKindsInClouds() {
        List<DustKinds.Entry> kinds = DustKinds.builtinEntries();
        assertEquals(Set.of(DustKinds.ICE), SensorPulse.scarcest(DustData.of(15f, 200f, 0f, 30.8f), kinds));
        assertEquals(Set.of(DustKinds.METALLIC), SensorPulse.scarcest(DustData.of(15f, 200f, 22.5f, 30.8f), kinds));
        // A tie is every kind of it: a new body holds none of two kinds, a full reserve is even.
        assertEquals(Set.of(DustKinds.ICE, DustKinds.CARBON), SensorPulse.scarcest(DustData.of(15f, 30f, 0f, 0f), kinds));
        assertEquals(Set.of(DustKinds.METALLIC, DustKinds.SILICATE, DustKinds.ICE, DustKinds.CARBON),
                SensorPulse.scarcest(DustData.of(200f, 200f, 200f, 200f), kinds));
        // A kind no cloud is made of is never looked for, however little of it there is.
        List<DustKinds.Entry> withARareKind = new ArrayList<>(kinds);
        ResourceLocation rare = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "rare");
        withARareKind.add(new DustKinds.Entry(rare, new DustKind(0xFFFFFF, 0.0, 9, rare)));
        assertEquals(Set.of(DustKinds.ICE), SensorPulse.scarcest(DustData.of(15f, 200f, 5f, 30.8f), withARareKind));
        assertEquals(Set.of(), SensorPulse.scarcest(DustData.EMPTY, List.of(withARareKind.get(withARareKind.size() - 1))));
    }

    @Test
    void theEchoIsOfTheNearestCloudOfAWantedKindAndElseOfTheNearestCloud() {
        TwoKinds spot = twoKinds();
        Vec3 toNearest = spot.nearest().center().subtract(spot.from()).normalize();
        Vec3 toOther = spot.other().center().subtract(spot.from()).normalize();
        ResourceLocation none = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "none");
        RandomSource random = RandomSource.create(11);
        for (int i = 0; i < 50; i++) {
            SensorPulse.Echo wanted = SensorPulse.computeEcho(FIELD, spot.from(), 2048, random, Set.of(spot.other().kind()));
            assertTrue(degrees(wanted.direction(), toOther) <= 30.0 + 1e-6, "the echo left the wanted kind's cloud");
            // The echo carries the kind of the cloud it came from, whichever rule chose the cloud.
            assertEquals(Optional.of(spot.other().kind()), wanted.kind());
            assertEquals(Optional.of(spot.nearest().kind()), SensorPulse.computeEcho(FIELD, spot.from(), 2048, random, Set.of(none)).kind());
            assertEquals(Optional.of(spot.nearest().kind()), SensorPulse.computeEcho(FIELD, spot.from(), 2048, random).kind());
            // No cloud of the kind within the range: the nearest cloud, as with no kind asked for.
            assertTrue(degrees(SensorPulse.computeEcho(FIELD, spot.from(), 2048, random, Set.of(none)).direction(), toNearest) <= 30.0 + 1e-6);
            assertTrue(degrees(SensorPulse.computeEcho(FIELD, spot.from(), 2048, random, Set.of()).direction(), toNearest) <= 30.0 + 1e-6);
            assertTrue(degrees(SensorPulse.computeEcho(FIELD, spot.from(), 2048, random).direction(), toNearest) <= 30.0 + 1e-6);
        }
        // Nothing in reach: no cloud, so no kind.
        SensorPulse.Echo silent = SensorPulse.computeEcho(FIELD, spot.from(), 1.0, random, Set.of(spot.other().kind()));
        assertEquals(SensorPulse.Strength.NONE, silent.strength());
        assertEquals(Optional.empty(), silent.kind());
        // Every kind wanted is the old rule again.
        assertTrue(degrees(SensorPulse.computeEcho(FIELD, spot.from(), 2048, random,
                Set.of(spot.nearest().kind(), spot.other().kind())).direction(), toNearest) <= 30.0 + 1e-6);
    }

    /** A place outside every cloud, its nearest cloud, and the nearest cloud of another kind, which lies well off to one side. */
    private record TwoKinds(Vec3 from, DustCloud nearest, DustCloud other) {}

    private static TwoKinds twoKinds() {
        for (int x = -4; x <= 4; x++) {
            for (int y = -4; y <= 4; y++) {
                for (int z = -4; z <= 4; z++) {
                    Optional<DustCloud> cloud = FIELD.cloudInCell(x, y, z);
                    if (cloud.isEmpty()) {
                        continue;
                    }
                    Vec3 from = cloud.get().center().add(cloud.get().radius() + 60, 0, 0);
                    Optional<DustCloud> nearest = FIELD.nearest(from, 2048, true);
                    if (nearest.isEmpty() || FIELD.sample(from).inCloud()) {
                        continue;
                    }
                    Optional<DustCloud> other = FIELD.nearest(from, 2048, true, c -> !c.kind().equals(nearest.get().kind()));
                    if (other.isPresent() && degrees(nearest.get().center().subtract(from).normalize(),
                            other.get().center().subtract(from).normalize()) > 70.0) {
                        return new TwoKinds(from, nearest.get(), other.get());
                    }
                }
            }
        }
        throw new IllegalStateException("no place with two kinds of cloud in reach");
    }

    private static double degrees(Vec3 a, Vec3 b) {
        return Math.toDegrees(Math.acos(Mth.clamp(a.dot(b), -1.0, 1.0)));
    }

    @Test
    void blurNeverExceedsTheMaximumError() {
        RandomSource random = RandomSource.create(3);
        Vec3 dir = new Vec3(0.3, -0.5, 0.8).normalize();
        double max = Math.toRadians(20);
        for (int i = 0; i < 500; i++) {
            Vec3 blurred = SensorPulse.blur(dir, max, random);
            assertTrue(Math.acos(Math.min(1.0, blurred.dot(dir))) <= max + 1e-5);
        }
    }

    @Test
    void dustGainScalesWithDensityAndSpeed() {
        float still = DustTicker.gainPerTick(1.0, 0.0, 0.1, 0.1);
        float flying = DustTicker.gainPerTick(1.0, 0.5, 0.1, 0.1);
        float edge = DustTicker.gainPerTick(0.2, 0.5, 0.1, 0.1);
        assertEquals(0.005f, still, 1e-6f);
        assertEquals(0.055f, flying, 1e-6f);
        assertEquals(0.011f, edge, 1e-6f);
        assertEquals(0f, DustTicker.gainPerTick(0.0, 0.5, 0.1, 0.1));
    }

    @Test
    void dustDataRespectsCapacityPerKind() {
        DustData data = DustData.EMPTY.add(DustKinds.ICE, 150f, 200f).add(DustKinds.ICE, 100f, 200f);
        assertEquals(200f, data.get(DustKinds.ICE));
        assertEquals(0f, data.get(DustKinds.METALLIC));
        assertEquals(5f, data.add(DustKinds.CARBON, 5f, 200f).get(DustKinds.CARBON));
        assertEquals(1, data.kindsHeld());
    }

    @Test
    void gainingDustNeverLowersAReserveAboveCapacity() {
        DustData over = DustData.EMPTY.with(DustKinds.ICE, 300f);
        assertEquals(300f, over.add(DustKinds.ICE, 5f, 200f).get(DustKinds.ICE), "a storage module came off: keep what is held");
        assertEquals(295f, over.add(DustKinds.ICE, -5f, 200f).get(DustKinds.ICE), "taking dust away still works");
        assertEquals(190f, DustData.EMPTY.with(DustKinds.ICE, 195f).add(DustKinds.ICE, -5f, 200f).get(DustKinds.ICE));
        assertEquals(200f, DustData.EMPTY.with(DustKinds.ICE, 200f).add(DustKinds.ICE, 5f, 200f).get(DustKinds.ICE), "exactly full stays full");
    }

    @Test
    void builtinKindsKeepThePhase3CloudRanges() {
        // Cumulative weights 0.30 / 0.65 / 0.85 / 1.0 in metallic, silicate, ice, carbon order: existing worlds keep their clouds.
        List<DustKinds.Entry> kinds = DustKinds.builtinEntries();
        assertEquals(DustKinds.METALLIC, DustKinds.pick(kinds, 0.0));
        assertEquals(DustKinds.METALLIC, DustKinds.pick(kinds, 0.29));
        assertEquals(DustKinds.SILICATE, DustKinds.pick(kinds, 0.31));
        assertEquals(DustKinds.ICE, DustKinds.pick(kinds, 0.66));
        assertEquals(DustKinds.CARBON, DustKinds.pick(kinds, 0.999));
    }

    @Test
    void theCostTooltipSaysAboutOneCloudInHowManyHoldsAKind() {
        List<DustKinds.Entry> kinds = DustKinds.builtinEntries();
        assertEquals(3, DustKinds.oneCloudIn(kinds, DustKinds.METALLIC), "0.30");
        assertEquals(3, DustKinds.oneCloudIn(kinds, DustKinds.SILICATE), "0.35");
        assertEquals(5, DustKinds.oneCloudIn(kinds, DustKinds.ICE), "0.20");
        assertEquals(7, DustKinds.oneCloudIn(kinds, DustKinds.CARBON), "0.15");
        ResourceLocation none = ResourceLocation.fromNamespaceAndPath("addon", "none");
        ResourceLocation most = ResourceLocation.fromNamespaceAndPath("addon", "most");
        List<DustKinds.Entry> added = List.of(new DustKinds.Entry(most, new DustKind(0, 9.0, 5)), new DustKinds.Entry(none, new DustKind(0, 0.0, 6)),
                new DustKinds.Entry(DustKinds.ICE, new DustKind(0, 1.0, 2)));
        assertEquals(0, DustKinds.oneCloudIn(added, none), "in no cloud");
        assertEquals(1, DustKinds.oneCloudIn(added, most), "nine clouds in ten");
        assertEquals(10, DustKinds.oneCloudIn(added, DustKinds.ICE));
        assertEquals(0, DustKinds.oneCloudIn(added, DustKinds.CARBON), "not registered");
    }

    @Test
    void addedKindsJoinTheWeightsAndZeroWeightKindsStayOut() {
        ResourceLocation plasma = ResourceLocation.fromNamespaceAndPath("addon", "plasma");
        List<DustKinds.Entry> kinds = new ArrayList<>(DustKinds.builtinEntries());
        kinds.add(new DustKinds.Entry(plasma, new DustKind(0xFF00FF, 1.0, DustKind.DEFAULT_ORDER)));
        kinds.add(new DustKinds.Entry(ResourceLocation.fromNamespaceAndPath("addon", "rare"), new DustKind(0xFFFFFF, 0.0, DustKind.DEFAULT_ORDER)));
        kinds.sort(DustKinds.ORDER);
        assertEquals(plasma, DustKinds.pick(kinds, 0.99));
        assertEquals(DustKinds.METALLIC, DustKinds.pick(kinds, 0.0));
        assertNull(DustKinds.pick(List.of(new DustKinds.Entry(plasma, new DustKind(0, 0.0, DustKind.DEFAULT_ORDER))), 0.5));
    }

    @Test
    void oldSavesWithBareKindNamesStillLoad() {
        JsonObject old = new JsonObject();
        old.addProperty("metallic", 12.5f);
        old.addProperty("silicate", 0f);
        old.addProperty("ice", 3f);
        old.addProperty("carbon", 0f);
        DustData data = DustData.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
        assertEquals(12.5f, data.get(DustKinds.METALLIC));
        assertEquals(3f, data.get(DustKinds.ICE));
        assertEquals(2, data.kindsHeld(), "empty kinds are not stored");
        DustData roundTrip = DustData.CODEC.parse(JsonOps.INSTANCE, DustData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow()).getOrThrow();
        assertEquals(data, roundTrip);
    }

    @Test
    void unknownKindsAreKeptNotDropped() {
        JsonObject json = new JsonObject();
        json.addProperty("addon:plasma", 7f);
        DustData data = DustData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(7f, data.get(ResourceLocation.fromNamespaceAndPath("addon", "plasma")));
    }

    @Test
    void starterNebulaHasEveryKindNearSpawn() {
        Vec3 spawn = new Vec3(0.5, 64, 0.5);
        Vec3 center = StarterNebula.center(1234L, spawn);
        assertEquals(StarterNebula.DISTANCE, center.distanceTo(spawn), 1.0E-6);
        assertEquals(center, StarterNebula.center(1234L, spawn), "same seed, same place");
        assertNotEquals(center, StarterNebula.center(99L, spawn), "direction depends on the seed");

        DustField withNebula = new DustField(1234L, center, DustKinds.builtinEntries());
        // Every kind found in clouds; Comet Dust (weight 0) only ever comes from a comet's tail.
        for (ResourceLocation kind : DustKinds.BUILTIN.entrySet().stream().filter(e -> e.getValue().cloudWeight() > 0).map(java.util.Map.Entry::getKey).toList()) {
            DustCloud pocket = StarterNebula.pockets(center).stream().filter(c -> c.kind().equals(kind)).findFirst().orElseThrow();
            DustField.Sample sample = withNebula.sample(pocket.center());
            assertTrue(sample.inCloud() && sample.density() > 0.3, kind + " pocket too thin: " + sample.density());
            // Reachable: every pocket's edge is well within the sensor hum range of spawn.
            assertTrue(pocket.surfaceDistance(spawn) < 400, kind + " pocket too far: " + pocket.surfaceDistance(spawn));
        }
        assertTrue(withNebula.nearest(spawn, 512, false).isPresent());
        // Without the rule the same seed has no nebula there.
        assertFalse(FIELD.cloudsAround(center, 0).stream().anyMatch(c -> c.radius() == StarterNebula.POCKET_RADIUS));
    }

    static DustCloud anyCloud() {
        for (int x = 0; x < 50; x++) {
            Optional<DustCloud> cloud = FIELD.cloudInCell(x, 0, 0);
            if (cloud.isPresent()) {
                return cloud.get();
            }
        }
        throw new AssertionError("no cloud in 50 cells");
    }

    static Vec3 farFromClouds() {
        for (int x = 0; x < 200; x++) {
            Vec3 pos = new Vec3(x * 97.0, 0, x * 31.0);
            List<DustCloud> around = FIELD.cloudsAround(pos, 0);
            if (around.stream().noneMatch(c -> c.contains(pos))) {
                return pos;
            }
        }
        throw new AssertionError("no empty point found");
    }
}
