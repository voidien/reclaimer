package com.voidreclaimer.gametest.api;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.world.DustGameTests;
import net.minecraft.world.entity.ai.attributes.Attributes;
import java.util.Optional;
import java.util.List;
import java.util.Map;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.Casing;
import com.voidreclaimer.api.body.Trail;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.api.replicator.ReplicatorCategory;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.Cosmetics;
import com.voidreclaimer.replicator.ReplicatorCategories;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.dust.DustCloud;
import com.voidreclaimer.dust.DustSensor;
import net.minecraft.world.item.ItemStack;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorLogic;
import com.voidreclaimer.replicator.Milestones;
import net.minecraft.world.item.Items;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Extension points, exercised with the {@link GameTestPack} (namespace {@value GameTestPack#NAMESPACE}) the way a
 * datapack or addon uses them.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ExtensionGameTests {
    private static final ResourceLocation PLASMA = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "plasma");
    private static final ResourceKey<Milestone> PLASMA_HOARDER = ResourceKey.create(VoidReclaimerRegistries.MILESTONE,
            ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "plasma_hoarder"));
    private static final ResourceLocation PLASMA_GLASS = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "replicator/plasma_glass");

    private static final ResourceKey<ReplicatorCategory> EXPERIMENTAL = ResourceKey.create(VoidReclaimerRegistries.REPLICATOR_CATEGORY,
            ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "experimental"));
    private static final ResourceKey<Casing> OBSIDIAN = ResourceKey.create(VoidReclaimerRegistries.CASING,
            ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "obsidian"));
    /** The test pack's trail, which needs {@link #PLASMA_HOARDER}. */
    private static final ResourceKey<Trail> COMET = ResourceKey.create(VoidReclaimerRegistries.TRAIL,
            ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "comet"));

    private ExtensionGameTests() {}

    /** A milestone criterion's type may be a bare name, read in our namespace and written back in full; an unknown type is refused. */
    @GameTest(template = "empty")
    public static void aBareCriterionTypeIsOurs(GameTestHelper helper) {
        var ops = com.mojang.serialization.JsonOps.INSTANCE;
        var codec = com.voidreclaimer.api.milestone.MilestoneCriterion.CODEC;
        var parsed = codec.parse(ops, com.google.gson.JsonParser.parseString("{\"type\": \"dust_collected\", \"amount\": 5}"));
        helper.assertTrue(parsed.isSuccess(), "a bare type was refused: " + parsed.error().map(e -> e.message()).orElse(""));
        String written = codec.encodeStart(ops, parsed.getOrThrow()).getOrThrow().getAsJsonObject().get("type").getAsString();
        helper.assertTrue(written.equals("void_reclaimer:dust_collected"), "written back as " + written);
        var unknown = codec.parse(ops, com.google.gson.JsonParser.parseString("{\"type\": \"no_such_criterion\", \"amount\": 5}"));
        helper.assertTrue(unknown.isError(), "an unknown type was read");
        helper.succeed();
    }

    /** A datapack casing that requires a milestone can only be picked once it is reached; unknown ids are refused. */
    @GameTest(template = "empty")
    public static void datapackCasingIsLockedBehindItsMilestone(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 61_000.5, 80, 0.5);
        try {
            Cosmetics start = Bodies.data(player).cosmetics();
            Bodies.setCosmetics(player, start.withCasing(OBSIDIAN));
            helper.assertTrue(Bodies.data(player).cosmetics().equals(start), "locked casing applied");
            Bodies.setCosmetics(player, start.withCasing(ResourceKey.create(VoidReclaimerRegistries.CASING,
                    ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "missing"))));
            helper.assertTrue(Bodies.data(player).cosmetics().equals(start), "unregistered casing applied");

            Replicator.store(player, Replicator.data(player).withUnlocked(PLASMA_HOARDER));
            Bodies.setCosmetics(player, start.withCasing(OBSIDIAN));
            helper.assertTrue(Bodies.data(player).cosmetics().casing().equals(OBSIDIAN), "unlocked casing refused");
            helper.assertTrue(Cosmetics.next(player.registryAccess(), VoidReclaimerRegistries.CASING, Casing::order,
                    Cosmetics.COPPER, Replicator.data(player)::isUnlocked).equals(OBSIDIAN), "cycle skips the datapack casing");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * A datapack trail that requires a milestone is offered in the Body tab's cycle, and can be picked, only once the milestone is reached:
     * the same gate as a casing's, through the trail's own checks.
     */
    @GameTest(template = "empty")
    public static void datapackTrailIsOfferedOnlyAfterItsMilestone(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 61_500.5, 80, 0.5);
        try {
            helper.assertTrue(com.voidreclaimer.registry.OrderedRegistry.get(player.registryAccess(), VoidReclaimerRegistries.TRAIL, COMET) != null,
                    "the test pack's trail did not load");
            Cosmetics start = Bodies.data(player).cosmetics();
            helper.assertFalse(offeredTrails(player).contains(COMET), "the locked trail is offered in the cycle");
            Bodies.setCosmetics(player, start.withTrail(COMET));
            helper.assertTrue(Bodies.data(player).cosmetics().equals(start), "the locked trail was applied");

            Replicator.store(player, Replicator.data(player).withUnlocked(PLASMA_HOARDER));
            helper.assertTrue(offeredTrails(player).contains(COMET), "the cycle skips the unlocked trail");
            Bodies.setCosmetics(player, start.withTrail(COMET));
            helper.assertTrue(Bodies.data(player).cosmetics().trail().equals(COMET), "the unlocked trail was refused");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** Every trail the Body tab's cycle offers the player, going once round it from the standard trail. */
    private static java.util.Set<ResourceKey<Trail>> offeredTrails(ServerPlayer player) {
        java.util.Set<ResourceKey<Trail>> offered = new java.util.HashSet<>();
        ResourceKey<Trail> at = Cosmetics.STANDARD;
        for (int step = 0; step < Cosmetics.trails(player.registryAccess()).size(); step++) {
            at = Cosmetics.next(player.registryAccess(), VoidReclaimerRegistries.TRAIL, Trail::order, at, Replicator.data(player)::isUnlocked);
            offered.add(at);
        }
        return offered;
    }

    /** A datapack dust kind is registered after the built-in ones, keeps its name, and stays out of clouds at weight 0. */
    @GameTest(template = "empty")
    public static void datapackDustKindIsRegistered(GameTestHelper helper) {
        var kinds = DustKinds.all(helper.getLevel().registryAccess());
        helper.assertTrue(kinds.size() == 6, "expected 5 built-in kinds + plasma, got " + kinds);
        helper.assertTrue(kinds.get(0).id().equals(DustKinds.METALLIC), "built-in order changed: " + kinds);
        helper.assertTrue(kinds.get(5).id().equals(PLASMA), "plasma not last: " + kinds);
        helper.assertTrue(DustKinds.name(helper.getLevel().registryAccess(), PLASMA).getString().equals("Plasma"), "inline name ignored");
        helper.assertTrue(DustKinds.pick(kinds, 0.999).equals(DustKinds.CARBON), "a weight-0 kind took part in cloud generation");
        helper.succeed();
    }

    /** A datapack milestone with a built-in criterion type unlocks a datapack recipe that costs the datapack kind. */
    @GameTest(template = "empty")
    public static void datapackMilestoneUnlocksDatapackRecipe(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 60_000.5, 80, 0.5);
        try {
            Replicator.checkMilestones(player);
            helper.assertFalse(Replicator.data(player).isUnlocked(PLASMA_HOARDER), "unlocked without plasma");
            helper.assertTrue(Replicator.queue(player, PLASMA_GLASS) == ReplicatorLogic.QueueResult.LOCKED, "recipe not locked");

            player.setData(ModAttachments.DUST, DustData.EMPTY.add(PLASMA, 5f, 200f));
            helper.assertFalse(checkAndUnlocked(player, PLASMA_HOARDER), "holding plasma is not gathering it");
            player.setData(ModAttachments.DUST_COLLECTED, DustData.EMPTY.add(PLASMA, 5f, 200f));
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(PLASMA_HOARDER), "milestone not reached at 5 plasma");
            helper.assertTrue(Replicator.queue(player, PLASMA_GLASS) == ReplicatorLogic.QueueResult.QUEUED, "recipe not queued");
            helper.assertTrue(Math.abs(player.getData(ModAttachments.DUST).get(PLASMA) - 3f) < 1e-4, "plasma not paid");
            helper.assertTrue(Replicator.recipe(player, PLASMA_GLASS).category().equals(EXPERIMENTAL), "recipe category not read");
            helper.assertTrue(Replicator.recipe(player, PLASMA_GLASS).description().map(c -> c.getString().equals("Melts plasma into glass panes.")).orElse(false),
                    "a datapack recipe's description was not read");
            helper.assertTrue(ReplicatorCategories.all(player.registryAccess()).getLast().key().equals(EXPERIMENTAL),
                    "datapack tab not after the built-in ones");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * A global pack (Open Loader, Paxi) is a datapack from a folder outside the world, loaded into every world. The GameTest pack is
     * loaded the same way, by a pack finder, so its milestone and recipe stand for a global pack's: the test above shows them working.
     */
    @GameTest(template = "empty")
    public static void aGlobalPackAddsAMilestoneAndARecipe(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        net.minecraft.server.packs.repository.Pack pack = null;
        for (var selected : server.getPackRepository().getSelectedPacks()) {
            try (var resources = selected.open()) {
                if (resources.getNamespaces(net.minecraft.server.packs.PackType.SERVER_DATA).contains(GameTestPack.NAMESPACE)) {
                    pack = selected;
                }
            }
        }
        helper.assertTrue(pack != null, "no loaded pack holds " + GameTestPack.NAMESPACE);
        helper.assertTrue(pack.location().source() != net.minecraft.server.packs.repository.PackSource.WORLD,
                "the test pack " + pack.getId() + " comes from the world's datapacks folder, so it proves nothing of a global pack");
        helper.assertTrue(server.registryAccess().registryOrThrow(VoidReclaimerRegistries.MILESTONE).containsKey(PLASMA_HOARDER.location()), "the pack's milestone did not load");
        helper.assertTrue(server.getRecipeManager().byKey(PLASMA_GLASS).isPresent(), "the pack's recipe did not load");
        helper.succeed();
    }

    /** DustGainEvent can replace the amount or cancel the gain. */
    @GameTest(template = "empty")
    public static void dustGainEventChangesOrCancelsGain(GameTestHelper helper) {
        DustCloud cloud = DustGameTests.findCloud(DustGameTests.field(helper));
        ServerPlayer fixed = TestPlayers.survivalInDeepSpace(helper, cloud.center().x, cloud.center().y, cloud.center().z);
        ServerPlayer cancelled = TestPlayers.survivalInDeepSpace(helper, cloud.center().x, cloud.center().y, cloud.center().z);
        try {
            fixed.addTag(TestEventListeners.FIXED_DUST);
            cancelled.addTag(TestEventListeners.NO_DUST);
            for (int i = 0; i < 10; i++) {
                fixed.doTick();
                cancelled.doTick();
            }
            float got = fixed.getData(ModAttachments.DUST).get(cloud.kind());
            helper.assertTrue(Math.abs(got - 10f) < 1e-3, "expected exactly 10 dust, got " + got);
            helper.assertTrue(cancelled.getData(ModAttachments.DUST).total() == 0f, "cancelled gain still added dust");
            helper.succeed();
        } finally {
            TestPlayers.remove(fixed);
            TestPlayers.remove(cancelled);
        }
    }

    private static boolean checkAndUnlocked(ServerPlayer player, net.minecraft.resources.ResourceKey<com.voidreclaimer.api.milestone.Milestone> milestone) {
        Replicator.checkMilestones(player);
        return Replicator.data(player).isUnlocked(milestone);
    }

    /** MilestoneReachedEvent fires once per milestone reached in play. */
    @GameTest(template = "empty")
    public static void milestoneReachedEventFiresOnce(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 62_000.5, 80, 0.5);
        try {
            TestPlayers.notYetAwake(player);
            Replicator.checkMilestones(player);
            Replicator.checkMilestones(player);
            var reached = TestEventListeners.REACHED.getOrDefault(player.getUUID(), java.util.List.of());
            helper.assertTrue(reached.equals(java.util.List.of(Milestones.AWAKENING)), "events: " + reached);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** ReplicatorJobFinishedEvent can add outputs. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void jobFinishedEventAddsOutputs(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 63_000.5, 80, 0.5);
        player.addTag(TestEventListeners.BONUS_OUTPUT);
        Replicator.store(player, Replicator.data(player).withUnlocked(PLASMA_HOARDER));
        player.setData(ModAttachments.DUST, DustData.EMPTY.add(PLASMA, 10f, 200f));
        helper.assertTrue(Replicator.queue(player, PLASMA_GLASS) == ReplicatorLogic.QueueResult.QUEUED, "not queued");
        helper.onEachTick(player::doTick);
        helper.runAfterDelay(60, () -> {
            try {
                helper.assertTrue(player.getInventory().countItem(Items.GLASS_PANE) == 4, "recipe output missing");
                helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 1, "event output missing");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** Any item in #void_reclaimer:modules/dust_sensor works as a sensor module (the test pack tags the spyglass). */
    @GameTest(template = "empty")
    public static void taggedItemWorksAsDustSensor(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 64_000.5, 80, 0.5);
        try {
            helper.assertFalse(DustSensor.has(player), "sensor without a module");
            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(Items.STICK));
            helper.assertFalse(DustSensor.has(player), "untagged item counted as a sensor");
            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(Items.SPYGLASS));
            helper.assertTrue(DustSensor.has(player), "tagged item not counted as a sensor");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * A datapack chassis (with a datapack size class) sets the layout of a body that has no core section. On a body of another frame its core
     * section is refused when the chassis declares a {@code basic_body}, as its shell is the way to it, and still sets the layout when it
     * declares none, as it then has no shell.
     */
    @GameTest(template = "empty")
    public static void datapackChassisSetsTheLayout(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 65_000.5, 80, 0.5);
        try {
            ResourceKey<com.voidreclaimer.api.body.Chassis> tripod = ResourceKey.create(VoidReclaimerRegistries.CHASSIS,
                    ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "tripod"));
            ItemStack core = new ItemStack(Items.IRON_BLOCK);
            core.set(ModDataComponents.SECTION.get(), new SectionStats(ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "tripod_body"),
                    1, 0.3f, 2f, 6f, 0f, 1f, 1, 0f, 0f, 0f, Map.of(ModuleKind.CORE, 1), Optional.of(tripod)));
            player.getInventory().items.set(0, core);
            BodyData drone = Bodies.data(player);
            BodyRules.Check check = Bodies.installSection(player, "hull", 0);
            helper.assertTrue(check == BodyRules.Check.OTHER_FRAME && Bodies.data(player).equals(drone), "the tripod's core on a Drone: " + check);

            com.voidreclaimer.body.BodyView view = Bodies.view(player);
            com.voidreclaimer.api.body.Chassis declared = view.layouts().apply(tripod);
            com.voidreclaimer.api.body.Chassis bare = new com.voidreclaimer.api.body.Chassis(declared.sizeClass(), declared.coreSocket(), declared.sockets(),
                    declared.name(), declared.cockpit(), declared.walks(), declared.trim(), Optional.empty());
            com.voidreclaimer.body.BodyView noShell = new com.voidreclaimer.body.BodyView(view.data(), view.chassis(), view.stats(), view.sizes(),
                    key -> key.equals(tripod) ? bare : view.layouts().apply(key));
            check = BodyRules.canInstallSection(noShell, "hull", core);
            helper.assertTrue(check == BodyRules.Check.OK, "the core section of a chassis with no shell, the only way to its body: " + check);
            BodyRules.Change switched = BodyRules.installSection(noShell, "hull", core.copy());
            helper.assertTrue(switched.body().coreSocket().equals("body") && switched.body().sections().size() == 1, "it did not switch: " + switched.body().sections());
            helper.assertTrue(BodyRules.modulesAmong(switched.returned()).size() + switched.body().modules().size() == drone.modules().size(),
                    "the switch lost a module: " + switched.returned() + " and " + switched.body().modules());

            // A Drone whose hull is gone is on no frame.
            Map<String, ItemStack> rest = new java.util.LinkedHashMap<>(drone.sections());
            rest.remove("hull");
            Bodies.store(player, new BodyData("hull", rest, drone.modules(), 0, drone.cosmetics(), List.of()));
            check = Bodies.installSection(player, "hull", 0);
            helper.assertTrue(check == BodyRules.Check.OK, "a body with no core section refused the tripod's: " + check);
            helper.assertTrue(Bodies.data(player).coreSocket().equals("body"), "layout not switched");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.SCALE) - 0.25) < 1e-6, "datapack size class not applied");
            helper.assertTrue(Bodies.view(player).missing().size() == 3, "tripod legs");
            int arm = TestPlayers.slotOf(player.getInventory(), ModItems.ROTOR_ARM.get());
            helper.assertTrue(Bodies.installSection(player, "leg_1", arm) == BodyRules.Check.OK, "rotor arm refused as a leg");
            int claw = TestPlayers.slotOf(player.getInventory(), ModItems.TOOL_CLAW.get());
            helper.assertTrue(Bodies.installSection(player, "leg_2", claw) == BodyRules.Check.WRONG_SOCKET, "claw accepted as a leg");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** An addon tool module type runs on use; ModuleUseEvent can stop it. */
    @GameTest(template = "empty")
    public static void addonToolModuleTypeAndModuleUseEvent(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 66_000.5, 80, 0.5);
        try {
            ItemStack marker = new ItemStack(Items.STICK);
            marker.set(ModDataComponents.MODULE.get(), ModuleStats.simple(ModuleKind.TOOL, 1, 0f));
            marker.set(ModDataComponents.TOOL_MODULE.get(), GameTestPack.MARKER);
            TestPlayers.installModule(player, ModuleKind.TOOL, 0, marker);
            Modules.use(player);
            helper.assertTrue(GameTestPack.MARKER_USES.getOrDefault(player.getUUID(), 0) == 1, "addon tool type not used");
            player.addTag(TestEventListeners.NO_MODULES);
            Modules.use(player);
            helper.assertTrue(GameTestPack.MARKER_USES.getOrDefault(player.getUUID(), 0) == 1, "cancelled use still ran");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** BodyStatsEvent changes computed stats; BodyChangedEvent fires once per change. */
    @GameTest(template = "empty")
    public static void bodyStatsAndChangedEvents(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 67_000.5, 80, 0.5);
        try {
            player.addTag(TestEventListeners.TOUGH);
            int before = TestEventListeners.BODY_CHANGES.getOrDefault(player.getUUID(), 0);
            player.getInventory().items.set(3, new ItemStack(ModItems.STORAGE_MK1.get()));
            helper.assertTrue(Bodies.installModule(player, new BodyData.Mount("hull", ModuleKind.STORAGE, 0), 3) == BodyRules.Check.OK,
                    "install failed");
            helper.assertTrue(TestEventListeners.BODY_CHANGES.getOrDefault(player.getUUID(), 0) == before + 1, "BodyChangedEvent count");
            helper.assertTrue(player.getMaxHealth() == 22f, "BodyStatsEvent ignored: " + player.getMaxHealth());
            // Both events hand over the body as the api's BodyParts (i189): what an addon's listener reads, against the real body.
            TestEventListeners.BodySeen seen = TestEventListeners.BODY_SEEN.get(player.getUUID());
            BodyData now = Bodies.data(player);
            helper.assertTrue(seen != null && seen.modulesAfter() == seen.modulesBefore() + 1 && seen.storageAfter(),
                    "BodyChangedEvent's BodyParts did not show the new module: " + seen);
            // The core socket does not change on an install: it shows only that BodyParts reads the player's body. The module counts show it is the new one.
            helper.assertTrue(seen.modulesAfter() == now.fittedModules().size() && seen.coreSocket().equals(now.coreSocket()),
                    "BodyChangedEvent's BodyParts is not the body now: " + seen);
            helper.assertTrue(Integer.valueOf(seen.modulesAfter()).equals(TestEventListeners.STATS_MODULES.get(player.getUUID())),
                    "BodyStatsEvent's BodyParts is not the body now: " + TestEventListeners.STATS_MODULES.get(player.getUUID()));
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * The advancement trigger {@code void_reclaimer:milestone}: the test pack's {@code milestone_mirror} names {@code awakening} (a bare
     * name, so ours) and is met when the player reaches it, and again by the catch-up a log-in runs for milestones reached before.
     */
    @GameTest(template = "empty")
    public static void theMilestoneTriggerMirrorsAMilestone(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 197_500.5, 80, 0.5);
        try {
            net.minecraft.advancements.AdvancementHolder mirror = player.server.getAdvancements()
                    .get(ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "milestone_mirror"));
            helper.assertTrue(mirror != null, "the test pack's milestone_mirror advancement is missing");
            TestPlayers.notYetAwake(player);
            player.getAdvancements().revoke(mirror, "reached");
            helper.assertFalse(player.getAdvancements().getOrStartProgress(mirror).isDone(), "the mirror is done before Awakening");
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.AWAKENING), "Awakening not reached");
            helper.assertTrue(player.getAdvancements().getOrStartProgress(mirror).isDone(), "reaching Awakening didn't meet the mirror");
            player.getAdvancements().revoke(mirror, "reached");
            com.voidreclaimer.replicator.MilestoneAdvancements.catchUp(player);
            helper.assertTrue(player.getAdvancements().getOrStartProgress(mirror).isDone(), "the catch-up didn't meet the mirror");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * The check a server runs as it starts ({@link com.voidreclaimer.registry.DatapackChecks}) finds the seven ids the test pack
     * leaves dangling on purpose and nothing else: every id our own data names exists, so a typo in a recipe's milestone or a
     * chassis's size class fails here and not in a player's game.
     */
    @GameTest(template = "empty")
    public static void onlyTheTestPacksDanglingIdsAreFound(GameTestHelper helper) {
        java.util.List<String> problems = com.voidreclaimer.registry.DatapackChecks.problems(helper.getLevel().getServer());
        java.util.List<String> meant = java.util.List.of(
                "Hint void_reclaimer_test:unknown_condition names the hint condition void_reclaimer_test:no_such_condition in \"when\","
                        + " which does not exist",
                "Milestone void_reclaimer_test:owed_table names the loot table void_reclaimer_test:reward/no_such_table in \"reward\","
                        + " which does not exist",
                "Codex entry void_reclaimer_test:test_entry names the codex category void_reclaimer_test:no_such_category in"
                        + " \"category\", which does not exist",
                "Black hole kind void_reclaimer_test:test_hole_dangling names the loot table"
                        + " void_reclaimer_test:black_hole/test_hole_dangling in \"extractor\", which does not exist",
                "Black hole kind void_reclaimer_test:test_hole_dangling names the dust kind void_reclaimer_test:no_such_dust in"
                        + " \"extractor.dust_per_minute\", which does not exist",
                "Fabricating recipe void_reclaimer_test:fabricator/lost_size names the size class void_reclaimer_test:no_such_size in"
                        + " \"min_size\", which does not exist",
                "rock_dust entry for block minecraft:honeycomb_block names the dust kind void_reclaimer_test:no_such_dust in \"kind\","
                        + " which does not exist");
        if (!java.util.Set.copyOf(problems).equals(java.util.Set.copyOf(meant)) || problems.size() != meant.size()) {
            helper.fail("the ids that name nothing: " + String.join("; ", problems));
        }
        helper.succeed();
    }

    /**
     * A module whose {@code min_size} names a size class nothing loaded has fits no body, the smallest and the biggest alike, and says why
     * (the test pack's {@code fabricator/lost_size}); it fitted every one, a Drone included (module-sizes).
     */
    @GameTest(template = "empty")
    public static void aModuleOfAnUnknownSizeFitsNoBody(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_625_500.5, 80, 0.5);
        try {
            var id = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "fabricator/lost_size");
            var recipe = player.server.getRecipeManager().byKey(id).orElseThrow().value();
            ItemStack lost = recipe.getResultItem(player.registryAccess()).copy();
            helper.assertTrue(com.voidreclaimer.body.Parts.module(lost) != null, "the test pack's item is no module: " + lost);
            for (var chassis : java.util.List.of(com.voidreclaimer.body.BuiltinBodies.DRONE, com.voidreclaimer.body.BuiltinBodies.MECH,
                    com.voidreclaimer.body.BuiltinBodies.COLOSSUS)) {
                Bodies.store(player, Bodies.preset(chassis));
                var view = Bodies.view(player);
                BodyData.Mount mount = view.mounts().stream().filter(found -> found.kind() == ModuleKind.UTILITY).findFirst().orElseThrow();
                BodyRules.Check check = BodyRules.canInstallModule(view, mount, lost);
                helper.assertTrue(check == BodyRules.Check.UNKNOWN_SIZE, chassis.location() + " answered " + check + " to a module of a size nobody has");
            }
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * The start-up check's other rock_dust line: the blocks that are ground to dust with no entry (n1201d-rockdust-startup-log) are the
     * test pack's two left without one on purpose, and none of ours, so every rock of ours that is ground gives its dust.
     */
    @GameTest(template = "empty")
    public static void onlyTheTestPacksGroundBlocksWithNoRockDustAreFound(GameTestHelper helper) {
        java.util.List<String> gaps = com.voidreclaimer.registry.DatapackChecks.rockDustGaps();
        java.util.List<String> meant = java.util.List.of(
                "Block minecraft:packed_mud is ground to dust (#void_reclaimer:asteroid_blocks) but has no rock_dust entry, so grinding it gives no dust",
                "Block minecraft:mud_bricks is ground to dust (#void_reclaimer:asteroid_blocks) but has no rock_dust entry, so grinding it gives no dust");
        if (!java.util.Set.copyOf(gaps).equals(java.util.Set.copyOf(meant)) || gaps.size() != meant.size()) {
            helper.fail("the ground blocks with no rock_dust: " + String.join("; ", gaps));
        }
        helper.succeed();
    }

    /**
     * {@code debug datapack} runs the same check again from the chat ({@link com.voidreclaimer.debug.DatapackReadout}): through the
     * command itself, it counts the test pack's seven dangling ids, says each as the check does, and returns the count.
     */
    @GameTest(template = "empty")
    public static void debugDatapackSaysTheIdsTheStartUpCheckFinds(GameTestHelper helper) {
        net.minecraft.server.MinecraftServer server = helper.getLevel().getServer();
        java.util.List<String> said = new java.util.ArrayList<>();
        net.minecraft.commands.CommandSource sink = new net.minecraft.commands.CommandSource() {
            @Override
            public void sendSystemMessage(net.minecraft.network.chat.Component message) {
                said.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        int count;
        try {
            count = server.getCommands().getDispatcher().execute("void_reclaimer debug datapack",
                    server.createCommandSourceStack().withSource(sink).withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException("debug datapack did not run: " + e.getMessage());
        }
        java.util.List<String> problems = com.voidreclaimer.registry.DatapackChecks.problems(server);
        java.util.List<String> meant = new java.util.ArrayList<>(java.util.List.of("7 ids in the loaded data name nothing (the recipes and"
                + " loot tables as of the last /reload, the other data as the world loaded):"));
        problems.forEach(problem -> meant.add("  " + problem));
        helper.assertTrue(problems.size() == 7, "the check found " + problems.size() + " ids, not the test pack's seven");
        helper.assertTrue(said.equals(meant), "debug datapack said: " + String.join(" | ", said));
        helper.assertTrue(count == 7, "debug datapack returned " + count + ", not 7");
        helper.succeed();
    }

    /**
     * A crash asks addons about each block through {@code ShipCrashEvent}. A handler that throws costs only itself: the block
     * breaks as if no addon had answered, and nothing reaches the tick that worked out the crash. One that cancels still keeps
     * its block.
     */
    @GameTest(template = "empty")
    public static void aThrowingCrashListenerCostsOnlyItself(GameTestHelper helper) {
        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(405_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            net.minecraft.server.level.ServerLevel space = TestPlayers.deepSpace(helper);
            net.minecraft.core.BlockPos keptAt = pos.east(2);
            space.setBlock(pos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            space.setBlock(keptAt, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            java.util.function.Consumer<com.voidreclaimer.api.event.ShipCrashEvent> keeper = event -> {
                if (event.getPos().equals(keptAt)) {
                    event.setCanceled(true);
                }
            };
            TestEventListeners.CRASH_THROWS.add(pos);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(keeper);
            try {
                com.voidreclaimer.ship.ShipCrash.breakBlock(space, pos, 12.0);
                com.voidreclaimer.ship.ShipCrash.breakBlock(space, keptAt, 12.0);
                helper.assertTrue(space.getBlockState(pos).isAir(), "a throwing listener kept the block from breaking");
                helper.assertTrue(!space.getBlockState(keptAt).isAir(), "a cancelled crash broke its block");
            } finally {
                TestEventListeners.CRASH_THROWS.remove(pos);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(keeper);
                space.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(keptAt, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(4))
                        .forEach(net.minecraft.world.entity.Entity::discard);
            }
            helper.succeed();
        });
    }

    /**
     * {@code ShipCrashEvent} says what the hit would do to its block (the owner's yes of 2026-11-19, {@code n1117k-crash-event-stages}),
     * as the test listener hears it: a whole gondola hull (hardness 1.5) hit at 1.6 would wear one stage and stay, at 3.3 three and stay,
     * with no limit four (past failing) and break; a failing one hit at 0.4 would wear one stage and still break; stone, which does not
     * wear, has no stages and breaks. The stages are the hit's own, before a {@code BlockWearEvent} listener changes them: a block
     * whose wear an addon doubles is told one stage and stays, and then wears two.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrashEventSaysWhetherTheHitWearsItsBlockOrBreaksIt(GameTestHelper helper) {
        net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(405_600, 80, 0);
        TestAreas.inLoadedArea(helper, at, 5, () -> {
            net.minecraft.server.level.ServerLevel space = TestPlayers.deepSpace(helper);
            net.minecraft.core.BlockPos hit16 = at;
            net.minecraft.core.BlockPos hit33 = at.east(2);
            net.minecraft.core.BlockPos hitAll = at.east(4);
            net.minecraft.core.BlockPos failing = at.west(2);
            net.minecraft.core.BlockPos stone = at.west(4);
            net.minecraft.core.BlockPos doubled = at.north(2);
            java.util.List<net.minecraft.core.BlockPos> tracked = java.util.List.of(hit16, hit33, hitAll, failing, stone, doubled);
            try {
                net.minecraft.world.level.block.state.BlockState whole = com.voidreclaimer.registry.ModBlocks.GONDOLA_HULL.get().defaultBlockState();
                for (net.minecraft.core.BlockPos pos : tracked) {
                    TestEventListeners.CRASH_TOLD.put(pos.immutable(), new java.util.concurrent.CopyOnWriteArrayList<>());
                }
                TestEventListeners.WEAR_DOUBLED.add(doubled);
                for (net.minecraft.core.BlockPos pos : List.of(hit16, hit33, hitAll, doubled)) {
                    space.setBlock(pos, whole, 3);
                }
                space.setBlock(failing, whole.setValue(com.voidreclaimer.api.blockwear.BlockWearStage.STAGE, com.voidreclaimer.api.blockwear.BlockWearStage.FAILING), 3);
                space.setBlock(stone, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);

                com.voidreclaimer.ship.ShipCrash.hit(space, hit16, 10.0, 1.6);
                com.voidreclaimer.ship.ShipCrash.hit(space, hit33, 10.0, 3.3);
                com.voidreclaimer.ship.ShipCrash.breakBlock(space, hitAll, 10.0);
                com.voidreclaimer.ship.ShipCrash.hit(space, failing, 10.0, 0.4);
                com.voidreclaimer.ship.ShipCrash.hit(space, stone, 10.0, 10.0);
                com.voidreclaimer.ship.ShipCrash.hit(space, doubled, 10.0, 1.6);

                helper.assertTrue(told(hit16).equals(List.of("1 stays")) && stageOf(space, hit16) == com.voidreclaimer.api.blockwear.BlockWearStage.WORN,
                        "a hit of 1.6 on a whole hull was told " + told(hit16) + " and left " + space.getBlockState(hit16));
                helper.assertTrue(told(hit33).equals(List.of("3 stays")) && stageOf(space, hit33) == com.voidreclaimer.api.blockwear.BlockWearStage.FAILING,
                        "a hit of 3.3 on a whole hull was told " + told(hit33) + " and left " + space.getBlockState(hit33));
                helper.assertTrue(told(hitAll).equals(List.of("4 breaks")) && space.getBlockState(hitAll).isAir(),
                        "a hit with no limit on a whole hull was told " + told(hitAll) + " and left " + space.getBlockState(hitAll));
                helper.assertTrue(told(failing).equals(List.of("1 breaks")) && space.getBlockState(failing).isAir(),
                        "a hit of 0.4 on a failing hull was told " + told(failing) + " and left " + space.getBlockState(failing));
                helper.assertTrue(told(stone).equals(List.of("0 breaks")) && space.getBlockState(stone).isAir(),
                        "a hit on stone was told " + told(stone) + " and left " + space.getBlockState(stone));
                helper.assertTrue(told(doubled).equals(List.of("1 stays")) && stageOf(space, doubled) == com.voidreclaimer.api.blockwear.BlockWearStage.DAMAGED,
                        "a hit on a block whose wear an addon doubles was told " + told(doubled) + " and left " + space.getBlockState(doubled));
                helper.succeed();
            } finally {
                TestEventListeners.WEAR_DOUBLED.remove(doubled);
                tracked.forEach(TestEventListeners.CRASH_TOLD::remove);
                for (net.minecraft.core.BlockPos pos : tracked) {
                    space.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(8))
                        .forEach(net.minecraft.world.entity.Entity::discard);
            }
        });
    }

    /** What the test listener heard of the crashes at {@code pos}: see {@code TestEventListeners.CRASH_TOLD}. */
    private static List<String> told(net.minecraft.core.BlockPos pos) {
        return List.copyOf(TestEventListeners.CRASH_TOLD.get(pos));
    }

    private static int stageOf(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos) {
        return com.voidreclaimer.api.blockwear.BlockWearStage.of(level.getBlockState(pos));
    }
}
