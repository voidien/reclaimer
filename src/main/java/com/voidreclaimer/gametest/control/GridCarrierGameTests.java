package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.control.GridCensus;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestGrids;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Grid part 2a ({@code control/CarrierWalk}, the owner's answer {@code n1203g-cp2-joins-scope}): a world-standing station's grid follows its
 * carriers ({@code #void_reclaimer:grid_carriers}) past the blocks its heart's fill takes, through loaded chunks only, and a ship's grid
 * does not change. A fill under the heart's limit already takes every block touching the station, so each world test sets
 * {@code station.anchorMaxBlocks} to 1, the Anchor alone: their own batch, which puts the value back.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class GridCarrierGameTests {
    private GridCarrierGameTests() {}

    private static final String BATCH = "grid_carriers";

    @AfterBatch(batch = BATCH)
    public static void afterCarriers(ServerLevel level) {
        Config.ANCHOR_MAX_BLOCKS.set(Config.ANCHOR_MAX_BLOCKS.getDefault());
    }

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    private static StationAnchorBlockEntity worldAnchor(ServerLevel space, BlockPos pos) {
        space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(pos, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
        StationAnchorBlockEntity anchor = (StationAnchorBlockEntity) space.getBlockEntity(pos);
        anchor.setStationName("Carrier");
        return anchor;
    }

    private static boolean lists(GridCensus.Look look, BlockPos pos) {
        return look.rows().rows().stream().anyMatch(row -> row.pos().equals(pos));
    }

    /**
     * A line of {@code length} {@code carrier} blocks east of an Anchor holding only itself, a chest at its end: the chest is listed, as
     * many carriers walked as the line holds; with the limit back, the fill takes them all and the walk is not taken.
     */
    private static void aLineLeadsTheGridToItsChest(GameTestHelper helper, BlockPos pos, BlockState carrier, int length) {
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = space(helper);
            List<BlockPos> placed = new ArrayList<>();
            StationAnchorBlockEntity anchor = worldAnchor(space, pos);
            placed.add(pos);
            for (int i = 1; i <= length + 1; i++) {
                BlockPos at = pos.east(i);
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(at, i <= length ? carrier : Blocks.CHEST.defaultBlockState(), 3);
                placed.add(at);
            }
            BlockPos chest = pos.east(length + 1);
            BlockPos apart = pos.east(length + 1).north();
            space.setBlock(apart, Blocks.CHEST.defaultBlockState(), 3);
            placed.add(apart);
            Config.ANCHOR_MAX_BLOCKS.set(1);
            helper.runAfterDelay(2, () -> {
                try {
                    GridCensus.Look look = GridCensus.of(space, anchor, 0);
                    helper.assertTrue(look.reached() == 1, "the Anchor's fill at a limit of 1 reached " + look.reached() + " blocks: " + look);
                    helper.assertTrue(lists(look, chest), "the chest at the end of the line of " + carrier.getBlock() + " is not listed: " + look);
                    helper.assertFalse(lists(look, apart), "a chest touching only the first chest, not a carrier, is listed: " + look);
                    helper.assertTrue(look.carriers() == length && !look.carriersCut(),
                            "the walk followed " + look.carriers() + " carriers, not the line's " + length + ": " + look);
                    Config.ANCHOR_MAX_BLOCKS.set(Config.ANCHOR_MAX_BLOCKS.getDefault());
                    GridCensus.Look whole = GridCensus.of(space, anchor, 0);
                    helper.assertTrue(lists(whole, chest) && whole.carriers() == 0,
                            "under its limit, the fill does not take the line and its chests alone: " + whole);
                    helper.succeed();
                } finally {
                    Config.ANCHOR_MAX_BLOCKS.set(Config.ANCHOR_MAX_BLOCKS.getDefault());
                    for (BlockPos at : placed) {
                        space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            });
        });
    }

    /** A Storage Link Cable line from a world station to a chest past the fill's limit lists that chest. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aWorldStationsCableLineListsTheMachineAtItsEnd(GameTestHelper helper) {
        aLineLeadsTheGridToItsChest(helper, new BlockPos(794_000, 230, 43_000), ModBlocks.STORAGE_LINK_CABLE.get().defaultBlockState(), 6);
    }

    /** A vanilla Chain the GameTest pack adds to {@code #void_reclaimer:grid_carriers} carries the grid as a cable does. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aBlockADatapackTagsACarrierCarriesTheGrid(GameTestHelper helper) {
        helper.assertTrue(Blocks.CHAIN.defaultBlockState().is(ModBlocks.GRID_CARRIERS), "the GameTest pack does not tag the chain a grid carrier");
        aLineLeadsTheGridToItsChest(helper, new BlockPos(797_000, 230, 43_000), Blocks.CHAIN.defaultBlockState(), 4);
    }

    /**
     * The carrier walk stops at a chunk that is not loaded and loads nothing: a cable line from the Anchor to the last block of the loaded
     * area is walked whole, and the chunk past it is still not loaded after the walk.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aCarrierWalkStopsAtAnUnloadedChunk(GameTestHelper helper) {
        BlockPos pos = new BlockPos(798_000, 230, 43_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = space(helper);
            int cz = pos.getZ() >> 4;
            int edge = (pos.getX() >> 4) + 1;
            while (edge <= (pos.getX() >> 4) + 8 && space.getChunkSource().getChunkNow(edge, cz) != null) {
                edge++;
            }
            int unloaded = edge;
            helper.assertTrue(space.getChunkSource().getChunkNow(unloaded, cz) == null, "no chunk within 8 east of the test is unloaded");
            int endX = (unloaded << 4) - 1;
            StationAnchorBlockEntity anchor = worldAnchor(space, pos);
            // No neighbour or shape updates (2 | 16): those read the next block over, which past the line would load its chunk.
            int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
            for (int x = pos.getX() + 1; x <= endX; x++) {
                BlockPos at = new BlockPos(x, pos.getY(), pos.getZ());
                space.setBlock(at, Blocks.AIR.defaultBlockState(), quiet);
                space.setBlock(at, ModBlocks.STORAGE_LINK_CABLE.get().defaultBlockState(), quiet);
            }
            Config.ANCHOR_MAX_BLOCKS.set(1);
            Runnable tidy = () -> {
                Config.ANCHOR_MAX_BLOCKS.set(Config.ANCHOR_MAX_BLOCKS.getDefault());
                for (int x = pos.getX() + 1; x <= endX; x++) {
                    space.setBlock(new BlockPos(x, pos.getY(), pos.getZ()), Blocks.AIR.defaultBlockState(), quiet);
                }
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            };
            walkPastTheEdge(helper, space, anchor, unloaded, cz, endX - pos.getX(), tidy, 100);
        });
    }

    /** Waits (at most {@code left} ticks) for chunk {@code unloaded} to be let go, then walks the station and checks the walk stopped there. */
    private static void walkPastTheEdge(GameTestHelper helper, ServerLevel space, StationAnchorBlockEntity anchor, int unloaded, int cz, int line,
            Runnable tidy, int left) {
        if (space.getChunkSource().getChunkNow(unloaded, cz) != null || space.getChunkSource().hasChunk(unloaded, cz)) {
            if (left <= 0) {
                tidy.run();
                helper.fail("the chunk past the line stayed loaded for 100 ticks after the line was placed");
                return;
            }
            helper.runAfterDelay(1, () -> walkPastTheEdge(helper, space, anchor, unloaded, cz, line, tidy, left - 1));
            return;
        }
        try {
            GridCensus.Look look = GridCensus.of(space, anchor, 0);
            helper.assertFalse(space.getChunkSource().hasChunk(unloaded, cz) || space.getChunkSource().getChunkNow(unloaded, cz) != null,
                    "the carrier walk loaded the chunk past the loaded area");
            helper.assertTrue(look.carriers() == line, "the walk followed " + look.carriers() + " carriers, not the line's " + line + ": " + look);
            helper.succeed();
        } finally {
            tidy.run();
        }
    }

    /**
     * A ship's grid is its plot, which holds everything touching it already: a cable line in the world from beside the deck to a chest
     * changes nothing, no carriers walked and the world's chest not listed, with the heart's limit at 1 too.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aShipsGridIsUnchangedByCarriers(GameTestHelper helper) {
        BlockPos pos = new BlockPos(799_000, 230, 43_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            TestGrids.Grid grid = TestGrids.build(space, pos);
            List<BlockPos> placed = new ArrayList<>();
            int out = TestGrids.HALF + 1;
            for (int i = 0; i <= 3; i++) {
                BlockPos at = pos.east(out + i);
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(at, i < 3 ? ModBlocks.STORAGE_LINK_CABLE.get().defaultBlockState() : Blocks.CHEST.defaultBlockState(), 3);
                placed.add(at);
            }
            Config.ANCHOR_MAX_BLOCKS.set(1);
            helper.runAfterDelay(5, () -> {
                try {
                    GridCensus.Look look = GridCensus.of(space, grid.deck().ship(), 0);
                    helper.assertTrue(look.carriers() == 0 && !look.carriersCut(), "a ship's grid walked carriers: " + look);
                    helper.assertFalse(lists(look, placed.get(3)), "a ship's grid lists a chest in the world at the end of a cable line: " + look);
                    helper.assertTrue(look.rows().rows().size() > 0, "the deck's grid lists nothing: " + look);
                    helper.succeed();
                } finally {
                    Config.ANCHOR_MAX_BLOCKS.set(Config.ANCHOR_MAX_BLOCKS.getDefault());
                    for (BlockPos at : placed) {
                        space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    }
                    grid.remove(space);
                    HeldDecks.removeShipsNear(space, pos, 16);
                }
            });
        });
    }
}
