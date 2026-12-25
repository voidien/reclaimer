package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.HullLinkBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** Draws the two items of a Hull Redstone Link's frequency, as Create draws its own link's, and times it. */
public class HullLinkRenderer extends SmartBlockEntityRenderer<HullLinkBlockEntity> {
    public HullLinkRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(HullLinkBlockEntity link, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        long started = FrameCost.start();
        super.renderSafe(link, partialTicks, pose, buffers, light, overlay);
        FrameCost.end(FrameCost.HULL_LINK, started);
    }
}
