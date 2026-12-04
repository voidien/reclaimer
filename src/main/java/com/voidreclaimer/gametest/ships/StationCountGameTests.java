package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.perf.ShipCostBench;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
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
    /** Blocks placed in a ship's plot: no neighbour's shape is updated, so a waterlogged slab beside one schedules no water to flow. */
    private static final int IN_PLOT = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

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
        scene(helper, pos, 1_201L, (space, ships) -> {
            StringBuilder wrong = new StringBuilder();
            int emptySections = 0;
            for (int i = 0; i < ships.size(); i++) {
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
            helper.assertTrue(wrong.isEmpty(), "the walk of a ship's blocks differs from the walk of every cell:" + wrong);
            helper.assertTrue(emptySections > 0, "no plot chunk's box held an empty section, so the step over one was not tried");
        });
    }

    /**
     * The count adds up each section a plot chunk's box holds whole from the section's palette and reads cell by cell only the sections
     * the box cuts (2026-12-01, {@code station-count-sections}), and gives the number the walk of every cell gives. Three seeded ships as
     * above, each then changed in its plot as a player changes a station ({@link #change}): a dense cube across a section line and a chunk
     * line, blocks broken (the walk's first and last among them, on their boxes' faces) and placed, and a whole section of a seeded mix
     * with waterlogged slabs in it, a section of only air between it and the ship. Then every section's counts are made again as a chunk's
     * load makes them (vanilla's own count of a section counts a block holding water twice there), and last a block is written straight
     * into a section the box cuts, outside the box, as only something writing sections past the chunk could: the walk leaves it out, so
     * the count must too.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aStationsCountReadsWholeSectionsFromTheirPalettesAndGivesTheWalksNumber(GameTestHelper helper) {
        BlockPos pos = new BlockPos(647_000, 120, 2_992);
        scene(helper, pos, 1_301L, (space, ships) -> {
            StringBuilder wrong = new StringBuilder();
            int[] kinds = new int[3];
            int past = 0;
            for (int i = 0; i < ships.size(); i++) {
                ServerSubLevel ship = ships.get(i);
                change(space, ship, RandomSource.create(1_401L + i));
                compare(wrong, "ship " + i + " changed", space, ship);
                withBoxes(ship).forEach(holder -> Arrays.stream(holder.getChunk().getSections()).forEach(LevelChunkSection::recalcBlockCounts));
                compare(wrong, "ship " + i + " counted again as a load counts", space, ship);
                int[] seen = sectionKinds(ship);
                for (int k = 0; k < kinds.length; k++) {
                    kinds[k] += seen[k];
                }
                if (writePastTheBox(wrong, "ship " + i + " with a block written past its box", space, ship)) {
                    past++;
                }
            }
            helper.assertTrue(wrong.isEmpty(), "the count of a ship's blocks differs from the walk of every cell:" + wrong);
            helper.assertTrue(kinds[0] > 0 && kinds[1] > 0 && kinds[2] > 0, String.format(Locale.ROOT,
                    "the boxes held %d whole sections with blocks, %d whole sections of only air and %d cut sections with blocks: each kind is needed",
                    kinds[0], kinds[1], kinds[2]));
            helper.assertTrue(past > 0, "no box cut a section with a cell outside it, so no block was written past a box");
        });
    }

    /**
     * Sable's box of a plot chunk holds every block of the chunk that is not air, after the assembly and after the changes of
     * {@link #change}. Its bytecode says why: the box is made from every cell when the holder is made, grows with each block placed through
     * the chunk, and is made again when a block on one of its faces goes. A block written straight into a section, past the chunk, is not
     * seen, so the count still reads a cut section's cells inside the box only, as the walk does: this is a finding about Sable, not
     * something the count relies on (2026-12-01, {@code station-count-sections}).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPlotChunkHoldsNoBlockOutsideItsBox(GameTestHelper helper) {
        BlockPos pos = new BlockPos(648_000, 120, 2_992);
        scene(helper, pos, 1_501L, (space, ships) -> {
            StringBuilder wrong = new StringBuilder();
            for (int i = 0; i < ships.size(); i++) {
                ServerSubLevel ship = ships.get(i);
                outside(wrong, "ship " + i + " as assembled", ship);
                change(space, ship, RandomSource.create(1_601L + i));
                outside(wrong, "ship " + i + " changed", ship);
            }
            helper.assertTrue(wrong.isEmpty(), "a plot chunk held blocks outside its box:" + wrong);
        });
    }

    /**
     * Builds {@link #SHIPS} seeded ships from {@code pos} along x, hands them to {@code body} five ticks later, then removes them and lets
     * their chunks go, whatever the body found, and passes the test if the body threw nothing.
     */
    private static void scene(GameTestHelper helper, BlockPos pos, long seed, BiConsumer<ServerLevel, List<ServerSubLevel>> body) {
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
                ships.add(build(space, pos.offset(i * APART, 0, 0), RandomSource.create(seed + i)));
            }
            helper.runAfterDelay(5, () -> {
                try {
                    body.accept(space, ships);
                } finally {
                    SubLevelContainer container = SubLevelContainer.getContainer(space);
                    ships.forEach(ship -> container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED));
                    held.forEach(chunk -> space.setChunkForced(chunk[0], chunk[1], false));
                }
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

    /**
     * Changes a ship in its plot, through the level as a block placed or broken goes, in seeded places: a cube of stone and glass 6 blocks
     * on a side across the bottom section line of one chunk's box and into the next chunk along x; 20 blocks broken and 20 placed on or
     * just outside the boxes; the walk's first and last blocks broken (each lies on its box's face, so Sable makes that box again); and,
     * last, a whole section of a seeded mix (a fifth air, the rest stone, glass, iron and waterlogged slabs) two sections above one
     * chunk's top, so the section between holds only air and the box holds both whole.
     */
    private static void change(ServerLevel level, ServerSubLevel ship, RandomSource random) {
        List<PlotChunkHolder> holders = withBoxes(ship);
        BlockState slab = Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED, true);
        BlockState[] kinds = {Blocks.STONE.defaultBlockState(), Blocks.GLASS.defaultBlockState(), Blocks.IRON_BLOCK.defaultBlockState(), slab};
        for (PlotChunkHolder holder : holders) {
            PlotChunkHolder next = holders.stream().filter(other -> other.getPos().x == holder.getPos().x + 1 && other.getPos().z == holder.getPos().z)
                    .findFirst().orElse(null);
            if (next != null) {
                var box = holder.getBoundingBox();
                int line = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(box.minY()));
                BlockPos corner = new BlockPos(holder.getPos().getMinBlockX() + 13, line - 3, holder.getPos().getMinBlockZ() + random.nextInt(11));
                for (int x = 0; x < 6; x++) {
                    for (int y = 0; y < 6; y++) {
                        for (int z = 0; z < 6; z++) {
                            level.setBlock(corner.offset(x, y, z), random.nextBoolean() ? Blocks.STONE.defaultBlockState() : Blocks.GLASS.defaultBlockState(), IN_PLOT);
                        }
                    }
                }
                break;
            }
        }
        List<BlockPos> blocks = StationAssembly.blocksOf(level, ship);
        for (int i = 0; i < 20; i++) {
            level.setBlock(blocks.get(random.nextInt(blocks.size())), Blocks.AIR.defaultBlockState(), IN_PLOT);
        }
        // A chunk whose last blocks went has no box now: each step below asks for the holders that still have one.
        holders = withBoxes(ship);
        for (int i = 0; i < 20; i++) {
            PlotChunkHolder holder = holders.get(random.nextInt(holders.size()));
            var box = holder.getBoundingBox();
            if (box == null) {
                continue;
            }
            int x = Math.clamp(box.minX() - 1 + random.nextInt(box.maxX() - box.minX() + 3), 0, 15);
            int z = Math.clamp(box.minZ() - 1 + random.nextInt(box.maxZ() - box.minZ() + 3), 0, 15);
            int y = box.minY() - 1 + random.nextInt(box.maxY() - box.minY() + 3);
            level.setBlock(new BlockPos(holder.getPos().getMinBlockX() + x, y, holder.getPos().getMinBlockZ() + z), kinds[random.nextInt(kinds.length)], IN_PLOT);
        }
        blocks = StationAssembly.blocksOf(level, ship);
        level.setBlock(blocks.getFirst(), Blocks.AIR.defaultBlockState(), IN_PLOT);
        level.setBlock(blocks.getLast(), Blocks.AIR.defaultBlockState(), IN_PLOT);
        holders = withBoxes(ship);
        PlotChunkHolder holder = holders.get(random.nextInt(holders.size()));
        int bottom = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(holder.getBoundingBox().maxY()) + 2);
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    BlockState state = random.nextInt(5) == 0 ? Blocks.AIR.defaultBlockState() : kinds[random.nextInt(kinds.length)];
                    level.setBlock(new BlockPos(holder.getPos().getMinBlockX() + x, bottom + y, holder.getPos().getMinBlockZ() + z), state, IN_PLOT);
                }
            }
        }
    }

    /** Adds to {@code wrong} when the count differs from the walk of every cell, or the ship has no blocks to count. */
    private static void compare(StringBuilder wrong, String label, ServerLevel level, ServerSubLevel ship) {
        int every = everyCell(ship).size();
        int counted = StationAssembly.countOf(level, ship);
        if (counted != every || every == 0) {
            wrong.append(' ').append(label).append(": every cell shows ").append(every).append(", the count gives ").append(counted).append(';');
        }
    }

    /**
     * Writes a block of stone straight into a section that one of the ship's boxes cuts, at a cell outside the box, past the chunk so that
     * Sable does not see it; compares the count with the walk; and takes the block out again the same way. False when no box cut a section
     * with a cell outside it.
     */
    private static boolean writePastTheBox(StringBuilder wrong, String label, ServerLevel level, ServerSubLevel ship) {
        for (PlotChunkHolder holder : withBoxes(ship)) {
            var box = holder.getBoundingBox();
            int x = box.minX(), y = box.minY(), z = box.minZ();
            if ((box.minY() & 15) != 0) {
                y = box.minY() - 1;
            } else if ((box.maxY() & 15) != 15) {
                y = box.maxY() + 1;
            } else if (box.minX() > 0) {
                x = box.minX() - 1;
            } else if (box.maxX() < 15) {
                x = box.maxX() + 1;
            } else if (box.minZ() > 0) {
                z = box.minZ() - 1;
            } else if (box.maxZ() < 15) {
                z = box.maxZ() + 1;
            } else {
                continue;
            }
            LevelChunkSection section = holder.getChunk().getSections()[holder.getChunk().getSectionIndex(y)];
            section.setBlockState(x, y & 15, z, Blocks.STONE.defaultBlockState());
            compare(wrong, label, level, ship);
            section.setBlockState(x, y & 15, z, Blocks.AIR.defaultBlockState());
            return true;
        }
        return false;
    }

    /**
     * How many sections of each kind the ship's boxes reach into: whole with blocks, whole with only air, and cut with blocks (a section
     * the box cuts that holds only air is in none).
     */
    private static int[] sectionKinds(ServerSubLevel ship) {
        int[] kinds = new int[3];
        for (PlotChunkHolder holder : withBoxes(ship)) {
            var box = holder.getBoundingBox();
            LevelChunk chunk = holder.getChunk();
            boolean column = box.minX() == 0 && box.maxX() == 15 && box.minZ() == 0 && box.maxZ() == 15;
            for (int sectionY = SectionPos.blockToSectionCoord(box.minY()); sectionY <= SectionPos.blockToSectionCoord(box.maxY()); sectionY++) {
                int index = chunk.getSectionIndexFromSectionY(sectionY);
                if (index < 0 || index >= chunk.getSections().length) {
                    continue;
                }
                boolean empty = chunk.getSections()[index].hasOnlyAir();
                boolean whole = column && box.minY() <= SectionPos.sectionToBlockCoord(sectionY) && box.maxY() >= SectionPos.sectionToBlockCoord(sectionY) + 15;
                if (whole) {
                    kinds[empty ? 1 : 0]++;
                } else if (!empty) {
                    kinds[2]++;
                }
            }
        }
        return kinds;
    }

    /** Adds to {@code wrong} each plot chunk of the ship holding a block that is not air outside its box, with how many and the first. */
    private static void outside(StringBuilder wrong, String label, ServerSubLevel ship) {
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            LevelChunk chunk = holder.getChunk();
            if (chunk == null) {
                continue;
            }
            var box = holder.getBoundingBox();
            int found = 0;
            BlockPos first = null;
            LevelChunkSection[] sections = chunk.getSections();
            for (int index = 0; index < sections.length; index++) {
                if (sections[index].hasOnlyAir()) {
                    continue;
                }
                int bottom = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index));
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            int at = bottom + y;
                            boolean inside = box != null && x >= box.minX() && x <= box.maxX() && at >= box.minY() && at <= box.maxY()
                                    && z >= box.minZ() && z <= box.maxZ();
                            if (!inside && !sections[index].getBlockState(x, y, z).isAir()) {
                                found++;
                                if (first == null) {
                                    first = new BlockPos(holder.getPos().getMinBlockX() + x, at, holder.getPos().getMinBlockZ() + z);
                                }
                            }
                        }
                    }
                }
            }
            if (found > 0) {
                wrong.append(' ').append(label).append(": chunk ").append(holder.getPos()).append(" has ").append(found)
                        .append(" outside its box ").append(box).append(", the first at ").append(first.toShortString()).append(';');
            }
        }
    }

    /** The ship's loaded plot chunks that have a chunk and a box: the ones the walk reads. */
    private static List<PlotChunkHolder> withBoxes(ServerSubLevel ship) {
        List<PlotChunkHolder> out = new ArrayList<>();
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            if (holder.getChunk() != null && holder.getBoundingBox() != null) {
                out.add(holder);
            }
        }
        return out;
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
