package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.ShelfBlock;
import com.voidreclaimer.hull.ShelfBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Draws what a {@link ShelfBlock} shows, each thing on its place with its face to the room, and two of it where there are more. The shelf itself is in the chunk's mesh. */
public class ShelfRenderer implements BlockEntityRenderer<ShelfBlockEntity> {
    private static final int VIEW_DISTANCE = 48;
    private final ItemRenderer items;

    public ShelfRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.getItemRenderer();
    }

    @Override
    public void render(ShelfBlockEntity shelf, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (shelf.isEmpty() || !(shelf.getBlockState().getBlock() instanceof ShelfBlock block)) {
            return;
        }
        long started = FrameCost.start();
        ShelfBlock.Layout layout = block.layout();
        float size = layout.size() / 16;
        pose.pushPose();
        pose.translate(0.5f, 0, 0.5f);
        // Now +x is to the left of one who faces it and +z is into the wall, as for an item frame.
        pose.mulPose(Axis.YP.rotationDegrees(180 - shelf.getBlockState().getValue(ShelfBlock.FACING).toYRot()));
        for (int place = 0; place < shelf.places(); place++) {
            ItemStack stack = shelf.item(place);
            if (stack.isEmpty()) {
                continue;
            }
            BakedModel model = items.getModel(stack, shelf.getLevel(), null, 0);
            pose.pushPose();
            pose.translate(0.5f - layout.across(place), layout.up(place), 0.5f - layout.off() / 16);
            // A block's own display on a frame is half its size.
            float scale = model.isGui3d() ? size * 2 : size;
            pose.scale(scale, scale, scale);
            items.render(stack, ItemDisplayContext.FIXED, false, pose, buffers, light, overlay, model);
            if (stack.getCount() > 1) {
                // To the right of the first and behind it, so more than one looks like more.
                pose.translate(-0.12f, 0.06f, 0.08f);
                items.render(stack, ItemDisplayContext.FIXED, false, pose, buffers, light, overlay, model);
            }
            pose.popPose();
        }
        pose.popPose();
        FrameCost.end(FrameCost.SHELF, started);
    }

    @Override
    public boolean shouldRender(ShelfBlockEntity shelf, Vec3 camera) {
        return !shelf.isEmpty() && BlockEntityRenderer.super.shouldRender(shelf, camera);
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }
}
