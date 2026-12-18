package com.voidreclaimer.client.render.camera;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * A program's camera feed drawn as a picture ({@code cam-display-feed}, ship cameras PR 9), as a Video Screen draws its own
 * ({@code VideoScreenRenderer}): the camera's live picture; with none (over the cap, too far, not drawn yet) its SENSOR picture, tagged
 * "SENSOR" in the top-left corner; with neither (the camera not loaded on this game) a dark panel saying "CAMERA n". On the HUD
 * ({@link #drawGui}) and as a flat panel in the world ({@link #drawWorld}).
 */
public final class FeedPanel {
    /** The SENSOR tag's and the text's colours, a screen's. */
    private static final int TAG_COLOUR = 0xFFFFD070, TAG_BACKGROUND = 0xA0000000, TEXT_COLOUR = 0xFF7FD8E8;
    /** A panel with no picture, and a panel's back: dark, as a screen's face. */
    private static final int DARK = 0xE0101418;
    /** In the world: the text's height as a share of the panel's height, its most width as a share of the width, the tag's height. */
    private static final float TEXT_HIGH = 0.12f, TEXT_WIDE = 0.8f, TAG_HIGH = 0.08f, TAG_MARGIN = 0.04f;
    /** In the world: how far in front of the picture its text floats, a share of the panel's height. */
    private static final float LIFT = 0.002f;
    /** The least lift off the ground, in blocks, as a Video Screen's picture: less speckles at a distance in a 24-bit depth buffer. */
    private static final float LEAST_LIFT = 0.005f;

    private FeedPanel() {}

    /** The live picture, or the SENSOR one, for the feed of key {@code key}: {@code [picture, null]}, {@code [null, sensor]} or both null. */
    private static ResourceLocation[] pictures(long key) {
        ResourceLocation live = CameraFeeds.picture(key);
        return new ResourceLocation[] {live, live == null ? CameraFeeds.sensorPicture(key) : null};
    }

    /**
     * The feed of key {@code key} (from {@link CameraFeeds#watched}) on the HUD, filling {@code left, top} to {@code right, bottom}
     * (exclusive), showing camera {@code camera}.
     */
    public static void drawGui(GuiGraphics graphics, long key, int camera, int left, int top, int right, int bottom) {
        Font font = Minecraft.getInstance().font;
        ResourceLocation[] pictures = pictures(key);
        int wide = right - left, high = bottom - top;
        // A live picture is see-through where the camera saw only sky: on a dark ground, as in the world, it keeps its edge.
        graphics.fill(left, top, right, bottom, DARK);
        if (pictures[0] != null) {
            // A framebuffer's rows run bottom up: v from 1 at the top to 0 at the bottom.
            graphics.blit(pictures[0], left, top, wide, high, 0f, 1f, 1, -1, 1, 1);
        } else if (pictures[1] != null) {
            graphics.blit(pictures[1], left, top, wide, high, 0f, 0f, 1, 1, 1, 1);
            Component tag = Component.translatable("screen.void_reclaimer.video_screen.sensor");
            graphics.fill(left + 2, top + 2, left + 5 + font.width(tag), top + 3 + font.lineHeight, TAG_BACKGROUND);
            graphics.drawString(font, tag, left + 4, top + 3, TAG_COLOUR, false);
        } else {
            Component text = Component.translatable("screen.void_reclaimer.video_screen.camera", camera);
            graphics.drawString(font, text, left + (wide - font.width(text)) / 2, top + (high - font.lineHeight) / 2 + 1, TEXT_COLOUR, false);
        }
    }

    /**
     * The feed of key {@code key} as a flat panel in the world, {@code wide} by {@code high} blocks, centred on {@code face}'s origin:
     * {@code face} turns its x to a viewer's right, its y up and its z out toward the viewer, as a Video Screen's face frame. The picture
     * in the shape's {@code colour} and {@code alpha} on the front, dark on the back; {@code through} draws it over blocks.
     */
    public static void drawWorld(Matrix4f face, long key, int camera, float wide, float high, int colour, float alpha, boolean through,
            MultiBufferSource out) {
        float left = -wide / 2, right = wide / 2, bottom = -high / 2, top = high / 2;
        int argb = Math.round(alpha * 255) << 24 | colour & 0xFFFFFF;
        int dark = Math.round(alpha * (DARK >>> 24)) << 24 | DARK & 0xFFFFFF;
        // The back: the front's corners the other way round, so each side is drawn only from its own side.
        VertexConsumer back = out.getBuffer(through ? RenderType.textBackgroundSeeThrough() : RenderType.textBackground());
        back.addVertex(face, left, top, 0).setColor(dark).setLight(LightTexture.FULL_BRIGHT);
        back.addVertex(face, right, top, 0).setColor(dark).setLight(LightTexture.FULL_BRIGHT);
        back.addVertex(face, right, bottom, 0).setColor(dark).setLight(LightTexture.FULL_BRIGHT);
        back.addVertex(face, left, bottom, 0).setColor(dark).setLight(LightTexture.FULL_BRIGHT);
        ResourceLocation[] pictures = pictures(key);
        ResourceLocation picture = pictures[0] != null ? pictures[0] : pictures[1];
        Font font = Minecraft.getInstance().font;
        Font.DisplayMode mode = through ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL;
        // The front's ground, under "CAMERA n" and under a picture, whose sky is see-through (a camera's picture keeps no alpha where it
        // saw nothing, and the text render type drops what is nearly see-through): the panel keeps its edge against a black sky.
        int ground = dark;
        VertexConsumer plain = out.getBuffer(through ? RenderType.textBackgroundSeeThrough() : RenderType.textBackground());
        plain.addVertex(face, left, bottom, 0).setColor(ground).setLight(LightTexture.FULL_BRIGHT);
        plain.addVertex(face, right, bottom, 0).setColor(ground).setLight(LightTexture.FULL_BRIGHT);
        plain.addVertex(face, right, top, 0).setColor(ground).setLight(LightTexture.FULL_BRIGHT);
        plain.addVertex(face, left, top, 0).setColor(ground).setLight(LightTexture.FULL_BRIGHT);
        if (picture != null) {
            boolean bottomUp = pictures[0] != null;
            float vBottom = bottomUp ? 0f : 1f, vTop = bottomUp ? 1f : 0f;
            float lift = lift(high) / 2;
            VertexConsumer quad = out.getBuffer(through ? RenderType.textSeeThrough(picture) : RenderType.text(picture));
            quad.addVertex(face, left, bottom, lift).setColor(argb).setUv(0f, vBottom).setLight(LightTexture.FULL_BRIGHT);
            quad.addVertex(face, right, bottom, lift).setColor(argb).setUv(1f, vBottom).setLight(LightTexture.FULL_BRIGHT);
            quad.addVertex(face, right, top, lift).setColor(argb).setUv(1f, vTop).setLight(LightTexture.FULL_BRIGHT);
            quad.addVertex(face, left, top, lift).setColor(argb).setUv(0f, vTop).setLight(LightTexture.FULL_BRIGHT);
            if (!bottomUp) {
                Component tag = Component.translatable("screen.void_reclaimer.video_screen.sensor");
                float scale = Math.min(TAG_HIGH * high / font.lineHeight, TEXT_WIDE * wide / Math.max(1, font.width(tag)));
                float margin = TAG_MARGIN * Math.min(wide, high);
                Matrix4f at = new Matrix4f(face).translate(left + margin, top - margin, lift(high)).scale(scale, -scale, scale);
                font.drawInBatch(tag, 0f, 0f, TAG_COLOUR, false, at, out, mode, TAG_BACKGROUND, LightTexture.FULL_BRIGHT);
            }
            return;
        }
        Component text = Component.translatable("screen.void_reclaimer.video_screen.camera", camera);
        float scale = Math.min(TEXT_HIGH * Math.min(wide, high) / font.lineHeight, TEXT_WIDE * wide / Math.max(1, font.width(text)));
        Matrix4f at = new Matrix4f(face).translate(0, 0, lift(high)).scale(scale, -scale, scale);
        font.drawInBatch(text, -font.width(text) / 2f, -font.lineHeight / 2f, TEXT_COLOUR, false, at, out, mode, 0, LightTexture.FULL_BRIGHT);
    }

    /** How far text stands off a panel {@code high} blocks high; its picture stands half as far. */
    private static float lift(float high) {
        return Math.max(LIFT * high, LEAST_LIFT);
    }
}
