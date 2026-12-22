package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.api.body.SizeClass;
import com.voidreclaimer.api.body.Socket;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class BodyStatsTest {
    private static final SizeClass DRONE = BuiltinBodies.SIZE_CLASSES.get(BuiltinBodies.DRONE_SIZE);
    /** The starter Drone's sections, as in ModItems: 0.5 mass in all, like the Phase 5a frame. */
    private static final List<SectionStats> DRONE_SECTIONS = List.of(
            section(0.2f, 1.6f, 12f, 1f, 1, Map.of(ModuleKind.CORE, 1, ModuleKind.STORAGE, 1)),
            section(0.05f, 0f, 0f, 0f, 0, Map.of(ModuleKind.SENSOR, 1)),
            section(0.05f, 0f, 0f, 0f, 0, Map.of(ModuleKind.THRUSTER, 1)),
            section(0.05f, 0f, 0f, 0f, 0, Map.of(ModuleKind.THRUSTER, 1)),
            section(0.05f, 0f, 0f, 0f, 0, Map.of(ModuleKind.THRUSTER, 1)),
            section(0.05f, 0f, 0f, 0f, 0, Map.of(ModuleKind.THRUSTER, 1)),
            section(0.05f, 0f, 0f, 0f, 0, Map.of(ModuleKind.TOOL, 2)));
    private static final ModuleStats CORE_MK1 = ModuleStats.core(1, 0.2f, new ModuleStats.Core(100f, 1.0f));
    private static final ModuleStats THRUSTER_MK1 = ModuleStats.thruster(1, 0.3f, Optional.empty(), new ModuleStats.Thruster(0.03f, 0.04f, 10f));
    private static final ModuleStats STORAGE_MK1 = ModuleStats.storage(1, 0.2f, new ModuleStats.Storage(1, 100f));

    private static SectionStats section(float mass, float budget, float health, float intake, int rows, Map<ModuleKind, Integer> mounts) {
        return new SectionStats(ResourceLocation.fromNamespaceAndPath("test", "part"), 1, mass, budget, health, 0f, intake, rows,
                0f, 0f, 0f, mounts, Optional.empty());
    }

    private static BodyStats drone(List<ModuleStats> modules) {
        return BodyStatsMath.compute(BuiltinBodies.DRONE_SIZE, DRONE, DRONE_SECTIONS, modules);
    }

    @Test
    void platingAddsHealthAndMassAndFadesWithItsSection() {
        ModuleStats plating = ModuleStats.utility(1, 0.5f, new ModuleStats.Plating(4f));
        BodyStats plated = drone(List.of(CORE_MK1, THRUSTER_MK1, plating));
        assertEquals(16f, plated.maxHealth());
        assertEquals(1.5, plated.mass(), 1e-6);

        List<BodyStatsMath.Installed<SectionStats>> sections = DRONE_SECTIONS.stream().map(section -> new BodyStatsMath.Installed<>(section, 1f)).toList();
        BodyStats worn = BodyStatsMath.computeWorn(BuiltinBodies.DRONE_SIZE, DRONE, sections, List.of(new BodyStatsMath.Installed<>(plating, 0.5f)));
        assertEquals(14f, worn.maxHealth());
        assertEquals(1.0, worn.mass(), 1e-6, "only the plating's mass: no core or thruster here");
    }

    /** A body with two cores (the owner's answer, 2026-11-12): stores and sunlight add up, and the weakest core sets the tier. */
    @Test
    void twoCoresAddUpAndTheWeakestSetsTheTier() {
        ModuleStats mk4 = ModuleStats.core(4, 1f, new ModuleStats.Core(1000f, 2f));
        BodyStats both = drone(List.of(mk4, CORE_MK1, THRUSTER_MK1));
        assertEquals(1100f, both.energyCapacity(), 1e-3);
        assertEquals(3f, both.solarRate(), 1e-6);
        assertEquals(1, both.coreTier(), "the weaker core");
        assertEquals(1, drone(List.of(CORE_MK1, mk4, THRUSTER_MK1)).coreTier(), "the weaker core, met first");
        assertEquals(4, drone(List.of(mk4, THRUSTER_MK1)).coreTier());
        assertEquals(4, drone(List.of(mk4, mk4, THRUSTER_MK1)).coreTier());
        assertEquals(2000f, drone(List.of(mk4, mk4, THRUSTER_MK1)).energyCapacity(), 1e-3);

        BodyStats none = drone(List.of(THRUSTER_MK1));
        assertEquals(BodyStatsMath.NO_CORE_CAPACITY, none.energyCapacity());
        assertEquals(1f, none.solarRate());
        assertEquals(0, none.coreTier());
    }

    /** The Dyson Sphere adds to each core what it would alone: the share is weighted by each core's sunlight. */
    @Test
    void twoCoresGainFromTheDysonSphereWhatEachWouldAlone() {
        ModuleStats solar = ModuleStats.core(3, 0.5f, new ModuleStats.Core(200f, 1f, 0.5f));
        ModuleStats plain = ModuleStats.core(3, 0.5f, new ModuleStats.Core(400f, 3f, 0f));
        BodyStats both = drone(List.of(solar, plain, THRUSTER_MK1));
        assertEquals(4f, both.solarRate(), 1e-6);
        assertEquals(0.125f, both.dysonSolar(), 1e-6);
        for (int tier = 0; tier <= 4; tier++) {
            float alone = 1f * (1f + 0.5f * tier) + 3f * (1f + 0f * tier);
            assertEquals(alone, both.solarRate() * (1f + both.dysonSolar() * tier), 1e-5, "Dyson tier " + tier);
        }
        assertEquals(0.5f, drone(List.of(solar, THRUSTER_MK1)).dysonSolar(), 1e-6, "one core keeps its own share");
    }

    @Test
    void aWornOutBodyStillCarriesItselfAndGathers() {
        List<BodyStatsMath.Installed<SectionStats>> sections = DRONE_SECTIONS.stream().map(section -> new BodyStatsMath.Installed<>(section, 0f)).toList();
        BodyStats fresh = drone(List.of(CORE_MK1, THRUSTER_MK1));
        BodyStats worn = BodyStatsMath.computeWorn(BuiltinBodies.DRONE_SIZE, DRONE, sections,
                List.of(new BodyStatsMath.Installed<>(CORE_MK1, 0f), new BodyStatsMath.Installed<>(THRUSTER_MK1, 0.75f)));
        assertEquals(0.75, worn.flight().maxSpeed() / fresh.flight().maxSpeed(), 1e-6, "the last thruster keeps three quarters of its speed");
        assertEquals(0.75, worn.flight().acceleration() / fresh.flight().acceleration(), 1e-6, "and no overload takes the rest");
        assertEquals(0.75, worn.dustIntake() / fresh.dustIntake(), 1e-6);
    }

    @Test
    void thrustersWornToNothingStillLimp() {
        List<BodyStatsMath.Installed<SectionStats>> sections = DRONE_SECTIONS.stream().map(section -> new BodyStatsMath.Installed<>(section, 0f)).toList();
        BodyStats worn = BodyStatsMath.computeWorn(BuiltinBodies.DRONE_SIZE, DRONE, sections,
                List.of(new BodyStatsMath.Installed<>(CORE_MK1, 0f), new BodyStatsMath.Installed<>(THRUSTER_MK1, 0f)));
        assertEquals(0.75, worn.flight().maxSpeed() / drone(List.of(CORE_MK1, THRUSTER_MK1)).flight().maxSpeed(), 1e-6);

        List<BodyStatsMath.Installed<SectionStats>> sound = DRONE_SECTIONS.stream().map(section -> new BodyStatsMath.Installed<>(section, 1f)).toList();
        BodyStats oneLeft = BodyStatsMath.computeWorn(BuiltinBodies.DRONE_SIZE, DRONE, sound, List.of(new BodyStatsMath.Installed<>(CORE_MK1, 1f),
                new BodyStatsMath.Installed<>(THRUSTER_MK1, 0f), new BodyStatsMath.Installed<>(THRUSTER_MK1, 1f)));
        assertEquals(drone(List.of(CORE_MK1, THRUSTER_MK1, THRUSTER_MK1)).flight().acceleration() / 2.0, oneLeft.flight().acceleration(), 1e-6,
                "a worn-out thruster gives nothing while another still works");
    }

    @Test
    void starterBodyKeepsThePhaseTwoHandling() {
        BodyStats stats = drone(List.of(CORE_MK1, THRUSTER_MK1));
        assertEquals(1.0, stats.mass(), 1e-6);
        assertEquals(0.03, stats.flight().acceleration(), 1e-6);
        assertEquals(0.04, stats.flight().brakeDeceleration(), 1e-6);
        assertEquals(0.5, stats.flight().maxSpeed(), 1e-6, "10 m/s");
        assertEquals(1.0, stats.energyUse(), 1e-6);
        assertEquals(100f, stats.energyCapacity());
        assertEquals(18, stats.inventorySlots(), "hotbar + one row");
        assertEquals(1, stats.coreTier());
        assertEquals(12f, stats.maxHealth());
        assertEquals(0.4, stats.scale());
        assertFalse(stats.overloaded());
    }

    @Test
    void overloadIsASoftPenalty() {
        // Two thrusters and extras: 1.0 + 0.3 + 0.6 = 1.9 of 1.6.
        BodyStats heavy = drone(List.of(CORE_MK1, THRUSTER_MK1, THRUSTER_MK1, ModuleStats.simple(ModuleKind.TOOL, 1, 0.6f)));
        assertTrue(heavy.overloaded());
        double overload = BodyStatsMath.overload(1.9f, 1.6f);
        assertEquals(0.1875, overload, 1e-6);
        assertEquals(0.06 / (1 + 2 * overload) / 1.9, heavy.flight().acceleration(), 1e-6);
        assertEquals(0.5 / (1 + overload), heavy.flight().maxSpeed(), 1e-6);
        assertEquals(1 + 2 * overload, heavy.energyUse(), 1e-6);
        assertTrue(heavy.flight().acceleration() > 0);
    }

    @Test
    void storageAddsRowsAndDustUpToTheMaximum() {
        BodyStats one = drone(List.of(CORE_MK1, THRUSTER_MK1, STORAGE_MK1));
        assertEquals(27, one.inventorySlots());
        assertEquals(100f, one.dustCapacity());
        BodyStats lots = drone(List.of(CORE_MK1, STORAGE_MK1, STORAGE_MK1, STORAGE_MK1, STORAGE_MK1));
        assertEquals(36, lots.inventorySlots(), "never more than the vanilla inventory");
    }

    @Test
    void missingSectionsTakeTheirStatsWithThem() {
        BodyStats hullOnly = BodyStatsMath.compute(BuiltinBodies.DRONE_SIZE, DRONE, List.of(DRONE_SECTIONS.get(0)), List.of(CORE_MK1));
        assertEquals(0.4, hullOnly.mass(), 1e-6);
        assertEquals(0.0, hullOnly.flight().acceleration(), 1e-9, "no thrusters, no thrust");
        BodyStats empty = BodyStatsMath.compute(BuiltinBodies.DRONE_SIZE, DRONE, List.of(), List.of());
        assertEquals(100f, empty.energyCapacity(), "fallback without a core");
        assertEquals(BodyStatsMath.MIN_HEALTH, empty.maxHealth(), "never zero health");
        assertEquals(9, empty.inventorySlots(), "hotbar only");
    }

    @Test
    void builtinLayoutsMatchTheDesign() {
        Chassis drone = BuiltinBodies.CHASSIS.get(BuiltinBodies.DRONE);
        Chassis mech = BuiltinBodies.CHASSIS.get(BuiltinBodies.MECH);
        Chassis freighter = TestBigBodies.FREIGHTER.chassis;
        assertEquals(7, drone.sockets().size());
        assertEquals(16, mech.sockets().size(), "15 + the optional back socket");
        assertEquals(31, freighter.sockets().size());
        Chassis diver = BuiltinBodies.CHASSIS.get(BuiltinBodies.DIVER);
        assertEquals(9, diver.sockets().size(), "8 + the hatch for a pack");
        for (Chassis chassis : List.of(drone, diver, mech, freighter)) {
            Set<String> ids = chassis.sockets().stream().map(Socket::id).collect(Collectors.toSet());
            assertEquals(chassis.sockets().size(), ids.size(), "socket ids unique");
            assertTrue(chassis.socket(chassis.coreSocket()).required(), "core socket required");
            assertEquals(1, chassis.sockets().stream().filter(Socket::required).count(), "only the core is required");
            // Round trip through the codec, which also validates parents.
            Chassis copy = Chassis.CODEC.parse(JsonOps.INSTANCE, Chassis.CODEC.encodeStart(JsonOps.INSTANCE, chassis).getOrThrow()).getOrThrow();
            assertEquals(chassis, copy);
        }
        // Cross-fit only through shared socket types: a freighter's hardpoints take a Mech hand, the Mech back a Drone rotor arm.
        assertTrue(freighter.socket("hardpoint_1").accepts(BuiltinBodies.HAND));
        assertTrue(mech.socket("back").accepts(BuiltinBodies.ROTOR_ARM));
        assertFalse(mech.socket("left_hand").accepts(BuiltinBodies.ROTOR_ARM));
        for (Socket socket : diver.sockets()) {
            assertTrue(List.of(drone, mech, freighter).stream().flatMap(other -> other.sockets().stream()).noneMatch(other -> socket.accepts().stream().anyMatch(other::accepts)),
                    "the Diver shares its " + socket.id() + " with another body");
        }
    }

    @Test
    void chassisCodecRejectsBrokenLayouts() {
        String noCore = "{\"size_class\":\"drone\",\"core_socket\":\"hull\",\"sockets\":[{\"id\":\"arm\",\"accepts\":[\"a:b\"]}]}";
        assertTrue(Chassis.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(noCore)).isError());
        String badParent = "{\"size_class\":\"drone\",\"core_socket\":\"hull\",\"sockets\":[{\"id\":\"hull\",\"accepts\":[\"a:b\"]},"
                + "{\"id\":\"arm\",\"accepts\":[\"a:c\"],\"parent\":\"nowhere\"}]}";
        assertTrue(Chassis.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(badParent)).isError());
    }

    @Test
    void moduleStatsCodecDefaults() {
        ModuleStats parsed = ModuleStats.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"kind\":\"thruster\",\"tier\":2,\"mass\":0.6,\"min_size\":\"mech\",\"thruster\":{\"thrust\":0.07,\"top_speed\":16}}"))
                .getOrThrow();
        assertEquals(ModuleKind.THRUSTER, parsed.kind());
        assertEquals(BuiltinBodies.MECH_SIZE, parsed.minSize().orElseThrow(), "bare size names are ours");
        assertEquals(0f, parsed.thruster().orElseThrow().brake(), "missing fields default");
        ModuleStats simple = ModuleStats.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"kind\":\"cosmetic\"}")).getOrThrow();
        assertEquals(1, simple.tier());
        assertTrue(simple.minSize().isEmpty());
        assertEquals(Cosmetics.DEFAULT, Cosmetics.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
    }

    /** The utility specs moved into a group of their own (the codec's sixteen fields were full): the data's shape must not change. */
    @Test
    void utilitySpecsStayKeysOfTheModuleItself() {
        String json = "{\"kind\":\"utility\",\"plating\":{\"health\":4.0},\"afterburner\":{\"speed_factor\":1.5,\"burn_seconds\":3.0,\"cooldown_seconds\":6.0},"
                + "\"mag_boots\":{\"energy_factor\":2.0}}";
        ModuleStats parsed = ModuleStats.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
        assertEquals(2f, parsed.magBoots().orElseThrow().energyFactor());
        assertEquals(1.5f, parsed.afterburner().orElseThrow().speedFactor());
        assertEquals(4f, parsed.plating().orElseThrow().health());
        assertTrue(parsed.lander().isEmpty());
        com.google.gson.JsonObject written = ModuleStats.CODEC.encodeStart(JsonOps.INSTANCE, parsed).getOrThrow().getAsJsonObject();
        assertTrue(written.has("mag_boots") && written.has("afterburner") && written.has("plating") && !written.has("utility") && !written.has("lander"),
                "a module is written as it was before the split: " + written);
        assertEquals(parsed, ModuleStats.CODEC.parse(JsonOps.INSTANCE, written).getOrThrow());
        ModuleStats boots = ModuleStats.utility(1, 0.5f, new ModuleStats.MagBoots(1f));
        assertTrue(boots.magBoots().isPresent() && boots.stabiliser().isEmpty() && boots.scaled(2f, 1f, 1f, 1f, 1f, 1f).magBoots().isPresent()
                && boots.withMinSize(BuiltinBodies.MECH_SIZE).magBoots().isPresent(), "a module keeps its utility specs when scaled or given a size");
    }

    @Test
    void oldCosmeticsWithBareNamesStillLoad() {
        com.google.gson.JsonObject json = new com.google.gson.JsonObject();
        json.addProperty("casing", "brass");
        json.addProperty("trail", "ember");
        Cosmetics cosmetics = Cosmetics.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(Cosmetics.BRASS, cosmetics.casing());
        assertEquals(Cosmetics.EMBER, cosmetics.trail());
        assertEquals(Cosmetics.DEFAULT_ACCENT, cosmetics.accent());
    }

    @Test
    void aSizeClassSetsHowFastItsBodiesGoUpToItsLimit() {
        double mk1 = drone(List.of(CORE_MK1, THRUSTER_MK1)).flight().maxSpeed();
        for (boolean heavy : new boolean[] {true, false}) {
            assertEquals(heavy, BodyStatsMath.compute(BuiltinBodies.DRONE_SIZE, new SizeClass(1.0, 1).turningWithWeight(heavy), DRONE_SECTIONS,
                    List.of(CORE_MK1)).turnsWithWeight(), "the class's own word on turning with weight reaches the stats");
        }
        SizeClass triple = new SizeClass(1.0, 0, 3.0);
        assertEquals(mk1 * 3.0, BodyStatsMath.compute(BuiltinBodies.DRONE_SIZE, triple, DRONE_SECTIONS, List.of(CORE_MK1, THRUSTER_MK1)).flight().maxSpeed(), 1e-4);
        SizeClass limited = new SizeClass(1.0, 0, Optional.empty(), 100.0, 25.0);
        assertEquals(25.0 / 20.0, BodyStatsMath.compute(BuiltinBodies.DRONE_SIZE, limited, DRONE_SECTIONS, List.of(CORE_MK1, THRUSTER_MK1)).flight().maxSpeed(), 1e-4, "the limit holds");
    }

    /** The Light Ion Drive's numbers, as in ModItems: 31 blocks a second on a Mech, from a Mk I's 14, for a third of a Mk I's push (row n1222y-q-small-ion). */
    @Test
    void aLightIonDriveTakesAMechToThirtyOne() {
        ModuleStats light = ModuleStats.thruster(3, 0.3f, Optional.of(BuiltinBodies.MECH_SIZE), new ModuleStats.Thruster(0.01f, 0.01f, 22f));
        SizeClass mech = BuiltinBodies.SIZE_CLASSES.get(BuiltinBodies.MECH_SIZE);
        List<SectionStats> torso = List.of(section(0.8f, 5f, 8f, 1.5f, 2, Map.of(ModuleKind.CORE, 1)));
        BodyStats plain = BodyStatsMath.compute(BuiltinBodies.MECH_SIZE, mech, torso, List.of(THRUSTER_MK1, THRUSTER_MK1));
        BodyStats lifted = BodyStatsMath.compute(BuiltinBodies.MECH_SIZE, mech, torso, List.of(THRUSTER_MK1, light));
        assertEquals(14.0, plain.flight().maxSpeed() * 20.0, 1e-4);
        assertEquals(30.8, lifted.flight().maxSpeed() * 20.0, 1e-4);
        assertEquals(plain.flight().thrust() - 0.02, lifted.flight().thrust(), 1e-6);
        assertEquals(plain.mass(), lifted.mass(), 1e-6, "it weighs what a Mk I does");
    }

    @Test
    void theSamePodsHoldMoreOnASizeClassThatSaysSo() {
        ModuleStats pod = ModuleStats.storage(1, 0.2f, new ModuleStats.Storage(1, 100f));
        float plain = BodyStatsMath.compute(BuiltinBodies.DRONE_SIZE, new SizeClass(1.0, 0), DRONE_SECTIONS, List.of(CORE_MK1, pod)).dustCapacity();
        assertTrue(plain > 0f, "the pod holds nothing, so this proves nothing");
        float four = BodyStatsMath.compute(BuiltinBodies.DRONE_SIZE, new SizeClass(1.0, 0, 1.0, 4.0), DRONE_SECTIONS, List.of(CORE_MK1, pod)).dustCapacity();
        assertEquals(plain * 4f, four, 1e-3f);
    }

    @Test
    void theSizeClassesGiveTheOwnersSpeedsOnAMarkOneThruster() {
        Map.of(BuiltinBodies.DRONE_SIZE, 10.0, BuiltinBodies.DIVER_SIZE, 12.0, BuiltinBodies.MECH_SIZE, 14.0, BuiltinBodies.COLOSSUS_SIZE, 20.0).forEach((key, wanted) ->
                assertEquals(wanted, markOneSpeed(BuiltinBodies.SIZE_CLASSES.get(key)), 1e-6, key.location().toString()));
        Map.of(TestBigBodies.LEVIATHAN, 20.0, TestBigBodies.FREIGHTER, 30.0, TestBigBodies.SKIFF, 40.0).forEach((body, wanted) ->
                assertEquals(wanted, markOneSpeed(body.size), 1e-6, body.chassis.sizeClass().location().toString()));
    }

    /** The sizes in order, so a module made for one fits it and the bigger ones. The Diver came in below the Mech (2026-12-22) and the others moved up. */
    @Test
    void theSizesStandInOrderAndTheDiverIsBelowTheMech() {
        assertEquals(List.of(0, 1, 2, 3), java.util.stream.Stream.of(BuiltinBodies.DRONE_SIZE, BuiltinBodies.DIVER_SIZE, BuiltinBodies.MECH_SIZE, BuiltinBodies.COLOSSUS_SIZE)
                .map(key -> BuiltinBodies.SIZE_CLASSES.get(key).rank()).toList());
        SizeClass diver = BuiltinBodies.SIZE_CLASSES.get(BuiltinBodies.DIVER_SIZE);
        assertEquals(1.2, 1.8 * diver.scale(), 0.05, "about 1.2 blocks tall");
        assertTrue(1.5 * diver.scale() > 1.0, "crouching it fits the one-block crawlspaces that are the Drone's alone");
        assertFalse(diver.heavy(), "it turns at once, as the Drone and the Mech do");
        assertTrue(BuiltinBodies.CHASSIS.get(BuiltinBodies.DIVER).walks());
    }

    private static double markOneSpeed(SizeClass size) {
        return Math.min(10.0 * size.speedFactor(), size.maxSpeed());
    }
}
