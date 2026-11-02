package com.voidreclaimer.client.render;

import com.voidreclaimer.ship.AirshipPropellerBlockEntity;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlock;
import dev.eriksonn.aeronautics.content.blocks.propeller.small.SimplePropellerRenderer;
import dev.eriksonn.aeronautics.index.AeroPartialModels;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** Draws our propeller with the Andesite Propeller's blades, as a placeholder until the owner's art. */
public class AirshipPropellerRenderer extends SimplePropellerRenderer<AirshipPropellerBlockEntity> {
    public AirshipPropellerRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public PartialModel getCurrentModel(AirshipPropellerBlockEntity propeller) {
        return propeller.getBlockState().getValue(BasePropellerBlock.REVERSED) ? AeroPartialModels.ANDESITE_PROPELLER_REVERSED : AeroPartialModels.ANDESITE_PROPELLER;
    }
}
