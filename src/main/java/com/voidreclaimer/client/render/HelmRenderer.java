package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.ship.HelmBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/** Draws the Helm from {@code geo/block/helm.geo.json}, turned to the chair's facing (GeoBlockRenderer reads the FACING property). */
public class HelmRenderer extends GeoBlockRenderer<HelmBlockEntity> {
    public HelmRenderer(BlockEntityRendererProvider.Context context) {
        super(new DefaultedBlockGeoModel<>(VoidReclaimer.id("helm")));
    }

    @Override
    public void render(HelmBlockEntity helm, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        long started = FrameCost.start();
        super.render(helm, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        FrameCost.end(FrameCost.HELM, started);
    }
}
