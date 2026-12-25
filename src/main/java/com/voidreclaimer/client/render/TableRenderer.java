package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.TableBlock;
import com.voidreclaimer.hull.TableBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Draws what lies on a {@link TableBlock}: a flat item on its back, a block standing. The table itself is in the chunk's mesh. */
public class TableRenderer implements BlockEntityRenderer<TableBlockEntity> {
    private static final int VIEW_DISTANCE = 48;
    private static final float TOP = TableBlock.TOP / 16f;
    /** How big a flat item is drawn, in blocks, and half its thickness. */
    private static final float FLAT = 0.6f;
    private static final float HALF_THICK = FLAT / 32f;
    /** A block's own display on a frame is half its size. */
    private static final float HALF_BLOCK = 0.25f;
    private final ItemRenderer items;

    public TableRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.getItemRenderer();
    }

    @Override
    public void render(TableBlockEntity table, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ItemStack stack = table.item();
        if (stack.isEmpty()) {
            return;
        }
        long started = FrameCost.start();
        BakedModel model = items.getModel(stack, table.getLevel(), null, 0);
        pose.pushPose();
        pose.translate(0.5f, TOP + 0.002f + (model.isGui3d() ? HALF_BLOCK : HALF_THICK), 0.5f);
        pose.mulPose(Axis.YP.rotationDegrees(180f - table.turn() * 360f / TableBlockEntity.TURNS));
        if (!model.isGui3d()) {
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.scale(FLAT, FLAT, FLAT);
            // A frame shows an item's back to the one who hung it: turned round, so its face is up.
            pose.mulPose(Axis.YP.rotationDegrees(180));
        }
        items.render(stack, ItemDisplayContext.FIXED, false, pose, buffers, light, overlay, model);
        pose.popPose();
        FrameCost.end(FrameCost.TABLE, started);
    }

    @Override
    public boolean shouldRender(TableBlockEntity table, Vec3 camera) {
        return !table.item().isEmpty() && BlockEntityRenderer.super.shouldRender(table, camera);
    }

    /** What stands on it is higher than its own block. */
    @Override
    public AABB getRenderBoundingBox(TableBlockEntity table) {
        return new AABB(table.getBlockPos()).expandTowards(0, 0.5, 0);
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }
}
