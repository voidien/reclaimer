package com.voidreclaimer.ship;

import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** The Bio Engine: a Chemical Thruster's shape and shaft. See {@link BioEngineBlockEntity}. */
public class BioEngineBlock extends ChemicalThrusterBlock {
    public BioEngineBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntityType<? extends ChemicalThrusterBlockEntity> getBlockEntityType() {
        return ModBlockEntities.BIO_ENGINE.get();
    }
}
