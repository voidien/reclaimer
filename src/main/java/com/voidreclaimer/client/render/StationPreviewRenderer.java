package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.StationPreviewPayload;
import com.voidreclaimer.station.PreviewArming;
import com.voidreclaimer.station.Silhouette;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * A station's preview in the world (UI 6.1): after a sneak-use on a Station Core or Anchor, the outline of what it would gather (or where
 * it would land) in AI cyan with its bounds fainter, and each block in the way, or where the count stopped, as an amber box crossed on
 * every face. Never red, and no blinking. It lasts as long as the preview stays armed on the server, and goes with a new level or a
 * logout. Depth-tested lines after entities, so chunk rendering is untouched.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class StationPreviewRenderer {
    private static final int ACCENT = 0x2FC0E0;
    private static final int CAUTION = 0xF2A33A;
    private static final float BOUNDS_ALPHA = 0.35f;
    /** How long a preview shows, in milliseconds: the time the server keeps it armed. */
    private static final long SHOWS_FOR = PreviewArming.TICKS * 50L;

    private static List<Silhouette.Edge> outline = List.of();
    private static List<BlockPos> problems = List.of();
    private static BlockPos min = BlockPos.ZERO;
    private static BlockPos max = BlockPos.ZERO;
    private static ClientLevel level;
    private static long until;

    static {
        com.voidreclaimer.client.ClientResets.register("station preview", () -> level == null ? 0 : 1, StationPreviewRenderer::clear);
    }

    private StationPreviewRenderer() {}

    /** Installed as {@link StationPreviewPayload#clientHandler}. */
    public static void onPreview(StationPreviewPayload payload) {
        if (payload.clears()) {
            clear();
            return;
        }
        outline = Silhouette.outline(payload.cells());
        problems = payload.problems();
        min = payload.min();
        max = payload.max();
        level = Minecraft.getInstance().level;
        until = System.currentTimeMillis() + SHOWS_FOR;
    }

    private static void clear() {
        outline = List.of();
        problems = List.of();
        level = null;
    }

    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        long started = FrameCost.start();
        renderStage(event);
        FrameCost.end(FrameCost.STATION_PREVIEW_STAGE, started);
    }

    private static void renderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || level == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level || System.currentTimeMillis() > until) {
            clear();
            return;
        }
        Vec3 eye = event.getCamera().getPosition();
        PoseStack poses = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        PoseStack.Pose pose = poses.last();
        // Corners are taken from the camera in doubles, so a station far out keeps its lines on its blocks.
        for (Silhouette.Edge edge : outline) {
            line(pose, lines, eye, Vec3.atLowerCornerOf(edge.from()), Vec3.atLowerCornerOf(edge.to()), ACCENT, 1f);
        }
        box(pose, lines, eye, Vec3.atLowerCornerOf(min).subtract(0.05, 0.05, 0.05), Vec3.atLowerCornerOf(max).add(1.05, 1.05, 1.05), ACCENT,
                BOUNDS_ALPHA, false);
        for (BlockPos problem : problems) {
            box(pose, lines, eye, Vec3.atLowerCornerOf(problem).subtract(0.03, 0.03, 0.03), Vec3.atLowerCornerOf(problem).add(1.03, 1.03, 1.03),
                    CAUTION, 1f, true);
        }
        buffers.endBatch(RenderType.lines());
    }

    /** A box from {@code lo} to {@code hi}; {@code crossed} adds both diagonals on each face. */
    private static void box(PoseStack.Pose pose, VertexConsumer lines, Vec3 eye, Vec3 lo, Vec3 hi, int colour, float alpha, boolean crossed) {
        Vec3[] c = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            c[i] = new Vec3((i & 1) == 0 ? lo.x : hi.x, (i & 2) == 0 ? lo.y : hi.y, (i & 4) == 0 ? lo.z : hi.z);
        }
        int[][] edges = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] e : edges) {
            line(pose, lines, eye, c[e[0]], c[e[1]], colour, alpha);
        }
        if (crossed) {
            // Each face's two diagonals: the faces at x lo and hi, y lo and hi, z lo and hi.
            int[][] crosses = {{0, 6}, {2, 4}, {1, 7}, {3, 5}, {0, 5}, {1, 4}, {2, 7}, {3, 6}, {0, 3}, {1, 2}, {4, 7}, {5, 6}};
            for (int[] e : crosses) {
                line(pose, lines, eye, c[e[0]], c[e[1]], colour, alpha);
            }
        }
    }

    private static void line(PoseStack.Pose pose, VertexConsumer lines, Vec3 eye, Vec3 from, Vec3 to, int colour, float alpha) {
        Vec3 way = to.subtract(from).normalize();
        float r = (colour >> 16 & 0xFF) / 255f;
        float g = (colour >> 8 & 0xFF) / 255f;
        float b = (colour & 0xFF) / 255f;
        lines.addVertex(pose, (float) (from.x - eye.x), (float) (from.y - eye.y), (float) (from.z - eye.z)).setColor(r, g, b, alpha)
                .setNormal(pose, (float) way.x, (float) way.y, (float) way.z);
        lines.addVertex(pose, (float) (to.x - eye.x), (float) (to.y - eye.y), (float) (to.z - eye.z)).setColor(r, g, b, alpha)
                .setNormal(pose, (float) way.x, (float) way.y, (float) way.z);
    }
}
