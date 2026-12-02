package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.weather.DebrisRock;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

/** A debris rock drawn as its item, three times the size and lit fully, as vanilla draws a thrown item; timed for {@code /vrclient framecost}. */
public class DebrisRockRenderer extends ThrownItemRenderer<DebrisRock> {
    public DebrisRockRenderer(EntityRendererProvider.Context context) {
        super(context, 3.0f, true);
    }

    @Override
    public void render(DebrisRock rock, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        long started = FrameCost.start();
        super.render(rock, entityYaw, partialTicks, poseStack, buffer, packedLight);
        FrameCost.end(FrameCost.DEBRIS_ROCK, started);
    }
}
