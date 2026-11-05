package com.voidreclaimer.debug.showcase.ships;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.ship.ChemicalThrusterBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Chemical Thruster's Ponder rig on a bench, not a ship: the thruster with its nozzle east, a motor at its back, a Create tank, and a
 * lever on top as the throttle. A pipe moves nothing by itself, so the rig's pipe is a pump here, turned by a second motor through a
 * cogwheel, so the tank's fuel reaches the thruster.
 */
public final class ChemicalThrusterExhibit implements Exhibit {
    /** The rig's lowest corner: its base plate stands on the floor. */
    static final BlockPos CORNER = new BlockPos(-2, 0, -2);
    private static final BlockPos RIG_PIPE = new BlockPos(3, 1, 1);
    private static final BlockPos RIG_THRUSTER = new BlockPos(3, 1, 2);
    private static final BlockPos RIG_LEVER = new BlockPos(3, 2, 2);
    private static final BlockPos RIG_COG = new BlockPos(2, 1, 1);
    private static final BlockPos RIG_PUMP_MOTOR = new BlockPos(2, 1, 0);

    @Override
    public String id() {
        return "chemical_thruster";
    }

    @Override
    public Wing wing() {
        return Wing.SHIPS;
    }

    @Override
    public int slot() {
        return 2;
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-10, -3, -12, 9, 8, 11);
    }

    @Override
    public List<String> label() {
        return List.of("Chemical Thruster, on a bench (no ship)",
                "Strong push; it burns fuel and needs a shaft",
                "Fill the Create tank with the propellant",
                "Scroll both motors up: one turns the pump",
                "that feeds the thruster, one the thruster",
                "Flip the lever: redstone is its throttle",
                "In a ship it pushes away from its nozzle,",
                "and a Helm aboard sets the throttle");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return Supplies.buckets(ModFluids.NEBULITE_PROPELLANT.source().get(), 4);
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(8, 10);
        List<Placed> blocks = new ArrayList<>();
        for (Placed part : ShipRigs.parts(site, "chemical_thruster", BlockPos.ZERO, CORNER, Rotation.NONE, at -> true)) {
            if (part.at().equals(CORNER.offset(RIG_PIPE))) {
                // The pump pulls from the tank behind it and pushes into the thruster ahead.
                blocks.add(new Placed(part.at(), AllBlocks.MECHANICAL_PUMP.getDefaultState().setValue(PumpBlock.FACING, Direction.SOUTH)));
            } else {
                blocks.add(part);
            }
        }
        blocks.add(new Placed(CORNER.offset(RIG_COG), AllBlocks.COGWHEEL.getDefaultState().setValue(CogWheelBlock.AXIS, Direction.Axis.Z)));
        blocks.add(new Placed(CORNER.offset(RIG_PUMP_MOTOR), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.SOUTH)));
        plan.blocks(blocks);
        plan.then("stop the motors", at -> Plan.stopMotors(at, CORNER, CORNER.offset(4, 2, 4)));
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        BlockPos thruster = site.at(CORNER.offset(RIG_THRUSTER));
        if (!(site.level().getBlockEntity(thruster) instanceof ChemicalThrusterBlockEntity engine)) {
            problems.add("no Chemical Thruster at " + thruster.toShortString());
        } else if (!engine.tank().isEmpty()) {
            problems.add("the thruster holds " + engine.tank().getFluidAmount() + " mB: built empty");
        }
        BlockPos pump = site.at(CORNER.offset(RIG_PIPE));
        if (!site.level().getBlockState(pump).is(AllBlocks.MECHANICAL_PUMP.get())) {
            problems.add("no pump between the tank and the thruster at " + pump.toShortString());
        }
        for (BlockPos motor : List.of(CORNER.offset(RIG_THRUSTER.west()), CORNER.offset(RIG_PUMP_MOTOR))) {
            if (!site.level().getBlockState(site.at(motor)).is(AllBlocks.CREATIVE_MOTOR.get())) {
                problems.add("no creative motor at " + site.at(motor).toShortString());
            }
        }
        BlockState lever = site.level().getBlockState(site.at(CORNER.offset(RIG_LEVER)));
        if (!lever.is(Blocks.LEVER) || lever.getValue(LeverBlock.POWERED)) {
            problems.add("the throttle lever is " + lever + ", not an unpowered lever");
        }
        return problems;
    }
}
