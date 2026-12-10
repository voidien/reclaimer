package com.voidreclaimer.client.render;

import com.mojang.blaze3d.shaders.FogShape;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SkyLook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Smog: terrain fog color and distance follow the sky on ruined Earth, so every restored sector thins it. */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class RuinedEarthFog {
    private RuinedEarthFog() {}

    private static SkyLook look() {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && RuinedEarth.is(level) ? SkyLook.in(level) : null;
    }

    @SubscribeEvent
    static void onFogColor(ViewportEvent.ComputeFogColor event) {
        long started = FrameCost.start();
        fogColor(event);
        FrameCost.end(FrameCost.RUINED_EARTH_FOG_COLOUR, started);
    }

    private static void fogColor(ViewportEvent.ComputeFogColor event) {
        SkyLook look = look();
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (look != null && level != null) {
            // At night the fog darkens with the dome, less where the mirrors keep a restored sector lit.
            float night = EarthNightMath.domeNight(level.getTimeOfDay((float) event.getPartialTick()),
                    RuinedEarthEffects.litAt(level, event.getCamera().getPosition()));
            int fog = SkyLook.mix(look.fog(), EarthNightMath.NIGHT_HORIZON, night);
            event.setRed(((fog >> 16) & 0xFF) / 255f);
            event.setGreen(((fog >> 8) & 0xFF) / 255f);
            event.setBlue((fog & 0xFF) / 255f);
        }
    }

    @SubscribeEvent
    static void onFogDistance(ViewportEvent.RenderFog event) {
        long started = FrameCost.start();
        fogDistance(event);
        FrameCost.end(FrameCost.RUINED_EARTH_FOG, started);
    }

    private static void fogDistance(ViewportEvent.RenderFog event) {
        SkyLook look = look();
        if (look == null || event.getType() != FogType.NONE || event.getMode() != FogRenderer.FogMode.FOG_TERRAIN) {
            return;
        }
        event.setNearPlaneDistance(0f);
        event.setFarPlaneDistance(Math.min(event.getFarPlaneDistance(), look.fogFar()));
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true);
    }
}
