package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.hud.ClientOrbit;
import com.voidreclaimer.client.hud.DriftLayer;
import com.voidreclaimer.client.hud.HiddenLayers;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.debug.FrameCost;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * The HUD Link Mk II's drift line in the world (docs/design/ui.md, "HUD Link Mk II: navigation"): cyan dashes from the body's feet along
 * its drift, with "5 s", "10 s" and "30 s" where it will be then ({@link DriftPath}). Shows and hides with the drift marks
 * ({@link DriftLayer}, the "Drift marks" piece); the Orbital Computer's curved path takes its place where that is drawn, as momentum alone
 * is not the way there. Drawn after the particles as plain lines and font text, so chunk rendering is untouched (Sodium safe).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class DriftLineRenderer {
    private static final int COLOUR = Kit.CYAN;
    /** The font's line height, and how far a text stands off its place, in the font's own units. */
    private static final float LINE = 9f;
    private static final float ASIDE = 5f;

    private DriftLineRenderer() {}

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.DRIFT_LINE_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || mc.player == null || mc.level == null || mc.options.hideGui
                || !DriftLayer.showsFor(mc) || HiddenLayers.hides(DriftLayer.ID) || ClientOrbit.get(mc.player) != null) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        Vec3 feet = mc.player.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        Vec3 drift = DriftLayer.drift(mc.player);
        double far = mc.gameRenderer.getDepthFar();
        List<OrbitPathDots.Dash> dashes = OrbitPathDots.dashes(DriftPath.line(feet, drift), eye, far);
        if (dashes.isEmpty()) {
            return;
        }
        PoseStack poses = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        poses.pushPose();
        poses.translate(-eye.x, -eye.y, -eye.z);
        OrbitPathRenderer.draw(dashes, COLOUR, poses.last(), buffers.getBuffer(RenderType.lines()));
        buffers.endBatch(RenderType.lines());
        poses.popPose();
        for (DriftPath.Stop stop : DriftPath.stops(feet, drift, eye, far)) {
            stop(mc.font, camera, eye, stop, poses, buffers);
        }
        buffers.endBatch();
    }

    /** One marked time: a short bar across the line, and its text beside it, facing the viewer. */
    private static void stop(Font font, Camera camera, Vec3 eye, DriftPath.Stop stop, PoseStack poses, MultiBufferSource out) {
        poses.pushPose();
        Vec3 at = stop.at().subtract(eye);
        float scale = (float) (DriftPath.textSize(stop.at(), eye) / LINE);
        poses.translate(at.x, at.y, at.z);
        poses.mulPose(camera.rotation());
        poses.scale(scale, -scale, scale);
        VertexConsumer lines = out.getBuffer(RenderType.lines());
        PoseStack.Pose last = poses.last();
        lines.addVertex(last, -3, 0, 0).setColor(0xFF000000 | COLOUR).setNormal(last, 1, 0, 0);
        lines.addVertex(last, 3, 0, 0).setColor(0xFF000000 | COLOUR).setNormal(last, 1, 0, 0);
        if (stop.text()) {
            String text = net.minecraft.network.chat.Component.translatable("hud.void_reclaimer.drift_seconds", stop.seconds()).getString();
            float x = stop.right() ? ASIDE : -ASIDE - font.width(text);
            font.drawInBatch(text, x, -LINE / 2f, 0xFF000000 | COLOUR, false, last.pose(), out, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        }
        poses.popPose();
    }
}
