package com.voidreclaimer.debug.showcase.space;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.launch.LaunchComplex;
import com.voidreclaimer.launch.LaunchControllerBlockEntity;
import com.voidreclaimer.launch.LaunchPad;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModMaterials;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The Dyson launch complex as the {@code launch} test scene builds it, but idle: a Launch Controller on a ring of Scaffold, assembled
 * through {@link LaunchComplex#assemble}, with a creative motor behind it at 0 RPM and the payloads in the chest, not in the controller.
 */
public final class DysonExhibit implements Exhibit {
    public static final DysonExhibit INSTANCE = new DysonExhibit();
    private static final Footprint BOUNDS = new Footprint(-20, -2, -20, 19, 24, 19);
    private static final Direction FACING = Direction.SOUTH;
    /** The controller, at the front edge of its pad, and the motor behind it. */
    private static final BlockPos CONTROLLER = new BlockPos(0, 0, -10);
    private static final BlockPos MOTOR = CONTROLLER.relative(FACING.getOpposite());

    private DysonExhibit() {}

    @Override
    public String id() {
        return "dyson";
    }

    @Override
    public Wing wing() {
        return Wing.SPACE;
    }

    @Override
    public int slot() {
        return 23;
    }

    @Override
    public int span() {
        return 2;
    }

    @Override
    public Footprint bounds() {
        return BOUNDS;
    }

    @Override
    public List<String> label() {
        return List.of("Dyson launch complex: a Launch Controller",
                "on a 15 by 15 ring of Scaffold, assembled",
                "Scroll the motor up to " + SpaceParts.minRpm() + " RPM or more, and",
                "put payloads in the controller from the chest",
                "It fires one at a time, faster when faster;",
                "satellites build the swarm, trusses the shell,",
                "and each launch shows in the sky",
                "Sneak-use the controller to set the pad down");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(new ItemStack(ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD.get(), 16), new ItemStack(ModMaterials.DYSON_SHELL_TRUSS_MODULE.get(), 16));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(BOUNDS.maxX(), BOUNDS.maxZ());
        List<Placed> blocks = new ArrayList<>();
        blocks.add(new Placed(CONTROLLER, ModBlocks.LAUNCH_CONTROLLER.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, FACING)));
        for (BlockPos cell : LaunchPad.ring(CONTROLLER, FACING)) {
            blocks.add(new Placed(cell, ModBlocks.SCAFFOLD.get().defaultBlockState()));
        }
        blocks.add(new Placed(MOTOR, AllBlocks.CREATIVE_MOTOR.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, FACING)));
        plan.blocks(blocks);
        plan.then("stop the motor", at -> Plan.stopMotors(at, MOTOR, MOTOR));
        plan.then("assemble the launch complex", at -> {
            if (!(at.level().getBlockEntity(at.at(CONTROLLER)) instanceof LaunchControllerBlockEntity controller)) {
                throw new IllegalStateException("no Launch Controller at " + at.at(CONTROLLER));
            }
            LaunchComplex.Result result = LaunchComplex.assemble(controller);
            if (result != LaunchComplex.Result.ASSEMBLED && result != LaunchComplex.Result.ALREADY_ASSEMBLED) {
                throw new IllegalStateException("the launch complex did not assemble: " + result);
            }
        });
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        if (!(site.level().getBlockEntity(site.at(CONTROLLER)) instanceof LaunchControllerBlockEntity controller)) {
            return List.of("no Launch Controller at " + site.at(CONTROLLER).toShortString());
        }
        if (!controller.assembled()) {
            problems.add("the launch complex is not assembled");
        }
        long pads = LaunchPad.interior(site.at(CONTROLLER), FACING).stream().filter(cell -> site.level().getBlockState(cell).is(ModBlocks.LAUNCH_PAD.get())).count();
        int cells = LaunchPad.interior(site.at(CONTROLLER), FACING).size();
        if (pads != cells) {
            problems.add("only " + pads + " of the pad's " + cells + " cells are filled");
        }
        for (int slot = 0; slot < controller.items().getSlots(); slot++) {
            if (!controller.items().getStackInSlot(slot).isEmpty()) {
                problems.add("the controller holds " + controller.items().getStackInSlot(slot) + ": it is built idle, payloads go in the chest");
            }
        }
        return problems;
    }
}
