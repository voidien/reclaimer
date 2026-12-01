package com.voidreclaimer.client.render.body;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

/**
 * A plain box drawn at a module's mount when the art has no model for the module yet ({@code geo/module/NAME.geo.json}), so a
 * fitted part still shows on the body until its art comes. The box takes the average colour of the item's icon, read once per
 * item and thrown away when resources reload. A module that gets a model later draws that model instead, with no code change.
 */
public final class ModuleStandIn implements ResourceManagerReloadListener {
    public static final ModuleStandIn INSTANCE = new ModuleStandIn();

    /** A plain white texture from the game itself, tinted by the vertex colour. */
    public static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    /** The colour when the icon can't be read or is fully see-through: a neutral grey. */
    public static final int FALLBACK = 0xFF8C8C8C;
    /** Half the box's width and depth, in model pixels: about the size of the drawn modules (3 to 4 pixels across). */
    static final float HALF = 1.5f;
    /** The box's height above its mount, in model pixels; it stands on the mount as the drawn modules do. */
    static final float HEIGHT = 3f;

    private final Map<ResourceLocation, Integer> colours = new HashMap<>();

    private ModuleStandIn() {}

    /** Whether a part in {@code folder} draws the stand-in: only a module (tools are modules too) whose model is missing. */
    public static boolean wanted(String folder, boolean hasModel) {
        return !hasModel && folder.equals("module");
    }

    /**
     * The average colour of an icon's pixels, as opaque ARGB. The pixels are ABGR, as {@link NativeImage#getPixelRGBA} gives
     * them; each one counts by its alpha, so a see-through pixel adds nothing. {@link #FALLBACK} when no pixel shows.
     */
    public static int averageColour(int[] abgr) {
        long red = 0;
        long green = 0;
        long blue = 0;
        long weight = 0;
        for (int pixel : abgr) {
            int alpha = pixel >>> 24;
            if (alpha == 0) {
                continue;
            }
            red += (long) (pixel & 0xFF) * alpha;
            green += (long) (pixel >> 8 & 0xFF) * alpha;
            blue += (long) (pixel >> 16 & 0xFF) * alpha;
            weight += alpha;
        }
        if (weight == 0) {
            return FALLBACK;
        }
        return 0xFF000000 | (int) Math.round((double) red / weight) << 16 | (int) Math.round((double) green / weight) << 8
                | (int) Math.round((double) blue / weight);
    }

    /** Two ARGB colours multiplied channel by channel, alpha too. */
    public static int multiply(int a, int b) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int channel = (a >>> shift & 0xFF) * (b >>> shift & 0xFF) / 255;
            out |= channel << shift;
        }
        return out;
    }

    /** The stand-in colour of the module item {@code item}: its icon {@code textures/item/PATH.png}, averaged once. */
    public int colour(ResourceLocation item) {
        Integer cached = colours.get(item);
        if (cached != null) {
            return cached;
        }
        int colour = read(Minecraft.getInstance().getResourceManager(), item.withPath(path -> "textures/item/" + path + ".png"));
        colours.put(item, colour);
        return colour;
    }

    private static int read(ResourceManager resources, ResourceLocation file) {
        try (InputStream in = resources.getResourceOrThrow(file).open(); NativeImage image = NativeImage.read(in)) {
            int[] pixels = new int[image.getWidth() * image.getHeight()];
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    pixels[y * image.getWidth() + x] = image.getPixelRGBA(x, y);
                }
            }
            return averageColour(pixels);
        } catch (IOException e) {
            VoidReclaimer.LOGGER.debug("No icon to colour the stand-in for {}: {}", file, e.toString());
            return FALLBACK;
        }
    }

    /** Draws the box on the mount at the pose's origin, in {@code colour} (ARGB), into a buffer textured with {@link #TEXTURE}. */
    public static void draw(PoseStack poseStack, VertexConsumer buffer, int colour, int light, int overlay) {
        PoseStack.Pose pose = poseStack.last();
        float h = HALF / 16f;
        float top = HEIGHT / 16f;
        // Each face: its outward normal, then its four corners counter-clockwise seen from outside.
        face(pose, buffer, colour, light, overlay, 0, 1, 0, -h, top, -h, -h, top, h, h, top, h, h, top, -h);
        face(pose, buffer, colour, light, overlay, 0, -1, 0, -h, 0, -h, h, 0, -h, h, 0, h, -h, 0, h);
        face(pose, buffer, colour, light, overlay, 0, 0, -1, -h, 0, -h, -h, top, -h, h, top, -h, h, 0, -h);
        face(pose, buffer, colour, light, overlay, 0, 0, 1, -h, 0, h, h, 0, h, h, top, h, -h, top, h);
        face(pose, buffer, colour, light, overlay, -1, 0, 0, -h, 0, -h, -h, 0, h, -h, top, h, -h, top, -h);
        face(pose, buffer, colour, light, overlay, 1, 0, 0, h, 0, -h, h, top, -h, h, top, h, h, 0, h);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer buffer, int colour, int light, int overlay, float nx, float ny, float nz,
                             float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3) {
        vertex(pose, buffer, colour, light, overlay, nx, ny, nz, x0, y0, z0, 0f, 0f);
        vertex(pose, buffer, colour, light, overlay, nx, ny, nz, x1, y1, z1, 0f, 1f);
        vertex(pose, buffer, colour, light, overlay, nx, ny, nz, x2, y2, z2, 1f, 1f);
        vertex(pose, buffer, colour, light, overlay, nx, ny, nz, x3, y3, z3, 1f, 0f);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int colour, int light, int overlay, float nx, float ny, float nz,
                               float x, float y, float z, float u, float v) {
        buffer.addVertex(pose, x, y, z).setColor(colour).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }

    @Override
    public void onResourceManagerReload(ResourceManager resources) {
        colours.clear();
    }
}
