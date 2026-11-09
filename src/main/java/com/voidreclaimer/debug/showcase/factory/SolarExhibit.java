package com.voidreclaimer.debug.showcase.factory;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * Solar power, the first power in space (2026-11-08): three touching Solar Panels lighting a Hull Lamp they touch, and a Solar Tracker
 * and a Solar Tracker Mk II, each on a shaft to a stressometer that shows what it gives. No motor: sunlight runs it, so it is the one
 * factory exhibit that works as soon as it is built. Nothing stands over it, since a roof stops every one of them.
 */
final class SolarExhibit extends FactoryExhibit {
    /** The panels' row, west to east, and the lamp at its east end. */
    static final BlockPos FIRST_PANEL = new BlockPos(-5, 0, -3);
    static final int PANELS = 3;
    static final BlockPos LAMP = FIRST_PANEL.east(PANELS);
    /** Each tracker, then two shafts and a stressometer east of it. */
    static final BlockPos TRACKER = new BlockPos(-3, 0, 1);
    static final BlockPos TRACKER_MK2 = new BlockPos(-3, 0, 4);
    private static final int SHAFTS = 2;

    SolarExhibit() {
        super("solar_power", 18);
    }

    @Override
    public List<String> label() {
        return List.of(
                "Solar power: sunlight, no motor",
                "Touching Solar Panels share 10 FE a tick",
                "each and push it into the lamp they touch.",
                "Solar Tracker: 16 RPM and 256 SU.",
                "Mk II, round a High-Output Solar Sail:",
                "32 RPM and 2,048 SU. A stressometer reads",
                "each: wear the goggles from the chest.",
                "A roof over any of them stops it.");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(Supplies.of("create:goggles", 1));
    }

    @Override
    List<Placed> layout(Site site) {
        List<Placed> blocks = new ArrayList<>();
        for (int i = 0; i < PANELS; i++) {
            blocks.add(new Placed(FIRST_PANEL.east(i), ModBlocks.SOLAR_PANEL.get().defaultBlockState()));
        }
        blocks.add(new Placed(LAMP, ModBlocks.HULL_LAMP.get().defaultBlockState()));
        line(blocks, TRACKER, ModBlocks.SOLAR_TRACKER.get());
        line(blocks, TRACKER_MK2, ModBlocks.SOLAR_TRACKER_MK2.get());
        return blocks;
    }

    /** A rotation source turning along x, shafts east of it, then a stressometer with its dial up and its shaft along x. */
    static void line(List<Placed> blocks, BlockPos at, Block tracker) {
        blocks.add(new Placed(at, tracker.defaultBlockState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.X)));
        for (int i = 1; i <= SHAFTS; i++) {
            blocks.add(new Placed(at.east(i), AllBlocks.SHAFT.get().defaultBlockState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.X)));
        }
        blocks.add(new Placed(at.east(SHAFTS + 1), AllBlocks.STRESSOMETER.get().defaultBlockState()
                .setValue(DirectionalKineticBlock.FACING, Direction.UP)
                .setValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE, true)));
    }

    @Override
    List<String> problems(Site site) {
        List<String> problems = new ArrayList<>();
        for (BlockPos meter : List.of(TRACKER.east(SHAFTS + 1), TRACKER_MK2.east(SHAFTS + 1))) {
            var state = site.level().getBlockState(site.at(meter));
            if (state.getBlock() instanceof DirectionalAxisKineticBlock gauge && gauge.getRotationAxis(state) != Direction.Axis.X) {
                problems.add("the stressometer at " + meter.toShortString() + " turns along " + gauge.getRotationAxis(state) + ", not with its tracker");
            }
        }
        return problems;
    }
}
