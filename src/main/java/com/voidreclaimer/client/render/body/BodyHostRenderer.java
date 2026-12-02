package com.voidreclaimer.client.render.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.link.BodyHost;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/** Draws an empty body with the same renderer as a player's, so a shell looks just as its wearer did. */
public final class BodyHostRenderer extends EntityRenderer<BodyHost> {
    public BodyHostRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(BodyHost host, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        long started = FrameCost.start();
        renderTimed(host, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        FrameCost.end(FrameCost.BODY_HOST, started);
    }

    private void renderTimed(BodyHost host, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        // Not a living renderer, so no RenderLivingEvent: a shell held on a ship is moved to its place here.
        boolean held = com.voidreclaimer.client.hold.HeldClient.push(host, partialTick, poseStack);
        try {
            BodyRenderer.get().render(host, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        } finally {
            if (held) {
                poseStack.popPose();
            }
        }
    }

    /** Never read: {@link BodyRenderer} picks the textures. */
    @Override
    public ResourceLocation getTextureLocation(BodyHost host) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
