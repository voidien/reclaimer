package com.voidreclaimer.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.hud.PerTick;
import com.voidreclaimer.debug.FrameCost;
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
 * <p>Shapes are computed once per cloud on a background thread and cached; each cloud's mesh, its points where they are seen and its
 * wires' ways, is made from the shape once and replayed each frame, made again only when the black hole that bends the dust changes
 * ({@link CloudMesh}). Which clouds are near is looked up once a client tick ({@link PerTick}). Drawn through a NeoForge render stage as
 * plain lines and translucent quads, unfogged (fog state is restored afterwards); chunk rendering is untouched
 * (Sodium-safe). {@code /vrclient clouds} reads what the last frame drew and what a frame costs ({@link #readout}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class CloudScannerRenderer {
    /** Clouds whose edge is within this distance are shown (the sensor hum range). */
    public static final double RANGE = 512.0;
    private static final int MAX_CACHED = 32;

    /** A body's most travel between two ticks, with room: the clouds are looked up this much wider than {@link #RANGE}, then held for the tick. */
    private static final double TICK_MARGIN = 64.0;

    private static final Map<Key, Outline> SHAPES = new HashMap<>();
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

    /** A cloud's shape as it is worked out on a background thread, and its mesh as last drawn. */
    private record Outline(CompletableFuture<CloudShape> shape, CloudMesh.Kept mesh) {}

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.CLOUD_SCANNER_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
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
        // The mesh is made with the bend once and kept until what the bend answers by changes.
        Vec3 read = field.read(cam);
        UnaryOperator<Vec3> shown = field::shown;
        Object bend = field.bendState();
        for (DustCloud cloud : AROUND.get(field, () -> field.cloudsAround(read, RANGE + TICK_MARGIN))) {
            if (cloud.surfaceDistance(read) > RANGE) {
                continue;
            }
            Outline outline = outline(field, cloud);
            CloudShape shape = outline.shape().getNow(null);
            if (shape == null) {
                framePending++;
                continue;
            }
            CloudMesh mesh = outline.mesh().get(shape, bend, shown);
            int rgb = DustKinds.color(mc.level.registryAccess(), cloud.kind());
            mesh.drawShell(buffers.getBuffer(RenderType.debugQuads()), pose, cam, rgb);
            mesh.drawWires(buffers.getBuffer(RenderType.lines()), poseStack.last(), cam, rgb);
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
        int made = 0;
        for (Outline outline : SHAPES.values()) {
            made += outline.mesh().made();
        }
        lines.add(SHAPES.size() + (SHAPES.size() == 1 ? " cloud" : " clouds") + " kept, " + made + (made == 1 ? " mesh" : " meshes")
                + " made for them (one each, and another when the black hole that bends them moves or goes)");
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

    /** The cloud's kept shape and mesh, its shape started on a background thread the first time. */
    private static Outline outline(DustField field, DustCloud cloud) {
        Key key = new Key(field.seed(), cloud);
        Outline outline = SHAPES.get(key);
        if (outline == null) {
            if (SHAPES.size() >= MAX_CACHED) {
                SHAPES.clear();
            }
            outline = new Outline(CompletableFuture.supplyAsync(() -> CloudShape.compute(field, cloud), Util.backgroundExecutor()),
                    new CloudMesh.Kept());
            SHAPES.put(key, outline);
        }
        return outline;
    }
}
