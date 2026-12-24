package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.ship.ThrusterFuel;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModDataMaps;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The late engine for Earth's skies: stronger than a Chemical Thruster, it runs on what the Spire runs on, the fuels in the
 * {@code bio_engine_fuel} data map, and only where there is air to burn them with, so a ship that heals Earth is flown by what heals it.
 */
public class BioEngineBlockEntity extends ChemicalThrusterBlockEntity {
    public BioEngineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BIO_ENGINE.get(), pos, state);
    }

    @Nullable
    @Override
    protected ThrusterFuel fuelOf(FluidStack stack) {
        return stack.isEmpty() ? null : stack.getFluidHolder().getData(ModDataMaps.BIO_ENGINE_FUEL);
    }

    @Override
    protected double fullForce() {
        return Config.BIO_ENGINE_THRUST.get();
    }

    @Override
    protected String notHere() {
        return Config.isEnabled("bioEngine") ? "thruster.not_here" : "thruster.off";
    }

    @Override
    public boolean works() {
        return Config.isEnabled("bioEngine") && level != null && RuinedEarth.is(level);
    }

    @Override
    public EnginePlume plume() {
        return EnginePlume.BIO;
    }
}
