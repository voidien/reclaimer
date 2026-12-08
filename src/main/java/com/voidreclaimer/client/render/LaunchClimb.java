package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.space.DeepSpaceSun;
import com.voidreclaimer.space.ModDimensions;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A launched payload seen climbing from the Mass Driver's muzzle towards the sun: a small pale-blue glint with a short trail,
 * rising and speeding up over four seconds ({@link LaunchClimbMath}), while the sky's streak ({@link DysonSky}) draws it reaching
 * the star. Deep space only, as the sun it climbs to is deep space's.
 *
 * <p>Drawn after particles as plain translucent quads, as the space specks are; it does not touch chunk rendering (Sodium-safe).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class LaunchClimb {
    /** More than this many at once and the oldest goes: a rapid driver can never grow the list. */
    private static final int MOST = 16;
    private static final List<Climb> CLIMBS = new ArrayList<>();
    /** Scratch for a position: drawn on the render thread only. */
    private static final double[] AT = new double[3];

    private record Climb(double x, double y, double z, boolean truss, long born) {}

    static {
        com.voidreclaimer.client.ClientResets.register("launch climbs", CLIMBS::size, CLIMBS::clear);
    }

    private LaunchClimb() {}

    /** Starts a climb from the muzzle block at the level's present tick. Client thread only. */
    static void add(BlockPos from, boolean truss, long gameTime) {
        if (CLIMBS.size() >= MOST) {
            CLIMBS.remove(0);
        }
        CLIMBS.add(new Climb(from.getX() + 0.5, from.getY() + 0.5, from.getZ() + 0.5, truss, gameTime));
    }

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.LAUNCH_CLIMB_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || CLIMBS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !ModDimensions.isDeepSpace(mc.level)) {
            CLIMBS.clear();
            return;
        }
        float now = mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        Vec3 sun = DeepSpaceSun.direction();
        Vector3f left = new Vector3f(camera.getLeftVector());
        Vector3f up = new Vector3f(camera.getUpVector());
        Matrix4f pose = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(RenderType.debugQuads());
        Iterator<Climb> it = CLIMBS.iterator();
        while (it.hasNext()) {
            Climb climb = it.next();
            float age = now - climb.born();
            if (!LaunchClimbMath.alive(age)) {
                it.remove();
                continue;
            }
            for (int i = 0; i <= LaunchClimbMath.TRAIL; i++) {
                float ghostAge = age - i * LaunchClimbMath.TRAIL_GAP;
                float fade = 1f - i / (float) (LaunchClimbMath.TRAIL + 1);
                float alpha = LaunchClimbMath.alpha(ghostAge) * fade * fade;
                if (alpha <= 0.01f) {
                    continue;
                }
                LaunchClimbMath.position(climb.x(), climb.y(), climb.z(), sun.x, sun.y, sun.z, ghostAge, AT);
                float size = LaunchClimbMath.size(climb.truss(), ghostAge) * (i == 0 ? 1f : 0.7f * fade);
                // The head is near white, its trail the sky streak's blue.
                float r = i == 0 ? 0.85f : 0.45f;
                float g = i == 0 ? 0.93f : 0.7f;
                quad(consumer, pose, (float) (AT[0] - cam.x), (float) (AT[1] - cam.y), (float) (AT[2] - cam.z), left, up, size, r, g, alpha);
            }
        }
        buffers.endBatch(RenderType.debugQuads());
    }

    private static void quad(VertexConsumer consumer, Matrix4f pose, float x, float y, float z, Vector3f left, Vector3f up, float size,
                             float r, float g, float alpha) {
        float lx = left.x * size, ly = left.y * size, lz = left.z * size;
        float ux = up.x * size, uy = up.y * size, uz = up.z * size;
        consumer.addVertex(pose, x - lx - ux, y - ly - uy, z - lz - uz).setColor(r, g, 1f, alpha);
        consumer.addVertex(pose, x - lx + ux, y - ly + uy, z - lz + uz).setColor(r, g, 1f, alpha);
        consumer.addVertex(pose, x + lx + ux, y + ly + uy, z + lz + uz).setColor(r, g, 1f, alpha);
        consumer.addVertex(pose, x + lx - ux, y + ly - uy, z + lz - uz).setColor(r, g, 1f, alpha);
    }
}
