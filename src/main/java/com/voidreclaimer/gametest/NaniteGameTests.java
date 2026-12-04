package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.nanite.Nanites;
import com.voidreclaimer.nanite.OpenSpaceHint;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 4b: the Nanite Swarm builds in empty space, and placed blocks count toward First Structure. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NaniteGameTests {
    private NaniteGameTests() {}

    /** Delegates to {@link TestAreas#inLoadedArea}, until the last move batch rewrites the callers (gametest-test-areas, 2026-12-04). */
    public static void inLoadedArea(GameTestHelper helper, BlockPos pos, int radius, Runnable body) {
        TestAreas.inLoadedArea(helper, pos, radius, body);
    }

    /** Delegates to {@link TestAreas#inEntityTickingArea(GameTestHelper, BlockPos, int, Runnable)}. */
    public static void inEntityTickingArea(GameTestHelper helper, BlockPos pos, int radius, Runnable body) {
        TestAreas.inEntityTickingArea(helper, pos, radius, body);
    }

    /** Delegates to {@link TestAreas#inEntityTickingArea(GameTestHelper, ServerLevel, BlockPos, int, Runnable)}. */
    public static void inEntityTickingArea(GameTestHelper helper, ServerLevel space, BlockPos pos, int radius, Runnable body) {
        TestAreas.inEntityTickingArea(helper, space, pos, radius, body);
    }

    /** Delegates to {@link TestAreas#whenEntitiesTick}. */
    public static void whenEntitiesTick(GameTestHelper helper, ServerLevel level, BlockPos pos, Runnable then) {
        TestAreas.whenEntitiesTick(helper, level, pos, then);
    }

    /** Delegates to {@link TestAreas#waitTicking}. */
    public static void waitTicking(GameTestHelper helper, ServerLevel space, BlockPos pos, int waited, Runnable then) {
        TestAreas.waitTicking(helper, space, pos, waited, then);
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void buildsScaffoldInEmptySpace(GameTestHelper helper) {
        BlockPos origin = new BlockPos(50_000, 80, 0);
        inLoadedArea(helper, origin, 8, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            try {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.NANITE_SWARM.get()));
                player.getInventory().setItem(5, new ItemStack(ModItems.SCAFFOLD.get(), 4));
                float energyBefore = player.getData(ModAttachments.ENERGY).energy();
                BlockPos target = Nanites.target(player, 3);

                helper.assertTrue(Nanites.build(player, 3) == Nanites.Result.BUILT, "build failed");
                ServerLevel space = player.serverLevel();
                helper.assertTrue(space.getBlockState(target).is(ModBlocks.SCAFFOLD.get()), "no scaffold at " + target);
                helper.assertTrue(target.getZ() > origin.getZ() + 1, "not built ahead: " + target);
                helper.assertTrue(player.getInventory().getItem(5).getCount() == 3, "scaffold not consumed");
                helper.assertTrue(Math.abs(energyBefore - player.getData(ModAttachments.ENERGY).energy() - 1f) < 1.0E-3, "energy not used");
                helper.assertTrue(Replicator.data(player).blocksPlaced() == 1, "block not counted");
                // Same spot again: occupied.
                helper.assertTrue(Nanites.build(player, 3) == Nanites.Result.BLOCKED, "built into a block");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** The swarm builds from the inventory with any block in {@code #void_reclaimer:nanite_fill}: the test pack adds Sponge to it. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void theSwarmBuildsWithAnyBlockInItsFillTag(GameTestHelper helper) {
        BlockPos origin = new BlockPos(52_000, 80, 0);
        inLoadedArea(helper, origin, 8, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            try {
                player.getInventory().clearContent();
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.NANITE_SWARM.get()));
                player.getInventory().setItem(5, new ItemStack(Items.SPONGE, 1));
                BlockPos target = Nanites.target(player, 3);
                helper.assertTrue(Nanites.build(player, 3) == Nanites.Result.BUILT, "it did not build with a block from its tag");
                helper.assertTrue(player.serverLevel().getBlockState(target).is(Blocks.SPONGE), "it built " + player.serverLevel().getBlockState(target));
                player.serverLevel().setBlock(target, Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void prefersOffhandAndNeedsMaterialAndPower(GameTestHelper helper) {
        BlockPos origin = new BlockPos(51_000, 80, 0);
        inLoadedArea(helper, origin, 8, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            try {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.NANITE_SWARM.get()));
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STONE, 1));
                player.getInventory().setItem(5, new ItemStack(ModItems.SCAFFOLD.get(), 1));
                BlockPos target = Nanites.target(player, 4);
                helper.assertTrue(Nanites.build(player, 4) == Nanites.Result.BUILT, "offhand build failed");
                helper.assertTrue(player.serverLevel().getBlockState(target).is(Blocks.STONE), "offhand block not used");

                player.getInventory().setItem(5, ItemStack.EMPTY);
                helper.assertTrue(Nanites.build(player, 2) == Nanites.Result.NO_BLOCKS, "built without material");

                player.getInventory().setItem(5, new ItemStack(ModItems.SCAFFOLD.get(), 1));
                EnergyData energy = player.getData(ModAttachments.ENERGY);
                player.setData(ModAttachments.ENERGY, new EnergyData(0f, energy.capacity(), true));
                helper.assertTrue(Nanites.build(player, 2) == Nanites.Result.NO_POWER, "built in low power");
                helper.assertTrue(player.serverLevel().getBlockState(Nanites.target(player, 2)).isAir(), "low power placed a block");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * A block used at nothing in deep space says why nothing happened, and names the Swarm (n1124c-first-block-wall): Scaffold does, an
     * item that is no block does not, and nor does Scaffold where there is ground.
     */
    @GameTest(template = "empty")
    public static void aBlockUsedAtNothingNamesTheSwarm(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 446_000.5, 80, 0.5);
        try {
            net.minecraft.world.item.ItemStack scaffold = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModBlocks.SCAFFOLD.get());
            net.minecraft.network.chat.Component line = OpenSpaceHint.line(player.level(), scaffold);
            helper.assertTrue(line != null && line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words
                    && words.getKey().equals(OpenSpaceHint.KEY), "Scaffold used at nothing in deep space says " + line);
            net.minecraft.network.chat.Component picked = OpenSpaceHint.line(player.level(), scaffold, true);
            helper.assertTrue(picked != null && picked.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents wants
                    && wants.getKey().equals(OpenSpaceHint.PICKED) && wants.getArgs().length == 1,
                    "with the Swarm picked, Scaffold used at nothing says what the Swarm wants, with the use key: " + picked);
            helper.assertTrue(OpenSpaceHint.line(player.level(), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK), true) == null,
                    "a stick used at nothing with the Swarm picked was spoken for");
            helper.assertTrue(OpenSpaceHint.line(player.level(), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK)) == null,
                    "a stick used at nothing was spoken for");
            helper.assertTrue(OpenSpaceHint.line(helper.getLevel(), scaffold) == null, "Scaffold used at nothing where there is ground was spoken for");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** First Structure is a first base: a Backup Core made, and ten blocks placed for its platform. */
    @GameTest(template = "empty")
    public static void aBackupCoreOnTenBlocksReachesFirstStructure(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 52_000.5, 80, 0.5);
        try {
            for (int i = 0; i < Milestones.STRUCTURE_BLOCKS - 1; i++) {
                Replicator.countBlockPlaced(player);
            }
            Replicator.checkMilestones(player);
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.FIRST_STRUCTURE), "unlocked one block early");
            Replicator.countBlockPlaced(player);
            Replicator.countBlockPlaced(player);
            Replicator.checkMilestones(player);
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.FIRST_STRUCTURE), "ten blocks with no Backup Core counted as a base");
            player.getInventory().add(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.BACKUP_CORE.get()));
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.FIRST_STRUCTURE), "not unlocked with a Backup Core and ten blocks");
            helper.assertTrue(Replicator.data(player).blocksPlaced() == Milestones.STRUCTURE_BLOCKS, "kept counting past the goal");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
