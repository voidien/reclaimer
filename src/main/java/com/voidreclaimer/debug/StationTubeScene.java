package com.voidreclaimer.debug;

import com.voidreclaimer.hull.tube.TubeKind;
import com.voidreclaimer.hull.tube.TubePlan;
import com.voidreclaimer.hull.tube.TubePort;
import com.voidreclaimer.machine.SolarWingBlock;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationCoreBlockEntity;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The test scene {@code tubes}: every part of a station tube in both widths, joined as an item joins them ({@link TubePlan}): a run with a window, a
 * crossing, a quarter turn and an end cap, three blocks across and, ten up, five; a closed ring of eight bends beside them; and four Folded Solar
 * Wings on a plate, three of which move as one. Loose blocks, no ship; building again clears it first.
 */
public final class StationTubeScene {
    /** The middle of the ring's first tube, from the scene's middle. */
    public static final BlockPos RING = new BlockPos(-24, 0, -8);
    /** The first of three wings side by side, along +x; a fourth stands alone three blocks past them. All open north. */
    public static final BlockPos WINGS = new BlockPos(2, 0, -14);
    /** The station with collars: the block of its tube's way through next to its western collar. */
    public static final BlockPos COLLARS = new BlockPos(0, 0, 44);
    private static final String COLLAR_STATION = "Test Collars";
    private static final String COLLAR_SHUTTLE = "Test Collar Shuttle";
    private static final int REACH = 40;

    private StationTubeScene() {}

    static TestScenes.View build(ServerLevel level, BlockPos origin) {
        BlockPos.betweenClosed(origin.offset(-REACH, -6, -28), origin.offset(REACH, 20, 28)).forEach(pos -> {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        });
        for (int width : new int[] {3, 5}) {
            BlockPos first = origin.above(width == 3 ? 0 : 10);
            run(level, new TubePort(first, Direction.EAST, null), Direction.SOUTH, width, List.of(TubeKind.SECTION, TubeKind.WINDOW, TubeKind.SECTION, TubeKind.CROSSING, TubeKind.SECTION,
                    TubeKind.BEND, TubeKind.SECTION, TubeKind.SECTION, TubeKind.BEND, TubeKind.SECTION, TubeKind.CAP));
            run(level, new TubePort(first.west(), Direction.WEST, null), Direction.SOUTH, width, List.of(TubeKind.CAP));
        }
        ring(level, origin.offset(RING));
        BlockState plate = ModBlocks.HULL.get(com.voidreclaimer.hull.HullGrade.STANDARD.name()).block().get().defaultBlockState();
        for (int x : new int[] {0, 1, 2, 5}) {
            BlockPos at = origin.offset(WINGS).east(x);
            level.setBlock(at.south(), plate, Block.UPDATE_ALL);
            level.setBlock(at, ModBlocks.SOLAR_WING.get().defaultBlockState().setValue(SolarWingBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        }
        collars(level, origin.offset(COLLARS));
        return new TestScenes.View(Vec3.atCenterOf(origin).add(6, 14, -30), 0f, 20f);
    }

    /**
     * A small station with a Docking Collar at each end of its tube, and a shuttle with one of its own at the powered eastern end, which docks it at
     * once. Built once, as the scenes' other ships are.
     */
    private static void collars(ServerLevel level, BlockPos first) {
        if (SubLevelContainer.getContainer(level).getAllSubLevels().stream().anyMatch(ship -> !ship.isRemoved() && COLLAR_STATION.equals(ship.getName()))) {
            return;
        }
        run(level, new TubePort(first, Direction.EAST, null), Direction.DOWN, 3, List.of(TubeKind.SECTION, TubeKind.WINDOW, TubeKind.SECTION, TubeKind.COLLAR));
        run(level, new TubePort(first.west(), Direction.WEST, null), Direction.DOWN, 3, List.of(TubeKind.COLLAR));
        level.setBlock(first.offset(3, 2, 0), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        BlockPos heart = first.offset(1, 2, 0);
        level.setBlock(heart, ModBlocks.STATION_CORE.get().defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(heart) instanceof StationCoreBlockEntity core) {
            core.setStationName(COLLAR_STATION);
            StationAssembly.assemble(core);
        }
        BlockPos bow = first.east(4);
        run(level, new TubePort(bow.east(), Direction.EAST, null), Direction.DOWN, 3, List.of(TubeKind.WINDOW, TubeKind.CAP));
        run(level, new TubePort(bow, Direction.WEST, null), Direction.UP, 3, List.of(TubeKind.COLLAR));
        List<BlockPos> hull = BlockPos.betweenClosedStream(bow.offset(0, -1, -1), bow.offset(2, 1, 1)).filter(pos -> !level.getBlockState(pos).isAir()).map(BlockPos::immutable).toList();
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, hull.getFirst(), hull, new BoundingBox3i(bow.offset(0, -1, -1), bow.offset(2, 1, 1)));
        if (ship != null) {
            ship.setName(COLLAR_SHUTTLE);
        }
    }

    /** Joins {@code kinds} one after another from {@code port} on, the bends turning toward {@code aim}; the end left open, or null after a cap. */
    public static TubePort run(ServerLevel level, TubePort port, Direction aim, int width, List<TubeKind> kinds) {
        TubePort end = port;
        for (TubeKind kind : kinds) {
            TubePlan plan = TubePlan.on(level, end, Vec3.atLowerCornerOf(aim.getNormal()), kind, made -> ModBlocks.TUBES.get(ModBlocks.tube(made, width)).get());
            if (plan.why() != null) {
                throw new IllegalStateException(kind + " can't go on " + end + ": " + plan.why());
            }
            plan.missing().forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_ALL));
            end = plan.end(end);
        }
        return end;
    }

    /** Eight bends, each pair a quarter turn, back to where they began; the first tube goes east from {@code first}. */
    private static void ring(ServerLevel level, BlockPos first) {
        TubePort end = new TubePort(first, Direction.EAST, null);
        for (Direction aim : List.of(Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST)) {
            end = run(level, end, aim, 3, List.of(TubeKind.BEND, TubeKind.BEND));
        }
    }
}
