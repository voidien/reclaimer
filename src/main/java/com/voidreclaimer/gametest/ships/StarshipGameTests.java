package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorLogic;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 10: the Starship milestone (one item from each nebula chain) and the Ship section recipes it unlocks. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StarshipGameTests {
    private StarshipGameTests() {}

    private static final ResourceLocation SHIP_KEEL = VoidReclaimer.id("replicator/ship_keel");
    private static final ResourceLocation SHIP_CORE_KIT = VoidReclaimer.id("replicator/ship_core_kit");
    private static final ResourceLocation SHUTTLE_HULL = VoidReclaimer.id("replicator/shuttle_hull");
    private static final ResourceLocation SHUTTLE_KIT = VoidReclaimer.id("replicator/shuttle_core_kit");
    private static final ResourceLocation COLOSSUS_TORSO = VoidReclaimer.id("replicator/colossus_torso");
    private static final ResourceLocation COLOSSUS_KIT = VoidReclaimer.id("replicator/colossus_core_kit");

    private static void give(ServerPlayer player, net.minecraft.world.item.Item item) {
        player.getInventory().add(new ItemStack(item));
    }

    private static void give(ServerPlayer player, net.minecraft.world.item.Item item, int count) {
        player.getInventory().add(new ItemStack(item, count));
    }

    private static void take(ServerPlayer player, net.minecraft.world.item.Item item) {
        player.getInventory().clearOrCountMatchingItems(stack -> stack.is(item), -1, player.inventoryMenu.getCraftSlots());
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void starshipNeedsOneItemFromEveryChainEvenIfLaterGivenAway(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 88_000.5, 80, 0.5);
        try {
            // Starship follows Expansion (starshipWaitsForExpansion); this test is about the four chains.
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.EXPANSION));
            Replicator.checkMilestones(player);
            give(player, ModMaterials.COOLANT_FRAME_PLATE.get());
            Replicator.checkMilestones(player);
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.STARSHIP), "unlocked with one chain");

            // Made once is made: the plate may leave the inventory (into a machine, a build) and still count.
            take(player, ModMaterials.COOLANT_FRAME_PLATE.get());
            give(player, ModMaterials.CARBON_COMPOSITE_PLATE.get());
            give(player, ModMaterials.HIGH_EFFICIENCY_SOLAR_CELL.get());
            Replicator.checkMilestones(player);
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.STARSHIP), "unlocked with three chains");
            helper.assertTrue(Replicator.data(player).itemsMade().contains(VoidReclaimer.id("coolant_frame_plate")), "coolant plate forgotten");

            give(player, ModMaterials.MICRO_ALLOY_SHEET.get());
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.STARSHIP), "not unlocked with all four chains");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void shipRecipesWaitForTheStarshipMilestone(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 88_020.5, 80, 0.5);
        try {
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.EXPANSION));
            Replicator.checkMilestones(player);
            player.setData(ModAttachments.DUST, DustData.of(1000, 1000, 1000, 1000));
            helper.assertTrue(Replicator.queue(player, SHIP_KEEL) == ReplicatorLogic.QueueResult.LOCKED, "keel unlocked before the milestone");
            helper.assertTrue(Replicator.queue(player, SHIP_CORE_KIT) == ReplicatorLogic.QueueResult.LOCKED, "core kit unlocked before the milestone");
            helper.assertTrue(Replicator.queue(player, SHUTTLE_HULL) == ReplicatorLogic.QueueResult.LOCKED, "shuttle hull unlocked before the milestone");
            helper.assertTrue(Replicator.queue(player, SHUTTLE_KIT) == ReplicatorLogic.QueueResult.LOCKED, "shuttle kit unlocked before the milestone");
            helper.assertTrue(Replicator.queue(player, COLOSSUS_TORSO) == ReplicatorLogic.QueueResult.LOCKED, "colossus torso unlocked before the milestone");
            helper.assertTrue(Replicator.queue(player, COLOSSUS_KIT) == ReplicatorLogic.QueueResult.LOCKED, "colossus kit unlocked before the milestone");

            give(player, ModMaterials.COOLANT_FRAME_PLATE.get());
            give(player, ModMaterials.CARBON_COMPOSITE_PLATE.get());
            give(player, ModMaterials.HIGH_EFFICIENCY_SOLAR_CELL.get());
            give(player, ModMaterials.MICRO_ALLOY_SHEET.get());
            Replicator.checkMilestones(player);
            // The sections take components (a keel 8 plates and a power cell, the kit the sum of its three, a shuttle hull 6 plates and a cell).
            give(player, ModMaterials.PLATE.get(), 8);
            give(player, ModMaterials.POWER_CELL.get(), 1);
            helper.assertTrue(Replicator.queue(player, SHIP_KEEL) == ReplicatorLogic.QueueResult.QUEUED, "keel still locked");
            give(player, ModMaterials.PLATE.get(), 10);
            give(player, ModMaterials.POWER_CELL.get(), 1);
            give(player, ModMaterials.CIRCUIT.get(), 3);
            helper.assertTrue(Replicator.queue(player, SHIP_CORE_KIT) == ReplicatorLogic.QueueResult.QUEUED, "core kit still locked");
            give(player, ModMaterials.PLATE.get(), 6);
            give(player, ModMaterials.POWER_CELL.get(), 1);
            helper.assertTrue(Replicator.queue(player, SHUTTLE_HULL) == ReplicatorLogic.QueueResult.QUEUED, "shuttle hull still locked");
            // The Colossus's torso takes 6 plates and a cell, its kit 10 plates, a cell and 2 circuits (the sum of the torso, the pelvis and the head).
            give(player, ModMaterials.PLATE.get(), 6);
            give(player, ModMaterials.POWER_CELL.get(), 1);
            helper.assertTrue(Replicator.queue(player, COLOSSUS_TORSO) == ReplicatorLogic.QueueResult.QUEUED, "colossus torso still locked");
            give(player, ModMaterials.PLATE.get(), 10);
            give(player, ModMaterials.POWER_CELL.get(), 1);
            give(player, ModMaterials.CIRCUIT.get(), 2);
            helper.assertTrue(Replicator.queue(player, COLOSSUS_KIT) == ReplicatorLogic.QueueResult.QUEUED, "colossus kit still locked");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** Starship follows Expansion (the owner's answer of 2026-11-02), and both can come in the same check. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void starshipWaitsForExpansion(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 88_200.5, 80, 0.5);
        try {
            give(player, ModMaterials.COOLANT_FRAME_PLATE.get());
            give(player, ModMaterials.CARBON_COMPOSITE_PLATE.get());
            give(player, ModMaterials.HIGH_EFFICIENCY_SOLAR_CELL.get());
            give(player, ModMaterials.MICRO_ALLOY_SHEET.get());
            Replicator.checkMilestones(player);
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.STARSHIP), "Starship with all four plates and no Expansion");
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.FIRST_STRUCTURE));
            player.setData(ModAttachments.DUST_COLLECTED, DustData.of(Milestones.EXPANSION_DUST, 0, 0, 0));
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.EXPANSION), "Expansion with 200 of one kind gathered");
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.STARSHIP), "Starship did not follow Expansion in the same check");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** all_of, milestone_reached and dust_collected's of_one_kind, from a datapack: a pack's milestone can follow another one. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void datapackMilestonesCanFollowOthers(GameTestHelper helper) {
        ResourceKey<com.voidreclaimer.api.milestone.Milestone> follower = ResourceKey.create(
                com.voidreclaimer.api.VoidReclaimerRegistries.MILESTONE, ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "follower"));
        ServerPlayer first = TestPlayers.survivalInDeepSpace(helper, 88_220.5, 80, 0.5);
        ServerPlayer second = TestPlayers.survivalInDeepSpace(helper, 88_240.5, 80, 0.5);
        try {
            first.setData(ModAttachments.DUST_COLLECTED, DustData.of(30, 0, 0, 0));
            Replicator.checkMilestones(first);
            helper.assertFalse(Replicator.data(first).isUnlocked(follower), "followed a milestone it had not reached");
            give(first, Items.STICK);
            give(first, Items.FLINT);
            Replicator.checkMilestones(first);
            helper.assertTrue(Replicator.data(first).isUnlocked(follower), "did not follow toolmaker in the same check");

            second.setData(ModAttachments.DUST_COLLECTED, DustData.of(20, 20, 0, 0));
            give(second, Items.STICK);
            give(second, Items.FLINT);
            Replicator.checkMilestones(second);
            helper.assertFalse(Replicator.data(second).isUnlocked(follower), "40 over two kinds counted as 30 of one");
            helper.succeed();
        } finally {
            TestPlayers.remove(first);
            TestPlayers.remove(second);
        }
    }

    /** The GameTest datapack adds a milestone with the same criterion type: addons can ask for any items. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void datapackMilestonesCanAskForAnyItems(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 88_040.5, 80, 0.5);
        try {
            ResourceKey<com.voidreclaimer.api.milestone.Milestone> toolmaker = ResourceKey.create(
                    com.voidreclaimer.api.VoidReclaimerRegistries.MILESTONE, ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "toolmaker"));
            give(player, Items.STICK);
            Replicator.checkMilestones(player);
            helper.assertFalse(Replicator.data(player).isUnlocked(toolmaker), "unlocked with only a stick");
            give(player, Items.FLINT);
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(toolmaker), "datapack items_made milestone not reached");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** The Titan's sections and Core Mk IV wait for the Titan milestone (a Dyson tier for now); Core Mk III waits for the Starship. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void titanAndCoreRecipesWaitForTheirMilestones(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 88_060.5, 80, 0.5);
        try {
            Replicator.checkMilestones(player);
            player.setData(ModAttachments.DUST, DustData.of(100_000, 100_000, 100_000, 100_000));
            for (String recipe : java.util.List.of("titan_saucer", "titan_nacelle", "titan_core_kit", "core_mk4", "core_mk3")) {
                helper.assertTrue(Replicator.queue(player, VoidReclaimer.id("replicator/" + recipe)) == ReplicatorLogic.QueueResult.LOCKED,
                        recipe + " unlocked too early");
            }
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.STARSHIP));
            // Core Mk III takes a superconductor, a circuit and 2 plates (components, step 4b).
            give(player, com.voidreclaimer.registry.ModMaterials.SUPERCONDUCTOR.get());
            give(player, com.voidreclaimer.registry.ModMaterials.CIRCUIT.get());
            player.getInventory().add(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.PLATE.get(), 2));
            helper.assertTrue(Replicator.queue(player, VoidReclaimer.id("replicator/core_mk3")) == ReplicatorLogic.QueueResult.QUEUED, "Core Mk III still locked");
            helper.assertTrue(Replicator.queue(player, VoidReclaimer.id("replicator/titan_saucer")) == ReplicatorLogic.QueueResult.LOCKED,
                    "the Starship milestone must not open the Titan");
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.DYSON_TIER_3));
            helper.assertTrue(Replicator.queue(player, VoidReclaimer.id("replicator/titan_saucer")) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "a Titan saucer took no Void Alloy");
            player.getInventory().add(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.VOID_ALLOY.get(), 10));
            helper.assertTrue(Replicator.queue(player, VoidReclaimer.id("replicator/titan_saucer")) == ReplicatorLogic.QueueResult.QUEUED, "Titan saucer still locked");
            helper.assertTrue(Replicator.queue(player, VoidReclaimer.id("replicator/core_mk4")) == ReplicatorLogic.QueueResult.QUEUED, "Core Mk IV still locked");
            helper.assertTrue(player.getInventory().countItem(com.voidreclaimer.registry.ModMaterials.VOID_ALLOY.get()) == 0, "the jobs left Void Alloy behind");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** The last tier is built from what the giants hold. The recipes are data, so this reads what really loaded. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void everyTopTierPartTakesVoidAlloy(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        for (String name : java.util.List.of("core_mk4", "solar_core_mk4", "titan_saucer", "titan_neck", "titan_bridge", "titan_sensor_array", "titan_deflector",
                "titan_bay_door", "titan_pylon", "titan_nacelle", "titan_core_kit")) {
            var recipe = (com.voidreclaimer.replicator.ReplicatorRecipe) recipes.byKey(VoidReclaimer.id("replicator/" + name)).orElseThrow().value();
            helper.assertTrue(recipe.inputs().stream().anyMatch(input -> input.test(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.VOID_ALLOY.get(), input.count()))),
                    name + " takes no Void Alloy: " + recipe.inputs());
        }
        helper.succeed();
    }
}
