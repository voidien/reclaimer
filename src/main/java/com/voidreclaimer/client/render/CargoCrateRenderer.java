package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.railgun.CargoCrate;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/** A crate, drawn for now as a small Railgun Catcher: placeholder art. */
public class CargoCrateRenderer extends EntityRenderer<CargoCrate> {
    private static final float SIZE = 0.8f;

    public CargoCrateRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(CargoCrate crate, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        long started = FrameCost.start();
        renderTimed(crate, yaw, partialTick, pose, buffers, light);
        FrameCost.end(FrameCost.CARGO_CRATE, started);
    }

    private void renderTimed(CargoCrate crate, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.scale(SIZE, SIZE, SIZE);
        pose.translate(-0.5, 0.0, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(ModBlocks.RAILGUN_CATCHER.get().defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(crate, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(CargoCrate crate) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
