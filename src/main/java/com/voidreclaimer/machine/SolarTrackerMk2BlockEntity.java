package com.voidreclaimer.machine;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Solar Tracker Mk II: the same sunlight rule as the first tracker ({@link SolarTrackerBlockEntity}), built round a
 * High-Output Solar Sail, so it comes after Starship. It turns at {@code solarTrackerMk2Rpm} (32) and gives up to
 * {@code solarTrackerMk2Stress} (2,048 SU), the owner's answer of 2026-11-08: one runs an alternator at 32 RPM.
 */
public class SolarTrackerMk2BlockEntity extends SolarTrackerBlockEntity {
    public SolarTrackerMk2BlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SOLAR_TRACKER_MK2.get(), pos, state);
    }

    @Override
    public int rpm() {
        return Config.SOLAR_TRACKER_MK2_RPM.get();
    }

    @Override
    public double fullStress() {
        return Config.SOLAR_TRACKER_MK2_STRESS.get();
    }
}
