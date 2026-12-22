package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.railgun.CargoCrate;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Draws a crate out in the world ({@code geo/entity/cargo_crate.geo.json}, a model kit model), tumbling while it drifts. */
public class CargoCrateRenderer extends GeoEntityRenderer<CargoCrate> {
    public CargoCrateRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(VoidReclaimer.id("cargo_crate")));
        shadowRadius = 0f;
    }

    @Override
    public void render(CargoCrate crate, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        long started = FrameCost.start();
        super.render(crate, yaw, partialTick, pose, buffers, light);
        FrameCost.end(FrameCost.CARGO_CRATE, started);
    }
}
