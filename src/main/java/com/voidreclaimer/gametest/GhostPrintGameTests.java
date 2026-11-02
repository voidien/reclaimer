package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.monolith.MonolithBlockEntity;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.nanite.GhostPrint;
import com.voidreclaimer.nanite.Nanites;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

/** The Nanite Swarm printing a ghost. The test pack's Monolith shape is 9 cells. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GhostPrintGameTests {
    private GhostPrintGameTests() {}

    private static int left(ServerLevel level, BlockPos pos) {
        return Monoliths.left(level, pos).size();
    }

    /** It fills the lowest cells first, from the offhand and then the pack, and stops when there is nothing left to print with. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theSwarmPrintsAGhostFromTheOffhandThenThePack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(196_008, 300, 8);
        NaniteGameTests.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
            try {
                level.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
                int cells = left(level, pos);
                player.getInventory().clearContent();
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.MONOLITH_STONE.get(), 1));
                player.getInventory().setItem(10, new ItemStack(ModItems.MONOLITH_STONE.get(), 2));

                helper.assertTrue(GhostPrint.use(player), "the ghost was not in reach");
                int perUse = Config.PRINT_CELLS.get();
                helper.assertTrue(left(level, pos) == cells - perUse, "cells left " + left(level, pos) + " of " + cells);
                helper.assertTrue(player.getOffhandItem().isEmpty(), "the offhand went first");
                helper.assertTrue(player.getInventory().getItem(10).getCount() == 2 - (perUse - 1), "the pack paid " + player.getInventory().getItem(10).getCount());
                var first = Monoliths.shape(level).cells().get(0);
                helper.assertTrue(level.getBlockState(pos.offset(first)).is(ModBlocks.MONOLITH_STONE.get()), "it did not start at the bottom");

                GhostPrint.use(player);
                helper.assertTrue(left(level, pos) == cells - 3, "it printed past its stone: " + left(level, pos));
                GhostPrint.use(player);
                helper.assertTrue(left(level, pos) == cells - 3, "it printed from nothing");
                helper.succeed();
            } finally {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                Monoliths.shape(level).cells().forEach(cell -> level.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
            }
        });
    }

    /** Out of reach the Swarm does what it usually does, and a raised Monolith is no ghost. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theSwarmOnlyPrintsAGhostInReach(GameTestHelper helper) {
        BlockPos pos = new BlockPos(196_408, 300, 8);
        NaniteGameTests.inEntityTickingArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            double reach = Config.PRINT_REACH.get();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + reach + 4.0, pos.getY(), pos.getZ() + 0.5);
            try {
                level.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
                MonolithBlockEntity monolith = (MonolithBlockEntity) level.getBlockEntity(pos);
                helper.assertFalse(GhostPrint.use(player), "it reached a ghost too far off");
                player.teleportTo(pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
                helper.assertTrue(GhostPrint.near(player) == monolith, "it missed the ghost beside it");
                Monoliths.shape(level).cells().forEach(cell -> level.setBlock(pos.offset(cell), ModBlocks.MONOLITH_STONE.get().defaultBlockState(), 3));
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(monolith.raised(), "it did not rise"))
                        .thenExecute(() -> {
                            helper.assertTrue(GhostPrint.near(player) == null, "a raised Monolith counted as a ghost");
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                            Monoliths.shape(level).cells().forEach(cell -> level.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                            TestPlayers.remove(player);
                        })
                        .thenSucceed();
            } catch (RuntimeException failed) {
                TestPlayers.remove(player);
                throw failed;
            }
        });
    }

    /** It places as a hand does: a body standing in a cell stops that cell and not the rest. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theSwarmPrintsAroundABody(GameTestHelper helper) {
        BlockPos pos = new BlockPos(197_208, 300, 8);
        NaniteGameTests.inEntityTickingArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos first = pos.offset(Monoliths.shape(level).cells().get(0));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, first.getX() + 0.5, first.getY(), first.getZ() + 0.5);
            try {
                level.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
                int cells = left(level, pos);
                player.getInventory().clearContent();
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.MONOLITH_STONE.get(), 8));
                GhostPrint.use(player);
                helper.assertTrue(level.getBlockState(first).isAir(), "it printed over the body in the cell");
                helper.assertTrue(left(level, pos) == cells - Config.PRINT_CELLS.get(), "it stopped at the body: " + left(level, pos) + " of " + cells);
                helper.assertTrue(player.getOffhandItem().getCount() == 8 - Config.PRINT_CELLS.get(), "it paid for " + (8 - player.getOffhandItem().getCount()));
                helper.succeed();
            } finally {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                Monoliths.shape(level).cells().forEach(cell -> level.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
            }
        });
    }

    /** The last block in the offhand: more of the same comes up from the pack, and nothing else does. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theSwarmRefillsTheOffhandFromThePack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(196_808, 300, 8);
        NaniteGameTests.inLoadedArea(helper, pos, 4, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() - 2.5);
            try {
                player.getInventory().clearContent();
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STONE, 1));
                player.getInventory().setItem(12, new ItemStack(Items.DIRT, 5));
                player.getInventory().setItem(11, new ItemStack(Items.STONE, 7));
                helper.assertTrue(Nanites.buildAt(player, pos, Direction.UP) == Nanites.Result.BUILT, "the Swarm did not build");
                helper.assertTrue(player.getOffhandItem().is(Items.STONE) && player.getOffhandItem().getCount() == 7, "the offhand holds " + player.getOffhandItem());
                helper.assertTrue(player.getInventory().getItem(11).isEmpty(), "the pack kept the stack it gave up");
                helper.assertTrue(player.getInventory().getItem(12).getCount() == 5, "another block came up");
                helper.succeed();
            } finally {
                TestPlayers.deepSpace(helper).setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
        });
    }
}
