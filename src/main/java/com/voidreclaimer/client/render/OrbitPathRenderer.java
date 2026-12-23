package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.hud.ClientOrbit;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.debug.FrameCost;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * The Orbital Computer's predicted path (docs/design/plans.md, "The Orbital Computer", PR (4)): while a module carrying the upgrade works
 * in the body and the body flies in a black hole's reach, the body's own path round it ({@code OrbitPlot.path}: one lap, or up to where it
 * meets the edge or leaves the reach; {@link ClientOrbit}) drawn as cyan dashes, thinned and fainter with distance ({@link OrbitPathDots}). Drawn after the
 * particles as plain lines, as the black hole's look is, so chunk rendering is untouched (Sodium safe). Worked out again each tick, not each
 * frame. Aboard a vessel, the vessel's path, from where this game sees it now (orbit-ship).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class OrbitPathRenderer {
    /** The path's points in a lap. */
    static final int POINTS = 128;
    private static final int COLOUR = Kit.CYAN;

    private static long pathTick = Long.MIN_VALUE;
    private static List<Vec3> path = List.of();

    private OrbitPathRenderer() {}

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.ORBIT_PATH_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || mc.player == null || mc.level == null) {
            return;
        }
        List<Vec3> points = path(mc.player, mc.level.getGameTime());
        if (points.size() < 2) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        List<OrbitPathDots.Dash> dashes = OrbitPathDots.dashes(points, eye, mc.gameRenderer.getDepthFar());
        if (dashes.isEmpty()) {
            return;
        }
        PoseStack poses = event.getPoseStack();
        poses.pushPose();
        poses.translate(-eye.x, -eye.y, -eye.z);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        draw(dashes, COLOUR, poses.last(), buffers.getBuffer(RenderType.lines()));
        buffers.endBatch(RenderType.lines());
        poses.popPose();
    }

    /** {@code dashes} into {@code lines} in {@code colour}, each at its own alpha; the drift line's too ({@link DriftLineRenderer}). */
    static void draw(List<OrbitPathDots.Dash> dashes, int colour, PoseStack.Pose last, VertexConsumer lines) {
        float red = (colour >> 16 & 0xFF) / 255f;
        float green = (colour >> 8 & 0xFF) / 255f;
        float blue = (colour & 0xFF) / 255f;
        for (OrbitPathDots.Dash dash : dashes) {
            Vec3 way = dash.to().subtract(dash.from()).normalize();
            lines.addVertex(last, (float) dash.from().x, (float) dash.from().y, (float) dash.from().z).setColor(red, green, blue, dash.alpha())
                    .setNormal(last, (float) way.x, (float) way.y, (float) way.z);
            lines.addVertex(last, (float) dash.to().x, (float) dash.to().y, (float) dash.to().z).setColor(red, green, blue, dash.alpha())
                    .setNormal(last, (float) way.x, (float) way.y, (float) way.z);
        }
    }

    /** The body's path this tick, worked out once a tick; none when the Orbital Computer shows nothing. */
    private static List<Vec3> path(LocalPlayer player, long tick) {
        if (tick != pathTick) {
            pathTick = tick;
            ClientOrbit.Reading reading = ClientOrbit.get(player);
            path = reading == null ? List.of() : reading.path(POINTS).points();
        }
        return path;
    }
}
