package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.hull.tube.TubeBlock;
import com.voidreclaimer.hull.tube.TubeKind;
import com.voidreclaimer.hull.tube.TubePlan;
import com.voidreclaimer.hull.tube.TubePort;
import com.voidreclaimer.machine.SolarWingBlock;
import com.voidreclaimer.machine.SolarWingBlockEntity;
import com.voidreclaimer.machine.SolarWingRules;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.StationAssembly;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What is many blocks across, set aboard a ship where the next chunk of its plot is not made yet ({@code PlotRoom}). */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class PlotRoomGameTests {
    private PlotRoomGameTests() {}

    /** A row of stone aboard the station out from its Anchor {@code way}, up to the last block whose third neighbour is in no chunk yet; that block. */
    static BlockPos rowToTheEdge(GameTestHelper helper, ServerLevel space, String station, Direction way) {
        BlockPos at = StationRigs.anchorOf(space, station).getBlockPos().relative(way);
        for (int i = 0; i < 32; i++, at = at.relative(way)) {
            helper.assertTrue(space.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState()), "no stone at " + at.toShortString());
            if (!space.isLoaded(at.relative(way, 3))) {
                return at;
            }
        }
        throw new IllegalStateException("every chunk " + way + " of the Anchor is made");
    }

    /** A Folded Solar Wing three blocks from the edge of what is made unfolds all the way, and a crossing set down there is whole. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWingAndACrossingGrowIntoAPlotChunkNotMadeYet(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_885_800, 200, 3_000);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        String station = "vr_test_" + pos.getX() + "_station";
        TestAreas.inLoadedArea(helper, pos, 12, () -> {
            var built = StationRigs.anchorStation(space.getServer(), space, pos, station);
            helper.assertTrue(built == StationAssembly.Result.ASSEMBLED, "the station: " + built);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> {
                        BlockPos root = rowToTheEdge(helper, space, station, Direction.EAST);
                        space.setBlockAndUpdate(root, ModBlocks.SOLAR_WING.get().defaultBlockState().setValue(SolarWingBlock.FACING, Direction.EAST));
                        helper.assertTrue(!space.isLoaded(root.east(3)), "the wing's root has made the next chunk already");
                        var wing = (SolarWingBlockEntity) space.getBlockEntity(root);
                        var blocked = wing.set(true);
                        helper.assertTrue(blocked == null, blocked == null ? "" : "blocked " + blocked.out() + " out by " + blocked.what().getString());
                        long sheets = IntStream.rangeClosed(1, SolarWingRules.LENGTH).filter(out -> space.getBlockState(root.east(out)).is(ModBlocks.SOLAR_WING_SHEET.get())).count();
                        helper.assertTrue(sheets == SolarWingRules.LENGTH, sheets + " sheets are out");

                        BlockPos end = rowToTheEdge(helper, space, station, Direction.WEST);
                        TubePlan plan = TubePlan.on(space, new TubePort(end.west(), Direction.WEST, null), Vec3.ZERO, TubeKind.CROSSING,
                                kind -> (TubeBlock) ModBlocks.TUBES.get(ModBlocks.tube(kind, 5)).get());
                        helper.assertTrue(plan.why() == null, "a crossing does not go there: " + plan.why());
                        int set = plan.build(space);
                        long stand = plan.missing().entrySet().stream().filter(each -> space.getBlockState(each.getKey()) == each.getValue()).count();
                        helper.assertTrue(set == plan.missing().size() && stand == set, set + " of " + plan.missing().size() + " blocks set, " + stand + " stand");
                    })
                    .thenExecuteAfter(5, () -> StationRigs.remove(space.getServer(), space, pos, station))
                    .thenSucceed();
        });
    }
}
