package com.voidreclaimer.station;

import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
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

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.VESSEL_SENSOR.get()) {
            return null;
        }
        return (at, pos, now, sensor) -> VesselSensorBlockEntity.serverTick(at, pos, now, (VesselSensorBlockEntity) sensor);
    }
}
