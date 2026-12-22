package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.helper.HelperDrone;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Draws a helper drone ({@code geo/entity/helper_drone.geo.json}, a model kit model) with the crate in its claw only while it has a load, and the
 * tank on its back only while its job fills one.
 */
public class HelperDroneRenderer extends GeoEntityRenderer<HelperDrone> {
    /** The two bones that come and go, looked up once a loaded model: a resource reload bakes a new one. */
    @Nullable
    private BakedGeoModel known;
    @Nullable
    private GeoBone cargo;
    @Nullable
    private GeoBone tank;

    public HelperDroneRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(VoidReclaimer.id("helper_drone")));
        shadowRadius = 0f;
    }

    @Override
    public void preRender(PoseStack poseStack, HelperDrone drone, BakedGeoModel model, @Nullable MultiBufferSource bufferSource, @Nullable VertexConsumer buffer,
                          boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        super.preRender(poseStack, drone, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
        if (model != known) {
            known = model;
            cargo = model.getBone("cargo").orElse(null);
            tank = model.getBone("tank").orElse(null);
        }
        show(drone.showsCargo(), drone.showsTank());
    }

    private void show(boolean withCargo, boolean withTank) {
        if (cargo != null) {
            cargo.setHidden(!withCargo);
        }
        if (tank != null) {
            tank.setHidden(!withTank);
        }
    }

    /** GeckoLib only turns living entities; this one is a plain entity, so use its own yaw. */
    @Override
    protected void applyRotations(HelperDrone drone, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick, float nativeScale) {
        super.applyRotations(drone, poseStack, ageInTicks, Mth.rotLerp(partialTick, drone.yRotO, drone.getYRot()), partialTick, nativeScale);
        // The model's nose is its +Z, so without this it flies tail first (the Drone's rig spec has the same turn).
        poseStack.mulPose(Axis.YP.rotationDegrees(180f));
    }

    @Override
    public void render(HelperDrone drone, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        long started = FrameCost.start();
        super.render(drone, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        // The baked model is shared with whatever else draws it, such as a Holo Projector: leave it whole.
        show(true, true);
        FrameCost.end(FrameCost.HELPER_DRONE, started);
    }
}
