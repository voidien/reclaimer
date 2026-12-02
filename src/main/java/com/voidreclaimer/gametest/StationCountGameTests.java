package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A ship's blocks as {@code StationAssembly} lists and counts them, for a station's goggles, its upkeep and every other reader. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StationCountGameTests {
    private StationCountGameTests() {}

    /** Ships built, each from a seed of its own, side by side. */
    private static final int SHIPS = 3;
    /** Blocks from one ship's corner to the next's. */
    private static final int APART = 48;

    /**
     * The walk of a ship's blocks steps over a section that holds only air, with one position moved from cell to cell (2026-12-01,
     * {@code station-count-walks-whole-plot}); it finds what the walk of every cell found, in the same order, and the count is the list's
     * size. Three ships of seeded shapes: a deck two or three chunks long, a pillar 17 to 60 blocks tall at one end and a beam along its
     * top, so the deck's far chunks hold blocks only at their bottom and top with empty sections between, and loose blocks of several
     * kinds on the deck and the beam, each shape at a seeded height and offset from the chunks' edges.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShipsBlocksAreFoundAsEveryCellOfItsBoxesShowsThem(GameTestHelper helper) {
        BlockPos pos = new BlockPos(646_000, 120, 2_992);
        ServerLevel space = TestPlayers.deepSpace(helper);
        // The ships reach at most 16 + 34 blocks past their corners along x, and 8 along z: one row of chunks.
        List<int[]> held = new ArrayList<>();
        for (int x = pos.getX() >> 4; x <= (pos.getX() + APART * SHIPS + 16) >> 4; x++) {
            space.setChunkForced(x, pos.getZ() >> 4, true);
            held.add(new int[] {x, pos.getZ() >> 4});
        }
        helper.runAfterDelay(5, () -> {
            ShipCostBench.clear(space, pos.offset(APART * SHIPS / 2, 40, 4), APART * SHIPS / 2 + 4, 44, 6);
            List<ServerSubLevel> ships = new ArrayList<>();
            for (int i = 0; i < SHIPS; i++) {
                ships.add(build(space, pos.offset(i * APART, 0, 0), RandomSource.create(1_201L + i)));
            }
            helper.runAfterDelay(5, () -> {
                StringBuilder wrong = new StringBuilder();
                int emptySections = 0;
                for (int i = 0; i < SHIPS; i++) {
                    ServerSubLevel ship = ships.get(i);
                    List<BlockPos> everyCell = everyCell(ship);
                    List<BlockPos> found = StationAssembly.blocksOf(space, ship);
                    int counted = StationAssembly.countOf(space, ship);
                    if (!found.equals(everyCell) || counted != everyCell.size() || everyCell.isEmpty()) {
                        wrong.append(" ship ").append(i).append(": every cell shows ").append(everyCell.size()).append(", the walk lists ")
                                .append(found.size()).append(found.equals(everyCell) ? " the same" : " others").append(" and counts ").append(counted);
                    }
                    emptySections += emptySectionsInBoxes(ship);
                }
                SubLevelContainer container = SubLevelContainer.getContainer(space);
                ships.forEach(ship -> container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED));
                held.forEach(chunk -> space.setChunkForced(chunk[0], chunk[1], false));
                helper.assertTrue(wrong.isEmpty(), "the walk of a ship's blocks differs from the walk of every cell:" + wrong);
                helper.assertTrue(emptySections > 0, "no plot chunk's box held an empty section, so the step over one was not tried");
                helper.succeed();
            });
        });
    }

    /** A seeded ship: a deck, a pillar at one end, a beam along its top, and loose blocks on the deck and the beam. */
    private static ServerSubLevel build(ServerLevel level, BlockPos corner, RandomSource random) {
        BlockPos at = corner.offset(random.nextInt(16), random.nextInt(16), 0);
        int length = 20 + random.nextInt(15);
        int width = 3 + random.nextInt(6);
        int height = 17 + random.nextInt(44);
        BlockState[] kinds = {Blocks.STONE.defaultBlockState(), Blocks.GLASS.defaultBlockState(), Blocks.SMOOTH_STONE_SLAB.defaultBlockState(),
                Blocks.IRON_BLOCK.defaultBlockState(), Blocks.OAK_PLANKS.defaultBlockState()};
        List<BlockPos> placed = new ArrayList<>();
        for (int x = 0; x < length; x++) {
            for (int z = 0; z < width; z++) {
                placed.add(set(level, at.offset(x, 0, z), Blocks.STONE.defaultBlockState()));
            }
            placed.add(set(level, at.offset(x, height, 0), Blocks.STONE.defaultBlockState()));
        }
        for (int y = 1; y < height; y++) {
            placed.add(set(level, at.offset(0, y, 0), Blocks.STONE.defaultBlockState()));
        }
        for (int i = 0; i < 30; i++) {
            boolean onBeam = random.nextBoolean();
            BlockPos loose = onBeam ? at.offset(1 + random.nextInt(length - 1), height + 1, 0) : at.offset(1 + random.nextInt(length - 1), 1, random.nextInt(width));
            placed.add(set(level, loose, kinds[random.nextInt(kinds.length)]));
        }
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, level, 10_000, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, at, gathered.blocks(), gathered.boundingBox());
        if (ship == null) {
            throw new IllegalStateException("Sable would not assemble the test ship at " + at);
        }
        ship.setName("vr_test_count_" + corner.getX());
        return ship;
    }

    private static BlockPos set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        return pos;
    }

    /** The ship's non-air blocks found as the walk found them before: every cell of each plot chunk's box read, a position for each. */
    private static List<BlockPos> everyCell(ServerSubLevel ship) {
        List<BlockPos> out = new ArrayList<>();
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            LevelChunk chunk = holder.getChunk();
            var box = holder.getBoundingBox();
            if (chunk == null || box == null) {
                continue;
            }
            int originX = holder.getPos().getMinBlockX(), originZ = holder.getPos().getMinBlockZ();
            for (int x = box.minX(); x <= box.maxX(); x++) {
                for (int y = box.minY(); y <= box.maxY(); y++) {
                    for (int z = box.minZ(); z <= box.maxZ(); z++) {
                        BlockPos cell = new BlockPos(originX + x, y, originZ + z);
                        if (!chunk.getBlockState(cell).isAir()) {
                            out.add(cell);
                        }
                    }
                }
            }
        }
        return out;
    }

    /** How many sections of only air lie inside the ship's plot chunks' boxes: the ones the walk steps over. */
    private static int emptySectionsInBoxes(ServerSubLevel ship) {
        int empty = 0;
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            LevelChunk chunk = holder.getChunk();
            var box = holder.getBoundingBox();
            if (chunk == null || box == null) {
                continue;
            }
            for (int section = box.minY() >> 4; section <= box.maxY() >> 4; section++) {
                int index = chunk.getSectionIndexFromSectionY(section);
                if (index >= 0 && index < chunk.getSections().length && chunk.getSections()[index].hasOnlyAir()) {
                    empty++;
                }
            }
        }
        return empty;
    }
}
