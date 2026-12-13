package com.voidreclaimer.client.render.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/** Replaces the vanilla player model with the GeckoLib body, and keeps the painted textures in step with resource reloads. */
public final class BodyRenderEvents {
    private BodyRenderEvents() {}

    @EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
    public static final class Game {
        @SubscribeEvent
        static void onCameraDistance(CalculateDetachedCameraDistanceEvent event) {
            long started = FrameCost.start();
            onCameraDistanceWork(event);
            FrameCost.end(FrameCost.BODY_CAMERA_DISTANCE, started);
        }

        private static void onCameraDistanceWork(CalculateDetachedCameraDistanceEvent event) {
            net.minecraft.world.entity.player.Player player = net.minecraft.client.Minecraft.getInstance().player;
            float radius = player == null ? 0f : BodyBounds.radius(com.voidreclaimer.body.Bodies.view(player));
            float scale = event.getEntityScalingFactor();
            float body = cameraDistance(event.getDistance(), scale, radius) * scale;
            // Seated at a Helm, the camera stands back by the ship's size instead (HelmCamera); elsewhere this is the body's own distance.
            float blocks = com.voidreclaimer.client.camera.HelmCamera.distance(event.getCamera().getEntity(), event.getCamera().getPosition(), body);
            float zoom = com.voidreclaimer.client.camera.OrbitCamera.zoom();
            com.voidreclaimer.client.debug.CameraProbe.noteWanted(body, blocks, zoom);
            event.setDistance(com.voidreclaimer.client.camera.HelmCameraMath.eventDistance(blocks, scale, zoom));
        }

        @SubscribeEvent
        static void onRenderPlayer(RenderPlayerEvent.Pre event) {
            long started = FrameCost.start();
            renderPlayer(event);
            FrameCost.end(FrameCost.BODY_PLAYER, started);
        }

        private static void renderPlayer(RenderPlayerEvent.Pre event) {
            event.setCanceled(true);
            // Cancelled here, the player's RenderLivingEvent never fires: a body held on a ship is moved to its place here instead.
            boolean held = com.voidreclaimer.client.hold.HeldClient.push(event.getEntity(), event.getPartialTick(), event.getPoseStack());
            try {
                BodyRenderer.get().render(event.getEntity(), event.getEntity().getYRot(), event.getPartialTick(), event.getPoseStack(),
                        event.getMultiBufferSource(), event.getPackedLight());
            } finally {
                if (held) {
                    event.getPoseStack().popPose();
                }
            }
        }
    }

    /** How many of the model's radii the third-person camera stands from a big body: it fills about the same share of the screen on all of them. */
    public static final float CAMERA_FIT = 3f;

    /**
     * Bodies much bigger than a player need the third-person camera further back to see them whole, by how big their model really is.
     * The event's distance is the unscaled 4 blocks and vanilla multiplies the result by the body's scale afterwards, so this works in
     * the model's own size: {@code radius} is {@link BodyBounds#radius}. The Ship ends up about 20 blocks away, the Shuttle about 30
     * and the Titan about 115. Bodies up to the Mech's size keep vanilla's distance.
     */
    public static float cameraDistance(float distance, float scale, float radius) {
        return scale <= 1.5f || radius <= 0f ? distance : CAMERA_FIT * radius;
    }

    @EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Mod {
        @SubscribeEvent
        static void onReloadListeners(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener(BodyTextures.INSTANCE);
            event.registerReloadListener(ModuleStandIn.INSTANCE);
            event.registerReloadListener(AccentMasks.INSTANCE);
            event.registerReloadListener(BodyRigSpec.Loader.INSTANCE);
        }
    }
}
