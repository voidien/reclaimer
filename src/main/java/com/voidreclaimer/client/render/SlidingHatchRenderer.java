package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.DoorGroups;
import com.voidreclaimer.hull.HatchMesh;
import com.voidreclaimer.hull.PanelCut;
import com.voidreclaimer.hull.SlidingHatchBlock;
import com.voidreclaimer.hull.SlidingHatchBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Draws a Sliding Hatch's panel where it is in its slide: shut in the middle of its block, open its door's whole width aside, or
 * partway, and only as far as the frame ({@link PanelCut}): what has slid past its door's last block is not drawn, so no panel shows in or
 * behind the hull beside a door. Eased over {@link DoorGroups#duration}, so a wide door takes longer, and faster or slower at the door's speed. A
 * shut, still door is drawn by the chunk mesh instead ({@link HatchMesh}, {@link SlidingHatchModel}): when a door comes to rest shut
 * this hands it over, drawing the shut panel until the mesh with it is on screen, and draws nothing after.
 */
public class SlidingHatchRenderer implements BlockEntityRenderer<SlidingHatchBlockEntity> {
    private static final int VIEW_DISTANCE = 256;
    private static final float OVERSHOOT = 1f / 16f;
    /** The six ways a side can be asked for, and none. */
    private static final Direction[] SIDES = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null};
    private final BlockRenderDispatcher blocks;
    private final RandomSource random = RandomSource.create();

    public SlidingHatchRenderer(BlockEntityRendererProvider.Context context) {
        this.blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(SlidingHatchBlockEntity hatch, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        long started = FrameCost.start();
        renderTimed(hatch, partialTick, pose, buffers, light, overlay);
        FrameCost.end(FrameCost.SLIDING_HATCH, started);
    }

    protected final void renderTimed(SlidingHatchBlockEntity hatch, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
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
        draw(hatch, hatch.opennessAfter(elapsed), hatch.beyond(tick), pose, buffers, light, overlay);
    }

    /** Draws its panel with the door {@code openness} open. {@code beyond}: the blocks of its door between it and the frame. */
    protected void draw(SlidingHatchBlockEntity hatch, float openness, int beyond, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = hatch.getBlockState();
        // A sixteenth past the door's width, so a fully open panel is wholly past the frame.
        float slid = openness * (hatch.travel() + OVERSHOOT);
        float left = slid <= 0f ? 1f : PanelCut.left(beyond, slid);
        if (left <= 0f) {
            return;
        }
        Direction slide = state.getValue(SlidingHatchBlock.SLIDE);
        pose.pushPose();
        pose.translate(slide.getStepX() * slid, slide.getStepY() * slid, slide.getStepZ() * slid);
        // The block's own model, not the one the chunk mesh asks, which draws only what the hatch says.
        BakedModel model = SlidingHatchModel.unwrap(blocks.getBlockModel(state));
        VertexConsumer buffer = buffers.getBuffer(RenderType.cutout());
        if (left >= 1f) {
            blocks.getModelRenderer().renderModel(pose.last(), buffer, state, model, 1f, 1f, 1f, light, overlay, ModelData.EMPTY, RenderType.cutout());
        } else {
            for (Direction side : SIDES) {
                random.setSeed(42L);
                for (BakedQuad quad : model.getQuads(state, side, random, ModelData.EMPTY, RenderType.cutout())) {
                    BakedQuad cut = cut(quad, slide, left);
                    if (cut != null) {
                        buffer.putBulkData(pose.last(), cut, 1f, 1f, 1f, 1f, light, overlay);
                    }
                }
            }
        }
        pose.popPose();
    }

    /** A copy of the side cut off {@code left} blocks along the slide, or none if nothing of it is left. The model's own side is never changed. */
    @Nullable
    private static BakedQuad cut(BakedQuad quad, Direction slide, float left) {
        int[] corners = quad.getVertices().clone();
        int stride = corners.length / 4;
        int axis = slide.getAxis().ordinal();
        boolean up = slide.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        float[] along = new float[4];
        float[] u = new float[4];
        float[] v = new float[4];
        for (int i = 0; i < 4; i++) {
            float at = Float.intBitsToFloat(corners[i * stride + axis]);
            along[i] = up ? at : 1f - at;
            u[i] = Float.intBitsToFloat(corners[i * stride + IQuadTransformer.UV0]);
            v[i] = Float.intBitsToFloat(corners[i * stride + IQuadTransformer.UV0 + 1]);
        }
        if (!PanelCut.cut(along, u, v, left, quad.getDirection() == slide)) {
            return null;
        }
        for (int i = 0; i < 4; i++) {
            corners[i * stride + axis] = Float.floatToRawIntBits(up ? along[i] : 1f - along[i]);
            corners[i * stride + IQuadTransformer.UV0] = Float.floatToRawIntBits(u[i]);
            corners[i * stride + IQuadTransformer.UV0 + 1] = Float.floatToRawIntBits(v[i]);
        }
        return new BakedQuad(corners, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion());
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
