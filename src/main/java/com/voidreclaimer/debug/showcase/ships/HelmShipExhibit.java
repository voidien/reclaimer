package com.voidreclaimer.debug.showcase.ships;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.ship.ChemicalThrusterBlockEntity;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.RcsThrusterBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The ship scene's layout, assembled and idle: a keel with a Helm, a Chemical Thruster at the stern on a creative motor, and RCS jets at
 * the bow and stern for turning. The jets meet round two empty sockets, where one Creative Energy block charges four (three at the
 * stern, whose top is left open to reach in). The thruster has no tank a bucket fills, so the ship carries a Create tank and a pump the
 * motor turns through a cogwheel, piped into it.
 */
public final class HelmShipExhibit implements Exhibit {
    /** The keel's stern end, where the ship is assembled from. */
    static final BlockPos SHIP = new BlockPos(0, 4, 0);
    static final BlockPos HELM = SHIP.offset(0, 1, -1);
    static final BlockPos THRUSTER = SHIP.offset(0, 0, 4);
    private static final int MOST_BLOCKS = 64;
    /** The bow jets point out of these four ways round their socket; the stern's top is open. */
    private static final List<Direction> BOW_JETS = List.of(Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN);
    private static final List<Direction> STERN_JETS = List.of(Direction.WEST, Direction.EAST, Direction.DOWN);

    @Override
    public String id() {
        return "ship_helm";
    }

    @Override
    public Wing wing() {
        return Wing.SHIPS;
    }

    @Override
    public int slot() {
        return 0;
    }

    @Override
    public Footprint bounds() {
        return new Footprint(-12, -3, -14, 11, 12, 13);
    }

    @Override
    public boolean needsSable() {
        return true;
    }

    @Override
    public List<String> label() {
        return List.of("A ship: Helm, Chemical Thruster, RCS jets",
                "Fill its Create tank with the propellant",
                "Put a Creative Energy block in each socket",
                "where the jets meet, at the bow and stern",
                "Scroll the motor up: it turns the thruster",
                "and the pump feeding it from the tank",
                "Sit at the Helm: WASD, space, shift move it,",
                "the mouse turns it, Q/E roll, Z dampener");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        List<ItemStack> out = new ArrayList<>(Supplies.buckets(ModFluids.NEBULITE_PROPELLANT.source().get(), 4));
        out.add(Supplies.creativeEnergy(2));
        return out;
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(10, 12);
        plan.blocks(layout());
        plan.then("stop the motor", at -> Plan.stopMotors(at, SHIP.offset(-1, -1, -3), SHIP.offset(1, 1, 4)));
        plan.assemble(site.shipName(0), SHIP, MOST_BLOCKS, null);
    }

    /** The ship's blocks, from {@link #SHIP}: the bow points north, toward the visitor. */
    static List<Placed> layout() {
        List<Placed> out = new ArrayList<>();
        BlockState hull = ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get().defaultBlockState();
        for (int along = -2; along <= 0; along++) {
            out.add(new Placed(SHIP.offset(0, 0, along), hull));
        }
        out.add(new Placed(HELM, ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH)));
        jets(out, SHIP.offset(0, 0, -3), BOW_JETS);
        jets(out, SHIP.offset(0, 0, 1), STERN_JETS);
        out.add(new Placed(SHIP.offset(0, 0, 2), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.SOUTH)));
        // The shaft goes on through the cogwheel to the thruster's back, and the cogwheel turns the pump beside it.
        out.add(new Placed(SHIP.offset(0, 0, 3), AllBlocks.COGWHEEL.getDefaultState().setValue(CogWheelBlock.AXIS, Direction.Axis.Z)));
        out.add(new Placed(THRUSTER, ModBlocks.CHEMICAL_THRUSTER.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.SOUTH)));
        out.add(new Placed(SHIP.offset(1, 0, 2), AllBlocks.FLUID_TANK.getDefaultState()));
        out.add(new Placed(SHIP.offset(1, 0, 3), AllBlocks.MECHANICAL_PUMP.getDefaultState().setValue(PumpBlock.FACING, Direction.SOUTH)));
        out.add(new Placed(SHIP.offset(1, 0, 4), pipe(Direction.NORTH, Direction.WEST)));
        return out;
    }

    /** RCS jets on the faces {@code ways} of the empty socket {@code socket}, each pointing away from it. */
    static void jets(List<Placed> out, BlockPos socket, List<Direction> ways) {
        for (Direction way : ways) {
            out.add(new Placed(socket.relative(way), ModBlocks.RCS_THRUSTER.get().defaultBlockState().setValue(BlockStateProperties.FACING, way)));
        }
    }

    /** A Create fluid pipe open only toward {@code ends}. */
    static BlockState pipe(Direction... ends) {
        BlockState pipe = AllBlocks.FLUID_PIPE.getDefaultState();
        for (Direction way : Direction.values()) {
            pipe = pipe.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(way), false);
        }
        for (Direction end : ends) {
            pipe = pipe.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(end), true);
        }
        return pipe;
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        var ship = ShipRigs.one(site, 0, problems);
        if (ship == null) {
            return problems;
        }
        ShipRigs.expect(site, ship, HelmBlockEntity.class, 1, "Helms", problems).forEach(helm -> ShipRigs.at(site, helm, HELM, problems));
        for (ChemicalThrusterBlockEntity thruster : ShipRigs.expect(site, ship, ChemicalThrusterBlockEntity.class, 1, "Chemical Thrusters", problems)) {
            ShipRigs.at(site, thruster, THRUSTER, problems);
            if (!thruster.tank().isEmpty()) {
                problems.add("the thruster holds " + thruster.tank().getFluidAmount() + " mB: built empty");
            }
        }
        for (RcsThrusterBlockEntity jet : ShipRigs.expect(site, ship, RcsThrusterBlockEntity.class, BOW_JETS.size() + STERN_JETS.size(), "RCS jets", problems)) {
            if (jet.storedEnergy() > 0) {
                problems.add("an RCS jet holds " + jet.storedEnergy() + " FE: built uncharged");
            }
        }
        for (FluidTankBlockEntity tank : ShipRigs.expect(site, ship, FluidTankBlockEntity.class, 1, "fluid tanks", problems)) {
            if (!tank.getTankInventory().isEmpty()) {
                problems.add("the ship's tank holds " + tank.getTankInventory().getFluidAmount() + " mB: built empty");
            }
        }
        ShipRigs.expect(site, ship, PumpBlockEntity.class, 1, "pumps", problems);
        ShipRigs.expect(site, ship, CreativeMotorBlockEntity.class, 1, "creative motors", problems);
        ShipRigs.motorsStopped(site, ship, problems);
        return problems;
    }
}
