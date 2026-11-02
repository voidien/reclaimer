package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import dev.eriksonn.aeronautics.config.AeroConfig;
import dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A propeller of ours on Aeronautics' thrust code: it needs air and a turning shaft, and it is flown as theirs are, with no Helm. Its push is
 * an Andesite Propeller's by a factor in our config, so it stays in step with whatever a player sets theirs to.
 */
public class AirshipPropellerBlockEntity extends BasePropellerBlockEntity {
    public AirshipPropellerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIRSHIP_PROPELLER.get(), pos, state);
    }

    @Override
    public double getConfigThrust() {
        return AeroConfig.server().physics.andesitePropellerThrust.get() * Config.AIRSHIP_PROPELLER_FACTOR.get();
    }

    @Override
    public double getConfigAirflow() {
        return AeroConfig.server().physics.andesitePropellerAirflow.get() * Config.AIRSHIP_PROPELLER_FACTOR.get();
    }

    @Override
    public float getRadius() {
        return 1f;
    }

    @Override
    public float getOffset() {
        return 0.1875f;
    }
}
