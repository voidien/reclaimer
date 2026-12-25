package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.SuitRackBlock;
import com.voidreclaimer.hull.SuitRackBlockEntity;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Draws the suit on both halves of a {@link SuitRackBlock} while a set hangs there. The rack itself is in the chunk's mesh, so a bare one costs nothing. */
public class SuitRackRenderer implements BlockEntityRenderer<SuitRackBlockEntity> {
    /** As far as a suit is more than a few pixels high. */
    private static final int VIEW_DISTANCE = 96;
    private static final PartialModel LEGS = PartialModel.of(VoidReclaimer.id("block/suit_rack_suit"));
    private static final PartialModel TORSO = PartialModel.of(VoidReclaimer.id("block/suit_rack_upper_suit"));
    private final BlockRenderDispatcher blocks;

    public SuitRackRenderer(BlockEntityRendererProvider.Context context) {
        this.blocks = context.getBlockRenderDispatcher();
    }

    /** Touches the models before they bake: Flywheel only bakes the partial models it has heard of by then. */
    public static void init() {}

    @Override
    public void render(SuitRackBlockEntity rack, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (rack.set().isEmpty()) {
            return;
        }
        long started = FrameCost.start();
        BlockState state = rack.getBlockState();
        VertexConsumer buffer = buffers.getBuffer(Sheets.cutoutBlockSheet());
        pose.pushPose();
        pose.translate(0.5f, 0, 0.5f);
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.getValue(SuitRackBlock.FACING).toYRot()));
        pose.translate(-0.5f, 0, -0.5f);
        blocks.getModelRenderer().renderModel(pose.last(), buffer, state, LEGS.get(), 1f, 1f, 1f, light, overlay, ModelData.EMPTY, null);
        pose.translate(0, 1, 0);
        blocks.getModelRenderer().renderModel(pose.last(), buffer, state, TORSO.get(), 1f, 1f, 1f, light, overlay, ModelData.EMPTY, null);
        pose.popPose();
        FrameCost.end(FrameCost.SUIT_RACK, started);
    }

    @Override
    public boolean shouldRender(SuitRackBlockEntity rack, Vec3 camera) {
        return !rack.set().isEmpty() && BlockEntityRenderer.super.shouldRender(rack, camera);
    }

    /** The block entity is the lower half's; the suit is two blocks high. */
    @Override
    public AABB getRenderBoundingBox(SuitRackBlockEntity rack) {
        return new AABB(rack.getBlockPos()).expandTowards(0, 1, 0);
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }
}
