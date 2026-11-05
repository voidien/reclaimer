package com.voidreclaimer.debug.showcase.ships;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * A ship on Create Propulsion's thrusters, which push at full strength in deep space since it has no air
 * ({@code aCreatePropulsionThrusterPushesItsShipInVacuum}): a deck with a Creative Thruster at each end, its exhaust outward,
 * and a lever on the keel beside each as its throttle. Creative, so it needs no fuel; the Helm doesn't fly Propulsion's thrusters.
 */
public final class PropulsionShipExhibit implements Exhibit {
    static final ResourceLocation THRUSTER = ResourceLocation.parse("createpropulsion:creative_thruster");
    static final BlockPos SHIP = new BlockPos(0, 4, 0);
    private static final int REACH = 2;
    private static final int MOST_BLOCKS = 64;

    @Override
    public String id() {
        return "propulsion";
    }

    @Override
    public Wing wing() {
        return Wing.SHIPS;
    }

    @Override
    public int slot() {
        return 6;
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
        return List.of("Create Propulsion: its thrusters work in",
                "space at full strength, as there is no air",
                "These are Creative Thrusters: no fuel, and",
                "redstone is the throttle. Each lever fires",
                "the thruster at its end: one pushes the",
                "ship ahead, the other back. Flip one on for",
                "a moment, then off. The Helm doesn't fly",
                "them: levers, links or a computer do");
    }

    @Override
    public void plan(Site site, Plan plan) {
        Block thruster = BuiltInRegistries.BLOCK.get(THRUSTER);
        if (thruster == Blocks.AIR) {
            throw new IllegalStateException("Create Propulsion is not loaded: no " + THRUSTER);
        }
        plan.floor(10, 12);
        List<Placed> blocks = new ArrayList<>();
        BlockState hull = ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get().defaultBlockState();
        for (int x = -1; x <= 1; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                if (x == 0 || Math.abs(z) < REACH) {
                    blocks.add(new Placed(SHIP.offset(x, 0, z), hull));
                }
            }
        }
        for (Direction end : List.of(Direction.NORTH, Direction.SOUTH)) {
            BlockPos keel = SHIP.relative(end, REACH);
            // Its exhaust leaves opposite its facing: outward, clear of the ship, or the keel would block it.
            blocks.add(new Placed(keel.relative(end), thruster.defaultBlockState().setValue(BlockStateProperties.FACING, end.getOpposite())));
            // A lever on the keel powers the keel block, and that powers the thruster beside it.
            blocks.add(new Placed(keel.above(), Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR)
                    .setValue(LeverBlock.FACING, Direction.NORTH).setValue(LeverBlock.POWERED, false)));
        }
        plan.blocks(blocks);
        plan.assemble(site.shipName(0), SHIP, MOST_BLOCKS, null);
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        var ship = ShipRigs.one(site, 0, problems);
        if (ship == null) {
            return problems;
        }
        Block thruster = BuiltInRegistries.BLOCK.get(THRUSTER);
        List<BlockPos> thrusters = ShipRigs.blocksAboard(site.level(), ship, state -> state.is(thruster));
        if (thrusters.size() != 2) {
            problems.add(ship.getName() + " has " + thrusters.size() + " Creative Thrusters aboard, not 2");
        }
        // Unpowered, they push nothing, so the ship is where it was built.
        thrusters.stream().filter(at -> site.level().getBlockState(at).getValue(BlockStateProperties.FACING) == Direction.SOUTH)
                .forEach(at -> ShipRigs.at(site, at, SHIP.north(REACH + 1), problems));
        List<BlockState> levers = ShipRigs.blocksAboard(site.level(), ship, state -> state.is(Blocks.LEVER)).stream()
                .map(site.level()::getBlockState).toList();
        if (levers.size() != 2 || levers.stream().anyMatch(lever -> lever.getValue(LeverBlock.POWERED))) {
            problems.add(ship.getName() + " has " + levers + " aboard, not two levers, off");
        }
        return problems;
    }
}
