package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.IrisHatchBlock;
import com.voidreclaimer.hull.IrisHatchBlockEntity;
import com.voidreclaimer.hull.IrisShape;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;

/**
 * Draws an Iris Hatch's blades for the whole iris, from the one segment that draws it ({@link IrisHatchBlockEntity#drawer()}): eight
 * blades around a round opening that grows from the middle and turns them as it goes ({@link IrisShape}), across the middle of the
 * segments, both sides. The blade texture runs out along each blade and across it.
 */
public class IrisHatchRenderer implements BlockEntityRenderer<IrisHatchBlockEntity> {
    private static final int VIEW_DISTANCE = 256;
    private static final float SHADE_ODD = 0.82f;

    public IrisHatchRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(IrisHatchBlockEntity iris, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        long started = FrameCost.start();
        renderTimed(iris, partialTick, pose, buffers, light, overlay);
        FrameCost.end(FrameCost.IRIS_HATCH, started);
    }

    private void renderTimed(IrisHatchBlockEntity iris, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (iris.getLevel() == null || !iris.drawer()) {
            return;
        }
        float openness = iris.opennessAt(iris.getLevel().getGameTime() + partialTick);
        List<List<double[]>> blades = IrisShape.blades(openness);
        if (blades.isEmpty()) {
            return;
        }
        Direction.Axis axis = iris.getBlockState().getValue(IrisHatchBlock.AXIS);
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(VoidReclaimer.id("block/iris_blade"));
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        PoseStack.Pose last = pose.last();
        float nx = axis == Direction.Axis.X ? 1 : 0;
        float ny = axis == Direction.Axis.Y ? 1 : 0;
        float nz = axis == Direction.Axis.Z ? 1 : 0;
        double turn = Math.max(0f, Math.min(1f, openness)) * IrisShape.TWIST;
        double step = 2.0 * Math.PI / IrisShape.BLADES;
        for (int i = 0; i < blades.size(); i++) {
            List<double[]> polygon = blades.get(i);
            int blade = IrisShape.bladeOf(i);
            float shade = blade % 2 == 0 ? 1f : SHADE_ODD;
            double start = blade * step + turn;
            for (int k = 1; k + 1 < polygon.size(); k++) {
                double[][] corners = {polygon.get(0), polygon.get(k), polygon.get(k + 1), polygon.get(k + 1)};
                for (double[] p : corners) {
                    vertex(buffer, last, iris, axis, p, sprite, start, step, shade, light, overlay, nx, ny, nz);
                }
            }
        }
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, IrisHatchBlockEntity iris, Direction.Axis axis, double[] p,
                               TextureAtlasSprite sprite, double bladeStart, double step, float shade, int light, int overlay, float nx, float ny, float nz) {
        float across = (float) ((p[0] + 1.0) / 2.0 * iris.width()) - iris.across();
        float up = (float) ((p[1] + 1.0) / 2.0 * iris.height()) - iris.up();
        float x = axis == Direction.Axis.X ? 0.5f : across;
        float y = axis == Direction.Axis.Y ? 0.5f : up;
        float z = axis == Direction.Axis.X ? across : axis == Direction.Axis.Y ? up : 0.5f;
        double radius = Math.hypot(p[0], p[1]) / IrisShape.CORNER;
        double angle = Math.atan2(p[1], p[0]) - bladeStart;
        angle = angle - 2.0 * Math.PI * Math.floor(angle / (2.0 * Math.PI));
        double along = Math.max(0.0, Math.min(1.0, angle > Math.PI ? 0.0 : angle / step));
        buffer.addVertex(pose, x, y, z).setColor(shade, shade, shade, 1f).setUv(sprite.getU((float) radius), sprite.getV((float) along))
                .setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    @Override
    public AABB getRenderBoundingBox(IrisHatchBlockEntity iris) {
        return iris.renderBox();
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public boolean shouldRenderOffScreen(IrisHatchBlockEntity iris) {
        return true;
    }
}
