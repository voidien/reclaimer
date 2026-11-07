package com.voidreclaimer.client.render.holo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.display.HoloGlobes;
import com.voidreclaimer.earth.PlanetMarks;
import com.voidreclaimer.earth.Sectors;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws the Dyson and Earth globes into the frame's shared buffers. The pose is at the globe's middle, one unit is one block. */
final class HoloGlobeRenderer {
    private static final float STAR_RADIUS = 0.35f;
    private static final float SATELLITE_SIZE = 0.035f;
    private static final float EARTH_ALPHA = 0.75f;
    private static final float AIR_RADIUS = 1.06f;
    private static final float AIR_ALPHA = 0.12f;
    private static final float LATTICE_ALPHA = 0.08f;
    private static final float PANEL_ALPHA = 0.5f;
    private static final float STAR_ALPHA = 0.9f;
    /** A tower's needle and a Monolith's pillar: half their width and height, in globe radii, and how far above the ground they stand. */
    private static final float NEEDLE_HALF_WIDTH = 0.02f;
    private static final float NEEDLE_HALF_HEIGHT = 0.08f;
    private static final float PILLAR_HALF_WIDTH = 0.045f;
    private static final float PILLAR_HALF_HEIGHT = 0.06f;
    private static final float MARK_LIFT = 1.08f;
    /** An opaque white texel of the panel texture (row 10 of 16, between its scanlines), so a mark is one colour; {@code HoloTexturesTest} checks it. */
    static final float FLAT_U = 0.5f;
    static final float FLAT_V = 10.5f / 16;

    private HoloGlobeRenderer() {}

    /**
     * The planet by sectors, green where restored and amber where a tower is at work, with a needle where a tower stands and a pillar where
     * a Monolith has risen (UI 6.4d), turned to {@code facing} and only on the side toward the viewer.
     */
    static void earth(PoseStack pose, MultiBufferSource buffers, HoloGlobes.Progress progress, float radius, float flicker, Quaternionf facing) {
        VertexConsumer panel = buffers.getBuffer(RenderType.entityTranslucentEmissive(HoloStyle.PANEL, false));
        Matrix4f matrix = pose.last().pose();
        PlanetMarks marks = progress.marks();
        for (SphereMesh.Cell cell : SphereMesh.of(GlobeLook.EARTH_ROWS, GlobeLook.EARTH_COLS)) {
            int sector = GlobeLook.sector(cell.row(), cell.col());
            int color = GlobeLook.earthColor(sector, progress.isRestored(sector), marks.isWorking(sector));
            cell(panel, pose, matrix, cell, radius, HoloStyle.argb(color, EARTH_ALPHA * flicker));
        }
        int air = HoloStyle.argb(GlobeLook.atmosphere(progress.era()), AIR_ALPHA * flicker);
        for (SphereMesh.Cell cell : SphereMesh.of(GlobeLook.EARTH_ROWS, GlobeLook.EARTH_COLS)) {
            cell(panel, pose, matrix, cell, radius * AIR_RADIUS, air);
        }
        // The marks are solid and write depth, so they don't depend on the order the translucent ground and air are drawn in:
        // ground in front of a mark on the far side covers it, and ground behind a near mark is kept from drawing over it.
        // In a translucent buffer of their own the ground was drawn over them (batches can be reordered, by ImmediatelyFast too).
        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(HoloStyle.PANEL));
        int mark = HoloStyle.argb(GlobeLook.markLit(flicker), 1);
        Vector3f toViewer = facing.transform(new Vector3f(0, 0, 1));
        for (int sector = 0; sector < Sectors.COUNT; sector++) {
            if (marks.hasTower(sector)) {
                mark(solid, pose, matrix, GlobeLook.mark(sector, true), radius, NEEDLE_HALF_WIDTH, NEEDLE_HALF_HEIGHT, facing, toViewer, mark);
            }
            if (marks.hasMonolith(sector)) {
                mark(solid, pose, matrix, GlobeLook.mark(sector, false), radius, PILLAR_HALF_WIDTH, PILLAR_HALF_HEIGHT, facing, toViewer, mark);
            }
        }
    }

    /** One flat mark facing the viewer, standing just off the ground at {@code at}; none on the far side, where the planet hides it. */
    private static void mark(VertexConsumer buffer, PoseStack pose, Matrix4f matrix, float[] at, float radius, float halfWidth, float halfHeight,
            Quaternionf facing, Vector3f toViewer, int color) {
        if (at[0] * toViewer.x + at[1] * toViewer.y + at[2] * toViewer.z <= 0) {
            return;
        }
        float lift = radius * MARK_LIFT;
        float x = at[0] * lift;
        float y = at[1] * lift;
        float z = at[2] * lift;
        Vector3f right = facing.transform(new Vector3f(halfWidth * radius, 0, 0));
        Vector3f up = facing.transform(new Vector3f(0, halfHeight * radius, 0));
        vertex(buffer, pose, matrix, x - right.x - up.x, y - right.y - up.y, z - right.z - up.z, FLAT_U, FLAT_V, color);
        vertex(buffer, pose, matrix, x + right.x - up.x, y + right.y - up.y, z + right.z - up.z, FLAT_U, FLAT_V, color);
        vertex(buffer, pose, matrix, x + right.x + up.x, y + right.y + up.y, z + right.z + up.z, FLAT_U, FLAT_V, color);
        vertex(buffer, pose, matrix, x - right.x + up.x, y - right.y + up.y, z - right.z + up.z, FLAT_U, FLAT_V, color);
    }

    static void dyson(PoseStack pose, MultiBufferSource buffers, HoloGlobes.Progress progress, float radius, float flicker, float time, Quaternionf facing) {
        VertexConsumer panel = buffers.getBuffer(RenderType.entityTranslucentEmissive(HoloStyle.PANEL, false));
        Matrix4f matrix = pose.last().pose();
        int star = HoloStyle.argb(GlobeLook.star(), STAR_ALPHA * flicker);
        for (SphereMesh.Cell cell : SphereMesh.of(8, 16)) {
            cell(panel, pose, matrix, cell, radius * STAR_RADIUS, star);
        }
        if (progress.tier() >= 3 || progress.shell() > 0) {
            int lattice = HoloStyle.argb(GlobeLook.shell(), LATTICE_ALPHA * flicker);
            int standing = HoloStyle.argb(GlobeLook.shell(), PANEL_ALPHA * flicker);
            for (SphereMesh.Cell cell : SphereMesh.of(GlobeLook.SHELL_ROWS, GlobeLook.SHELL_COLS)) {
                cell(panel, pose, matrix, cell, radius * 0.8f, GlobeLook.panelStands(cell.row(), cell.col(), progress.shell()) ? standing : lattice);
            }
        }
        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(HoloStyle.GLOW, false));
        int dot = HoloStyle.argb(HoloStyle.CYAN, flicker);
        Vector3f right = facing.transform(new Vector3f(SATELLITE_SIZE, 0, 0));
        Vector3f up = facing.transform(new Vector3f(0, SATELLITE_SIZE, 0));
        int shown = GlobeLook.satellitesShown(progress.satellites());
        for (int i = 0; i < shown; i++) {
            float[] at = GlobeLook.satellite(i, time);
            float x = at[0] * radius * 0.8f;
            float y = at[1] * radius * 0.8f;
            float z = at[2] * radius * 0.8f;
            vertex(glow, pose, matrix, x - right.x - up.x, y - right.y - up.y, z - right.z - up.z, 0, 1, dot);
            vertex(glow, pose, matrix, x + right.x - up.x, y + right.y - up.y, z + right.z - up.z, 1, 1, dot);
            vertex(glow, pose, matrix, x + right.x + up.x, y + right.y + up.y, z + right.z + up.z, 1, 0, dot);
            vertex(glow, pose, matrix, x - right.x + up.x, y - right.y + up.y, z - right.z + up.z, 0, 0, dot);
        }
    }

    private static void cell(VertexConsumer buffer, PoseStack pose, Matrix4f matrix, SphereMesh.Cell cell, float radius, int color) {
        float[] c = cell.corners();
        float v = cell.row() / HoloStyle.SCANLINE_PIXELS;
        float nextV = (cell.row() + 1) / HoloStyle.SCANLINE_PIXELS;
        vertex(buffer, pose, matrix, c[0] * radius, c[1] * radius, c[2] * radius, 0, v, color);
        vertex(buffer, pose, matrix, c[3] * radius, c[4] * radius, c[5] * radius, 0, nextV, color);
        vertex(buffer, pose, matrix, c[6] * radius, c[7] * radius, c[8] * radius, 1, nextV, color);
        vertex(buffer, pose, matrix, c[9] * radius, c[10] * radius, c[11] * radius, 1, v, color);
    }

    private static void vertex(VertexConsumer buffer, PoseStack pose, Matrix4f matrix, float x, float y, float z, float u, float v, int argb) {
        buffer.addVertex(matrix, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 1, 0);
    }
}
