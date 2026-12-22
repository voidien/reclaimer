package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.fabricator.StorageLabelBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** Draws the filter in a Storage Label's slot, as Create draws its own (within its own short distance), and times it. */
public class StorageLabelRenderer extends SmartBlockEntityRenderer<StorageLabelBlockEntity> {
    public StorageLabelRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(StorageLabelBlockEntity label, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        long started = FrameCost.start();
        super.renderSafe(label, partialTicks, pose, buffers, light, overlay);
        FrameCost.end(FrameCost.STORAGE_LABEL, started);
    }
}
