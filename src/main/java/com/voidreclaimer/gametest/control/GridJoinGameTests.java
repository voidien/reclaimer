package com.voidreclaimer.gametest.control;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.voidreclaimer.control.GridCensus;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Grid part 2b ({@code api.control.GridJoin}, the owner's answer {@code n1203g-cp2-joins-scope}): a world-standing station's grid follows
 * joins across a gap, Create's chain conveyors and an addon's registered join (the GameTest pack's {@link GameTestPack#BARREL_JOIN}), with
 * the heart's fill at its default limit, and a join into a chunk that is not loaded loads nothing.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class GridJoinGameTests {
    private GridJoinGameTests() {}

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    private static StationAnchorBlockEntity worldAnchor(ServerLevel space, BlockPos pos) {
        space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(pos, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
        StationAnchorBlockEntity anchor = (StationAnchorBlockEntity) space.getBlockEntity(pos);
        anchor.setStationName("Joined");
        return anchor;
    }

    private static void set(ServerLevel space, List<BlockPos> placed, BlockPos at, BlockState state) {
        space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(at, state, 3);
        placed.add(at);
    }

    private static boolean lists(GridCensus.Look look, BlockPos pos) {
        return look.rows().rows().stream().anyMatch(row -> row.pos().equals(pos));
    }

    /**
     * Two chain conveyors chained across a five-block gap, one beside an Anchor, a chest beside the other: the chest is on the Anchor's
     * grid, and a chest standing alone in the gap is not.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aChainConveyorJoinsAMachineAcrossAGap(GameTestHelper helper) {
        BlockPos pos = new BlockPos(811_000, 230, 44_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = space(helper);
            List<BlockPos> placed = new ArrayList<>();
            StationAnchorBlockEntity anchor = worldAnchor(space, pos);
            placed.add(pos);
            BlockPos near = pos.east();
            BlockPos far = pos.east(7);
            BlockPos chest = far.east();
            BlockPos alone = pos.east(4).north(2);
            set(space, placed, near, AllBlocks.CHAIN_CONVEYOR.getDefaultState());
            set(space, placed, far, AllBlocks.CHAIN_CONVEYOR.getDefaultState());
            set(space, placed, chest, Blocks.CHEST.defaultBlockState());
            set(space, placed, alone, Blocks.CHEST.defaultBlockState());
            ChainConveyorBlockEntity nearConveyor = (ChainConveyorBlockEntity) space.getBlockEntity(near);
            ChainConveyorBlockEntity farConveyor = (ChainConveyorBlockEntity) space.getBlockEntity(far);
            // Create makes a conveyor's chain stats as it first ticks; a chain added before that needs them made.
            nearConveyor.prepareStats();
            farConveyor.prepareStats();
            nearConveyor.addConnectionTo(far);
            farConveyor.addConnectionTo(near);
            Runnable tidy = () -> {
                for (BlockPos at : List.of(near, far)) {
                    if (space.getBlockEntity(at) instanceof ChainConveyorBlockEntity conveyor) {
                        conveyor.cancelDrops = true;
                    }
                }
                for (BlockPos at : placed) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            };
            helper.runAfterDelay(2, () -> {
                try {
                    helper.assertTrue(nearConveyor.connections.contains(far.subtract(near)), "the near conveyor lost its chain: " + nearConveyor.connections);
                    GridCensus.Look look = GridCensus.of(space, anchor, 0);
                    helper.assertTrue(lists(look, chest), "the chest beside the far end of the chain is not listed: " + look);
                    helper.assertFalse(lists(look, alone), "a chest standing alone in the gap is listed: " + look);
                    helper.assertTrue(look.carriers() == 1, "the walk took " + look.carriers() + " places, not the chain's far end alone: " + look);
                    helper.succeed();
                } finally {
                    tidy.run();
                }
            });
        });
    }

    /**
     * An addon's join (the GameTest pack's barrel join) beside an Anchor, joined to a chest seven blocks off: that chest and the chest
     * beside it are listed, and the walk took the joined place.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAddonsRegisteredJoinIsFollowed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(812_000, 230, 44_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = space(helper);
            List<BlockPos> placed = new ArrayList<>();
            StationAnchorBlockEntity anchor = worldAnchor(space, pos);
            placed.add(pos);
            BlockPos barrel = pos.east();
            BlockPos joined = pos.east(8);
            BlockPos beside = joined.east();
            set(space, placed, barrel, Blocks.BARREL.defaultBlockState());
            set(space, placed, joined, Blocks.CHEST.defaultBlockState());
            set(space, placed, beside, Blocks.CHEST.defaultBlockState());
            GameTestPack.BARREL_JOINS.put(barrel, List.of(joined));
            helper.runAfterDelay(2, () -> {
                try {
                    GridCensus.Look look = GridCensus.of(space, anchor, 0);
                    helper.assertTrue(lists(look, joined), "the chest the barrel is joined to is not listed: " + look);
                    helper.assertTrue(lists(look, beside), "the chest beside the joined one is not listed: " + look);
                    helper.assertTrue(look.carriers() == 1, "the walk took " + look.carriers() + " places, not the joined one alone: " + look);
                    helper.succeed();
                } finally {
                    GameTestPack.BARREL_JOINS.remove(barrel);
                    for (BlockPos at : placed) {
                        space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            });
        });
    }

    /** A join to a place in a chunk that is not loaded is left out, and the chunk stays unloaded after the census. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aJoinIntoAnUnloadedChunkLoadsNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(813_000, 230, 44_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = space(helper);
            int cz = pos.getZ() >> 4;
            int edge = (pos.getX() >> 4) + 1;
            while (edge <= (pos.getX() >> 4) + 8 && space.getChunkSource().getChunkNow(edge, cz) != null) {
                edge++;
            }
            int unloaded = edge;
            helper.assertTrue(space.getChunkSource().getChunkNow(unloaded, cz) == null, "no chunk within 8 east of the test is unloaded");
            List<BlockPos> placed = new ArrayList<>();
            StationAnchorBlockEntity anchor = worldAnchor(space, pos);
            placed.add(pos);
            BlockPos barrel = pos.east();
            set(space, placed, barrel, Blocks.BARREL.defaultBlockState());
            BlockPos far = new BlockPos((unloaded << 4) + 8, pos.getY(), pos.getZ());
            GameTestPack.BARREL_JOINS.put(barrel, List.of(far));
            Runnable tidy = () -> {
                GameTestPack.BARREL_JOINS.remove(barrel);
                for (BlockPos at : placed) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            };
            censusWhenUnloaded(helper, space, anchor, unloaded, cz, tidy, 100);
        });
    }

    /** Waits (at most {@code left} ticks) for chunk {@code unloaded} to be let go, then takes the census and checks it left the join out. */
    private static void censusWhenUnloaded(GameTestHelper helper, ServerLevel space, StationAnchorBlockEntity anchor, int unloaded, int cz,
            Runnable tidy, int left) {
        if (space.getChunkSource().getChunkNow(unloaded, cz) != null || space.getChunkSource().hasChunk(unloaded, cz)) {
            if (left <= 0) {
                tidy.run();
                helper.fail("the chunk of the joined place stayed loaded for 100 ticks");
                return;
            }
            helper.runAfterDelay(1, () -> censusWhenUnloaded(helper, space, anchor, unloaded, cz, tidy, left - 1));
            return;
        }
        try {
            GridCensus.Look look = GridCensus.of(space, anchor, 0);
            helper.assertFalse(space.getChunkSource().hasChunk(unloaded, cz) || space.getChunkSource().getChunkNow(unloaded, cz) != null,
                    "the census loaded the chunk of a joined place");
            helper.assertTrue(look.carriers() == 0, "the walk took " + look.carriers() + " places, though the joined one is not loaded: " + look);
            helper.succeed();
        } finally {
            tidy.run();
        }
    }

    /**
     * Two chain conveyors chained across a gap, one beside an Anchor; a frogport on the far conveyor's loop and a chest beside the
     * frogport, not beside the conveyor: packages get off a chain only at its frogports, so that chest is on the Anchor's grid.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aChainsFrogportJoinsTheChestBesideIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(814_000, 230, 44_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = space(helper);
            List<BlockPos> placed = new ArrayList<>();
            StationAnchorBlockEntity anchor = worldAnchor(space, pos);
            placed.add(pos);
            BlockPos near = pos.east();
            BlockPos far = pos.east(7);
            BlockPos port = far.south(2);
            BlockPos chest = port.south();
            set(space, placed, near, AllBlocks.CHAIN_CONVEYOR.getDefaultState());
            set(space, placed, far, AllBlocks.CHAIN_CONVEYOR.getDefaultState());
            set(space, placed, port, AllBlocks.PACKAGE_FROGPORT.getDefaultState());
            set(space, placed, chest, Blocks.CHEST.defaultBlockState());
            ChainConveyorBlockEntity nearConveyor = (ChainConveyorBlockEntity) space.getBlockEntity(near);
            ChainConveyorBlockEntity farConveyor = (ChainConveyorBlockEntity) space.getBlockEntity(far);
            nearConveyor.prepareStats();
            farConveyor.prepareStats();
            nearConveyor.addConnectionTo(far);
            farConveyor.addConnectionTo(near);
            // As Create's frogport target keeps it: the port's place relative to the conveyor keys the loop's ports.
            farConveyor.loopPorts.put(port.subtract(far), new ChainConveyorBlockEntity.ConnectedPort(0, null, ""));
            Runnable tidy = () -> {
                for (BlockPos at : List.of(near, far)) {
                    if (space.getBlockEntity(at) instanceof ChainConveyorBlockEntity conveyor) {
                        conveyor.cancelDrops = true;
                        conveyor.loopPorts.clear();
                    }
                }
                for (BlockPos at : placed) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            };
            try {
                GridCensus.Look look = GridCensus.of(space, anchor, 0);
                helper.assertTrue(lists(look, chest), "the chest beside the chain's frogport is not listed: " + look);
                helper.succeed();
            } finally {
                tidy.run();
            }
        });
    }

    /**
     * An addon's join that throws, and one that names a null place: the census goes on, the throwing join joins nothing, and the
     * other join's real place is still followed (the review of grid-gap-joins: a broken join must not stop the server tick).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenJoinCostsOnlyItself(GameTestHelper helper) {
        BlockPos pos = new BlockPos(815_000, 230, 44_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = space(helper);
            List<BlockPos> placed = new ArrayList<>();
            StationAnchorBlockEntity anchor = worldAnchor(space, pos);
            placed.add(pos);
            BlockPos throwing = pos.east();
            BlockPos nulls = pos.west();
            BlockPos joined = pos.east(8);
            set(space, placed, throwing, Blocks.BARREL.defaultBlockState());
            set(space, placed, nulls, Blocks.BARREL.defaultBlockState());
            set(space, placed, joined, Blocks.CHEST.defaultBlockState());
            GameTestPack.BARREL_JOINS.put(throwing, new java.util.AbstractList<BlockPos>() {
                @Override
                public BlockPos get(int index) {
                    throw new IllegalStateException("a broken addon join (test)");
                }

                @Override
                public int size() {
                    return 1;
                }
            });
            GameTestPack.BARREL_JOINS.put(nulls, java.util.Arrays.asList(null, joined));
            try {
                GridCensus.Look look = GridCensus.of(space, anchor, 0);
                helper.assertTrue(lists(look, joined), "the chest the null-naming join also names is not listed: " + look);
                helper.succeed();
            } finally {
                GameTestPack.BARREL_JOINS.remove(throwing);
                GameTestPack.BARREL_JOINS.remove(nulls);
                for (BlockPos at : placed) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        });
    }

    /**
     * Two Crafts &amp; Additions small connectors wired across a five-block gap, one beside an Anchor, a chest beside the other: the
     * chest is on the Anchor's grid (Grid part 2c), and a chest standing alone in the gap is not.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWireJoinsAMachineAcrossAGap(GameTestHelper helper) {
        BlockPos pos = new BlockPos(816_000, 230, 44_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = space(helper);
            List<BlockPos> placed = new ArrayList<>();
            StationAnchorBlockEntity anchor = worldAnchor(space, pos);
            placed.add(pos);
            BlockPos near = pos.east();
            BlockPos far = pos.east(7);
            BlockPos chest = far.east();
            BlockPos alone = pos.east(4).north(2);
            set(space, placed, near, com.mrh0.createaddition.index.CABlocks.SMALL_CONNECTOR.getDefaultState());
            set(space, placed, far, com.mrh0.createaddition.index.CABlocks.SMALL_CONNECTOR.getDefaultState());
            set(space, placed, chest, Blocks.CHEST.defaultBlockState());
            set(space, placed, alone, Blocks.CHEST.defaultBlockState());
            com.mrh0.createaddition.energy.IWireNode nearNode = (com.mrh0.createaddition.energy.IWireNode) space.getBlockEntity(near);
            com.mrh0.createaddition.energy.IWireNode farNode = (com.mrh0.createaddition.energy.IWireNode) space.getBlockEntity(far);
            // As a wire spool does: each end's node 0 holds the other end.
            nearNode.setNode(0, 0, far, com.mrh0.createaddition.energy.WireType.COPPER);
            farNode.setNode(0, 0, near, com.mrh0.createaddition.energy.WireType.COPPER);
            Runnable tidy = () -> {
                for (BlockPos at : placed) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
                // A connector taken away drops its wire.
                for (net.minecraft.world.entity.item.ItemEntity dropped : space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(pos).inflate(12))) {
                    dropped.discard();
                }
            };
            helper.runAfterDelay(2, () -> {
                try {
                    helper.assertTrue(far.equals(nearNode.getNodePos(0)), "the near connector lost its wire: " + nearNode.getNodePos(0));
                    GridCensus.Look look = GridCensus.of(space, anchor, 0);
                    helper.assertTrue(lists(look, chest), "the chest beside the far end of the wire is not listed: " + look);
                    helper.assertFalse(lists(look, alone), "a chest standing alone in the gap is listed: " + look);
                    helper.succeed();
                } finally {
                    tidy.run();
                }
            });
        });
    }
}
