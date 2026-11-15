package com.voidreclaimer.station;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Vessel Sensor: lists the vessels in reach to a CC: Tweaked computer ({@code compat/cc/VesselSensorPeripheral}). It runs on Forge Energy
 * from any energy mod, a scan at a time ({@link VesselSensorBlockEntity}); it has no settings and no screen.
 */
public class VesselSensorBlock extends Block implements EntityBlock {
    public VesselSensorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VesselSensorBlockEntity(pos, state);
    }
}
