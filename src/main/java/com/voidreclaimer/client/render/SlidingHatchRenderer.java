package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.DoorGroups;
import com.voidreclaimer.hull.HatchMesh;
import com.voidreclaimer.hull.SlidingHatchBlock;
import com.voidreclaimer.hull.SlidingHatchBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Draws a Sliding Hatch's panel where it is in its slide: shut in the middle of its block, open its door's whole width aside, into the
 * frame, or partway. Eased over {@link DoorGroups#duration}, so a wide door takes longer, and faster or slower at the door's speed. A
 * shut, still door is drawn by the chunk mesh instead ({@link HatchMesh}, {@link SlidingHatchModel}): when a door comes to rest shut
 * this hands it over, drawing the shut panel until the mesh with it is on screen, and draws nothing after.
 */
public class SlidingHatchRenderer implements BlockEntityRenderer<SlidingHatchBlockEntity> {
    private static final int VIEW_DISTANCE = 256;
    private static final float OVERSHOOT = 1f / 16f;
    private final BlockRenderDispatcher blocks;

    public SlidingHatchRenderer(BlockEntityRendererProvider.Context context) {
        this.blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(SlidingHatchBlockEntity hatch, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        long started = FrameCost.start();
        renderTimed(hatch, partialTick, pose, buffers, light, overlay);
        FrameCost.end(FrameCost.SLIDING_HATCH, started);
    }

    private void renderTimed(SlidingHatchBlockEntity hatch, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = hatch.getLevel();
        if (level == null) {
            return;
        }
        HatchMesh mesh = hatch.mesh();
        long tick = level.getGameTime();
        int frame = FrameClock.frame();
        float elapsed = mesh.drawnElapsed(hatch.elapsed(tick, partialTick), mesh.sinceHold(tick, partialTick), frame);
        // Come to rest shut: over to the chunk mesh. Only in the world itself, not a scene's own level (Ponder's), whose mesh never reads it.
        if (!mesh.meshed() && level == Minecraft.getInstance().level && hatch.shutAndStillAfter(elapsed) && mesh.enter()) {
            hatch.meshChanged();
        }
        if (mesh.hidden(frame)) {
            return;
        }
        BlockState state = hatch.getBlockState();
        // A sixteenth past the door's width, so a fully open panel's edge sits inside the wall, not on its face.
        float slid = hatch.opennessAfter(elapsed) * (hatch.travel() + OVERSHOOT);
        Direction slide = state.getValue(SlidingHatchBlock.SLIDE);
        pose.pushPose();
        pose.translate(slide.getStepX() * slid, slide.getStepY() * slid, slide.getStepZ() * slid);
        // The block's own model, not the one the chunk mesh asks, which draws only what the hatch says.
        BakedModel model = SlidingHatchModel.unwrap(blocks.getBlockModel(state));
        blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), state, model, 1f, 1f, 1f, light, overlay,
                ModelData.EMPTY, RenderType.cutout());
        pose.popPose();
    }

    /** Nothing to draw, not even the light looked up, once the chunk mesh with the panel is on screen. */
    @Override
    public boolean shouldRender(SlidingHatchBlockEntity hatch, Vec3 camera) {
        return !hatch.mesh().hidden(FrameClock.frame()) && BlockEntityRenderer.super.shouldRender(hatch, camera);
    }

    @Override
    public AABB getRenderBoundingBox(SlidingHatchBlockEntity hatch) {
        return hatch.renderBox();
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    /**
     * A moving or open panel is drawn wherever it slides, even past its own section; a shut, still one is in its section's mesh, so its
     * block entity waits with the section's own (asked when the section is built, which every hand-off asks for).
     */
    @Override
    public boolean shouldRenderOffScreen(SlidingHatchBlockEntity hatch) {
        return !hatch.mesh().meshed();
    }
}
