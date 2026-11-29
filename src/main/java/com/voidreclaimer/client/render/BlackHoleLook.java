package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.DebugAttractorPayload;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Black hole spike (b), the owner's order of 2026-11-08: the look, like the black hole in Interstellar, from plain quads with no
 * shaders (Iris is unsupported) and nothing mixed into chunk rendering (Sodium). A preview placed on this client only, by
 * {@code /vrphoto blackhole here <radius>}: a black shadow, a flat accretion disk round it whose near half crosses in front and far
 * half hides behind, the bent image of the disk's far side as arcs over and under the shadow, and a thin bright ring at its edge. The
 * side of the disk turning toward the viewer is brighter. Drawn far off at its real size on screen, as wreck beacons are.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class BlackHoleLook {
    /** The disk, in shadow radii: from just outside the bent arcs out to its faint edge. */
    private static final float DISK_INNER = 1.12f;
    private static final float DISK_OUTER = 6.5f;
    /** The bent image of the far side, hugging the shadow. */
    private static final float ARC_INNER = 1.05f;
    private static final float ARC_OUTER = 2.3f;
    /** The thin ring of light that went round the hole. */
    private static final float RING_INNER = 1.0f;
    private static final float RING_OUTER = 1.05f;
    private static final int SEGMENTS = 128;
    private static final int RINGS = 10;
    /** The disk's tilt from the hole's level plane, so a viewer level with the hole still sees its face a little. */
    private static final float TILT = (float) Math.toRadians(4);
    private static final double SHOWN_AT_SHARE = 0.75;

    @Nullable
    private static Vec3 centre;
    private static float radius;

    static {
        com.voidreclaimer.client.ClientResets.register("test black hole", () -> centre == null ? 0 : 1, () -> centre = null);
    }

    private BlackHoleLook() {}

    /** The server's test black hole ({@code debug/DebugAttractor}) for this level, or none: drawn here, edge radius as the shadow's. */
    public static void onAttractor(DebugAttractorPayload payload) {
        Minecraft.getInstance().execute(() -> {
            if (payload.on()) {
                radius = payload.edge();
                centre = new Vec3(payload.x(), payload.y(), payload.z());
            } else {
                centre = null;
            }
        });
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vrphoto").then(Commands.literal("blackhole")
                .then(Commands.literal("here").then(Commands.argument("radius", FloatArgumentType.floatArg(0.5f, 200f)).executes(c -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player == null) {
                        return 0;
                    }
                    radius = FloatArgumentType.getFloat(c, "radius");
                    Vec3 look = mc.player.getLookAngle();
                    centre = mc.player.getEyePosition().add(look.scale(radius * 12));
                    c.getSource().sendSuccess(() -> Component.literal("A preview black hole, its shadow " + radius + " blocks round, " + Math.round(radius * 12) + " blocks ahead"), false);
                    return 1;
                })))
                .then(Commands.literal("clear").executes(c -> {
                    centre = null;
                    return 1;
                }))));
    }

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        Vec3 at = centre;
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || at == null || mc.level == null) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 toward = at.subtract(camera.getPosition());
        double distance = toward.length();
        if (distance < 1e-3) {
            return;
        }
        // Far off, drawn nearer at the same size on screen, inside the render distance.
        double farthest = mc.options.getEffectiveRenderDistance() * 16.0 * SHOWN_AT_SHARE;
        double scale = distance > farthest ? farthest / distance : 1.0;
        Vector3f c = new Vector3f((float) (toward.x * scale), (float) (toward.y * scale), (float) (toward.z * scale));
        float r = (float) (radius * scale);
        float time = (mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false)) / 20f;

        Vector3f view = new Vector3f(c).normalize();
        Vector3f left = new Vector3f(camera.getLeftVector());
        Vector3f up = new Vector3f(camera.getUpVector());
        // The disk's plane: level, tilted a little about x.
        Vector3f diskU = new Vector3f(1, 0, 0);
        Vector3f diskV = new Vector3f(0, Mth.sin(TILT), Mth.cos(TILT));
        Vector3f normal = new Vector3f(diskU).cross(diskV).normalize();
        // On screen, the disk's normal points to where the bent arcs are brightest (over and under the shadow).
        Vector3f screenNormal = new Vector3f(normal).sub(new Vector3f(view).mul(normal.dot(view)));
        if (screenNormal.lengthSquared() < 1e-6f) {
            screenNormal.set(up);
        }
        screenNormal.normalize();

        PoseStack poses = event.getPoseStack();
        Matrix4f pose = poses.last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        // Behind everything: the bent image of the far side, then the disk's far half.
        VertexConsumer glow = buffers.getBuffer(Glow.TYPE);
        arcs(glow, pose, c, r, left, up, screenNormal, time);
        disk(glow, pose, c, r, diskU, diskV, view, time, false);
        buffers.endBatch(Glow.TYPE);
        // The shadow, which hides the far half.
        VertexConsumer dark = buffers.getBuffer(RenderType.debugQuads());
        billboardRing(dark, pose, c, left, up, 0f, r * RING_INNER, 0f, 0f, 0f, 1f);
        buffers.endBatch(RenderType.debugQuads());
        // In front of it: the photon ring and the disk's near half.
        glow = buffers.getBuffer(Glow.TYPE);
        billboardRing(glow, pose, c, left, up, r * RING_INNER, r * RING_OUTER, 1.0f, 0.86f, 0.62f, 0.9f);
        disk(glow, pose, c, r, diskU, diskV, view, time, true);
        buffers.endBatch(Glow.TYPE);
    }

    /** The disk's colour by radius: white-gold at its hot inner edge to a dim red at its outer edge. */
    private static float[] heat(float share) {
        float t = Mth.clamp(share, 0f, 1f);
        return new float[] {Mth.lerp(t, 1.0f, 0.55f), Mth.lerp(t, 0.82f, 0.16f), Mth.lerp(t, 0.55f, 0.04f)};
    }

    /** How bright a piece of the disk at {@code angle} and {@code share} of the way out is: streaks that swirl inward, and the approaching side brighter. */
    private static float brightness(float angle, float share, float time, float approach) {
        float swirl = 0.72f + 0.28f * Mth.sin(9f * angle - time * (3.2f / (0.35f + share)) + share * 11f);
        float fade = (1f - share) * (1f - share) * 0.85f + 0.15f * (1f - share);
        float doppler = 0.55f + 0.45f * approach;
        return swirl * fade * doppler;
    }

    /** One half of the disk: the far half ({@code near} false) or the near one, by which side of the hole's centre each piece lies. */
    private static void disk(VertexConsumer out, Matrix4f pose, Vector3f c, float r, Vector3f u, Vector3f v, Vector3f view, float time, boolean near) {
        Vector3f spin = new Vector3f(u).cross(v).normalize();
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = Mth.TWO_PI * i / SEGMENTS, a1 = Mth.TWO_PI * (i + 1) / SEGMENTS, mid = (a0 + a1) / 2;
            Vector3f middle = point(new Vector3f(), u, v, mid, 1f);
            boolean isNear = middle.dot(view) < 0;
            if (isNear != near) {
                continue;
            }
            // Moving with the disk's spin, toward the viewer or away.
            Vector3f motion = new Vector3f(spin).cross(middle).normalize();
            float approach = -motion.dot(view);
            for (int j = 0; j < RINGS; j++) {
                float s0 = (float) j / RINGS, s1 = (float) (j + 1) / RINGS;
                float r0 = r * Mth.lerp(s0, DISK_INNER, DISK_OUTER), r1 = r * Mth.lerp(s1, DISK_INNER, DISK_OUTER);
                float b0 = 1.9f * brightness(mid, s0, time, approach), b1 = 1.9f * brightness(mid, s1, time, approach);
                float[] h0 = heat(s0), h1 = heat(s1);
                vertex(out, pose, c, point(new Vector3f(), u, v, a0, r0), h0, b0);
                vertex(out, pose, c, point(new Vector3f(), u, v, a0, r1), h1, b1);
                vertex(out, pose, c, point(new Vector3f(), u, v, a1, r1), h1, b1);
                vertex(out, pose, c, point(new Vector3f(), u, v, a1, r0), h0, b0);
            }
        }
    }

    /** The bent image of the disk's far side: a ring facing the camera, brightest along the disk's normal as seen on screen. */
    private static void arcs(VertexConsumer out, Matrix4f pose, Vector3f c, float r, Vector3f left, Vector3f up, Vector3f screenNormal, float time) {
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = Mth.TWO_PI * i / SEGMENTS, a1 = Mth.TWO_PI * (i + 1) / SEGMENTS, mid = (a0 + a1) / 2;
            Vector3f dir = new Vector3f(left).mul(Mth.cos(mid)).add(new Vector3f(up).mul(Mth.sin(mid)));
            float over = Math.abs(dir.dot(screenNormal));
            float weight = 0.12f + 0.88f * over * over * over * over;
            for (int j = 0; j < 4; j++) {
                float s0 = j / 4f, s1 = (j + 1) / 4f;
                float rr0 = r * Mth.lerp(s0, ARC_INNER, ARC_OUTER), rr1 = r * Mth.lerp(s1, ARC_INNER, ARC_OUTER);
                float edge0 = (1f - s0) * (1f - s0), edge1 = (1f - s1) * (1f - s1);
                float b0 = weight * edge0 * 1.5f, b1 = weight * edge1 * 1.5f;
                float[] h0 = heat(s0 * 0.4f), h1 = heat(s1 * 0.4f);
                vertex(out, pose, c, screenPoint(left, up, a0, rr0), h0, b0);
                vertex(out, pose, c, screenPoint(left, up, a0, rr1), h1, b1);
                vertex(out, pose, c, screenPoint(left, up, a1, rr1), h1, b1);
                vertex(out, pose, c, screenPoint(left, up, a1, rr0), h0, b0);
            }
        }
    }

    /** A flat ring (or a disc, from 0) facing the camera, in one colour. */
    private static void billboardRing(VertexConsumer out, Matrix4f pose, Vector3f c, Vector3f left, Vector3f up, float inner, float outer,
                                      float red, float green, float blue, float alpha) {
        float[] colour = {red, green, blue};
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = Mth.TWO_PI * i / SEGMENTS, a1 = Mth.TWO_PI * (i + 1) / SEGMENTS;
            vertex(out, pose, c, screenPoint(left, up, a0, inner), colour, alpha);
            vertex(out, pose, c, screenPoint(left, up, a0, outer), colour, alpha);
            vertex(out, pose, c, screenPoint(left, up, a1, outer), colour, alpha);
            vertex(out, pose, c, screenPoint(left, up, a1, inner), colour, alpha);
        }
    }

    private static Vector3f point(Vector3f into, Vector3f u, Vector3f v, float angle, float distance) {
        return into.set(u).mul(Mth.cos(angle) * distance).add(new Vector3f(v).mul(Mth.sin(angle) * distance));
    }

    private static Vector3f screenPoint(Vector3f left, Vector3f up, float angle, float distance) {
        return new Vector3f(left).mul(Mth.cos(angle) * distance).add(new Vector3f(up).mul(Mth.sin(angle) * distance));
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, Vector3f c, Vector3f offset, float[] colour, float alpha) {
        out.addVertex(pose, c.x + offset.x, c.y + offset.y, c.z + offset.z).setColor(colour[0], colour[1], colour[2], Mth.clamp(alpha, 0f, 1f));
    }

    /**
     * Light that adds up, as glowing gas does: vanilla's own states (its lightning's blend), no texture, both faces, drawn over the world
     * by depth. The far disc and ring ({@link BlackHoleFar}) draw with it too.
     */
    static final class Glow extends RenderType {
        static final RenderType TYPE = create("void_reclaimer_black_hole_glow", com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR,
                com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 1536, false, true, CompositeState.builder()
                        .setShaderState(POSITION_COLOR_SHADER)
                        .setTransparencyState(LIGHTNING_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .setDepthTestState(LEQUAL_DEPTH_TEST)
                        .createCompositeState(false));

        private Glow(String name, com.mojang.blaze3d.vertex.VertexFormat format, com.mojang.blaze3d.vertex.VertexFormat.Mode mode, int size,
                     boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }
    }
}
