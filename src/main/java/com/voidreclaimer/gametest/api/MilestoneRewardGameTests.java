package com.voidreclaimer.gametest.api;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.blueprint.BlueprintFiles;
import com.voidreclaimer.blueprint.PackSchematics;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.BlueprintFilePayload;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What a milestone gives ({@code replicator/MilestoneRewards}), by the test pack's {@code void_reclaimer_test:rewarded}, whose loot table gives
 * three named echo shards and a Create schematic of the pack's own structure; and what Starship gives.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MilestoneRewardGameTests {
    private static final ResourceKey<Milestone> REWARDED = ResourceKey.create(VoidReclaimerRegistries.MILESTONE,
            ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "rewarded"));
    private static final ResourceLocation BOX = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "relic/test_box");

    private MilestoneRewardGameTests() {}

    /** Takes the milestone away, as {@code /void_reclaimer milestone revoke} does. */
    private static void revoke(ServerPlayer player, ResourceKey<Milestone> milestone) {
        ReplicatorData data = Replicator.data(player);
        List<ResourceKey<Milestone>> left = new ArrayList<>(data.unlocked());
        left.remove(milestone);
        Replicator.store(player, new ReplicatorData(data.jobs(), data.buffer(), left, data.blocksPlaced(), data.itemsMade(), data.dimensionsVisited()));
    }

    /** How many shards and schematics of {@code structure} are among {@code stacks}: "3 shards, 1 schematics". */
    private static String count(Iterable<ItemStack> stacks, ResourceLocation structure) {
        int shards = 0;
        int schematics = 0;
        for (ItemStack stack : stacks) {
            shards += stack.is(Items.ECHO_SHARD) ? stack.getCount() : 0;
            schematics += stack.is(AllItems.SCHEMATIC.get()) && structure.equals(PackSchematics.structure(stack)) ? stack.getCount() : 0;
        }
        return shards + " shards, " + schematics + " schematics";
    }

    /** Reached twice, with the milestone taken away between, and after a log-out and back in, it has given once. */
    @GameTest(template = "empty")
    public static void aMilestoneGivesItsRewardOnce(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 0.5);
        try {
            player.getInventory().clearContent();
            Replicator.grant(player, REWARDED);
            String first = count(player.getInventory().items, BOX);
            revoke(player, REWARDED);
            helper.assertTrue(!Replicator.data(player).isUnlocked(REWARDED), "the milestone was not taken away");
            Replicator.grant(player, REWARDED);
            String again = count(player.getInventory().items, BOX);
            player = TestPlayers.rejoin(helper, player);
            String back = count(player.getInventory().items, BOX);
            helper.assertTrue(first.equals("3 shards, 1 schematics"), "the milestone gave " + first);
            helper.assertTrue(again.equals(first), "reached again it left " + again);
            helper.assertTrue(back.equals(first), "after a log-in the player has " + back);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** A save whose milestone was reached before it gave anything: the log-in gives it. */
    @GameTest(template = "empty")
    public static void aLogInGivesWhatAnEarlierMilestoneOwes(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 100.5);
        try {
            player.getInventory().clearContent();
            Replicator.store(player, Replicator.data(player).withUnlocked(REWARDED)); // as a save from before the reward holds it: no event
            String before = count(player.getInventory().items, BOX);
            player = TestPlayers.rejoin(helper, player);
            String after = count(player.getInventory().items, BOX);
            helper.assertTrue(before.equals("0 shards, 0 schematics"), "before the log-in the player had " + before);
            helper.assertTrue(after.equals("3 shards, 1 schematics"), "the log-in gave " + after);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** With a full inventory, in survival and in creative, the reward waits in the Replicator's output, nothing is dropped, and Collect brings it. */
    @GameTest(template = "empty")
    public static void aRewardWithNoRoomWaitsInTheReplicator(GameTestHelper helper) {
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 200.5);
            try {
                player.setGameMode(mode);
                for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
                    player.getInventory().items.set(slot, new ItemStack(Items.COBBLESTONE, 64));
                }
                Replicator.grant(player, REWARDED);
                String waits = count(Replicator.data(player).buffer(), BOX);
                int dropped = player.serverLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8)).size();
                player.getInventory().items.set(3, ItemStack.EMPTY);
                player.getInventory().items.set(4, ItemStack.EMPTY);
                Replicator.collect(player);
                String got = count(player.getInventory().items, BOX);
                helper.assertTrue(waits.equals("3 shards, 1 schematics"), mode + ": with no room the Replicator's output holds " + waits);
                helper.assertTrue(dropped == 0, mode + ": " + dropped + " items were dropped");
                helper.assertTrue(got.equals("3 shards, 1 schematics"), mode + ": Collect brought " + got);
            } finally {
                TestPlayers.remove(player);
            }
        }
        helper.succeed();
    }

    /** Starship gives one Create schematic of the first ship, named, not placed yet, knowing the ship's size. */
    @GameTest(template = "empty")
    public static void starshipGivesTheFirstShipsSchematic(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 300.5);
        try {
            player.getInventory().clearContent();
            Replicator.grant(player, Milestones.STARSHIP);
            List<ItemStack> got = player.getInventory().items.stream().filter(stack -> stack.is(AllItems.SCHEMATIC.get())).toList();
            helper.assertTrue(got.size() == 1 && got.getFirst().getCount() == 1, "Starship gave " + got);
            ItemStack ship = got.getFirst();
            helper.assertTrue(VoidReclaimer.id("first_ship").equals(PackSchematics.structure(ship)), "it is of " + PackSchematics.structure(ship));
            helper.assertTrue(Boolean.FALSE.equals(ship.get(AllDataComponents.SCHEMATIC_DEPLOYED)), "it is placed already");
            helper.assertTrue(new Vec3i(11, 4, 10).equals(ship.get(AllDataComponents.SCHEMATIC_BOUNDS)), "its size is " + ship.get(AllDataComponents.SCHEMATIC_BOUNDS));
            helper.assertTrue(ship.getHoverName().getString().equals("First Vessel"), "it is named " + ship.getHoverName().getString());
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** The outline a client shows comes from the server: a player who carries the schematic is sent the whole structure, one who doesn't is not. */
    @GameTest(template = "empty")
    public static void theFirstShipsPlanIsSentToWhoCarriesIt(GameTestHelper helper) throws java.io.IOException {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_689_500.5, 80, 400.5);
        try {
            player.getInventory().clearContent();
            ResourceLocation ship = VoidReclaimer.id("first_ship");
            TestPlayers.Recorder sent = TestPlayers.record(player, BlueprintFilePayload.Data.TYPE);
            BlueprintFiles.answer(player, PackSchematics.owner(ship), PackSchematics.file(ship));
            int without = sent.lastSent(BlueprintFilePayload.Data.class).bytes().length;
            Replicator.grant(player, Milestones.STARSHIP);
            BlueprintFiles.answer(player, PackSchematics.owner(ship), PackSchematics.file(ship));
            byte[] bytes = sent.lastSent(BlueprintFilePayload.Data.class).bytes();
            helper.assertTrue(without == 0, "a player without the schematic was sent " + without + " bytes");
            helper.assertTrue(bytes.length > 0, "the plan was refused to a player who carries it");
            var plan = new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate();
            plan.load(helper.getLevel().holderLookup(net.minecraft.core.registries.Registries.BLOCK),
                    net.minecraft.nbt.NbtIo.readCompressed(new java.io.ByteArrayInputStream(bytes), net.minecraft.nbt.NbtAccounter.unlimitedHeap()));
            helper.assertTrue(new Vec3i(11, 4, 10).equals(plan.getSize()), "the plan sent is " + plan.getSize());
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
