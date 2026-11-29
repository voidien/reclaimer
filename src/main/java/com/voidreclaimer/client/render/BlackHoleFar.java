package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleDisk;
import com.voidreclaimer.network.BlackHoleSightPayload;
import com.voidreclaimer.space.ModDimensions;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A black hole seen from afar (black holes Phase 3 PR 2, the owner's answers of 2026-11-14): a simple black disc in a glowing ring, in
 * its true direction, past the render distance, as the server tells of each one within its kind's sight ({@link BlackHoleSightPayload}).
 * Drawn at its true size on screen but never under a few pixels ({@link FarSize}), so a far small one is a faint speck; fading in over the
 * last tenth of its sight. Where it is: each point past two render distances is pulled in along its own line toward the far plane
 * ({@link FarSize#depth}, black holes Phase 4), so it keeps its pixel and the world in front of it hides it. Plain quads after the
 * particles, so chunk rendering is untouched (Sodium) and no shader is needed (Iris is unsupported); nothing of it writes depth.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class BlackHoleFar {
    /** The ring, in edge radii: a thin bright line at the edge, then a glow fading out to {@link #GLOW_OUTER}. */
    private static final float RING_OUTER = 1.08f;
    static final float GLOW_OUTER = 3.0f;
    /** The whole picture, glow and all, is never under this many pixels round. */
    static final double MIN_PIXELS = 3.0;
    /** A mark held at the floor is dimmed with how far under it the true one is, to no less than this. */
    static final double DIMMEST = 0.35;
    /** It fades in over the last tenth of its sight. */
    static final double FADES_OVER = 0.1;
    private static final int SEGMENTS = 48;

    private static volatile List<BlackHoleSightPayload.Seen> seen = List.of();
    /** Whether a list has come from the server since joining, for {@code /vrclient statics}. */
    private static volatile boolean came;
    /** The last frame drawn in deep space, for {@code /vrclient blackholes}: the camera, the far plane, one pixel. */
    private static volatile Vec3 drawnFrom;
    private static volatile double drawnFar;
    private static volatile double drawnPixelShare;
    /** The far plane of the frame being drawn, for {@link FarSize#squeeze}. Render thread only. */
    private static float frameFar = Float.MAX_VALUE;

    static {
        // The server sends this list on joining deep space, so a count straight after joining is no leak (ClientResets.registerSent).
        com.voidreclaimer.client.ClientResets.registerSent("black holes in sight", () -> seen.size(), () -> came ? null : "no list yet",
                () -> {
                    seen = List.of();
                    came = false;
                    drawnFrom = null;
                    drawnFar = 0;
                    drawnPixelShare = 0;
                });
    }

    private BlackHoleFar() {}

    /** Installed as {@link BlackHoleSightPayload#clientHandler}. */
    public static void onSight(BlackHoleSightPayload payload) {
        seen = payload.holes();
        came = true;
    }

    /** The black holes the server last told of, for {@code /vrclient} and tests. */
    public static List<BlackHoleSightPayload.Seen> seen() {
        return seen;
    }

    /**
     * The lines of {@code /vrclient blackholes}: the heading, then one for each black hole in the last list, nearest first, as the last
     * frame drew it ({@link BlackHoleReadout}).
     */
    public static List<String> readout() {
        Minecraft mc = Minecraft.getInstance();
        boolean deepSpace = mc.level != null && mc.level.dimension().equals(ModDimensions.DEEP_SPACE);
        List<BlackHoleSightPayload.Seen> holes = seen;
        Vec3 from = drawnFrom != null ? drawnFrom : mc.player != null ? mc.player.getEyePosition() : Vec3.ZERO;
        double far = deepSpace ? drawnFar : 0;
        double pixelShare = deepSpace ? drawnPixelShare : 0;
        List<String> lines = new java.util.ArrayList<>();
        lines.add(BlackHoleReadout.heading(holes.size(), deepSpace));
        List<BlackHoleSightPayload.Seen> nearest = new java.util.ArrayList<>(holes);
        nearest.sort(java.util.Comparator.comparingDouble(hole -> hole.centre().distanceToSqr(from)));
        for (int i = 0; i < nearest.size(); i++) {
            BlackHoleSightPayload.Seen hole = nearest.get(i);
            Vec3 c = hole.centre();
            lines.add(BlackHoleReadout.line(i + 1, c.x, c.y, c.z, hole.edge(), hole.sight(), c.distanceTo(from), far, pixelShare)
                    + BlackHoleReadout.disk(BlackHoleDisk.of(c.x, c.y, c.z)));
        }
        return lines;
    }

    /** Last of all, so everything else in the stage is drawn for the depth test to see. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRenderStage(RenderLevelStageEvent event) {
        List<BlackHoleSightPayload.Seen> holes = seen;
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || mc.level == null
                || !mc.level.dimension().equals(ModDimensions.DEEP_SPACE)) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 from = camera.getPosition();
        float far = mc.gameRenderer.getDepthFar();
        // One pixel's height as a share of the distance: the projection's y scale is 1 / tan(half the vertical field of view).
        double pixelShare = 2.0 / (event.getProjectionMatrix().m11() * Math.max(1, mc.getWindow().getHeight()));
        drawnFrom = from;
        drawnFar = far;
        frameFar = far;
        drawnPixelShare = pixelShare;
        if (holes.isEmpty()) {
            return;
        }
        Vector3f left = new Vector3f(camera.getLeftVector());
        Vector3f up = new Vector3f(camera.getUpVector());
        Matrix4f pose = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        // Far to near, every shadow, then every glow: two draw calls in all, however many are in sight. Nothing writes depth, so the
        // order paints them; a farther speck's glow over a nearer one's shadow is a few pixels at most.
        List<BlackHoleSightPayload.Seen> order = new java.util.ArrayList<>(holes);
        order.sort(java.util.Comparator.comparingDouble(hole -> -hole.centre().distanceToSqr(from)));
        VertexConsumer dark = buffers.getBuffer(BlackHoleRenderTypes.SHADOW);
        for (BlackHoleSightPayload.Seen hole : order) {
            draw(dark, true, hole, from, pixelShare, pose, left, up);
        }
        buffers.endBatch(BlackHoleRenderTypes.SHADOW);
        VertexConsumer glow = buffers.getBuffer(BlackHoleRenderTypes.GLOW);
        for (BlackHoleSightPayload.Seen hole : order) {
            draw(glow, false, hole, from, pixelShare, pose, left, up);
        }
        buffers.endBatch(BlackHoleRenderTypes.GLOW);
    }

    /** One black hole's black disc ({@code shadow}) or its ring and glow, where and how big it is drawn; nothing past its sight. */
    private static void draw(VertexConsumer out, boolean shadow, BlackHoleSightPayload.Seen hole, Vec3 from, double pixelShare,
                             Matrix4f pose, Vector3f left, Vector3f up) {
        Vec3 toward = hole.centre().subtract(from);
        double distance = toward.length();
        float fade = (float) FarSize.fade(distance, hole.sight(), FADES_OVER);
        if (distance < 1e-3 || fade <= 0f) {
            return;
        }
        Vector3f c = new Vector3f((float) toward.x, (float) toward.y, (float) toward.z);
        double outer = hole.edge() * GLOW_OUTER;
        // In edge radii as drawn: the true edge, or the floor's share of it.
        float unit = (float) (FarSize.share(outer, distance, pixelShare, MIN_PIXELS) * distance / GLOW_OUTER);
        if (shadow) {
            ring(out, pose, c, left, up, 0f, unit, 0f, 0f, 0f, fade, 0f, 0f, 0f, fade);
            return;
        }
        float bright = fade * (float) FarSize.dimming(outer, distance, pixelShare, MIN_PIXELS, DIMMEST);
        ring(out, pose, c, left, up, unit, unit * RING_OUTER, 1.0f, 0.86f, 0.62f, 0.95f * bright, 1.0f, 0.78f, 0.5f, 0.8f * bright);
        ring(out, pose, c, left, up, unit * RING_OUTER, unit * GLOW_OUTER, 1.0f, 0.62f, 0.3f, 0.55f * bright, 0.55f, 0.16f, 0.04f, 0f);
    }

    /** A flat ring facing the camera (a disc, from 0), its colour going from the inner one to the outer. */
    private static void ring(VertexConsumer out, Matrix4f pose, Vector3f c, Vector3f left, Vector3f up, float inner, float outer,
                             float r0, float g0, float b0, float a0, float r1, float g1, float b1, float a1) {
        for (int i = 0; i < SEGMENTS; i++) {
            float from = Mth.TWO_PI * i / SEGMENTS;
            float to = Mth.TWO_PI * (i + 1) / SEGMENTS;
            vertex(out, pose, c, left, up, from, inner, r0, g0, b0, a0);
            vertex(out, pose, c, left, up, from, outer, r1, g1, b1, a1);
            vertex(out, pose, c, left, up, to, outer, r1, g1, b1, a1);
            vertex(out, pose, c, left, up, to, inner, r0, g0, b0, a0);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, Vector3f c, Vector3f left, Vector3f up, float angle, float distance,
                               float red, float green, float blue, float alpha) {
        float cos = Mth.cos(angle) * distance;
        float sin = Mth.sin(angle) * distance;
        float x = c.x + left.x * cos + up.x * sin, y = c.y + left.y * cos + up.y * sin, z = c.z + left.z * cos + up.z * sin;
        float k = (float) FarSize.squeeze(Math.sqrt(x * x + y * y + z * z), frameFar);
        out.addVertex(pose, x * k, y * k, z * k).setColor(red, green, blue, Mth.clamp(alpha, 0f, 1f));
    }
}
