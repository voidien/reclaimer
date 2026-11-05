package com.voidreclaimer.debug.showcase.ships;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.hull.HullHatchBlock;
import com.voidreclaimer.hull.IrisHatchBlock;
import com.voidreclaimer.hull.IrisHatchBlockEntity;
import com.voidreclaimer.hull.LightStripBlock;
import com.voidreclaimer.hull.ShipLightBlock;
import com.voidreclaimer.hull.SlidingHatchBlock;
import com.voidreclaimer.hull.SlidingHatchBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * A small hull room ({@link HatchRoom}) with every door and hatch the mod has, shut, and its lights dark for want of power. These are
 * world blocks, not a ship: they work the same aboard one, and a room that can't drift off is easier to try them in.
 */
public final class HatchesExhibit implements Exhibit {
    private static final int WIDTH = 4;
    private static final int IRIS = 3;

    @Override
    public String id() {
        return "hatches";
    }

    @Override
    public Wing wing() {
        return Wing.SHIPS;
    }

    @Override
    public int slot() {
        return 5;
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-14, -3, -14, 13, 8, 12);
    }

    @Override
    public List<String> label() {
        return List.of("Doors and hatches, and ship lights",
                "Click a door or hatch to open or shut it;",
                "a lever on the wall by one holds it open",
                "Touching Sliding Hatches are one door, and",
                "touching Iris segments one iris, to 16 x 16",
                "A computer beside one: setOpenness(0.5),",
                "setSpeed(0.25). Lights need Forge Energy:",
                "put the Creative Energy against a lamp");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(Supplies.creativeEnergy(1), Supplies.of(Items.LEVER, 4), Supplies.of("computercraft:computer_advanced", 1));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(12, 12);
        plan.blocks(blocks());
        // Placed by the builder, the doors don't yet know their size: told they were placed, as a hand would, each works it out.
        plan.then("size the doors", at -> {
            for (BlockPos rel : List.of(HatchRoom.SLIDING.get(0), HatchRoom.IRIS.get(0))) {
                BlockPos pos = at.at(rel);
                BlockState state = at.level().getBlockState(pos);
                state.getBlock().setPlacedBy(at.level(), pos, state, null, ItemStack.EMPTY);
            }
        });
    }

    static List<Placed> blocks() {
        List<Placed> out = new ArrayList<>();
        BlockState plate = ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get().defaultBlockState();
        HatchRoom.plate().forEach(at -> out.add(new Placed(at, plate)));
        HatchRoom.VIEWPORTS.forEach(at -> out.add(new Placed(at, ModBlocks.VIEWPORT.get().defaultBlockState())));
        BlockState sliding = ModBlocks.SLIDING_HATCH.get().defaultBlockState().setValue(SlidingHatchBlock.AXIS, Direction.Axis.Z)
                .setValue(SlidingHatchBlock.SLIDE, Direction.WEST);
        HatchRoom.SLIDING.forEach(at -> out.add(new Placed(at, sliding)));
        BlockState iris = ModBlocks.IRIS_HATCH.get().defaultBlockState().setValue(IrisHatchBlock.AXIS, Direction.Axis.Z);
        HatchRoom.IRIS.forEach(at -> out.add(new Placed(at, iris)));
        BlockState door = ModBlocks.HULL_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH)
                .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT).setValue(DoorBlock.OPEN, false).setValue(DoorBlock.POWERED, false);
        out.add(new Placed(HatchRoom.DOOR, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER)));
        out.add(new Placed(HatchRoom.DOOR.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER)));
        // Each hatch lies flush with the room's inside face and swings on its north edge.
        out.add(new Placed(HatchRoom.FLOOR_HATCH, hatch(Direction.UP)));
        out.add(new Placed(HatchRoom.CEILING_HATCH, hatch(Direction.DOWN)));
        out.add(new Placed(HatchRoom.WALL_HATCH, hatch(Direction.WEST)));
        HatchRoom.STRIPS.forEach(at -> out.add(new Placed(at, ModBlocks.LIGHT_STRIP.get().defaultBlockState().setValue(LightStripBlock.FACING, Direction.DOWN))));
        HatchRoom.LAMPS.forEach(at -> out.add(new Placed(at, ModBlocks.HULL_LAMP.get().defaultBlockState())));
        return out;
    }

    private static BlockState hatch(Direction side) {
        return ModBlocks.HULL_HATCH.get().defaultBlockState().setValue(HullHatchBlock.SIDE, side).setValue(HullHatchBlock.HINGE, Direction.NORTH);
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        ServerLevel level = site.level();
        for (BlockPos rel : HatchRoom.SLIDING) {
            BlockPos at = site.at(rel);
            if (!(level.getBlockEntity(at) instanceof SlidingHatchBlockEntity hatch) || level.getBlockState(at).getValue(SlidingHatchBlock.OPEN)) {
                problems.add("no shut Sliding Hatch at " + at.toShortString());
            } else if (hatch.travel() != WIDTH) {
                problems.add("the Sliding Hatch at " + at.toShortString() + " slides " + hatch.travel() + " blocks, not the door's width " + WIDTH);
            }
        }
        for (BlockPos rel : HatchRoom.IRIS) {
            BlockPos at = site.at(rel);
            if (!(level.getBlockEntity(at) instanceof IrisHatchBlockEntity iris) || level.getBlockState(at).getValue(IrisHatchBlock.OPEN)) {
                problems.add("no shut Iris Hatch at " + at.toShortString());
            } else if (iris.width() != IRIS || iris.height() != IRIS) {
                problems.add("the iris segment at " + at.toShortString() + " is part of a " + iris.width() + " x " + iris.height() + " iris, not 3 x 3");
            }
        }
        for (BlockPos rel : List.of(HatchRoom.DOOR, HatchRoom.DOOR.above())) {
            BlockState state = level.getBlockState(site.at(rel));
            if (!state.is(ModBlocks.HULL_DOOR.get()) || state.getValue(DoorBlock.OPEN)) {
                problems.add("no shut Hull Door at " + site.at(rel).toShortString() + ": " + state);
            }
        }
        for (BlockPos rel : List.of(HatchRoom.FLOOR_HATCH, HatchRoom.CEILING_HATCH, HatchRoom.WALL_HATCH)) {
            BlockState state = level.getBlockState(site.at(rel));
            if (!state.is(ModBlocks.HULL_HATCH.get()) || state.getValue(HullHatchBlock.OPEN)) {
                problems.add("no shut Hull Hatch at " + site.at(rel).toShortString() + ": " + state);
            }
        }
        List<BlockPos> lights = new ArrayList<>(HatchRoom.STRIPS);
        lights.addAll(HatchRoom.LAMPS);
        for (BlockPos rel : lights) {
            BlockState state = level.getBlockState(site.at(rel));
            if (!(state.getBlock() instanceof ShipLightBlock) || state.getValue(ShipLightBlock.LIT)) {
                problems.add("no dark ship light at " + site.at(rel).toShortString() + ": " + state);
            }
        }
        return problems;
    }
}
