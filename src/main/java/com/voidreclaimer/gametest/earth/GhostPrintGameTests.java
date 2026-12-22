package com.voidreclaimer.gametest.earth;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.ToolModules;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.ships.ShipSpeedLimitGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** The Nanite Swarm printing a ghost. The test pack's Monolith shape is 9 cells. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GhostPrintGameTests {
    private GhostPrintGameTests() {}

    /** Whether the last system line the player was sent is the Swarm's "needs" line, naming {@code item}. */
    private static boolean lastWants(java.util.List<net.minecraft.network.protocol.Packet<?>> said, net.minecraft.world.item.Item item) {
        return !said.isEmpty() && said.get(said.size() - 1) instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket packet
                && packet.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents line
                && line.getKey().equals("message.void_reclaimer.nanite.print_wants")
                && line.getArgs()[0] instanceof net.minecraft.network.chat.Component name && name.equals(new ItemStack(item).getHoverName());
    }

    private static int left(ServerLevel level, BlockPos pos) {
        return Monoliths.left(level, pos).size();
    }

    /** It fills the lowest cells first, from the offhand and then the pack, and stops when there is nothing left to print with. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theSwarmPrintsAGhostFromTheOffhandThenThePack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(196_008, 300, 8);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
            try {
                level.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
                int cells = left(level, pos);
                player.getInventory().clearContent();
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.MONOLITH_STONE.get(), 1));
                player.getInventory().setItem(10, new ItemStack(ModItems.MONOLITH_STONE.get(), 2));

                helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.PRINTED, "the ghost was not in reach");
                int perUse = Config.PRINT_CELLS.get();
                helper.assertTrue(left(level, pos) == cells - perUse, "cells left " + left(level, pos) + " of " + cells);
                helper.assertTrue(player.getOffhandItem().isEmpty(), "the offhand went first");
                helper.assertTrue(player.getInventory().getItem(10).getCount() == 2 - (perUse - 1), "the pack paid " + player.getInventory().getItem(10).getCount());
                var first = Monoliths.shape(level).cells().get(0);
                helper.assertTrue(level.getBlockState(pos.offset(first)).is(ModBlocks.MONOLITH_STONE.get()), "it did not start at the bottom");

                GhostPrint.use(player);
                helper.assertTrue(left(level, pos) == cells - 3, "it printed past its stone: " + left(level, pos));
                var said = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
                helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.NOTHING, "it printed from nothing");
                helper.assertTrue(lastWants(said, ModItems.MONOLITH_STONE.get()), "out of stone it did not name it: " + said);
                helper.assertTrue(left(level, pos) == cells - 3, "it printed from nothing: " + left(level, pos));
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
        TestAreas.inEntityTickingArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            double reach = Config.PRINT_REACH.get();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + reach + 4.0, pos.getY(), pos.getZ() + 0.5);
            try {
                level.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
                MonolithBlockEntity monolith = (MonolithBlockEntity) level.getBlockEntity(pos);
                helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.NO_GHOST, "it reached a ghost too far off");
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

    /**
     * Click rewind, PR 3 ({@code docs/design/plans.md}, "Click rewind on fast ships"): a ghost aboard a ship is found and printed, with the
     * reach and the body in its cells measured in the ship's own frame. A ship's blocks are in its plot, far off in the same dimension, so the
     * chunks around the player held none of them and a ghost aboard was never found. The deck is turned a quarter about up.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theSwarmPrintsAGhostAboardAShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(198_008, 300, 8);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, level, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(level, pos, 2, new Quaterniond().rotateY(Math.PI / 2),
                    (space, top) -> space.setBlock(top, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3));
            helper.runAfterDelay(10, () -> {
                BlockPos origin = BlockPos.containing(deck.top().add(0, 0.5, 0));
                BlockPos first = Monoliths.shape(level).cells().get(0);
                Vec3 feet = deck.world(deck.local(first.getX(), 0.0, first.getZ()));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, feet.x, feet.y, feet.z);
                try {
                    helper.assertTrue(level.getBlockEntity(origin) instanceof MonolithBlockEntity, "no Monolith aboard at " + origin);
                    int cells = left(level, origin);
                    player.getInventory().clearContent();
                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.MONOLITH_STONE.get(), 32));
                    helper.assertTrue(GhostPrint.near(player) == level.getBlockEntity(origin), "the ghost aboard the ship was not found");
                    helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.PRINTED, "the ghost aboard the ship was not printed");
                    helper.assertTrue(level.getBlockState(origin.offset(first)).isAir(), "it printed over the body standing in a cell aboard");
                    helper.assertTrue(left(level, origin) == cells - Config.PRINT_CELLS.get(), "cells left " + left(level, origin) + " of " + cells);
                    // Under the deck, in the Monolith's column: the cell over it waits, as in the world, only if the body is measured aboard.
                    Vec3 under = deck.world(deck.local(0.0, -3.0, 0.0));
                    player.teleportTo(under.x, under.y, under.z);
                    for (int use = 0; use < cells; use++) {
                        GhostPrint.use(player);
                    }
                    helper.assertTrue(left(level, origin) == 1, "cells left " + left(level, origin) + " with the body under the deck");
                    helper.assertTrue(level.getBlockState(origin.above()).isAir(), "it printed over the body under the deck");
                    Vec3 far = deck.world(deck.local(Config.PRINT_REACH.get() + 6.0, 0.0, 0.0));
                    player.teleportTo(far.x, far.y, far.z);
                    helper.assertTrue(GhostPrint.near(player) == null, "it found a ghost aboard a ship out of reach");
                    helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.NO_GHOST, "it printed a ghost aboard a ship out of reach");
                    helper.succeed();
                } finally {
                    TestPlayers.remove(player);
                    deck.remove(level);
                }
            });
        });
    }

    /**
     * Click rewind for prints: a print from off a fast ship, which has nothing to aim at, is measured as the ship lay in its last
     * {@code ships.clickRewindTicks} ticks, as a click on it is. A player where the ghost passed eight ticks ago, now far out of reach, finds and
     * prints it; with the rewind switched off it doesn't (a known issue of click rewind PR 3, 2026-11-13).
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "print_rewind")
    public static void aPrintFromOffAFastShipIsMeasuredWhereTheShipWas(GameTestHelper helper) {
        BlockPos pos = new BlockPos(203_308, 300, 1_208);
        ServerLevel level = TestPlayers.deepSpace(helper);
        ShipSpeedLimitGameTests.sweepSetup();
        TestAreas.inEntityTickingArea(helper, level, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(level, pos, 2, new Quaterniond(),
                    (space, top) -> space.setBlock(top, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3));
            helper.runAfterDelay(10, () -> {
                BlockPos origin = BlockPos.containing(deck.top().add(0, 0.5, 0));
                helper.assertTrue(level.getBlockEntity(origin) instanceof MonolithBlockEntity, "no Monolith aboard at " + origin);
                com.voidreclaimer.debug.ShipSpeed.set(deck.ship(), new Vec3(60.0, 0.0, 0.0));
                helper.runAfterDelay(2, () -> {
                    Vec3 passed = deck.ship().logicalPose().transformPosition(Vec3.atCenterOf(origin));
                    helper.runAfterDelay(8, () -> {
                        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, passed.x, passed.y, passed.z);
                        int rewind = Config.SHIP_CLICK_REWIND_TICKS.get();
                        try {
                            player.getInventory().clearContent();
                            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.MONOLITH_STONE.get(), 32));
                            double away = deck.ship().logicalPose().transformPosition(Vec3.atCenterOf(origin)).distanceTo(player.getEyePosition());
                            helper.assertTrue(away > Config.PRINT_REACH.get() + 4.0, "the ship didn't leave the player behind: " + away + " blocks");
                            Config.SHIP_CLICK_REWIND_TICKS.set(0);
                            helper.assertTrue(GhostPrint.near(player) == null, "with no rewind it found a ghost " + away + " blocks off");
                            Config.SHIP_CLICK_REWIND_TICKS.set(rewind);
                            helper.assertTrue(GhostPrint.near(player) == level.getBlockEntity(origin), "with the rewind it didn't find the ghost it passed, now " + away + " blocks off");
                            helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.PRINTED, "with the rewind it didn't print the ghost it passed");
                            helper.succeed();
                        } finally {
                            Config.SHIP_CLICK_REWIND_TICKS.set(rewind);
                            TestPlayers.remove(player);
                            deck.remove(level);
                            ShipSpeedLimitGameTests.sweepRestore();
                        }
                    });
                });
            });
        });
    }

    /** After the batch too: the test's own `finally` is never reached by a failure before its deck stands. */
    @net.minecraft.gametest.framework.AfterBatch(batch = "print_rewind")
    public static void afterRewind(ServerLevel level) {
        ShipSpeedLimitGameTests.sweepRestore();
    }

    /** It places as a hand does: a body standing in a cell stops that cell and not the rest. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theSwarmPrintsAroundABody(GameTestHelper helper) {
        BlockPos pos = new BlockPos(197_208, 300, 8);
        TestAreas.inEntityTickingArea(helper, pos, 6, () -> {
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

    /** A body under a shape keeps its way out: the cell over it waits, and fills once the body has moved. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theSwarmLeavesABodyItsWayOut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(197_608, 300, 8);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() - 2, pos.getZ() + 0.5);
            try {
                level.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
                int cells = left(level, pos);
                player.getInventory().clearContent();
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.MONOLITH_STONE.get(), 32));
                for (int use = 0; use < cells; use++) {
                    GhostPrint.use(player);
                }
                helper.assertTrue(left(level, pos) == 1, "cells left " + left(level, pos));
                helper.assertTrue(level.getBlockState(pos.above()).isAir(), "it printed over the body");
                player.teleportTo(pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
                helper.assertTrue(GhostPrint.use(player) == GhostPrint.Result.PRINTED, "the cell did not fill once the body moved");
                helper.assertTrue(left(level, pos) == 0, "cells left " + left(level, pos));
                helper.succeed();
            } finally {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                Monoliths.shape(level).cells().forEach(cell -> level.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * Near a ghost, a click on a block that does something uses it rather than printing (i016): a block entity, and a block with a use of its
     * own, ours or vanilla's, inherited too. A plain block prints, and so does any block but a block entity in one of the ghost's own cells,
     * such as a Monolith stone already printed, though a stone elsewhere reaches its Monolith. The ghost is never placed: only its place and
     * shape are read.
     */
    @GameTest(template = "empty")
    public static void aBlockThatDoesSomethingIsUsedNotPrinted(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = new BlockPos(196_008, 300, 8);
        MonolithBlockEntity ghost = new MonolithBlockEntity(origin, ModBlocks.DATA_MONOLITH.get().defaultBlockState());
        BlockPos away = origin.above(1_000);
        BlockPos cell = origin.offset(Monoliths.shape(level).cells().get(0));
        for (net.minecraft.world.level.block.Block block : java.util.List.of(Blocks.LEVER, Blocks.OAK_DOOR, Blocks.COPPER_DOOR, Blocks.STONE_BUTTON, Blocks.ACACIA_TRAPDOOR,
                Blocks.CRAFTING_TABLE, Blocks.CHEST, ModBlocks.HELM_TOP.get(), ModBlocks.DATA_MONOLITH.get(), ModBlocks.MONOLITH_STONE.get())) {
            helper.assertTrue(GhostPrint.usedByHand(level, away, block.defaultBlockState(), ghost), block + " does something but would be printed over");
        }
        for (net.minecraft.world.level.block.Block block : java.util.List.of(Blocks.STONE, Blocks.GLASS, Blocks.OAK_PLANKS, Blocks.OAK_STAIRS)) {
            helper.assertFalse(GhostPrint.usedByHand(level, away, block.defaultBlockState(), ghost), block + " does nothing but would be used");
        }
        helper.assertFalse(GhostPrint.usedByHand(level, cell, ModBlocks.MONOLITH_STONE.get().defaultBlockState(), ghost), "a printed stone in the ghost would be used");
        helper.assertFalse(GhostPrint.usedByHand(level, cell, Blocks.LEVER.defaultBlockState(), ghost), "a lever in a cell would be used, not printed on");
        helper.assertTrue(GhostPrint.usedByHand(level, cell, Blocks.CHEST.defaultBlockState(), ghost), "a chest in a cell would be printed over");
        helper.assertTrue(GhostPrint.usedByHand(level, cell, Blocks.LEVER.defaultBlockState(), null), "with no ghost, a lever would be printed over");
        helper.succeed();
    }

    /**
     * A pack decides where the rule is wrong (i016): a block in {@code #void_reclaimer:used_near_ghosts} is used, near the ghost or in one of its
     * cells, though it does nothing a click could see; one in {@code #void_reclaimer:printed_near_ghosts} is printed on, block entity, use and
     * menu or not; one in both is used. The test pack puts a wet sponge and a note block in the first, and the note block, a barrel and a loom in
     * the second. An untagged block with a menu is still used.
     */
    @GameTest(template = "empty")
    public static void aPackTagDecidesWhatAClickNearAGhostDoes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = new BlockPos(196_108, 300, 8);
        MonolithBlockEntity ghost = new MonolithBlockEntity(origin, ModBlocks.DATA_MONOLITH.get().defaultBlockState());
        BlockPos away = origin.above(1_000);
        BlockPos cell = origin.offset(Monoliths.shape(level).cells().get(0));
        var sponge = Blocks.WET_SPONGE.defaultBlockState();
        helper.assertTrue(GhostPrint.usedByHand(level, away, sponge, ghost), "a wet sponge in the used tag would be printed on");
        helper.assertFalse(GhostPrint.clickPrints(level, away, sponge, ghost), "a click on a wet sponge in the used tag would print");
        helper.assertTrue(GhostPrint.usedByHand(level, cell, sponge, ghost), "a wet sponge in the used tag, in a ghost's cell, would be printed on");
        helper.assertTrue(GhostPrint.usedByHand(level, away, Blocks.NOTE_BLOCK.defaultBlockState(), ghost), "a note block in both tags would be printed on");
        for (var block : java.util.List.of(Blocks.BARREL, Blocks.LOOM)) {
            helper.assertFalse(GhostPrint.usedByHand(level, away, block.defaultBlockState(), ghost), block + " in the printed tag would be used");
            helper.assertTrue(GhostPrint.clickPrints(level, away, block.defaultBlockState(), ghost), "a click on " + block + " in the printed tag would not print");
        }
        helper.assertFalse(GhostPrint.usedByHand(level, cell, Blocks.BARREL.defaultBlockState(), ghost), "a barrel in the printed tag, in a ghost's cell, would be used");
        helper.assertFalse(GhostPrint.clickPrints(level, away, Blocks.CRAFTING_TABLE.defaultBlockState(), ghost), "a click on an untagged crafting table would print");
        helper.assertTrue(GhostPrint.clickPrints(level, away, Blocks.STONE.defaultBlockState(), ghost), "a click on untagged stone would not print");
        helper.succeed();
    }

    /** A wrong block stops its own cell and not the rest, is found, and costs the tool nothing once nothing else is left to print. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockInAGhostsWayIsFound(GameTestHelper helper) {
        // Not 198_008, 300, 8: theSwarmPrintsAGhostAboardAShip clears that cube, and the two ran side by side.
        BlockPos pos = new BlockPos(198_008, 300, 408);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
            BlockPos wrong = pos.offset(Monoliths.shape(level).cells().get(0));
            try {
                level.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
                level.setBlock(wrong, Blocks.STONE.defaultBlockState(), 3);
                int cells = left(level, pos);
                player.getInventory().clearContent();
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.MONOLITH_STONE.get(), 32));
                for (int use = 0; use < cells; use++) {
                    GhostPrint.use(player);
                }
                helper.assertTrue(level.getBlockState(wrong).is(Blocks.STONE), "it printed over the wrong block");
                helper.assertTrue(left(level, pos) == 1, "cells left " + left(level, pos));
                var key = ((MonolithBlockEntity) level.getBlockEntity(pos)).shapeKey();
                helper.assertTrue(Monoliths.blocked(level, pos, key).equals(java.util.List.of(wrong)), "found " + Monoliths.blocked(level, pos, key));
                helper.assertFalse(ToolModules.NANITE_SWARM.get().use(player, new ItemStack(ModItems.NANITE_SWARM.get()), false, false), "a print of nothing wore the tool");
                helper.succeed();
            } finally {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(wrong, Blocks.AIR.defaultBlockState(), 3);
                Monoliths.shape(level).cells().forEach(cell -> level.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
            }
        });
    }

    /** The last block in the offhand: more of the same comes up from the pack, and nothing else does. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theSwarmRefillsTheOffhandFromThePack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(196_808, 300, 8);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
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
