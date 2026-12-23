package com.voidreclaimer.relic;

import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A {@link WreckDoorBlock}'s: it keeps nothing. It is how a wreck's doors are found in a chunk, and how one that was not loaded, or not made
 * yet, when its wreck was woken opens as it loads.
 */
public class WreckDoorBlockEntity extends BlockEntity {
    public WreckDoorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WRECK_DOOR.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        // This comes a tick after its chunk loaded; one that is gone again by then opens the next time.
        if (level instanceof ServerLevel server && server.getChunkSource().getChunkNow(worldPosition.getX() >> 4, worldPosition.getZ() >> 4) != null
                && WreckWake.awake(server, worldPosition)) {
            WreckDoorBlock.open(server, worldPosition, false);
        }
    }
}
