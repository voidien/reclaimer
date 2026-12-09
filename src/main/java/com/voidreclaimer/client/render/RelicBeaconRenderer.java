package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.RelicBeaconsPayload;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The dim blink of a far wreck: a small amber point in the wreck's real direction, a steady size on screen. Where it is: each point past
 * two render distances is pulled in along its own line toward the far plane ({@link FarSize#depth}, as a far black hole is), so it keeps
 * its pixel and the world in front of it hides it (it was drawn at 0.8 of the render distance, in front of whatever stood further off,
 * until {@code n1128q-beacon-depth}). Drawn last after the particles as plain translucent quads that write no depth, so chunk rendering is
 * untouched.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class RelicBeaconRenderer {
    /** A blink comes every 5 seconds and lasts about a second, each wreck in its own time. */
    private static final int PERIOD_TICKS = 100;
    private static final int BLINK_TICKS = 22;
    private static final float RED = 1.0f;
    private static final float GREEN = 0.62f;
    private static final float BLUE = 0.22f;
    /** Half the width of the point, as a share of its distance. */
    private static final float CORE_SIZE = 0.0028f;
    private static final float GLOW_SIZE = 0.0085f;
    private static final float CORE_ALPHA = 0.85f;
    private static final float GLOW_ALPHA = 0.22f;
    /** Nearer than this the wreck can speak for itself. */
    private static final double HIDDEN_WITHIN = 40.0;
    private static final double FADES_IN_OVER = 40.0;

    private static volatile List<BlockPos> beacons = List.of();

    static {
        com.voidreclaimer.client.ClientResets.register("relic beacons", () -> beacons.size(), () -> beacons = List.of());
    }

    private RelicBeaconRenderer() {}

    /** Installed as {@link RelicBeaconsPayload#clientHandler}. */
    public static void onBeacons(RelicBeaconsPayload payload) {
        beacons = payload.beacons().stream().map(com.voidreclaimer.relic.RelicBeacons.Beacon::at).toList();
    }

    /** Last of all, so everything else in the stage is drawn for the depth test to see. */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.RELIC_BEACON_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        List<BlockPos> lit = beacons;
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || lit.isEmpty() || mc.level == null) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 from = camera.getPosition();
        float far = mc.gameRenderer.getDepthFar();
        float time = mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vector3f left = new Vector3f(camera.getLeftVector());
        Vector3f up = new Vector3f(camera.getUpVector());
        PoseStack poses = event.getPoseStack();
        Matrix4f pose = poses.last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(BlackHoleRenderTypes.SHADOW);
        for (BlockPos beacon : lit) {
            Vec3 toward = Vec3.atCenterOf(beacon).subtract(from);
            double distance = toward.length();
            float alpha = blink(time, beacon) * (float) Mth.clamp((distance - HIDDEN_WITHIN) / FADES_IN_OVER, 0.0, 1.0);
            if (alpha > 0f) {
                dot(consumer, pose, toward, left, up, (float) distance * GLOW_SIZE, alpha * GLOW_ALPHA, far);
                dot(consumer, pose, toward, left, up, (float) distance * CORE_SIZE, alpha * CORE_ALPHA, far);
            }
        }
        buffers.endBatch(BlackHoleRenderTypes.SHADOW);
    }

    /** From 0 to 1 and back over a blink, in the wreck's own time. */
    private static float blink(float time, BlockPos beacon) {
        float into = (time + Math.floorMod(beacon.hashCode(), PERIOD_TICKS)) % PERIOD_TICKS;
        return into < BLINK_TICKS ? Mth.sin(into / BLINK_TICKS * Mth.PI) : 0f;
    }

    /** A square {@code size} from its middle {@code at} (from the camera) to each side, each corner drawn where {@link #drawn} puts it. */
    private static void dot(VertexConsumer consumer, Matrix4f pose, Vec3 at, Vector3f left, Vector3f up, float size, float alpha, float far) {
        double lx = left.x * size, ly = left.y * size, lz = left.z * size;
        double ux = up.x * size, uy = up.y * size, uz = up.z * size;
        corner(consumer, pose, drawn(at.x - lx - ux, at.y - ly - uy, at.z - lz - uz, far), alpha);
        corner(consumer, pose, drawn(at.x - lx + ux, at.y - ly + uy, at.z - lz + uz, far), alpha);
        corner(consumer, pose, drawn(at.x + lx + ux, at.y + ly + uy, at.z + lz + uz, far), alpha);
        corner(consumer, pose, drawn(at.x + lx - ux, at.y + ly - uy, at.z + lz - uz, far), alpha);
    }

    private static void corner(VertexConsumer consumer, Matrix4f pose, Vec3 at, float alpha) {
        consumer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(RED, GREEN, BLUE, alpha);
    }

    /**
     * Where a point {@code x, y, z} from the camera is drawn: where it is, or past two render distances pulled in along its own line
     * ({@link FarSize#squeeze}), so it keeps its pixel and stays inside the far plane {@code far}.
     */
    static Vec3 drawn(double x, double y, double z, float far) {
        double k = FarSize.squeeze(Math.sqrt(x * x + y * y + z * z), far);
        return new Vec3(x * k, y * k, z * k);
    }
}
