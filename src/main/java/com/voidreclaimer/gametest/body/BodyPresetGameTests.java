package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The body presets behind {@code /void_reclaimer body preset}: complete, valid bodies of each built-in chassis. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BodyPresetGameTests {
    private BodyPresetGameTests() {}

    private static void check(GameTestHelper helper, ResourceKey<Chassis> key, double x, boolean full) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, x, 80, 0.5);
        try {
            Chassis chassis = BuiltinBodies.CHASSIS.get(key);
            BodyData preset = Bodies.preset(key, full);
            helper.assertTrue(BodyRules.normalize(preset, chassis).returned().isEmpty(), key.location() + " preset has parts that don't fit");
            Bodies.store(player, preset);
            helper.assertTrue(Bodies.view(player).missing().isEmpty(), key.location() + " preset leaves sockets empty");
            helper.assertTrue(Bodies.data(player).pending().isEmpty(), "parts were handed back");
            helper.assertTrue(Bodies.stats(player).size().equals(chassis.sizeClass()), "wrong size class " + Bodies.stats(player).size());
            helper.assertTrue(!Bodies.data(player).modules().isEmpty(), "no modules installed");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void dronePresetIsComplete(GameTestHelper helper) {
        check(helper, BuiltinBodies.DRONE, 89_000.5, false);
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void diverPresetIsComplete(GameTestHelper helper) {
        check(helper, BuiltinBodies.DIVER, 89_010.5, false);
        check(helper, BuiltinBodies.DIVER, 89_015.5, true);
    }

    /**
     * The owner's numbers for the Diver (2026-12-22): 16 health, half a block more reach, 1.2 times a Drone's speed, two tools, two storage pods and
     * one sensor, on the Mk I core a First Structure player has; it lifts what it carries.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aDiverHasTheOwnersNumbers(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var view = Bodies.preview(Bodies.preset(BuiltinBodies.DIVER), access);
        var stats = view.stats();
        var drone = Bodies.preview(Bodies.preset(BuiltinBodies.DRONE), access).stats();
        String facts = String.format(java.util.Locale.ROOT, "health %.2f mass %.2f budget %.2f reach %.2f (a Drone %.2f) rows %d scale %.2f rank %d core %d", stats.maxHealth(),
                stats.mass(), stats.massBudget(), stats.reach(), drone.reach(), stats.rows(), stats.scale(), stats.sizeRank(), stats.coreTier());
        helper.assertTrue(Math.abs(stats.maxHealth() - 16f) < 1e-3, "health " + facts);
        helper.assertTrue(Math.abs(stats.reach() - 0.5f) < 1e-3, "reach " + facts);
        helper.assertTrue(stats.scale() == 0.68 && stats.sizeRank() == 1, "size " + facts);
        helper.assertTrue(stats.rows() == 3, "a row of its own and one in each of two Storage Mk I: " + facts);
        // Three is also the most a body opens, so its own row is read off the suit.
        int own = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.DIVER_SUIT.get()).get(com.voidreclaimer.registry.ModDataComponents.SECTION.get()).baseRows();
        helper.assertTrue(own == 1, "the suit alone opens " + own + " rows");
        helper.assertTrue(stats.coreTier() == 1, "its preset is not on a Mk I core: " + facts);
        java.util.Map<com.voidreclaimer.api.body.ModuleKind, Long> mounts = view.mounts().stream()
                .collect(java.util.stream.Collectors.groupingBy(BodyData.Mount::kind, java.util.stream.Collectors.counting()));
        helper.assertTrue(mounts.equals(java.util.Map.of(com.voidreclaimer.api.body.ModuleKind.CORE, 1L, com.voidreclaimer.api.body.ModuleKind.UTILITY, 1L,
                com.voidreclaimer.api.body.ModuleKind.COSMETIC, 1L, com.voidreclaimer.api.body.ModuleKind.SENSOR, 1L, com.voidreclaimer.api.body.ModuleKind.TOOL, 2L,
                com.voidreclaimer.api.body.ModuleKind.STORAGE, 2L, com.voidreclaimer.api.body.ModuleKind.THRUSTER, 2L)), "mounts " + mounts);
        for (boolean full : new boolean[] {false, true}) {
            helper.assertTrue(!Bodies.preview(Bodies.preset(BuiltinBodies.DIVER, full), access).stats().overloaded(), (full ? "full" : "basic") + ": over its budget");
        }
        // The Mech's own modules are not for it, and a Mech's limb has no place on it.
        for (var module : List.of(com.voidreclaimer.registry.ModItems.MINING_LASER, com.voidreclaimer.registry.ModItems.HEAVY_SALVAGE_TOOL)) {
            var full = Bodies.preview(Bodies.preset(BuiltinBodies.DIVER, true), access);
            var mount = full.mounts().stream().filter(found -> found.kind() == com.voidreclaimer.api.body.ModuleKind.TOOL).findFirst().orElseThrow();
            var answer = BodyRules.canInstallModule(full, mount, new net.minecraft.world.item.ItemStack(module.get()));
            helper.assertTrue(answer == BodyRules.Check.TOO_SMALL, "a Diver answered " + answer + " to " + module.getId());
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void mechPresetIsComplete(GameTestHelper helper) {
        check(helper, BuiltinBodies.MECH, 89_020.5, false);
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void colossusPresetIsComplete(GameTestHelper helper) {
        check(helper, BuiltinBodies.COLOSSUS, 89_180.5, false);
        check(helper, BuiltinBodies.COLOSSUS, 89_190.5, true);
    }

    /**
     * The Colossus Calls (2026-11-19): a body comes to health 40, mass about 8 with its modules and a budget of 12, and reaches 6 blocks more than a
     * Mech (10.5 in all with the player's 4.5), and is the Mech's shape at scale 5 with twice the speed and storage.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aColossusHasTheCallsNumbers(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var basic = Bodies.preview(Bodies.preset(BuiltinBodies.COLOSSUS), access).stats();
        helper.assertTrue(Math.abs(basic.mass() - 8f) <= 0.3f, "the basic body weighs " + basic.mass() + ", not about 8");
        var stats = Bodies.preview(Bodies.preset(BuiltinBodies.COLOSSUS, true), access).stats();
        String facts = String.format(java.util.Locale.ROOT, "health %.2f mass %.2f budget %.2f reach %.2f rows %d turn %.3f capacity %.1f", stats.maxHealth(), stats.mass(),
                stats.massBudget(), stats.reach(), stats.rows(), stats.turnRate(), stats.dustCapacity());
        helper.assertTrue(Math.abs(stats.maxHealth() - 40f) <= 4f, "health " + facts);
        helper.assertTrue(stats.mass() < stats.massBudget(), "mass " + facts);
        helper.assertTrue(Math.abs(stats.massBudget() - 12f) <= 1f, "budget " + facts);
        helper.assertTrue(!stats.overloaded(), "over its budget: " + facts);
        helper.assertTrue(stats.scale() == 5.0 && stats.sizeRank() == 3, "scale or rank " + facts);
        helper.assertTrue(stats.rows() == 3, "rows " + facts);
        var mech = Bodies.preview(Bodies.preset(BuiltinBodies.MECH, true), access).stats();
        helper.assertTrue(Math.abs(stats.reach() - (mech.reach() + 6f)) < 1e-3, "reach is the Mech's and 6 more: " + facts + ", Mech " + mech.reach());
        helper.assertTrue(stats.dustCapacity() >= mech.dustCapacity() * 2f, "it holds less than twice a Mech: " + facts + ", Mech " + mech.dustCapacity());
        helper.succeed();
    }

    /**
     * The Colossus steps a block and a quarter and walks half again as fast as a player (Colossus PR 2, the Calls row n1119m-colossus-walking),
     * from its size class's data, and a Mech after it steps and walks as a player again.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aColossusStepsUpABlockAndWalksHalfAgainAsFast(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 89_200.5, 80, 0.5);
        try {
            var step = player.getAttribute(Attributes.STEP_HEIGHT);
            var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
            Bodies.store(player, Bodies.preset(BuiltinBodies.COLOSSUS));
            double colossusStep = step.getValue();
            double colossusSpeed = speed.getValue();
            String colossusWalk = com.voidreclaimer.debug.WalkReadout.line(player);
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            String mechWalk = com.voidreclaimer.debug.WalkReadout.line(player);
            double mechStep = step.getValue();
            double mechSpeed = speed.getValue();
            String facts = String.format(java.util.Locale.ROOT, "Colossus step %.3f speed %.4f, Mech step %.3f speed %.4f, base step %.3f",
                    colossusStep, colossusSpeed, mechStep, mechSpeed, step.getBaseValue());
            helper.assertTrue(Math.abs(colossusStep - 1.25) < 1e-6, "the Colossus does not step 1.25: " + facts);
            helper.assertTrue(Math.abs(colossusSpeed - mechSpeed * 1.5) < 1e-6, "the Colossus does not walk 1.5 times a Mech: " + facts);
            helper.assertTrue(Math.abs(mechStep - step.getBaseValue()) < 1e-6, "the Mech kept the Colossus's step: " + facts);
            helper.assertTrue(Math.abs(mechSpeed - speed.getBaseValue()) < 1e-6, "the Mech kept a pace: " + facts);
            // debug walk reads the same numbers off the body (idea n1120z-debug-walk).
            helper.assertTrue(colossusWalk.startsWith("Walk: void_reclaimer:colossus, step 1.25 blocks") && colossusWalk.contains("pace x1.50"),
                    "debug walk does not give the Colossus's step and pace: " + colossusWalk);
            helper.assertTrue(mechWalk.startsWith("Walk: void_reclaimer:mech,") && mechWalk.contains("pace x1.00"),
                    "debug walk does not give the Mech a player's pace: " + mechWalk);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** A Diver walks at 0.7 of a player's pace, from its size class's data (diver-walk; the owner, 2026-12-22), with a player's step, and a Mech after it walks as a player again. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aDiverWalksAtSevenTenthsOfAPlayersPace(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 89_210.5, 80, 0.5);
        try {
            var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
            var step = player.getAttribute(Attributes.STEP_HEIGHT);
            Bodies.store(player, Bodies.preset(BuiltinBodies.DIVER));
            double walk = speed.getValue();
            double steps = step.getValue();
            player.setSprinting(true);
            double run = speed.getValue();
            player.setSprinting(false);
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            double mech = speed.getValue();
            player.setSprinting(true);
            double mechRun = speed.getValue();
            String facts = String.format(java.util.Locale.ROOT, "Diver walk %.4f run %.4f step %.2f, Mech walk %.4f run %.4f", walk, run, steps, mech, mechRun);
            helper.assertTrue(Math.abs(mech - speed.getBaseValue()) < 1e-6 && Math.abs(walk - mech * 0.7) < 1e-6, "walking: " + facts);
            helper.assertTrue(Math.abs(run - mechRun * 0.7) < 1e-6 && run > walk, "running: " + facts);
            helper.assertTrue(Math.abs(steps - step.getBaseValue()) < 1e-6, "its step: " + facts);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** The five heavy pieces take their sockets, and every piece of a Mech's but its torso fits a Colossus too, which keeps a Colossus repairable with a Mech's parts. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aColossusTakesItsHeavyPiecesAndAMechsLimbs(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var torso = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.COLOSSUS_TORSO.get());
        BodyData mech = Bodies.preset(BuiltinBodies.MECH, true);
        for (String socket : mech.sections().keySet()) {
            var worn = Bodies.preview(Bodies.preset(BuiltinBodies.COLOSSUS), access);
            BodyRules.Check check = BodyRules.canInstallSection(worn, socket, mech.section(socket));
            helper.assertTrue(check == (socket.equals("torso") ? BodyRules.Check.OTHER_FRAME : BodyRules.Check.OK), "a Mech's " + socket + " on a Colossus: " + check);
        }
        // Each heavy piece goes where it belongs, and the Colossus's own torso goes nowhere else.
        BodyData colossus = Bodies.preset(BuiltinBodies.COLOSSUS);
        var colossusView = Bodies.preview(colossus, access);
        for (var heavy : java.util.Map.of("head", com.voidreclaimer.registry.ModItems.COLOSSUS_HEAD, "pelvis", com.voidreclaimer.registry.ModItems.COLOSSUS_PELVIS,
                "left_hand", com.voidreclaimer.registry.ModItems.COLOSSUS_HAND, "back", com.voidreclaimer.registry.ModItems.COLOSSUS_BACK_FRAME).entrySet()) {
            helper.assertTrue(BodyRules.canInstallSection(colossusView, heavy.getKey(), new net.minecraft.world.item.ItemStack(heavy.getValue().get())) == BodyRules.Check.OK,
                    heavy.getKey() + " will not take its heavy piece");
        }
        helper.assertTrue(BodyRules.canInstallSection(colossusView, "head", new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.MECH_HEAD.get())) == BodyRules.Check.OK,
                "a Colossus will not take a Mech's head");
        helper.assertTrue(BodyRules.canInstallSection(colossusView, "head", torso) != BodyRules.Check.OK, "a torso went on a head");
        helper.succeed();
    }

    /** A section can't be above the core's tier: the Colossus's pieces (3) need a Core Mk III. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void colossusPiecesNeedTheirCore(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 89_100.5, 80, 0.5);
        try {
            check(helper, player, BuiltinBodies.COLOSSUS, "head", new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.COLOSSUS_HEAD.get()),
                    com.voidreclaimer.registry.ModItems.CORE_MK2.get(), com.voidreclaimer.registry.ModItems.CORE_MK3.get());
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    private static void check(GameTestHelper helper, ServerPlayer player, ResourceKey<Chassis> chassis, String socket,
                              net.minecraft.world.item.ItemStack section, net.minecraft.world.item.Item tooLow, net.minecraft.world.item.Item enough) {
        for (var item : java.util.List.of(tooLow, enough)) {
            BodyData base = Bodies.preset(chassis);
            BodyData.Mount core = base.modules().keySet().stream().filter(m -> m.kind() == com.voidreclaimer.api.body.ModuleKind.CORE).findFirst().orElseThrow();
            Bodies.store(player, base.withModule(core, new net.minecraft.world.item.ItemStack(item)));
            BodyRules.Check result = BodyRules.canInstallSection(Bodies.view(player), socket, section);
            boolean expectOk = item == enough;
            helper.assertTrue((result == BodyRules.Check.OK) == expectOk,
                    chassis.location() + " " + socket + " with " + item + ": " + result);
        }
    }

    /** The Mech's jetpack is a rotor arm on its back, with a thruster. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void mechPresetHasAJetpack(GameTestHelper helper) {
        BodyData preset = Bodies.preset(BuiltinBodies.MECH);
        helper.assertFalse(preset.section("back").isEmpty(), "no jetpack on the back");
        helper.assertTrue(preset.modules().keySet().stream().anyMatch(m -> m.socket().equals("back")), "no thruster on the jetpack");
        helper.succeed();
    }

    /** Taking a section off empties its socket and leaves the other limbs alone. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void removingASectionLeavesTheOtherLimbs(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 89_060.5, 80, 0.5);
        try {
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            helper.assertTrue(Bodies.removeSection(player, "left_forearm") == BodyRules.Check.OK, "forearm not removed");
            BodyData body = Bodies.data(player);
            helper.assertTrue(body.section("left_forearm").isEmpty(), "forearm still there");
            helper.assertFalse(body.section("left_upper_arm").isEmpty(), "the upper arm went too");
            helper.assertFalse(body.section("right_forearm").isEmpty(), "the other forearm went too");
            // The hand hangs off the forearm, so it came off with it (body.md: a missing section empties its child sockets).
            helper.assertTrue(body.section("left_hand").isEmpty(), "the hand stayed on an empty forearm");
            helper.assertFalse(body.section("right_hand").isEmpty(), "the other hand went too");
            var inventory = player.getInventory();
            helper.assertTrue(TestPlayers.slotOf(inventory, com.voidreclaimer.registry.ModItems.MECH_HAND.get()) >= 0, "the hand didn't come back to the pack");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * A hand can't go on an empty forearm socket's child, and goes on once the forearm is back; a body loaded with a hand on no forearm
     * (from before the rule, or a datapack's change) gives the hand back.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aSectionHangsOnlyOffAFittedOne(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 89_140.5, 80, 0.5);
        try {
            Bodies.store(player, strongMech());
            helper.assertTrue(Bodies.removeSection(player, "left_forearm") == BodyRules.Check.OK, "forearm not removed");
            var inventory = player.getInventory();
            int hand = TestPlayers.slotOf(inventory, com.voidreclaimer.registry.ModItems.MECH_HAND.get());
            helper.assertTrue(hand >= 0, "no hand in the pack");
            BodyRules.Check onNothing = Bodies.installSection(player, "left_hand", hand);
            helper.assertTrue(onNothing == BodyRules.Check.NO_PARENT, "a hand went on with no forearm: " + onNothing);
            BodyRules.Check forearm = Bodies.installSection(player, "left_forearm", TestPlayers.slotOf(inventory, com.voidreclaimer.registry.ModItems.MECH_FOREARM.get()));
            helper.assertTrue(forearm == BodyRules.Check.OK, "the forearm didn't go back on: " + forearm);
            BodyRules.Check onForearm = Bodies.installSection(player, "left_hand", TestPlayers.slotOf(inventory, com.voidreclaimer.registry.ModItems.MECH_HAND.get()));
            helper.assertTrue(onForearm == BodyRules.Check.OK, "the hand didn't go on the forearm: " + onForearm);

            BodyData full = Bodies.preset(BuiltinBodies.MECH);
            java.util.Map<String, net.minecraft.world.item.ItemStack> sections = new java.util.LinkedHashMap<>(full.sections());
            sections.remove("left_upper_arm");
            BodyData orphaned = new BodyData(full.coreSocket(), sections, full.modules(), full.activeTool(), full.cosmetics(), full.pending(), full.unread(), full.docked());
            BodyRules.Change fitted = BodyRules.normalize(orphaned, BuiltinBodies.CHASSIS.get(BuiltinBodies.MECH));
            java.util.List<net.minecraft.world.item.Item> back = fitted.returned().stream().map(net.minecraft.world.item.ItemStack::getItem).toList();
            helper.assertTrue(back.contains(com.voidreclaimer.registry.ModItems.MECH_FOREARM.get()) && back.contains(com.voidreclaimer.registry.ModItems.MECH_HAND.get()),
                    "a forearm and hand on no upper arm weren't given back: " + back);
            helper.assertTrue(fitted.body().section("left_hand").isEmpty() && fitted.body().section("left_forearm").isEmpty(), "they stayed on the body");
            helper.assertFalse(fitted.body().section("right_hand").isEmpty(), "the other arm's hand was given back too");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** The Mech preset with a Mk IV core, which runs its tier 2 limbs (the plain preset's core doesn't: they can come off but not go on). */
    private static BodyData strongMech() {
        BodyData base = Bodies.preset(BuiltinBodies.MECH);
        BodyData.Mount core = base.modules().keySet().stream().filter(m -> m.kind() == com.voidreclaimer.api.body.ModuleKind.CORE).findFirst().orElseThrow();
        return base.withModule(core, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.CORE_MK4.get()));
    }

    /** A design lists a hand before its arm: building it still fits the arm first, so nothing is refused. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aBlueprintFitsAnArmBeforeItsHand(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 89_160.5, 80, 0.5);
        try {
            Bodies.store(player, strongMech());
            net.minecraft.world.item.ItemStack paper = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.BODY_BLUEPRINT.get());
            com.voidreclaimer.body.Blueprints.save(player, paper);
            com.voidreclaimer.body.Blueprint saved = paper.get(com.voidreclaimer.registry.ModDataComponents.BLUEPRINT.get());
            // Children first: the order a saved map may come back in.
            java.util.Map<String, net.minecraft.resources.ResourceLocation> reversed = new java.util.LinkedHashMap<>();
            java.util.List<String> sockets = new java.util.ArrayList<>(saved.sections().keySet());
            java.util.Collections.reverse(sockets);
            sockets.forEach(socket -> reversed.put(socket, saved.sections().get(socket)));
            com.voidreclaimer.body.Blueprint design = new com.voidreclaimer.body.Blueprint(saved.coreSocket(), reversed, saved.modules(), saved.cosmetics());
            helper.assertTrue(Bodies.removeSection(player, "left_upper_arm") == BodyRules.Check.OK, "the upper arm not removed");
            var built = com.voidreclaimer.body.Blueprints.build(player, design);
            helper.assertTrue(built.missing().isEmpty() && built.refused().isEmpty(), "building the arm back: " + built);
            for (String socket : java.util.List.of("left_upper_arm", "left_forearm", "left_hand")) {
                helper.assertFalse(Bodies.data(player).section(socket).isEmpty(), socket + " not back");
            }
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * The full presets fit the sensor modules in turn, one of each (the owner's "Build it" on n1123r-preset-full-one-of-each-sensor): the
     * list holds every sensor module of ours, and each chassis' sensor mounts take the front of it, none twice.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void fullPresetsFitOneOfEachSensorInTurn(GameTestHelper helper) {
        java.util.List<String> listed = Bodies.presetSensors().stream()
                .map(item -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath()).toList();
        java.util.Set<String> sensors = new java.util.HashSet<>();
        net.minecraft.core.registries.BuiltInRegistries.ITEM.entrySet().forEach(entry -> {
            com.voidreclaimer.api.body.ModuleStats stats = com.voidreclaimer.body.Parts.module(entry.getValue().getDefaultInstance());
            if (entry.getKey().location().getNamespace().equals(VoidReclaimer.MOD_ID) && stats != null
                    && stats.kind() == com.voidreclaimer.api.body.ModuleKind.SENSOR) {
                sensors.add(entry.getKey().location().getPath());
            }
        });
        helper.assertTrue(listed.containsAll(sensors), "sensor modules the full preset leaves out: " + sensors.stream().filter(s -> !listed.contains(s)).toList());
        helper.assertTrue(listed.size() == new java.util.HashSet<>(listed).size(), "a sensor is listed twice: " + listed);
        helper.assertTrue(listed.subList(0, 4).equals(java.util.List.of("dust_sensor", "ore_prospector", "wreck_finder", "relic_scanner")),
                "the first sensors in turn are " + listed.subList(0, 4));
        int most = 0;
        for (ResourceKey<Chassis> key : java.util.List.of(BuiltinBodies.DRONE, BuiltinBodies.MECH, BuiltinBodies.COLOSSUS)) {
            java.util.List<String> fitted = Bodies.preset(key, true).modules().entrySet().stream()
                    .filter(entry -> entry.getKey().kind() == com.voidreclaimer.api.body.ModuleKind.SENSOR)
                    .map(entry -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(entry.getValue().getItem()).getPath()).toList();
            helper.assertTrue(new java.util.HashSet<>(fitted).size() == fitted.size(), key.location() + " fits a sensor twice: " + fitted);
            helper.assertTrue(new java.util.HashSet<>(fitted).equals(new java.util.HashSet<>(listed.subList(0, Math.min(fitted.size(), listed.size())))),
                    key.location() + " fits " + fitted + ", not the first " + fitted.size() + " of " + listed);
            most = Math.max(most, fitted.size());
        }
        helper.assertTrue(most >= 2, "no chassis has two sensor mounts, so no chassis shows sensors in turn: " + most);
        helper.succeed();
    }

    /** The full presets put every kind of module on the body, and all of them fit the chassis. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void fullPresetsCarryEveryModuleAndAllFit(GameTestHelper helper) {
        java.util.Set<String> expected = java.util.Set.of("dust_sensor", "mechanical_drill", "matter_harvester", "salvage_tool",
                "nanite_swarm", "core_mk2", "core_mk3", "storage_mk1", "storage_mk2");
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (ResourceKey<Chassis> key : java.util.List.of(BuiltinBodies.DRONE, BuiltinBodies.MECH, BuiltinBodies.COLOSSUS)) {
            BodyData preset = Bodies.preset(key, true);
            helper.assertTrue(BodyRules.normalize(preset, BuiltinBodies.CHASSIS.get(key)).returned().isEmpty(),
                    key.location() + " full preset has parts that don't fit");
            preset.modules().values().forEach(m -> seen.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(m.getItem()).getPath()));
        }
        helper.assertTrue(seen.containsAll(expected), "missing modules on the full presets: " + expected.stream().filter(e -> !seen.contains(e)).toList());
        helper.succeed();
    }
}
