package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.monolith.Raised;
import java.util.List;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/** The ghost of a block still being raised, a Data Monolith or a pylon: every cell left to fill, the lowest layer brightest, since that is the one to fill next. */
public class MonolithGhostRenderer<T extends BlockEntity & Raised> implements BlockEntityRenderer<T> {
    private static final float RED = 0.62f;
    private static final float GREEN = 0.45f;
    private static final float BLUE = 1f;
    private static final float NEXT = 0.38f;
    private static final float LATER = 0.07f;
    private static final float INSET = 0.04f;
    private static final int VIEW_DISTANCE = 128;

    public MonolithGhostRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(T monolith, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (monolith.getLevel() == null || monolith.raised()) {
            return;
        }
        List<BlockPos> left = Monoliths.left(monolith.getLevel(), monolith.getBlockPos(), monolith.shapeKey());
        if (left.isEmpty()) {
            return;
        }
        int next = left.get(0).getY();
        VertexConsumer buffer = buffers.getBuffer(RenderType.debugFilledBox());
        for (BlockPos cell : left) {
            float x = cell.getX();
            float y = cell.getY();
            float z = cell.getZ();
            LevelRenderer.addChainedFilledBoxVertices(pose, buffer, x + INSET, y + INSET, z + INSET, x + 1f - INSET, y + 1f - INSET, z + 1f - INSET,
                    RED, GREEN, BLUE, cell.getY() == next ? NEXT : LATER);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(T monolith) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(T monolith) {
        var shape = Monoliths.shape(monolith.getLevel(), monolith.shapeKey());
        return new AABB(monolith.getBlockPos()).inflate(shape.half()).expandTowards(0.0, shape.height(), 0.0);
    }
}
