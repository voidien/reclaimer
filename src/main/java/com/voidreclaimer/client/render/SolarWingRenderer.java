package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.machine.SolarWingBlock;
import com.voidreclaimer.machine.SolarWingBlockEntity;
import com.voidreclaimer.machine.SolarWingRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;

/**
 * Draws a Folded Solar Wing's sheets, hinged edge to edge in a zig-zag, from a stack in its root's block to all the way out; a brass bar at the end and
 * a rod under them that slides out with it. The root itself is an ordinary block model.
 */
public class SolarWingRenderer implements BlockEntityRenderer<SolarWingBlockEntity> {
    private static final int VIEW_DISTANCE = 192;
    private static final float INSET = 1 / 16f;

    public SolarWingRenderer(BlockEntityRendererProvider.Context context) {}

    private static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(VoidReclaimer.id("block/" + name));
    }

    @Override
    public void render(SolarWingBlockEntity wing, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        long started = FrameCost.start();
        if (wing.getLevel() != null) {
            draw(wing, partialTick, pose, buffers, light);
        }
        FrameCost.end(FrameCost.SOLAR_WING, started);
    }

    private static void draw(SolarWingBlockEntity wing, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        double open = wing.opennessAt(wing.getLevel().getGameTime(), partialTick);
        Direction way = wing.getBlockState().getValue(SolarWingBlock.FACING);
        int lit = LevelRenderer.getLightColor(wing.getLevel(), wing.getBlockPos().relative(way));
        pose.pushPose();
        // From here on it runs toward +z, its middle at x 0 and y 0.
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-way.toYRot()));
        pose.translate(0, 0, -0.5);
        VertexConsumer out = buffers.getBuffer(RenderType.cutout());
        TextureAtlasSprite cells = sprite("solar_wing_cells");
        TextureAtlasSprite back = sprite("solar_wing_back");
        TextureAtlasSprite brass = sprite("solar_wing_root");
        double lean = SolarWingRules.lean(open);
        float along = (float) (SolarWingRules.SHEET * Math.cos(lean));
        float rise = (float) (SolarWingRules.SHEET * Math.sin(lean) / 2);
        PoseStack.Pose at = pose.last();
        float z = (float) SolarWingRules.HINGE;
        for (int sheet = 0; sheet < SolarWingRules.SHEETS; sheet++) {
            boolean up = sheet % 2 == 0;
            float from = up ? -rise : rise;
            float to = -from;
            float v0 = up ? 0f : 0.5f;
            // The normal of the top side leans against the way the sheet climbs.
            float ny = along / (float) SolarWingRules.SHEET;
            float nz = -(to - from) / (float) SolarWingRules.SHEET;
            float side = 0.5f - INSET;
            quad(out, at, cells, lit, new float[] {-side, from, z, -side, to, z + along, side, to, z + along, side, from, z}, INSET, v0, 1 - INSET, v0 + 0.5f, 0, ny, nz);
            quad(out, at, back, lit, new float[] {side, from - 0.004f, z, side, to - 0.004f, z + along, -side, to - 0.004f, z + along, -side, from - 0.004f, z}, INSET, v0, 1 - INSET, v0 + 0.5f, 0, -ny, -nz);
            z += along;
        }
        // The rod slides out from under the stack; the bar holds the last sheet.
        float rod = 1.5f / 16;
        float low = -0.31f;
        box(out, at, back, lit, -rod / 2, low, 0.25f, rod / 2, low + rod, z);
        box(out, at, brass, lit, -0.5f, -0.06f, z - 0.01f, 0.5f, 0.06f, z + 1 / 16f);
        box(out, at, brass, lit, -rod, low - 0.01f, z - 0.01f, rod, 0f, z + 1 / 20f);
        pose.popPose();
    }

    /** Four corners against the clock as seen from the side it faces. */
    private static void quad(VertexConsumer out, PoseStack.Pose pose, TextureAtlasSprite sprite, int light, float[] at, float u0, float v0, float u1, float v1, float nx, float ny, float nz) {
        float[] us = {u0, u0, u1, u1};
        float[] vs = {v0, v1, v1, v0};
        // The same shade a block's sides get, as nothing else shades this buffer.
        float shade = nx * nx * 0.6f + ny * ny * (ny > 0 ? 1f : 0.5f) + nz * nz * 0.8f;
        for (int i = 0; i < 4; i++) {
            out.addVertex(pose, at[i * 3], at[i * 3 + 1], at[i * 3 + 2]).setColor(shade, shade, shade, 1f).setUv(sprite.getU(us[i]), sprite.getV(vs[i])).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light).setNormal(pose, nx, ny, nz);
        }
    }

    private static void box(VertexConsumer out, PoseStack.Pose pose, TextureAtlasSprite sprite, int light, float x0, float y0, float z0, float x1, float y1, float z1) {
        float u = Math.min(1, x1 - x0);
        float v = Math.min(1, y1 - y0);
        float w = Math.min(1, z1 - z0);
        quad(out, pose, sprite, light, new float[] {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0}, 0, 0, u, w, 0, 1, 0);
        quad(out, pose, sprite, light, new float[] {x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1}, 0, 0, u, w, 0, -1, 0);
        quad(out, pose, sprite, light, new float[] {x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1}, 0, 0, u, v, 0, 0, 1);
        quad(out, pose, sprite, light, new float[] {x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0}, 0, 0, u, v, 0, 0, -1);
        quad(out, pose, sprite, light, new float[] {x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0}, 0, 0, w, v, 1, 0, 0);
        quad(out, pose, sprite, light, new float[] {x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1}, 0, 0, w, v, -1, 0, 0);
    }

    @Override
    public AABB getRenderBoundingBox(SolarWingBlockEntity wing) {
        return wing.renderBox();
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public boolean shouldRenderOffScreen(SolarWingBlockEntity wing) {
        return true;
    }
}
