package com.voidreclaimer.client.render;

import com.voidreclaimer.ship.AirshipPropellerBlockEntity;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlock;
import dev.eriksonn.aeronautics.content.blocks.propeller.small.SimplePropellerVisual;
import dev.eriksonn.aeronautics.index.AeroPartialModels;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Our propeller's blades under Flywheel, the Andesite Propeller's as a placeholder. {@link AirshipPropellerRenderer} draws nothing while Flywheel
 * can, which is the default, so without this a propeller has no blades.
 */
public class AirshipPropellerVisual extends SimplePropellerVisual<AirshipPropellerBlockEntity> {
    public AirshipPropellerVisual(VisualizationContext context, AirshipPropellerBlockEntity propeller, float partialTick) {
        super(context, propeller, partialTick);
    }

    @Override
    public PartialModel getModel(BlockState state) {
        return state.getValue(BasePropellerBlock.REVERSED) ? AeroPartialModels.ANDESITE_PROPELLER_REVERSED : AeroPartialModels.ANDESITE_PROPELLER;
    }
}
