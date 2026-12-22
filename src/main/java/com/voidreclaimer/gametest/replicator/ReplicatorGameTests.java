package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.control.LinkOutboxGameTests;
import com.voidreclaimer.network.ReplicatorActionPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import com.voidreclaimer.replicator.ReplicatorJob;
import com.voidreclaimer.replicator.ReplicatorLogic;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.salvage.Salvage;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 4a: Replicator queue, milestones, output buffer, and the Salvage Tool, against the datagen recipes. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ReplicatorGameTests {
    private static final ResourceLocation SCAFFOLD = VoidReclaimer.id("replicator/scaffold");
    private static final ResourceLocation SALVAGE_TOOL = VoidReclaimer.id("replicator/salvage_tool");
    private static final ResourceLocation DRONE_KIT = VoidReclaimer.id("replicator/drone_kit");
    /** Scaffold recipe: 5 s build. */
    private static final int SCAFFOLD_TICKS = 100;

    private ReplicatorGameTests() {}

    @GameTest(template = "empty")
    public static void queuedJobsCanBeReorderedButTheRunningOneStays(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 99_000.5, 80, 0.5);
        try {
            Replicator.checkMilestones(player);
            player.setData(ModAttachments.DUST, DustData.of(100, 100, 0, 0));
            ResourceLocation thruster = VoidReclaimer.id("replicator/thruster_mk1");
            ResourceLocation rotor = VoidReclaimer.id("replicator/rotor_arm");
            helper.assertTrue(Replicator.queue(player, SCAFFOLD) == ReplicatorLogic.QueueResult.QUEUED, "queue 1");
            helper.assertTrue(Replicator.queue(player, thruster) == ReplicatorLogic.QueueResult.QUEUED, "queue 2");
            helper.assertTrue(Replicator.queue(player, rotor) == ReplicatorLogic.QueueResult.QUEUED, "queue 3");
            helper.assertFalse(Replicator.move(player, 0, 2), "the running job moved");
            helper.assertFalse(Replicator.move(player, 1, 1), "a move to the same place changed the queue");
            helper.assertTrue(Replicator.move(player, 2, 1), "a waiting job could not be moved up");
            var jobs = Replicator.data(player).jobs();
            helper.assertTrue(jobs.get(0).recipe().equals(SCAFFOLD) && jobs.get(1).recipe().equals(rotor) && jobs.get(2).recipe().equals(thruster),
                    "order after the move: " + jobs.stream().map(j -> j.recipe().getPath()).toList());
            helper.assertTrue(jobs.get(0).progress() == Replicator.data(player).jobs().get(0).progress(), "the running job lost progress");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty")
    public static void awakeningUnlocksStarterDesigns(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 40_000.5, 80, 0.5);
        try {
            TestPlayers.notYetAwake(player);
            helper.assertTrue(Replicator.queue(player, SCAFFOLD) == ReplicatorLogic.QueueResult.LOCKED, "scaffold unlocked before awakening");
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.AWAKENING), "awakening not granted");
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.FIRST_DUST), "first dust granted without dust");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty")
    public static void firstDustUnlocksSalvageTool(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 41_000.5, 80, 0.5);
        try {
            Replicator.checkMilestones(player);
            player.setData(ModAttachments.DUST, DustData.of(50, 50, 0, 0));
            // Held dust (a gift, say) isn't first dust: only dust gathered from a cloud or by drilling counts.
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.queue(player, SALVAGE_TOOL) == ReplicatorLogic.QueueResult.LOCKED, "salvage tool unlocked by held dust");
            player.setData(ModAttachments.DUST_COLLECTED, DustData.of(50, 50, 0, 0));
            // Gathering alone doesn't unlock until the milestone check runs.
            helper.assertTrue(Replicator.queue(player, SALVAGE_TOOL) == ReplicatorLogic.QueueResult.LOCKED, "salvage tool unlocked too early");
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.queue(player, SALVAGE_TOOL) == ReplicatorLogic.QueueResult.QUEUED, "salvage tool not unlocked by first dust");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * A job whose results are all a gone mod's (kept as saved) waits behind the job that can be made, keeping what it took, and is still
     * there once that job is done; a cancel gives back what it took (i146).
     */
    @GameTest(template = "empty")
    public static void aJobFromAGoneModWaitsBehindTheOthers(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 43_000.5, 80, 600.5);
        try {
            player.setData(ModAttachments.DUST, DustData.of(1, 1, 0, 0));
            net.minecraft.nbt.CompoundTag gone = com.voidreclaimer.debug.UnreadReadout.unreadableItem(false);
            ReplicatorJob waiting = new ReplicatorJob(VoidReclaimer.id("replicator/gone"), java.util.List.of(), DustCost.of(4, 3, 0, 0),
                    java.util.List.of(new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 3)), java.util.Optional.empty(), 0, 20,
                    java.util.List.of(gone), java.util.List.of()).withId(11);
            ReplicatorJob ready = new ReplicatorJob(VoidReclaimer.id("replicator/stone"), java.util.List.of(new ItemStack(net.minecraft.world.item.Items.STONE, 2)),
                    DustCost.NONE, java.util.List.of(), java.util.Optional.empty(), 18, 20).withId(12);
            Replicator.store(player, Replicator.data(player).withJobs(java.util.List.of(waiting, ready)));
            player.doTick();
            helper.assertTrue(Replicator.data(player).jobs().stream().map(ReplicatorJob::id).toList().equals(java.util.List.of(12, 11)),
                    "the waiting job didn't go behind: " + Replicator.data(player).jobs());
            for (int i = 0; i < 6; i++) {
                player.doTick();
            }
            String facts = "queue " + Replicator.data(player).jobs() + ", dust " + player.getData(ModAttachments.DUST) + ", iron "
                    + countOf(player, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT)) + ", stone " + countOf(player, new ItemStack(net.minecraft.world.item.Items.STONE));
            helper.assertTrue(countOf(player, new ItemStack(net.minecraft.world.item.Items.STONE)) == 2, "the job behind it was not made: " + facts);
            java.util.List<ReplicatorJob> left = Replicator.data(player).jobs();
            helper.assertTrue(left.size() == 1 && left.get(0).id() == 11 && left.get(0).unreadResults().size() == 1,
                    "the waiting job didn't stay, with its gone result: " + facts);
            helper.assertTrue(countOf(player, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT)) == 0
                    && Math.abs(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) - 1f) < 1e-4, "it gave back what it took: " + facts);
            helper.assertTrue(Replicator.cancel(player, 0), "no cancel");
            helper.assertTrue(countOf(player, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT)) == 3
                    && Math.abs(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) - 5f) < 1e-4,
                    "a cancel didn't give back what it took: dust " + player.getData(ModAttachments.DUST));
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * A job that makes nothing at all, readable or not, can never finish: it gives back the dust and items it took, as a cancel does,
     * when it reaches the front. (One whose results are a gone mod's waits instead, above.)
     */
    @GameTest(template = "empty")
    public static void anUnreadableJobGivesBackWhatItTook(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 42_000.5, 80, 600.5);
        try {
            player.setData(ModAttachments.DUST, DustData.of(1, 1, 0, 0));
            ReplicatorJob unreadable = new ReplicatorJob(VoidReclaimer.id("replicator/gone"), java.util.List.of(), DustCost.of(4, 3, 0, 0),
                    java.util.List.of(new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 3)), java.util.Optional.empty(), 10, 20);
            Replicator.store(player, Replicator.data(player).withJobs(java.util.List.of(unreadable)));
            player.doTick();
            DustData dust = player.getData(ModAttachments.DUST);
            String facts = "queue " + Replicator.data(player).jobs() + ", dust " + dust + ", iron " + countOf(player, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
            helper.assertTrue(Replicator.data(player).jobs().isEmpty(), "the unreadable job is still queued: " + facts);
            helper.assertTrue(Math.abs(dust.get(DustKinds.METALLIC) - 5f) < 1e-4 && Math.abs(dust.get(DustKinds.SILICATE) - 4f) < 1e-4,
                    "its dust was not given back: " + facts);
            helper.assertTrue(countOf(player, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT)) == 3, "its items were not given back: " + facts);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty")
    public static void replicatingScaffoldTakesDustTimeAndDelivers(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 42_000.5, 80, 0.5);
        try {
            Replicator.checkMilestones(player);
            player.setData(ModAttachments.DUST, DustData.of(0, 10, 0, 0));
            helper.assertTrue(Replicator.queue(player, SCAFFOLD) == ReplicatorLogic.QueueResult.QUEUED, "queue failed");
            helper.assertTrue(Math.abs(player.getData(ModAttachments.DUST).get(DustKinds.SILICATE) - 2f) < 1e-4, "dust not taken on queue");
            helper.assertTrue(Replicator.queue(player, SCAFFOLD) == ReplicatorLogic.QueueResult.NOT_ENOUGH_DUST, "queued without enough dust");

            for (int i = 0; i < SCAFFOLD_TICKS - 1; i++) {
                player.doTick();
            }
            helper.assertTrue(countOf(player, ModItems.SCAFFOLD.get().getDefaultInstance()) == 0, "delivered too early");
            player.doTick();
            player.doTick();
            helper.assertTrue(countOf(player, ModItems.SCAFFOLD.get().getDefaultInstance()) == 8, "8 scaffold not delivered");
            helper.assertTrue(Replicator.data(player).jobs().isEmpty(), "job not removed");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty")
    public static void lowPowerPausesTheReplicator(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 43_000.5, 80, 0.5);
        try {
            Replicator.checkMilestones(player);
            player.setData(ModAttachments.DUST, DustData.of(0, 8, 0, 0));
            Replicator.queue(player, SCAFFOLD);
            EnergyData energy = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new EnergyData(0.01f, energy.capacity(), true));
            for (int i = 0; i < 40; i++) {
                player.doTick();
            }
            helper.assertTrue(Replicator.data(player).jobs().get(0).progress() == 0, "worked in low power");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * The screen names the job it cancels or moves (review 2026-11-06, "Replicator cancel can hit the wrong job"; i186, a per-job id): a
     * click on a queue that has moved on since, such as a double-click or the job ahead finishing, acts on the job the screen showed,
     * wherever it is now, or does nothing; never on the job behind it, even one of the same recipe.
     */
    @GameTest(template = "empty")
    public static void aCancelOrMoveNamesItsOwnJobWhereverTheQueueMovedIt(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 99_500.5, 80, 0.5);
        try {
            Replicator.checkMilestones(player);
            player.setData(ModAttachments.DUST, DustData.of(100, 100, 0, 0));
            ResourceLocation thruster = VoidReclaimer.id("replicator/thruster_mk1");
            ResourceLocation rotor = VoidReclaimer.id("replicator/rotor_arm");
            helper.assertTrue(Replicator.queue(player, SCAFFOLD) == ReplicatorLogic.QueueResult.QUEUED, "queue 1");
            helper.assertTrue(Replicator.queue(player, thruster) == ReplicatorLogic.QueueResult.QUEUED, "queue 2");
            helper.assertTrue(Replicator.queue(player, rotor) == ReplicatorLogic.QueueResult.QUEUED, "queue 3");
            List<ReplicatorJob> seen = Replicator.data(player).jobs();
            helper.assertTrue(seen.stream().mapToInt(ReplicatorJob::id).distinct().count() == 3
                    && seen.stream().noneMatch(job -> job.id() == ReplicatorJob.NO_ID), "the jobs' ids: " + ids(seen));
            // A double-click on the scaffold's "x": the first cancels it, the second must leave the thruster now in its place.
            // Through the payload the screen sends, so the handler's wiring is tested too.
            helper.assertTrue(ReplicatorActionPayload.cancel(0, seen.get(0)).apply(player), "the scaffold job was not cancelled");
            helper.assertFalse(ReplicatorActionPayload.cancel(0, seen.get(0)).apply(player), "a second click cancelled the job behind the scaffold");
            helper.assertFalse(new ReplicatorActionPayload(ReplicatorActionPayload.Action.CANCEL, Optional.empty(), 0, 0, seen.get(1).id()).apply(player),
                    "a cancel naming no recipe did something");
            helper.assertFalse(new ReplicatorActionPayload(ReplicatorActionPayload.Action.CANCEL, Optional.of(thruster), 0, 0, ReplicatorJob.NO_ID)
                    .apply(player), "a cancel with no id took a job that has one");
            helper.assertFalse(new ReplicatorActionPayload(ReplicatorActionPayload.Action.MOVE, Optional.empty(), 1, 0, seen.get(2).id()).apply(player),
                    "a move naming no recipe did something");
            helper.assertTrue(ids(Replicator.data(player).jobs()).equals(List.of(seen.get(1).id(), seen.get(2).id())),
                    "queue after the stale clicks: " + ids(Replicator.data(player).jobs()));

            // Two jobs of the same recipe side by side, and the job ahead finishes between what the screen showed and the click.
            helper.assertTrue(Replicator.queue(player, SCAFFOLD) == ReplicatorLogic.QueueResult.QUEUED, "queue 4");
            helper.assertTrue(Replicator.queue(player, SCAFFOLD) == ReplicatorLogic.QueueResult.QUEUED, "queue 5");
            seen = Replicator.data(player).jobs();
            helper.assertTrue(Replicator.cancel(player, 0), "the thruster did not end");
            helper.assertTrue(ReplicatorActionPayload.cancel(2, seen.get(2)).apply(player), "a cancel of the first scaffold, sent before the queue moved up, did nothing");
            helper.assertTrue(ids(Replicator.data(player).jobs()).equals(List.of(seen.get(1).id(), seen.get(3).id())),
                    "the cancel took the other scaffold, or another job: " + ids(Replicator.data(player).jobs()) + " of " + ids(seen));

            // A move sent before the queue moved up still puts the job where the player put it among the others.
            helper.assertTrue(Replicator.queue(player, thruster) == ReplicatorLogic.QueueResult.QUEUED, "queue 6");
            helper.assertTrue(Replicator.queue(player, rotor) == ReplicatorLogic.QueueResult.QUEUED, "queue 7");
            seen = Replicator.data(player).jobs();
            helper.assertTrue(Replicator.cancel(player, 0), "the rotor arm did not end");
            helper.assertTrue(ReplicatorActionPayload.move(3, 2, seen.get(3)).apply(player), "a move sent before the queue moved up did nothing");
            helper.assertTrue(ids(Replicator.data(player).jobs()).equals(List.of(seen.get(1).id(), seen.get(3).id(), seen.get(2).id())),
                    "the move put the job elsewhere: " + ids(Replicator.data(player).jobs()) + " of " + ids(seen));

            // A job saved before jobs had ids is named by its place and recipe, as before.
            ReplicatorJob old = new ReplicatorJob(rotor, List.of(new ItemStack(Items.STICK)), DustCost.NONE, List.of(), Optional.empty(), 0, 100);
            Replicator.store(player, Replicator.data(player).withJobs(List.of(old, old, old)));
            helper.assertFalse(ReplicatorActionPayload.cancel(1, old.withId(12345)).apply(player), "a cancel naming an id no job has did something");
            helper.assertFalse(ReplicatorActionPayload.cancel(1, new ReplicatorJob(thruster, List.of(), DustCost.NONE, List.of(), Optional.empty(), 0, 1))
                    .apply(player), "a cancel of an old job named another recipe and did something");
            helper.assertTrue(ReplicatorActionPayload.cancel(2, old).apply(player), "an old job could not be cancelled by its place and recipe");
            helper.assertFalse(ReplicatorActionPayload.cancel(2, old).apply(player), "a cancel past the end did something");
            helper.assertTrue(Replicator.data(player).jobs().size() == 2, "old jobs left: " + Replicator.data(player).jobs().size());
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    private static List<Integer> ids(List<ReplicatorJob> jobs) {
        return jobs.stream().map(ReplicatorJob::id).toList();
    }

    @GameTest(template = "empty")
    public static void cancelRefundsDust(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 44_000.5, 80, 0.5);
        try {
            Replicator.checkMilestones(player);
            player.setData(ModAttachments.DUST, DustData.of(0, 8, 0, 0));
            Replicator.queue(player, SCAFFOLD);
            helper.assertTrue(Replicator.cancel(player, 0), "cancel failed");
            helper.assertTrue(Math.abs(player.getData(ModAttachments.DUST).get(DustKinds.SILICATE) - 8f) < 1e-4, "dust not refunded");
            helper.assertFalse(Replicator.cancel(player, 0), "cancelled a job that doesn't exist");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty")
    public static void fullInventoryFillsTheOutputBuffer(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 45_000.5, 80, 0.5);
        try {
            Replicator.checkMilestones(player);
            for (int i = 0; i < player.getInventory().items.size(); i++) {
                player.getInventory().items.set(i, new ItemStack(Items.STONE, 64));
            }
            player.setData(ModAttachments.DUST, DustData.of(0, 8, 0, 0));
            Replicator.queue(player, SCAFFOLD);
            for (int i = 0; i < SCAFFOLD_TICKS + 1; i++) {
                player.doTick();
            }
            ReplicatorData data = Replicator.data(player);
            helper.assertTrue(data.buffer().size() == 1 && data.buffer().get(0).getCount() == 8, "output not buffered: " + data.buffer());

            player.getInventory().items.set(0, ItemStack.EMPTY);
            Replicator.collect(player);
            helper.assertTrue(Replicator.data(player).buffer().isEmpty(), "buffer not collected");
            helper.assertTrue(player.getInventory().items.get(0).is(ModItems.SCAFFOLD.get()), "collected item not in inventory");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** On the death screen a job waits: what it made there would go in the dead body's inventory, which the respawn does not bring. */
    @GameTest(template = "empty")
    public static void aDeadPlayersJobWaitsForTheNewBody(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 45_500.5, 80, 0.5);
        try {
            Replicator.checkMilestones(player);
            player.getInventory().clearContent();
            player.setData(ModAttachments.DUST, DustData.of(0, 8, 0, 0));
            Replicator.queue(player, SCAFFOLD);
            player.setHealth(0);
            for (int i = 0; i < SCAFFOLD_TICKS + 1; i++) {
                net.neoforged.neoforge.event.EventHooks.firePlayerTickPost(player);
            }
            boolean waits = Replicator.data(player).jobs().size() == 1 && player.getInventory().isEmpty() && Replicator.data(player).buffer().isEmpty();
            player.setHealth(player.getMaxHealth());
            for (int i = 0; i < SCAFFOLD_TICKS + 1; i++) {
                net.neoforged.neoforge.event.EventHooks.firePlayerTickPost(player);
            }
            int made = player.getInventory().countItem(ModItems.SCAFFOLD.get());
            helper.assertTrue(waits, "a dead player's job went on");
            helper.assertTrue(made == 8, "alive again the job made " + made);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void salvageToolDismantlesForDustWithoutDrops(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(46_000, 80, 2);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        // A fresh world has to generate this chunk first, and a dropped item is only found by getEntitiesOfClass once the chunk
        // ticks entities, which can come a few ticks after the chunk is loaded: wait for it instead of a fixed delay.
        space.getChunk(pos);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.isPositionEntityTicking(pos), "chunk not ticking entities yet"))
                .thenExecute(() -> {
                    ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() - 1.5);
                    try {
                        space.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).forEach(ItemEntity::discard);
                        space.setBlock(pos, ModBlocks.SCAFFOLD.get().defaultBlockState(), 3);
                        space.setBlock(pos.east(), ModBlocks.SCAFFOLD.get().defaultBlockState(), 3);
                        space.setBlock(pos.west(), Blocks.STONE.defaultBlockState(), 3);
                        TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.SALVAGE_TOOL.get()));

                        player.gameMode.destroyBlock(pos);
                        helper.assertTrue(space.getBlockState(pos).isAir(), "scaffold not removed");
                        float refund = player.getData(ModAttachments.DUST).get(DustKinds.SILICATE);
                        // 8 silicate per 8 scaffold, 50% refund: 0.5 per block.
                        helper.assertTrue(Math.abs(refund - 0.5f) < 1e-4, "expected 0.5 silicate refund, got " + refund);

                        // With something in hand the module is idle: the block drops itself and refunds nothing.
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                        player.gameMode.destroyBlock(pos.east());
                        helper.assertTrue(Math.abs(player.getData(ModAttachments.DUST).get(DustKinds.SILICATE) - 0.5f) < 1e-4, "refund without the tool");

                        // Natural blocks aren't salvageable: no refund.
                        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                        player.gameMode.destroyBlock(pos.west());
                        helper.assertTrue(Math.abs(player.getData(ModAttachments.DUST).get(DustKinds.SILICATE) - 0.5f) < 1e-4, "stone gave a refund");
                    } finally {
                        TestPlayers.remove(player);
                    }
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    long scaffoldDrops = space.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).stream()
                            .filter(e -> e.getItem().is(ModItems.SCAFFOLD.get())).mapToInt(e -> e.getItem().getCount()).sum();
                    space.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).forEach(ItemEntity::discard);
                    space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
                    helper.assertTrue(scaffoldDrops == 1, "expected exactly the hand-broken scaffold to drop, got " + scaffoldDrops);
                })
                .thenSucceed();
    }

    private static final net.minecraft.resources.ResourceLocation ITEMS_TOO =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "replicator/items_too");

    private static int held(ServerPlayer player, net.minecraft.world.item.Item item) {
        return player.getInventory().countItem(item);
    }

    /** Queue in a shell, wake at home and cancel: that would carry the items any distance for nothing, so only the body that paid can. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCancelFromAnotherBodyIsRefused(GameTestHelper helper) {
        BlockPos origin = new BlockPos(47_800, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            var shell = com.voidreclaimer.link.BodyHost.spawn(player.serverLevel(), player.position().add(0, 0, 4), com.voidreclaimer.link.HostRole.SHELL,
                    com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DRONE), player.getUUID());
            var id = shell.getUUID();
            helper.assertTrue(com.voidreclaimer.link.Links.link(player, shell) == com.voidreclaimer.link.Links.Result.LINKED, "no link");
            player.getInventory().clearContent();
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.AWAKENING));
            player.setData(ModAttachments.DUST, DustData.of(10, 0, 0, 0));
            player.getInventory().setItem(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 3));
            player.getInventory().setItem(1, new ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 1));
            helper.assertTrue(Replicator.queue(player, ITEMS_TOO) == ReplicatorLogic.QueueResult.QUEUED, "not queued in the shell");

            helper.assertTrue(com.voidreclaimer.link.Links.wake(player) == com.voidreclaimer.link.Links.Result.WOKEN, "no wake");
            helper.assertFalse(Replicator.cancel(player, 0), "the main body cancelled a job its shell paid for");
            helper.assertTrue(held(player, net.minecraft.world.item.Items.IRON_INGOT) == 0, "the items came home for free");
            helper.assertTrue(Replicator.data(player).jobs().size() == 1, "a refused cancel lost the job");

            var back = (com.voidreclaimer.link.BodyHost) player.serverLevel().getEntity(id);
            helper.assertTrue(com.voidreclaimer.link.Links.link(player, back) == com.voidreclaimer.link.Links.Result.LINKED, "no second link");
            helper.assertTrue(Replicator.cancel(player, 0), "the shell that paid could not cancel");
            helper.assertTrue(held(player, net.minecraft.world.item.Items.IRON_INGOT) == 3, "the items did not come back to the shell");
            com.voidreclaimer.link.Links.wake(player);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** Queued items are carried things: a death leaves them in the wreck with the rest, and the dust comes back. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDyingBodyLeavesWhatItsJobsTookInItsWreck(GameTestHelper helper) {
        net.minecraft.core.BlockPos origin = new net.minecraft.core.BlockPos(48_100, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.getInventory().clearContent();
            Replicator.store(player, ReplicatorData.EMPTY.withUnlocked(Milestones.AWAKENING));
            player.setData(ModAttachments.DUST, DustData.of(10, 0, 0, 0));
            player.getInventory().setItem(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 3));
            player.getInventory().setItem(1, new ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 1));
            helper.assertTrue(Replicator.queue(player, ITEMS_TOO) == ReplicatorLogic.QueueResult.QUEUED, "not queued");
            player.hasChangedDimension();
            player.hurt(player.serverLevel().damageSources().genericKill(), Float.MAX_VALUE);
            var wreck = (com.voidreclaimer.link.BodyHost) player.serverLevel().getEntity(TestEventListeners.WRECKS.remove(player.getUUID()));
            int ingots = 0;
            for (int i = 0; i < wreck.items().size(); i++) {
                ItemStack stack = ItemStack.parseOptional(player.registryAccess(), wreck.items().getCompound(i));
                ingots += stack.is(net.minecraft.world.item.Items.IRON_INGOT) ? stack.getCount() : 0;
            }
            helper.assertTrue(ingots == 3, ingots + " of 3 ingots are in the wreck");
            helper.assertTrue(Replicator.data(player).jobs().isEmpty(), "the job outlived the items it took");
            helper.assertTrue(Math.abs(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) - 10f) < 1e-4, "the dust did not come back");
            wreck.discard();
            player.setData(ModAttachments.LINK, com.voidreclaimer.link.LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A shell that dies with a job running leaves those items in its wreck, like everything else it carried. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWreckKeepsWhatItsShellsJobsTook(GameTestHelper helper) {
        net.minecraft.core.BlockPos origin = new net.minecraft.core.BlockPos(48_300, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            var level = player.serverLevel();
            var shell = com.voidreclaimer.link.BodyHost.spawn(level, player.position().add(0, 0, 4), com.voidreclaimer.link.HostRole.SHELL,
                    com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DRONE), player.getUUID());
            var id = shell.getUUID();
            helper.assertTrue(com.voidreclaimer.link.Links.link(player, shell) == com.voidreclaimer.link.Links.Result.LINKED, "no link");
            player.getInventory().clearContent();
            Replicator.store(player, ReplicatorData.EMPTY.withUnlocked(Milestones.AWAKENING));
            player.setData(ModAttachments.DUST, DustData.of(10, 0, 0, 0));
            player.getInventory().setItem(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 3));
            player.getInventory().setItem(1, new ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 1));
            helper.assertTrue(Replicator.queue(player, ITEMS_TOO) == ReplicatorLogic.QueueResult.QUEUED, "not queued in the shell");
            player.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertFalse(com.voidreclaimer.link.Links.state(player).linked(), "still in the shell"))
                    .thenExecute(() -> {
                        var wreck = (com.voidreclaimer.link.BodyHost) level.getEntity(id);
                        helper.assertTrue(wreck != null && wreck.role() == com.voidreclaimer.link.HostRole.WRECK, "no wreck");
                        int ingots = 0;
                        for (int i = 0; i < wreck.items().size(); i++) {
                            ItemStack stack = ItemStack.parseOptional(player.registryAccess(), wreck.items().getCompound(i));
                            ingots += stack.is(net.minecraft.world.item.Items.IRON_INGOT) ? stack.getCount() : 0;
                        }
                        helper.assertTrue(ingots == 3, "the wreck holds " + ingots + " of 3 ingots");
                        helper.assertTrue(Replicator.data(player).jobs().isEmpty(), "the job outlived its shell");
                        helper.assertTrue(Math.abs(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) - 10f) < 1e-4, "the dust did not come back");
                        LinkOutboxGameTests.finish(helper, player, level, id);
                    });
        });
    }

    /** A part in the offhand or worn counts, as it does for milestones, and the main inventory is spent first. */
    @GameTest(template = "empty")
    public static void aRecipeLooksInTheOffhandAndArmorLast(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 47_900.5, 80, 0.5);
        try {
            player.getInventory().clearContent();
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.AWAKENING));
            player.setData(ModAttachments.DUST, DustData.of(20, 0, 0, 0));
            player.getInventory().setItem(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 1));
            player.getInventory().offhand.set(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 3));
            player.getInventory().armor.set(0, new ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 1));
            helper.assertTrue(Replicator.queue(player, ITEMS_TOO) == ReplicatorLogic.QueueResult.QUEUED, "the offhand and armor did not count");
            helper.assertTrue(player.getInventory().items.get(0).isEmpty(), "the main inventory was not spent first");
            helper.assertTrue(player.getInventory().offhand.get(0).getCount() == 1, "the offhand lost " + (3 - player.getInventory().offhand.get(0).getCount()) + " of 2");
            helper.assertTrue(player.getInventory().armor.get(0).isEmpty(), "the armor slot kept its item");
            helper.assertTrue(Replicator.cancel(player, 0), "not cancelled");
            helper.assertTrue(held(player, net.minecraft.world.item.Items.IRON_INGOT) == 4, "the ingots did not all come back");
            helper.assertTrue(held(player, net.minecraft.world.item.Items.OAK_PLANKS) == 1, "the planks did not come back");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** The extension point: a recipe's {@code inputs} are taken with the dust, by item or tag, and a cancel gives back the same items. */
    @GameTest(template = "empty")
    public static void aRecipeTakesItemsAndACancelGivesTheSameOnesBack(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 47_500.5, 80, 0.5);
        try {
            player.getInventory().clearContent();
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.AWAKENING));
            player.setData(ModAttachments.DUST, DustData.of(10, 0, 0, 0));
            player.getInventory().setItem(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 2));
            player.getInventory().setItem(1, new ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 1));

            helper.assertTrue(Replicator.queue(player, ITEMS_TOO) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "queued with one ingot short");
            helper.assertTrue(held(player, net.minecraft.world.item.Items.IRON_INGOT) == 2, "a refused job took the ingots");
            helper.assertTrue(Math.abs(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) - 10f) < 1e-4, "a refused job took dust");

            // The third ingot is in another slot, and it has a name that a cancel must not lose.
            ItemStack named = new ItemStack(net.minecraft.world.item.Items.IRON_INGOT);
            named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Spare"));
            player.getInventory().setItem(8, named);
            var census = com.voidreclaimer.debug.ItemCensus.of(player);
            helper.assertTrue(Replicator.queue(player, ITEMS_TOO) == ReplicatorLogic.QueueResult.QUEUED, "not queued with everything there");
            helper.assertTrue(com.voidreclaimer.debug.ItemCensus.of(player).since(census).isEmpty(), "the census lost track of a queued job's items");
            helper.assertTrue(held(player, net.minecraft.world.item.Items.IRON_INGOT) == 0, "the ingots stayed");
            helper.assertTrue(held(player, net.minecraft.world.item.Items.OAK_PLANKS) == 0, "the tag did not take the planks");
            helper.assertTrue(Math.abs(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) - 5f) < 1e-4, "the dust was not paid");

            helper.assertTrue(Replicator.cancel(player, 0), "not cancelled");
            helper.assertTrue(held(player, net.minecraft.world.item.Items.IRON_INGOT) == 3, "the ingots did not come back");
            helper.assertTrue(held(player, net.minecraft.world.item.Items.OAK_PLANKS) == 1, "the planks did not come back");
            helper.assertTrue(Math.abs(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) - 10f) < 1e-4, "the dust did not come back");
            boolean nameKept = false;
            for (ItemStack stack : player.getInventory().items) {
                nameKept |= stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
            }
            helper.assertTrue(nameKept, "a cancel gave back a plain ingot, not the same one");

            // With no room, nothing is lost: it waits in the output.
            helper.assertTrue(Replicator.queue(player, ITEMS_TOO) == ReplicatorLogic.QueueResult.QUEUED, "not queued the second time");
            for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
                player.getInventory().setItem(slot, new ItemStack(net.minecraft.world.item.Items.DIRT, 64));
            }
            helper.assertTrue(Replicator.cancel(player, 0), "not cancelled with a full inventory");
            int waiting = Replicator.data(player).buffer().stream().mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(waiting == 4, "with no room, " + waiting + " items of 4 wait in the output");

            // A finished job keeps what it took.
            player.getInventory().clearContent();
            Replicator.store(player, Replicator.data(player).withBuffer(List.of()));
            player.getInventory().setItem(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 3));
            player.getInventory().setItem(1, new ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 1));
            helper.assertTrue(Replicator.queue(player, ITEMS_TOO) == ReplicatorLogic.QueueResult.QUEUED, "not queued the third time");
            ReplicatorData data = Replicator.data(player);
            ReplicatorJob job = data.jobs().get(0);
            Replicator.store(player, data.withJobs(List.of(job.withProgress(job.total() - 1))));
            player.doTick();
            player.doTick();
            helper.assertTrue(held(player, net.minecraft.world.item.Items.DIAMOND) == 1, "no result");
            helper.assertTrue(held(player, net.minecraft.world.item.Items.IRON_INGOT) == 0, "a finished job gave the ingots back");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty")
    public static void kitsDeliverEveryPartAndKeepSalvagePrices(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 47_000.5, 80, 0.5);
        try {
            player.getInventory().clearContent();
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.AWAKENING).withUnlocked(Milestones.FIRST_DUST));
            player.setData(ModAttachments.DUST, DustData.of(40, 20, 0, 0));
            helper.assertTrue(Replicator.queue(player, DRONE_KIT) == ReplicatorLogic.QueueResult.QUEUED, "kit not queued");
            // Skip to the last tick of the 80 s job.
            ReplicatorData data = Replicator.data(player);
            ReplicatorJob job = data.jobs().get(0);
            Replicator.store(player, data.withJobs(List.of(job.withProgress(job.total() - 1))));
            player.doTick();
            player.doTick();
            helper.assertTrue(countOf(player, ModItems.DRONE_HULL.get().getDefaultInstance()) == 1, "hull not delivered");
            helper.assertTrue(countOf(player, ModItems.SENSOR_DOME.get().getDefaultInstance()) == 1, "dome not delivered");
            helper.assertTrue(countOf(player, ModItems.TOOL_CLAW.get().getDefaultInstance()) == 1, "claw not delivered");
            helper.assertTrue(countOf(player, ModItems.ROTOR_ARM.get().getDefaultInstance()) == 4, "4 rotor arms not delivered");

            // Salvage prices a hull by its own recipe, not by a seventh of the kit: its cheapest price, 20/10 less the 4 plates it takes (12/10).
            DustCost hull = Salvage.refundFor(player.server.getRecipeManager(), ModItems.DRONE_HULL.get(), 1f);
            helper.assertTrue(Math.abs(hull.get(DustKinds.METALLIC) - 12f) < 1e-4, "hull refund " + hull);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    private static int countOf(ServerPlayer player, ItemStack target) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (ItemStack.isSameItem(stack, target)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /**
     * The Objectives panel's list, from the real milestones: a new player works toward First Dust first; once it's reached, First
     * Structure (a Backup Core made and ten blocks placed) is among the next, at nothing done yet; what's sent survives the wire.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theObjectivesAreTheNextMilestones(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 275_600.5, 300, 0.5);
        com.voidreclaimer.replicator.Replicator.checkMilestones(player);
        var access = player.registryAccess();
        var names = new com.voidreclaimer.replicator.MilestoneProgress.Names() {
            @Override
            public net.minecraft.network.chat.Component dustKind(net.minecraft.resources.ResourceLocation kind) {
                return net.minecraft.network.chat.Component.literal(kind.toString());
            }

            @Override
            public net.minecraft.network.chat.Component item(net.minecraft.resources.ResourceLocation item) {
                return net.minecraft.network.chat.Component.literal(item.toString());
            }

            @Override
            public net.minecraft.network.chat.Component dimension(net.minecraft.resources.ResourceLocation dimension) {
                return net.minecraft.network.chat.Component.literal(dimension.toString());
            }
        };
        java.util.function.Supplier<java.util.List<String>> next = () -> com.voidreclaimer.replicator.Objectives.next(
                com.voidreclaimer.replicator.Milestones.all(access), com.voidreclaimer.replicator.Replicator.context(player, com.voidreclaimer.replicator.Replicator.data(player)),
                names, com.voidreclaimer.replicator.Objectives.SHOWN).stream().map(o -> o.key().location().getPath()).toList();
        var first = next.get();
        helper.assertTrue(!first.isEmpty() && first.get(0).equals("first_dust") && first.size() <= 3, "a new player's objectives: " + first);
        com.voidreclaimer.replicator.Replicator.grant(player, com.voidreclaimer.replicator.Milestones.FIRST_DUST);
        var after = next.get();
        helper.assertTrue(!after.contains("first_dust") && after.contains("first_structure"), "after First Dust: " + after);
        var sent = com.voidreclaimer.replicator.ObjectivesSync.of(player);
        var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), access);
        com.voidreclaimer.network.ObjectivesPayload.STREAM_CODEC.encode(buffer, new com.voidreclaimer.network.ObjectivesPayload(sent));
        var read = com.voidreclaimer.network.ObjectivesPayload.STREAM_CODEC.decode(buffer);
        helper.assertTrue(read.objectives().size() == sent.size() && !read.objectives().isEmpty()
                && read.objectives().get(0).line().getString().equals(sent.get(0).line().getString()), "the payload read back as " + read.objectives());
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * The Dyson objectives count launches (n1123d-objective-bar-launches): with one satellite up, what a player past Starship is sent
     * for tier 2 reads "1 / 51 satellites (tier 2)" with its bar at one fifty-first, not at half. All in one tick, and the sphere is
     * put back, so no other test sees the count.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theDysonObjectiveCountsLaunches(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 281_600.5, 300, 0.5);
        for (var reached : List.of(com.voidreclaimer.replicator.Milestones.AWAKENING, com.voidreclaimer.replicator.Milestones.FIRST_DUST,
                com.voidreclaimer.replicator.Milestones.DIVERSIFIED, com.voidreclaimer.replicator.Milestones.FIRST_STRUCTURE,
                com.voidreclaimer.replicator.Milestones.EXPANSION, com.voidreclaimer.replicator.Milestones.STARSHIP)) {
            com.voidreclaimer.replicator.Replicator.grant(player, reached);
        }
        var server = helper.getLevel().getServer();
        var before = com.voidreclaimer.dyson.DysonSphereData.of(server);
        List<com.voidreclaimer.network.ObjectivesPayload.Entry> sent;
        try {
            com.voidreclaimer.dyson.Dyson.set(server, before.withSatellites(1).withTrusses(0));
            sent = com.voidreclaimer.replicator.ObjectivesSync.of(player);
        } finally {
            com.voidreclaimer.dyson.Dyson.set(server, before);
        }
        String tierTwo = null;
        float share = -1f;
        for (var entry : sent) {
            if (entry.line().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents line
                    && line.getKey().equals("objective.void_reclaimer.dyson_satellites")) {
                tierTwo = java.util.Arrays.toString(line.getArgs());
                share = entry.share();
            }
        }
        helper.assertTrue("[1, 2, 1, 51]".equals(tierTwo) && Math.abs(share - 1f / 51f) < 1.0e-4f,
                "tier 2's objective with one satellite up: " + tierTwo + " at " + share + " (want [1, 2, 1, 51] at 0.0196), of "
                        + sent.stream().map(entry -> entry.line().getString()).toList());
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * Extensibility rule 9: a job's items and results, a whole job, and an output item that can't be read (their mod gone) are kept as
     * saved and written back; a cancel, a finish or a body gone sends a job's unread items to the output's unread list, never nowhere.
     */
    @GameTest(template = "empty")
    public static void aGoneModsItemsWaitInTheReplicator(GameTestHelper helper) {
        var ops = net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, helper.getLevel().registryAccess());
        ReplicatorJob job = new ReplicatorJob(VoidReclaimer.id("replicator/scaffold"), List.of(new ItemStack(Items.IRON_INGOT)), DustCost.of(4, 0, 0, 0),
                List.of(new ItemStack(Items.COBBLESTONE, 2)), java.util.Optional.empty(), 0, 2);
        ReplicatorData plain = ReplicatorData.EMPTY.withJobs(List.of(job)).withBuffer(List.of(new ItemStack(Items.STICK)));
        net.minecraft.nbt.CompoundTag saved = (net.minecraft.nbt.CompoundTag) ReplicatorData.CODEC.encodeStart(ops, plain).getOrThrow();
        net.minecraft.nbt.ListTag jobs = saved.getList("jobs", net.minecraft.nbt.Tag.TAG_COMPOUND);
        net.minecraft.nbt.CompoundTag jobTag = jobs.getCompound(0);
        jobTag.getList("items", net.minecraft.nbt.Tag.TAG_COMPOUND).add(gone("gone_mod:paid"));
        jobTag.getList("results", net.minecraft.nbt.Tag.TAG_COMPOUND).add(gone("gone_mod:made"));
        net.minecraft.nbt.CompoundTag badJob = jobTag.copy();
        badJob.putString("recipe", "Not An Id!");
        jobs.add(badJob);
        saved.getList("buffer", net.minecraft.nbt.Tag.TAG_COMPOUND).add(gone("gone_mod:output"));

        ReplicatorData data = ReplicatorData.CODEC.parse(ops, saved).getOrThrow();
        ReplicatorJob read = data.jobs().isEmpty() ? null : data.jobs().get(0);
        helper.assertTrue(data.jobs().size() == 1 && data.unreadJobs().size() == 1, "jobs read as " + data.jobs() + ", kept " + data.unreadJobs());
        helper.assertTrue(read != null && read.items().size() == 1 && read.results().size() == 1 && read.unreadItems().size() == 1
                && read.unreadResults().size() == 1, "the job read as " + read);
        helper.assertTrue(data.buffer().size() == 1 && data.unreadItems().size() == 1, "the output read as " + data.buffer() + ", kept " + data.unreadItems());
        helper.assertTrue(ReplicatorData.CODEC.encodeStart(ops, data).getOrThrow().equals(saved), "not written back as saved");
        var milestone = net.minecraft.resources.ResourceKey.create(com.voidreclaimer.api.VoidReclaimerRegistries.MILESTONE, VoidReclaimer.id("kept_test"));
        ReplicatorData changed = data.withBuffer(List.of()).withBlocksPlaced(3).withJobs(data.jobs()).withUnlocked(milestone).withoutUnlocked(milestone)
                .withDimensionVisited(VoidReclaimer.id("kept_test")).withItemMade(VoidReclaimer.id("kept_test")).withUnreadItems(List.of());
        helper.assertTrue(changed.unreadItems().equals(data.unreadItems()) && changed.unreadJobs().equals(data.unreadJobs()),
                "a change to the data lost what was kept");
        ReplicatorData worked = ReplicatorLogic.tick(data, true).data();
        helper.assertTrue(worked.jobs().size() == 1 && worked.jobs().get(0).unreadItems().equals(read.unreadItems()), "a tick of work lost the job's kept items");

        ReplicatorData cancelled = ReplicatorLogic.cancel(data, DustData.EMPTY, 0, 1000f).data();
        helper.assertTrue(cancelled.unreadItems().size() == 2 && cancelled.unreadItems().contains(gone("gone_mod:paid")),
                "a cancel left the job's unreadable item nowhere: " + cancelled.unreadItems());
        ReplicatorData finished = ReplicatorLogic.tick(data, true, 5).data();
        helper.assertTrue(finished.jobs().isEmpty() && finished.unreadItems().contains(gone("gone_mod:made")) && !finished.unreadItems().contains(gone("gone_mod:paid")),
                "a finish didn't hand on the unreadable result, or gave back what it used: " + finished.unreadItems());
        // A job that was done but waited for room finishes on a later tick, by another path.
        ReplicatorJob done = new ReplicatorJob(read.recipe(), read.results(), read.paid(), read.items(), read.paidBy(), read.total(), read.total(),
                read.unreadResults(), read.unreadItems());
        ReplicatorData waited = ReplicatorLogic.tick(data.withJobs(List.of(done)), true).data();
        helper.assertTrue(waited.jobs().isEmpty() && waited.unreadItems().contains(gone("gone_mod:made")),
                "a job that waited for room didn't hand on the unreadable result: " + waited.unreadItems());
        ReplicatorLogic.Lost lost = ReplicatorLogic.loseBody(data, DustData.EMPTY, java.util.Optional.empty(), 1000f);
        helper.assertTrue(lost.data().jobs().isEmpty() && lost.data().unreadItems().contains(gone("gone_mod:paid")),
                "a body gone left the job's unreadable item nowhere: " + lost.data().unreadItems());
        // A job that took only what can't be read still took items: only its body cancels it, and that body's loss ends it.
        java.util.UUID shell = java.util.UUID.randomUUID();
        ReplicatorJob onlyGone = new ReplicatorJob(read.recipe(), read.results(), read.paid(), List.of(), java.util.Optional.of(shell), 0, 2,
                List.of(), read.unreadItems());
        helper.assertTrue(!ReplicatorLogic.canCancel(onlyGone, java.util.Optional.empty(), id -> false), "another body could cancel a job that took a gone mod's item");
        ReplicatorLogic.Lost shellLost = ReplicatorLogic.loseBody(data.withJobs(List.of(onlyGone)), DustData.EMPTY, java.util.Optional.of(shell), 1000f);
        helper.assertTrue(shellLost.ended() && shellLost.data().jobs().isEmpty() && shellLost.data().unreadItems().contains(gone("gone_mod:paid")),
                "a body's loss didn't end its job that took only a gone mod's item: " + shellLost.data().jobs());
        // A job saved before multi-output recipes, with a single result from a gone mod, keeps it.
        net.minecraft.nbt.CompoundTag legacy = (net.minecraft.nbt.CompoundTag) ReplicatorJob.CODEC.encodeStart(ops, job).getOrThrow();
        legacy.remove("results");
        legacy.put("result", gone("gone_mod:old"));
        ReplicatorJob old = ReplicatorJob.CODEC.parse(ops, legacy).getOrThrow();
        helper.assertTrue(old.results().isEmpty() && old.unreadResults().equals(List.of(gone("gone_mod:old"))), "an old job's gone result read as " + old);
        legacy.put("result", new ItemStack(Items.IRON_INGOT).save(helper.getLevel().registryAccess()));
        helper.assertTrue(ReplicatorJob.CODEC.parse(ops, legacy).getOrThrow().result().is(Items.IRON_INGOT), "an old job's result didn't read");
        // i186: a job's id survives a save and the trip to the client; a job saved before ids came in reads as NO_ID.
        ReplicatorJob named = job.withId(77);
        net.minecraft.nbt.CompoundTag namedTag = (net.minecraft.nbt.CompoundTag) ReplicatorJob.CODEC.encodeStart(ops, named).getOrThrow();
        helper.assertTrue(namedTag.getInt("id") == 77 && ReplicatorJob.CODEC.parse(ops, namedTag).getOrThrow().id() == 77,
                "a job's id didn't survive a save: " + namedTag);
        net.minecraft.nbt.CompoundTag noId = (net.minecraft.nbt.CompoundTag) ReplicatorJob.CODEC.encodeStart(ops, job).getOrThrow();
        helper.assertTrue(!noId.contains("id") && ReplicatorJob.CODEC.parse(ops, noId).getOrThrow().id() == ReplicatorJob.NO_ID,
                "a job saved with no id read as another: " + noId);
        var wire = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
        ReplicatorJob.STREAM_CODEC.encode(wire, named);
        helper.assertTrue(ReplicatorJob.STREAM_CODEC.decode(wire).id() == 77, "a job's id didn't reach the client");

        ReplicatorData again = ReplicatorData.CODEC.parse(ops, ReplicatorData.CODEC.encodeStart(ops, cancelled).getOrThrow()).getOrThrow();
        helper.assertTrue(again.unreadItems().equals(cancelled.unreadItems()), "the output's kept items didn't survive a save");
        helper.succeed();
    }

    private static net.minecraft.nbt.CompoundTag gone(String id) {
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("id", id);
        tag.putInt("count", 1);
        return tag;
    }

    /**
     * What a block is worth in dust alone ({@code replicator/DustWorth}), from the game's own recipes: hull plating by its cheapest price;
     * a cyan one, eight from eight and a dye, the same; a slab, two cut from one, half; stairs, one cut from one, the same; a gondola hull
     * by its Replicator price alone (30 dust for four); and nothing for stone, which no recipe here makes. Asked twice, after the worths
     * are forgotten (as a reload forgets them), it is the same.
     */
    @GameTest(template = "empty")
    public static void aBlockIsWorthItsCheapestRecipesDust(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        var registries = helper.getLevel().registryAccess();
        var set = com.voidreclaimer.registry.ModBlocks.HULL.values().stream().filter(each -> each.grade().name().equals("hull_plating")).findFirst().orElseThrow();
        var cyan = com.voidreclaimer.registry.ModBlocks.HULL.values().stream().filter(each -> each.grade().name().equals("cyan_hull_plating")).findFirst().orElseThrow();
        float hull = com.voidreclaimer.replicator.DustWorth.of(recipes, registries, set.block().get().asItem()).total();
        helper.assertTrue(hull > 0f && hull <= 1f, "hull plating is worth " + hull + ", not more than its price in dust alone (8 for eight)");
        float painted = com.voidreclaimer.replicator.DustWorth.of(recipes, registries, cyan.block().get().asItem()).total();
        float slab = com.voidreclaimer.replicator.DustWorth.of(recipes, registries, set.slab().get().asItem()).total();
        float stairs = com.voidreclaimer.replicator.DustWorth.of(recipes, registries, set.stairs().get().asItem()).total();
        helper.assertTrue(Math.abs(painted - hull) < 1e-4f && Math.abs(slab - hull / 2f) < 1e-4f && Math.abs(stairs - hull) < 1e-4f,
                "worths: hull " + hull + ", cyan " + painted + ", slab " + slab + ", stairs " + stairs);
        float gondola = com.voidreclaimer.replicator.DustWorth.of(recipes, registries, com.voidreclaimer.registry.ModBlocks.GONDOLA_HULL.get().asItem()).total();
        helper.assertTrue(Math.abs(gondola - 7.5f) < 1e-4f, "a gondola hull is worth " + gondola + ", not 7.5");
        helper.assertTrue(com.voidreclaimer.replicator.DustWorth.of(recipes, registries, net.minecraft.world.item.Items.STONE).isFree(), "stone is worth dust");
        com.voidreclaimer.replicator.DustWorth.forget();
        helper.assertTrue(com.voidreclaimer.replicator.DustWorth.of(recipes, registries, set.block().get().asItem()).total() == hull, "worked out again, it changed");
        helper.succeed();
    }
}
