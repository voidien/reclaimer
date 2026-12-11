package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.IrisHatchBlock;
import com.voidreclaimer.hull.IrisHatchBlockEntity;
import com.voidreclaimer.hull.IrisShape;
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
        IrisBladeMesh mesh = IrisBladeMesh.at(iris.opennessAt(iris.getLevel().getGameTime() + partialTick));
        if (mesh.corners == 0) {
            return;
        }
        Direction.Axis axis = iris.getBlockState().getValue(IrisHatchBlock.AXIS);
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(VoidReclaimer.id("block/iris_blade"));
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        PoseStack.Pose last = pose.last();
        float nx = axis == Direction.Axis.X ? 1 : 0;
        float ny = axis == Direction.Axis.Y ? 1 : 0;
        float nz = axis == Direction.Axis.Z ? 1 : 0;
        double width = iris.width(), height = iris.height();
        float across0 = iris.across(), up0 = iris.up();
        for (int i = 0; i < mesh.corners; i++) {
            float across = (float) ((mesh.x[i] + 1.0) / 2.0 * width) - across0;
            float up = (float) ((mesh.y[i] + 1.0) / 2.0 * height) - up0;
            float x = axis == Direction.Axis.X ? 0.5f : across;
            float y = axis == Direction.Axis.Y ? 0.5f : up;
            float z = axis == Direction.Axis.X ? across : axis == Direction.Axis.Y ? up : 0.5f;
            float shade = mesh.shade[i];
            buffer.addVertex(last, x, y, z).setColor(shade, shade, shade, 1f).setUv(sprite.getU(mesh.radius[i]), sprite.getV(mesh.along[i]))
                    .setOverlay(overlay).setLight(light).setNormal(last, nx, ny, nz);
        }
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
