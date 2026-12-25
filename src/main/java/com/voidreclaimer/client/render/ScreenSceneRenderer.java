package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.shipcam.ScreenObjects;
import com.voidreclaimer.shipcam.ScreenScene;
import com.voidreclaimer.shipcam.ScreenSpace;
import com.voidreclaimer.shipcam.VideoScreenBlock;
import com.voidreclaimer.shipcam.VideoScreenBlockEntity;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/**
 * What programs drew on a joined Video Screen ({@code cam-screen-display}), over its picture, in the same block entity render as the picture
 * (no pass of its own): every shape of every shown layer as flat quads in one batch, in the order the computers drew, their layers were
 * made and their objects first put, a later one over an earlier one; then every text over all the shapes. Places are the screen's pixels
 * from its top-left corner ({@link ScreenSpace}); what falls off the face is cut away, and a text that does not start on it or stand wholly
 * inside it is left out.
 */
final class ScreenSceneRenderer {
    /** How far in front of the face the scene floats: in front of the picture, level with the SENSOR tag. */
    private static final float LIFT = 0.01f;
    /** An object at most this faint is not drawn: the font draws a text this faint as solid. */
    private static final int FAINTEST = 4;

    private ScreenSceneRenderer() {}

    /** Draws {@code screen}'s scene over its joined face, from its bottom-left screen. */
    static void draw(VideoScreenBlockEntity screen, PoseStack pose, MultiBufferSource buffers) {
        Map<Integer, Map<String, ScreenScene.Layer>> scene = screen.sceneLayers();
        if (scene.isEmpty()) {
            return;
        }
        int wide = screen.wide(), high = screen.high();
        float width = ScreenSpace.width(wide), height = ScreenSpace.height(high);
        pose.pushPose();
        // Into the face's own frame (VideoScreenRenderer.frame), then to its top-left corner, in pixels with y down as a GUI counts.
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(VideoScreenRenderer.frame(screen.getBlockState()));
        pose.translate(-0.5, -0.5 + high, VideoScreenBlock.depth(screen.getBlockState()) + LIFT);
        float pixel = 1f / ScreenSpace.PIXELS;
        pose.scale(pixel, -pixel, pixel);
        Matrix4f at = pose.last().pose();
        VertexConsumer quads = buffers.getBuffer(RenderType.gui());
        Font font = Minecraft.getInstance().font;
        for (Map<String, ScreenScene.Layer> layers : scene.values()) {
            for (ScreenScene.Layer layer : layers.values()) {
                if (layer.options().shown()) {
                    for (ScreenObjects.Shape shape : layer.objects().values()) {
                        shapes(quads, at, font, shape, layer.options(), wide, high, width, height);
                    }
                }
            }
        }
        for (Map<String, ScreenScene.Layer> layers : scene.values()) {
            for (ScreenScene.Layer layer : layers.values()) {
                if (layer.options().shown()) {
                    for (ScreenObjects.Shape shape : layer.objects().values()) {
                        texts(pose, buffers, font, shape, layer.options(), wide, high, width, height);
                    }
                }
            }
        }
        pose.popPose();
    }

    private static int argb(int colour, float alpha) {
        return Math.round(alpha * 255) << 24 | colour & 0xFFFFFF;
    }

    /** The quads of one object: a rectangle, a line, a gauge's ground and bar, a text's background. */
    private static void shapes(VertexConsumer quads, Matrix4f at, Font font, ScreenObjects.Shape shape, ScreenObjects.Options layer, int wide,
            int high, float width, float height) {
        if (Math.round(shape.alpha() * 255) < FAINTEST) {
            return;
        }
        int colour = argb(shape.colour(), shape.alpha());
        boolean share = layer.share();
        float ox = ScreenSpace.x(share, layer.x(), wide), oy = ScreenSpace.y(share, layer.y(), high);
        switch (shape.form()) {
            case ScreenObjects.Rect rect -> {
                ScreenSpace.Box box = new ScreenSpace.Box(ox + ScreenSpace.x(share, rect.x(), wide), oy + ScreenSpace.y(share, rect.y(), high),
                        ScreenSpace.x(share, rect.w(), wide), ScreenSpace.y(share, rect.h(), high));
                for (ScreenSpace.Box part : rect.fill() ? new ScreenSpace.Box[] {box} : ScreenSpace.edges(box, 1)) {
                    box(quads, at, ScreenSpace.clip(part, width, height), colour);
                }
            }
            case ScreenObjects.Line line -> {
                ScreenSpace.Segment cut = ScreenSpace.clipLine(new ScreenSpace.Segment(ox + ScreenSpace.x(share, line.x(), wide),
                        oy + ScreenSpace.y(share, line.y(), high), ox + ScreenSpace.x(share, line.x2(), wide), oy + ScreenSpace.y(share, line.y2(), high)),
                        width, height);
                if (cut != null) {
                    line(quads, at, cut, line.width() > 0 ? ScreenSpace.y(share, line.width(), high) : ScreenSpace.THIN, width, height, colour);
                }
            }
            case ScreenObjects.Gauge gauge -> {
                float x = ox + ScreenSpace.x(share, gauge.x(), wide), y = oy + ScreenSpace.y(share, gauge.y(), high);
                float w = ScreenSpace.x(share, gauge.w(), wide), h = gauge.h() > 0 ? ScreenSpace.y(share, gauge.h(), high) : ScreenSpace.LINE;
                box(quads, at, ScreenSpace.clip(new ScreenSpace.Box(x, y, w, h), width, height), argb(gauge.background(), shape.alpha()));
                if (gauge.value() > 0) {
                    box(quads, at, ScreenSpace.clip(new ScreenSpace.Box(x, y, w * gauge.value(), h), width, height), colour);
                }
            }
            case ScreenObjects.Text text -> {
                if (text.background() != ScreenObjects.NONE) {
                    float x = ox + ScreenSpace.x(share, text.x(), wide), y = oy + ScreenSpace.y(share, text.y(), high);
                    float size = text.size() > 0 ? ScreenSpace.y(share, text.size(), high) : ScreenSpace.LINE;
                    if (ScreenSpace.textFits(x, y, size, width, height)) {
                        float scale = size / ScreenSpace.LINE;
                        String shown = font.plainSubstrByWidth(text.text(), (int) ((width - x) / scale));
                        box(quads, at, ScreenSpace.clip(new ScreenSpace.Box(x, y, font.width(shown) * scale, size), width, height),
                                argb(text.background(), shape.alpha()));
                    }
                }
            }
        }
    }

    /** The text of one object: a text, a gauge's label. */
    private static void texts(PoseStack pose, MultiBufferSource buffers, Font font, ScreenObjects.Shape shape, ScreenObjects.Options layer,
            int wide, int high, float width, float height) {
        if (Math.round(shape.alpha() * 255) < FAINTEST) {
            return;
        }
        boolean share = layer.share();
        float ox = ScreenSpace.x(share, layer.x(), wide), oy = ScreenSpace.y(share, layer.y(), high);
        if (shape.form() instanceof ScreenObjects.Text text) {
            float x = ox + ScreenSpace.x(share, text.x(), wide), y = oy + ScreenSpace.y(share, text.y(), high);
            float size = text.size() > 0 ? ScreenSpace.y(share, text.size(), high) : ScreenSpace.LINE;
            text(pose, buffers, font, text.text(), x, y, size, argb(shape.colour(), shape.alpha()), width, height);
        } else if (shape.form() instanceof ScreenObjects.Gauge gauge && !gauge.label().isEmpty()) {
            float x = ox + ScreenSpace.x(share, gauge.x(), wide), y = oy + ScreenSpace.y(share, gauge.y(), high);
            float h = gauge.h() > 0 ? ScreenSpace.y(share, gauge.h(), high) : ScreenSpace.LINE;
            float size = Math.min(h, ScreenSpace.LINE);
            text(pose, buffers, font, gauge.label(), x + 1, y + (h - size) / 2, size, argb(gauge.textColour(), shape.alpha()), width, height);
        }
    }

    /** {@code text} from {@code x, y}, {@code size} high, cut at the face's right edge; none unless it starts on the face and fits its height. */
    private static void text(PoseStack pose, MultiBufferSource buffers, Font font, String text, float x, float y, float size, int colour,
            float width, float height) {
        if (!ScreenSpace.textFits(x, y, size, width, height)) {
            return;
        }
        float scale = size / ScreenSpace.LINE;
        String shown = font.plainSubstrByWidth(text, (int) ((width - x) / scale));
        if (shown.isEmpty()) {
            return;
        }
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(scale, scale, 1);
        // Polygon offset: in front of the shapes drawn on the same plane, whatever their order.
        font.drawInBatch(shown, 0, 1, colour, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** A box as one quad, in the font's own corner order so it faces the viewer as text does; none for null. */
    private static void box(VertexConsumer quads, Matrix4f at, ScreenSpace.Box box, int colour) {
        if (box == null) {
            return;
        }
        float x0 = box.x(), y0 = box.y(), x1 = box.x() + box.w(), y1 = box.y() + box.h();
        quads.addVertex(at, x0, y0, 0).setColor(colour);
        quads.addVertex(at, x0, y1, 0).setColor(colour);
        quads.addVertex(at, x1, y1, 0).setColor(colour);
        quads.addVertex(at, x1, y0, 0).setColor(colour);
    }

    /** A line as a quad {@code thick} wide along it, drawn both ways round, so it faces the viewer whichever way it runs. */
    private static void line(VertexConsumer quads, Matrix4f at, ScreenSpace.Segment line, float thick, float width, float height, int colour) {
        float[] c = ScreenSpace.lineCorners(line, thick, width, height);
        float ax = c[0], ay = c[1], bx = c[2], by = c[3], cx = c[4], cy = c[5], ex = c[6], ey = c[7];
        quads.addVertex(at, ax, ay, 0).setColor(colour);
        quads.addVertex(at, bx, by, 0).setColor(colour);
        quads.addVertex(at, cx, cy, 0).setColor(colour);
        quads.addVertex(at, ex, ey, 0).setColor(colour);
        quads.addVertex(at, ex, ey, 0).setColor(colour);
        quads.addVertex(at, cx, cy, 0).setColor(colour);
        quads.addVertex(at, bx, by, 0).setColor(colour);
        quads.addVertex(at, ax, ay, 0).setColor(colour);
    }
}
