package com.voidreclaimer.client.render;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.HatchMesh;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * A Sliding Hatch's block model as the chunk mesh sees it: its panel only while its block entity says the door is shut and still
 * ({@link HatchMesh#PROPERTY}), nothing otherwise, when its renderer draws it. Asked without that word (a level that keeps no model data,
 * such as a Ponder scene's), it draws nothing, so a hatch's renderer is never doubled by a mesh that does not know. A mesh build that
 * reads it says so with the frame ({@link HatchMesh.Snapshot#built}), for the renderer to know when that mesh is on screen. The quads
 * are the block's own, shared and never changed (FerriteCore); the renderer draws the model inside ({@link #unwrap}).
 */
public final class SlidingHatchModel extends BakedModelWrapper<BakedModel> {
    SlidingHatchModel(BakedModel model) {
        super(model);
    }

    /** The block's own model inside a hatch's, or the model itself. */
    public static BakedModel unwrap(BakedModel model) {
        return model instanceof SlidingHatchModel hatch ? hatch.originalModel : model;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
        return List.of();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType renderType) {
        HatchMesh.Snapshot asked = data.get(HatchMesh.PROPERTY);
        if (asked == null) {
            return List.of();
        }
        // A chunk layer: a mesh is built. The block-breaking overlay asks with none, and is no mesh.
        if (renderType != null) {
            asked.built(FrameClock.frame());
        }
        return asked.inMesh() ? originalModel.getQuads(state, side, rand, data, renderType) : List.of();
    }

    /** Every Sliding Hatch state's model, wrapped once the models are baked (and again on each resource reload). */
    @EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Wrap {
        private Wrap() {}

        @SubscribeEvent
        static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
            for (BlockState state : ModBlocks.SLIDING_HATCH.get().getStateDefinition().getPossibleStates()) {
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                        (location, model) -> model instanceof SlidingHatchModel ? model : new SlidingHatchModel(model));
            }
        }
    }
}
