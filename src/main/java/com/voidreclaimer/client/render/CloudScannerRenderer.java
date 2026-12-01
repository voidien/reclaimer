package com.voidreclaimer.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.hud.PerTick;
import com.voidreclaimer.dust.CloudShape;
import com.voidreclaimer.dust.DustCloud;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustSensor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.UnaryOperator;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Dust Sensor scanner view (toggle with the scanner key): every cloud within {@link #RANGE} blocks of its edge is drawn
 * as a wire mesh in its kind's color, following its true lumpy edge ({@link CloudShape}), with a faint tinted shell.
 *
 * <p>Meshes are computed once per cloud on a background thread and cached; which clouds are near is looked up once a client tick
 * ({@link PerTick}). Drawn through a NeoForge render stage as
 * plain lines and translucent quads, unfogged (fog state is restored afterwards); chunk rendering is untouched
 * (Sodium-safe). {@code /vrclient clouds} reads what the last frame drew and what a frame costs ({@link #readout}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class CloudScannerRenderer {
    /** Clouds whose edge is within this distance are shown (the sensor hum range). */
    public static final double RANGE = 512.0;
    private static final float LINE_ALPHA = 0.55f;
    private static final float SHELL_ALPHA = 0.07f;
    private static final int MAX_CACHED = 32;

    /** A body's most travel between two ticks, with room: the clouds are looked up this much wider than {@link #RANGE}, then held for the tick. */
    private static final double TICK_MARGIN = 64.0;

    private static final Map<Key, CompletableFuture<CloudShape>> SHAPES = new HashMap<>();
    /** The clouds around the camera, looked up once a tick: a frame only sorts out which of them are within {@link #RANGE} of it. */
    private static final PerTick<List<DustCloud>> AROUND = new PerTick<>();
    /** How many frames {@code /vrclient clouds} times, the last that drew any outline. */
    private static final int TIMED_FRAMES = 100;
    /** Each timed frame's time making the vertices and sending them, in nanoseconds, oldest overwritten first. */
    private static final long[] MAKE_NANOS = new long[TIMED_FRAMES];
    private static final long[] SEND_NANOS = new long[TIMED_FRAMES];
    private static int timedFrames;
    /** The last frame's outlines drawn, clouds in range whose shape was still being worked out, and why none were drawn. */
    private static int frameDrawn;
    private static int framePending;
    private static String frameWhy = "no frame drawn yet";

    static {
        com.voidreclaimer.client.ClientResets.register("cloud scanner shapes", SHAPES::size, SHAPES::clear);
    }

    private CloudScannerRenderer() {}

    private record Key(long seed, DustCloud cloud) {}

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        frameDrawn = 0;
        framePending = 0;
        if (!ClientConfig.CLOUD_SCANNER.get()) {
            frameWhy = "the scanner is off (its key shows it)";
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui || !DustSensor.has(player)) {
            frameWhy = player == null || mc.level == null ? "no world" : mc.options.hideGui ? "the HUD is hidden" : "no Dust Sensor on the body";
            return;
        }
        DustField field = DustField.of(mc.level);
        if (field == null) {
            frameWhy = "no dust field here";
            return;
        }
        long start = System.nanoTime();
        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        Matrix4f pose = poseStack.last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        // A shape is the cloud's own, in the field's unbent space; near a black hole each vertex is drawn where it is seen (DustBend).
        Vec3 read = field.read(cam);
        UnaryOperator<Vec3> shown = field::shown;
        for (DustCloud cloud : AROUND.get(field, () -> field.cloudsAround(read, RANGE + TICK_MARGIN))) {
            if (cloud.surfaceDistance(read) > RANGE) {
                continue;
            }
            CloudShape shape = shape(field, cloud);
            if (shape == null) {
                framePending++;
                continue;
            }
            int rgb = DustKinds.color(mc.level.registryAccess(), cloud.kind());
            drawShell(buffers.getBuffer(RenderType.debugQuads()), pose, shape, shown, cam, rgb);
            drawWires(buffers.getBuffer(RenderType.lines()), poseStack.last(), shape, shown, cam, rgb);
            frameDrawn++;
        }
        frameWhy = framePending > 0 ? framePending + " still being worked out" : "no cloud's edge within " + (int) RANGE + " blocks";
        if (frameDrawn > 0) {
            long made = System.nanoTime();
            // A scanner overlay, not scenery: draw it unfogged (deep space fog is black), then restore the fog.
            float fogStart = RenderSystem.getShaderFogStart();
            RenderSystem.setShaderFogStart(Float.MAX_VALUE);
            buffers.endBatch(RenderType.debugQuads());
            buffers.endBatch(RenderType.lines());
            RenderSystem.setShaderFogStart(fogStart);
            int slot = timedFrames++ % TIMED_FRAMES;
            MAKE_NANOS[slot] = made - start;
            SEND_NANOS[slot] = System.nanoTime() - made;
        }
    }

    /**
     * What the scanner drew in the last frame, for {@code /vrclient clouds}: how many outlines, or why none, and the time a frame took
     * over the last {@link #TIMED_FRAMES} frames that drew any, making the vertices and sending them (the sort and the upload).
     */
    public static List<String> readout() {
        List<String> lines = new ArrayList<>();
        lines.add(frameDrawn == 0 ? "Cloud outlines: none drawn last frame: " + frameWhy
                : "Cloud outlines: " + frameDrawn + " drawn last frame" + (framePending > 0 ? " (" + framePending + " still being worked out)" : ""));
        int frames = Math.min(timedFrames, TIMED_FRAMES);
        if (frames > 0) {
            lines.add(String.format(Locale.ROOT, "over the last %d frames that drew any: %.3f ms a frame making the vertices, %.3f ms sending them",
                    frames, mean(MAKE_NANOS, frames) / 1.0e6, mean(SEND_NANOS, frames) / 1.0e6));
        }
        return lines;
    }

    private static double mean(long[] nanos, int frames) {
        long sum = 0;
        for (int i = 0; i < frames; i++) {
            sum += nanos[i];
        }
        return (double) sum / frames;
    }

    /** The cached shape, or null while it is still being computed. */
    private static CloudShape shape(DustField field, DustCloud cloud) {
        Key key = new Key(field.seed(), cloud);
        CompletableFuture<CloudShape> future = SHAPES.get(key);
        if (future == null) {
            if (SHAPES.size() >= MAX_CACHED) {
                SHAPES.clear();
            }
            future = CompletableFuture.supplyAsync(() -> CloudShape.compute(field, cloud), Util.backgroundExecutor());
            SHAPES.put(key, future);
        }
        return future.getNow(null);
    }

    private static void drawWires(VertexConsumer lines, PoseStack.Pose pose, CloudShape shape, UnaryOperator<Vec3> shown, Vec3 cam, int rgb) {
        float r = (rgb >> 16 & 0xFF) / 255f, g = (rgb >> 8 & 0xFF) / 255f, b = (rgb & 0xFF) / 255f;
        for (int lat = 0; lat <= CloudShape.LAT_BANDS; lat++) {
            for (int lon = 0; lon < CloudShape.LON_SEGMENTS; lon++) {
                if (lat > 0 && lat < CloudShape.LAT_BANDS) {
                    line(lines, pose, shown.apply(shape.vertex(lat, lon)), shown.apply(shape.vertex(lat, lon + 1)), cam, r, g, b);
                }
                if (lat < CloudShape.LAT_BANDS && lon % 2 == 0) {
                    line(lines, pose, shown.apply(shape.vertex(lat, lon)), shown.apply(shape.vertex(lat + 1, lon)), cam, r, g, b);
                }
            }
        }
    }

    private static void line(VertexConsumer lines, PoseStack.Pose pose, Vec3 from, Vec3 to, Vec3 cam, float r, float g, float b) {
        Vec3 normal = to.subtract(from).normalize();
        lines.addVertex(pose, (float) (from.x - cam.x), (float) (from.y - cam.y), (float) (from.z - cam.z))
                .setColor(r, g, b, LINE_ALPHA).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
        lines.addVertex(pose, (float) (to.x - cam.x), (float) (to.y - cam.y), (float) (to.z - cam.z))
                .setColor(r, g, b, LINE_ALPHA).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }

    private static void drawShell(VertexConsumer quads, Matrix4f pose, CloudShape shape, UnaryOperator<Vec3> shown, Vec3 cam, int rgb) {
        float r = (rgb >> 16 & 0xFF) / 255f, g = (rgb >> 8 & 0xFF) / 255f, b = (rgb & 0xFF) / 255f;
        for (int lat = 0; lat < CloudShape.LAT_BANDS; lat++) {
            for (int lon = 0; lon < CloudShape.LON_SEGMENTS; lon++) {
                quadVertex(quads, pose, shown.apply(shape.vertex(lat, lon)), cam, r, g, b);
                quadVertex(quads, pose, shown.apply(shape.vertex(lat + 1, lon)), cam, r, g, b);
                quadVertex(quads, pose, shown.apply(shape.vertex(lat + 1, lon + 1)), cam, r, g, b);
                quadVertex(quads, pose, shown.apply(shape.vertex(lat, lon + 1)), cam, r, g, b);
            }
        }
    }

    private static void quadVertex(VertexConsumer quads, Matrix4f pose, Vec3 p, Vec3 cam, float r, float g, float b) {
        quads.addVertex(pose, (float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z)).setColor(r, g, b, SHELL_ALPHA);
    }
}
