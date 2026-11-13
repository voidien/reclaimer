package com.voidreclaimer.debug.showcase.blocks;

import com.simibubi.create.AllBlocks;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.registry.ModFluids;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Every fluid of ours in a Create fluid tank of its own, filled, since a fluid has no block to show it by: one of the few things the
 * showcase fills (the owner's answer: only what can't be shown otherwise). The tanks stand apart, so they don't join.
 */
final class FluidsExhibit implements Exhibit {
    @Override
    public String id() {
        return "fluids";
    }

    @Override
    public Wing wing() {
        return Wing.BLOCKS;
    }

    @Override
    public int slot() {
        return 8;
    }

    @Override
    public Footprint bounds() {
        return Pedestals.footprint(ModFluids.ALL.size());
    }

    @Override
    public List<String> label() {
        return List.of("Every fluid of the mod, each in a Create",
                "fluid tank, filled to show it. The nebula",
                "chains and terraforming make and use them.");
    }

    @Override
    public void plan(Site site, Plan plan) {
        pedestals().plan(site, plan);
    }

    @Override
    public List<String> check(Site site) {
        return pedestals().check(site);
    }

    @Override
    public Optional<String> what(Site site, BlockPos at) {
        return pedestals().what(site, at);
    }

    private static Pedestals pedestals() {
        return new Pedestals(ModFluids.ALL.stream()
                .map(fluid -> new Pedestals.Piece(fluid.name(), Pedestals.Kind.BLOCK, AllBlocks.FLUID_TANK.get().defaultBlockState(), List.of(BlockPos.ZERO),
                        new Filled(fluid)))
                .toList(), 1);
    }

    /** A tank filled to the top with one fluid. */
    private record Filled(ModFluids.Entry fluid) implements Pedestals.Fill {
        @Override
        public void fill(ServerLevel level, BlockPos at) {
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, at, null);
            if (tank != null) {
                tank.fill(new FluidStack(fluid.source().get(), tank.getTankCapacity(0)), IFluidHandler.FluidAction.EXECUTE);
            }
        }

        @Nullable
        @Override
        public String problem(ServerLevel level, BlockPos at) {
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, at, null);
            if (tank == null) {
                return "no tank at " + at.toShortString();
            }
            FluidStack held = tank.getFluidInTank(0);
            return held.getFluid() == fluid.source().get() && held.getAmount() == tank.getTankCapacity(0) ? null
                    : "the tank holds " + held.getAmount() + " mB of " + held.getFluid() + ", not a full tank of " + fluid.id();
        }
    }
}
