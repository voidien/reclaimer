package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.WaitSpots;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.BayShape;
import com.voidreclaimer.station.RepairBayBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Repair Bay's frame forming in the world (bay-blocks): a closed box forms, a broken frame block unforms it, no chunk is loaded to look. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RepairBayGameTests {
    private RepairBayGameTests() {}

    /** Frame blocks along the 12 edges of the box from {@code min} to {@code max}, but the bay's own place, which gets the bay. */
    public static RepairBayBlockEntity build(ServerLevel level, BlockPos min, BlockPos max, BlockPos bay) {
        BayShape.Box box = new BayShape.Box(min, max);
        BlockState frame = ModBlocks.REPAIR_BAY_FRAME.get().defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (box.onEdge(pos) && !pos.equals(bay)) {
                level.setBlock(pos, frame, 3);
            }
        }
        level.setBlock(bay, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(bay, ModBlocks.REPAIR_BAY.get().defaultBlockState(), 3);
        return (RepairBayBlockEntity) level.getBlockEntity(bay);
    }

    /** Placing and breaking a frame block makes the bay look again by itself, on its next tick: no use, no computer. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRepairBayFormsWhenItsEdgesCloseAndUnformsWhenAFrameBreaks(GameTestHelper helper) {
        BlockPos min = new BlockPos(1_470_000, 80, 4);
        BlockPos max = min.offset(4, 3, 5);
        BlockPos bayPos = min.offset(4, 1, 0);
        BlockPos gap = min.offset(2, 3, 5);
        TestAreas.inLoadedArea(helper, min.offset(2, 2, 2), 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            RepairBayBlockEntity bay = build(level, min, max, bayPos);
            helper.startSequence()
                    .thenIdle(2)
                    .thenExecute(() -> {
                        helper.assertTrue(bay.isFormed(), "a closed box did not form: " + bay.status());
                        helper.assertTrue(new BayShape.Box(min, max).equals(bay.box()), "formed as " + bay.box());
                        level.setBlock(gap, Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenIdle(2)
                    .thenExecute(() -> {
                        helper.assertTrue(!bay.isFormed() && bay.status() == RepairBayBlockEntity.Status.OPEN, "a broken frame left it " + bay.status());
                        helper.assertTrue(gap.equals(bay.at()), "the gap is said to be at " + bay.at());
                        level.setBlock(gap, ModBlocks.REPAIR_BAY_FRAME.get().defaultBlockState(), 3);
                    })
                    .thenIdle(2)
                    .thenExecute(() -> {
                        helper.assertTrue(bay.isFormed(), "the frame put back did not form it again: " + bay.status());
                        level.setBlock(gap, Blocks.STONE.defaultBlockState(), 3);
                    })
                    .thenIdle(2)
                    .thenExecute(() -> helper.assertTrue(!bay.isFormed(), "stone in the edge counts as frame"))
                    .thenExecute(() -> clear(level, min, max))
                    .thenSucceed();
        });
    }

    /**
     * A bay saved formed whose frame runs on into a chunk that is not loaded keeps its state, and looking loads no chunk. The bay stands on
     * the last block of the chunk two east of the test's forced one, the last its ticket keeps loaded, so its box's west face is all that is loaded
     * and its frame runs straight into the next chunk. Setting a block can load the chunk beside it for a moment (an update that reads across), so the test waits
     * until that one is gone again before it looks.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aRepairBayWithPartOfItsFrameUnloadedKeepsItsStateAndLoadsNoChunk(GameTestHelper helper) {
        BlockPos area = new BlockPos(1_480_008, 80, 8);
        TestAreas.inLoadedArea(helper, area, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos bayPos = new BlockPos((((area.getX() >> 4) + 3) << 4) - 1, area.getY(), area.getZ());
            BlockPos unloaded = bayPos.east();
            WaitSpots.waitsOn(helper, level, unloaded, "the bay's unloaded edge");
            // No neighbour or shape updates: one at the loaded chunks' edge reads the next chunk, and that loads it.
            int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
            for (BlockPos pos : new BlockPos[] {bayPos.west(), bayPos.below(), bayPos.north(), bayPos}) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), quiet);
            }
            level.setBlock(bayPos, ModBlocks.REPAIR_BAY.get().defaultBlockState(), quiet);
            // The saved box's west face, a 3 x 3 ring, is all of it that lies in the loaded chunk: a gap there would unform the bay.
            for (int y = 0; y <= 2; y++) {
                for (int z = 0; z <= 2; z++) {
                    if ((y != 1 || z != 1) && (y != 0 || z != 0)) {
                        level.setBlock(bayPos.offset(0, y, z), ModBlocks.REPAIR_BAY_FRAME.get().defaultBlockState(), quiet);
                    }
                }
            }
            RepairBayBlockEntity bay = (RepairBayBlockEntity) level.getBlockEntity(bayPos);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(loaded(level, bayPos) && !loaded(level, unloaded),
                            "the chunk east of the bay is still loaded, or the bay's is not: " + bayPos))
                    .thenExecute(() -> {
                        CompoundTag saved = new CompoundTag();
                        saved.putBoolean("bay_formed", true);
                        saved.putLong("bay_min", bayPos.asLong());
                        saved.putLong("bay_max", bayPos.offset(200, 2, 2).asLong());
                        bay.loadWithComponents(saved, level.registryAccess());
                        bay.recheck();
                        helper.assertTrue(bay.isFormed(), "a bay partly unloaded unformed: " + bay.status() + " at " + bay.at());
                        helper.assertTrue(bay.status() == RepairBayBlockEntity.Status.UNLOADED, "status " + bay.status());
                        helper.assertTrue(bay.at() != null && bay.at().getX() > bayPos.getX() && !loaded(level, bay.at()),
                                "the cell not loaded is said to be " + bay.at());
                        helper.assertTrue(!loaded(level, unloaded), "looking loaded the chunk at " + unloaded);
                        for (BlockPos pos : BlockPos.betweenClosed(bayPos, bayPos.offset(0, 2, 2))) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), quiet);
                        }
                    })
                    .thenSucceed();
        });
    }

    /** Whether the chunk at {@code pos} is loaded now; never loads it. */
    /**
     * Crash plan PR 11 (bay-look): a bay tells a client its box and what it shows when it forms and again when it opens, for the formed
     * frame's outline, and use with empty hands opens its screen, whose numbers say formed and its size, then the gap's place. What it
     * writes for the client's menu reads back whole (it opens by hand only, so {@code MenuRoundTripGameTests} leaves it to this test).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRepairBayOpensItsScreenAndSendsItsBoxToTheClient(GameTestHelper helper) {
        BlockPos min = new BlockPos(1_560_000, 80, 4);
        BlockPos max = min.offset(4, 4, 4);
        BlockPos bayPos = min.offset(2, 0, 0);
        BlockPos gap = min.offset(4, 4, 2);
        TestAreas.inLoadedArea(helper, min.offset(2, 2, 2), 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, min, max);
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, bayPos.getX() + 0.5, bayPos.getY(), bayPos.getZ() - 1.5);
            java.util.List<CompoundTag> sent = TestPlayers.blockEntityUpdates(player, bayPos);
            build(level, min, max, bayPos);
            helper.startSequence()
                    .thenIdle(3)
                    .thenExecute(() -> {
                        CompoundTag last = last(helper, sent, "forming");
                        helper.assertTrue(last.getLong("bay_min") == min.asLong() && last.getLong("bay_max") == max.asLong(),
                                "the client was sent the box " + BlockPos.of(last.getLong("bay_min")) + " to " + BlockPos.of(last.getLong("bay_max")));
                        helper.assertTrue("FORMED".equals(last.getString(RepairBayBlockEntity.SHOWN)), "the client was told " + last.getString(RepairBayBlockEntity.SHOWN));
                        net.minecraft.world.InteractionResult used = level.getBlockState(bayPos).useWithoutItem(level, player,
                                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(bayPos), net.minecraft.core.Direction.NORTH, bayPos, false));
                        helper.assertTrue(used.consumesAction(), "use with empty hands did nothing: " + used);
                        helper.assertTrue(player.containerMenu instanceof com.voidreclaimer.station.RepairBayMenu, "use opened " + player.containerMenu);
                        com.voidreclaimer.station.RepairBayView view = ((com.voidreclaimer.station.RepairBayMenu) player.containerMenu).view(null);
                        helper.assertTrue(view.status() == RepairBayBlockEntity.Status.FORMED && view.sizeX() == 5 && view.sizeY() == 5 && view.sizeZ() == 5,
                                "the screen says " + view);
                        // Its power bar reads the bay's buffer, and with no vessel inside no copy shows.
                        helper.assertTrue(view.work().feCapacity() == com.voidreclaimer.Config.REPAIR_BAY_FE_BUFFER.get() && view.work().copy() == -1
                                && view.work().feCost() == ((RepairBayBlockEntity) level.getBlockEntity(bayPos)).fePerBlock() && view.work().feShort() == 0, "the screen's work says " + view.work());
                        helper.assertTrue(player.containerMenu.stillValid(player), "the screen closes at once");
                        // What the bay writes for the client's menu reads back as the client reads it: its place, every byte read.
                        net.minecraft.network.RegistryFriendlyByteBuf buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
                        ((RepairBayBlockEntity) level.getBlockEntity(bayPos)).writeClientSideData(player.containerMenu, buffer);
                        com.voidreclaimer.station.RepairBayMenu read = new com.voidreclaimer.station.RepairBayMenu(0, player.getInventory(), buffer);
                        helper.assertTrue(read.pos().equals(bayPos) && buffer.readableBytes() == 0,
                                "the client's menu read " + read.pos() + " with " + buffer.readableBytes() + " bytes left");
                        level.setBlock(gap, Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenIdle(3)
                    .thenExecute(() -> {
                        CompoundTag last = last(helper, sent, "opening");
                        helper.assertTrue(!last.contains("bay_min") && "OPEN".equals(last.getString(RepairBayBlockEntity.SHOWN)),
                                "a broken frame sent the client " + last);
                        com.voidreclaimer.station.RepairBayView view = ((com.voidreclaimer.station.RepairBayMenu) player.containerMenu).view(null);
                        helper.assertTrue(view.status() == RepairBayBlockEntity.Status.OPEN && gap.equals(view.at()), "the screen says " + view);
                    })
                    .thenExecute(() -> {
                        player.closeContainer();
                        TestPlayers.stopRecording(player);
                        TestPlayers.remove(player);
                        clear(level, min, max);
                    })
                    .thenSucceed();
        });
    }

    /** The last update a client was sent for the bay, failing the test when none was. */
    private static CompoundTag last(GameTestHelper helper, java.util.List<CompoundTag> sent, String when) {
        helper.assertTrue(!sent.isEmpty(), "no update was sent to the client on " + when);
        return sent.get(sent.size() - 1);
    }

    private static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    public static void clear(ServerLevel level, BlockPos min, BlockPos max) {
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    }
}
