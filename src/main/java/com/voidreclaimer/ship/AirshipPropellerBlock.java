package com.voidreclaimer.ship;

import com.voidreclaimer.registry.ModBlockEntities;
import dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlock;
import dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Our propeller: Aeronautics' own, with our numbers. See {@link AirshipPropellerBlockEntity}. */
public class AirshipPropellerBlock extends BasePropellerBlock {
    public AirshipPropellerBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntityType<? extends BasePropellerBlockEntity> getBlockEntityType() {
        return ModBlockEntities.AIRSHIP_PROPELLER.get();
    }
}
