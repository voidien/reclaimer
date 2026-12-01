package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.helper.HelperDrone;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Draws a helper drone with the mining probe model ({@code geo/entity/mining_probe.geo.json}) at half size. */
public class HelperDroneRenderer extends GeoEntityRenderer<HelperDrone> {
    public HelperDroneRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(VoidReclaimer.id("mining_probe")));
        shadowRadius = 0f;
        withScale(0.5f);
    }

    /** GeckoLib only turns living entities; this one is a plain entity, so use its own yaw. */
    @Override
    protected void applyRotations(HelperDrone drone, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick, float nativeScale) {
        super.applyRotations(drone, poseStack, ageInTicks, Mth.rotLerp(partialTick, drone.yRotO, drone.getYRot()), partialTick, nativeScale);
        // The probe model's nose is its +Z, so without this it flies tail first (the Drone's rig spec has the same turn).
        poseStack.mulPose(Axis.YP.rotationDegrees(180f));
    }

    @Override
    public void render(HelperDrone drone, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        long started = FrameCost.start();
        super.render(drone, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        FrameCost.end(FrameCost.HELPER_DRONE, started);
    }
}
