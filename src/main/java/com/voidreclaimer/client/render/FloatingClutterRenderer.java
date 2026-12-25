package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.ClutterDrift;
import com.voidreclaimer.hull.FloatingClutterBlock;
import com.voidreclaimer.hull.FloatingClutterBlockEntity;
import com.voidreclaimer.space.ZeroGravity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Draws a {@link FloatingClutterBlock}'s one small model where its {@link ClutterDrift} has it now, or lying still where there is gravity. */
public class FloatingClutterRenderer implements BlockEntityRenderer<FloatingClutterBlockEntity> {
    /** Small things: further off they are a few pixels. */
    private static final int VIEW_DISTANCE = 32;
    /** Just off the floor it lies on, so the two do not flicker. */
    private static final float LIFT = 0.01f;
    private final BlockRenderDispatcher blocks;

    public FloatingClutterRenderer(BlockEntityRendererProvider.Context context) {
        this.blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(FloatingClutterBlockEntity clutter, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = clutter.getLevel();
        if (level == null) {
            return;
        }
        long started = FrameCost.start();
        BlockState state = clutter.getBlockState();
        long seed = Mth.getSeed(clutter.getBlockPos());
        float middle = state.getValue(FloatingClutterBlock.LOOK).middle;
        pose.pushPose();
        if (ZeroGravity.isZeroG(level, clutter.getBlockPos())) {
            ClutterDrift drift = ClutterDrift.at(seed, level.getGameTime() + (double) partialTick);
            pose.translate(0.5f + drift.x(), 0.5f + drift.y(), 0.5f + drift.z());
            pose.mulPose(Axis.YP.rotationDegrees(drift.yaw()));
            pose.mulPose(Axis.XP.rotationDegrees(drift.pitch()));
            pose.mulPose(Axis.ZP.rotationDegrees(drift.roll()));
        } else {
            pose.translate(0.5f, middle + LIFT, 0.5f);
            pose.mulPose(Axis.YP.rotationDegrees(ClutterDrift.lyingYaw(seed)));
        }
        pose.translate(-0.5f, -middle, -0.5f);
        // An entity's sheet, not a block's: its sides are shaded by the way they are turned now.
        blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.solidBlockSheet()), state, blocks.getBlockModel(state), 1f, 1f, 1f, light, overlay, ModelData.EMPTY, RenderType.solid());
        pose.popPose();
        FrameCost.end(FrameCost.FLOATING_CLUTTER, started);
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }
}
