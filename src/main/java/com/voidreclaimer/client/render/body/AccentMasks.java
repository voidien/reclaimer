package com.voidreclaimer.client.render.body;

import com.mojang.blaze3d.platform.NativeImage;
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
 * Which accent masks light nothing. A part's accent pass is drawn additively ({@code RenderType.eyes}: the texel times the
 * accent colour, the colour modulator and the fog's fade, added to what is there), so a mask black in every pixel adds
 * nothing and its pass can be left out: 19 of the 54 masks were, among them the Mk1 thruster, storage and core, and each
 * pass wrote every vertex of its part a second time. The mask is read once, from the resources as loaded, so a resource
 * pack or new art that lights one is drawn again; the answers are thrown away when resources reload.
 */
public final class AccentMasks implements ResourceManagerReloadListener {
    public static final AccentMasks INSTANCE = new AccentMasks();

    private final Map<ResourceLocation, Boolean> dark = new HashMap<>();

    private AccentMasks() {}

    /**
     * Whether no pixel of a mask adds light: each is black in red, green and blue, whatever its alpha (the additive blend
     * adds a see-through pixel's colour too). The pixels are ABGR, as {@link NativeImage#getPixelRGBA} gives them.
     */
    public static boolean dark(int[] abgr) {
        for (int pixel : abgr) {
            if ((pixel & 0x00FFFFFF) != 0) {
                return false;
            }
        }
        return true;
    }

    /** Whether the accent pass of a part with the mask {@code mask} can be left out. A mask that can't be read is drawn. */
    public boolean dark(ResourceLocation mask) {
        Boolean cached = dark.get(mask);
        if (cached != null) {
            return cached;
        }
        boolean answer = read(Minecraft.getInstance().getResourceManager(), mask);
        dark.put(mask, answer);
        return answer;
    }

    private static boolean read(ResourceManager resources, ResourceLocation file) {
        try (InputStream in = resources.getResourceOrThrow(file).open(); NativeImage image = NativeImage.read(in)) {
            int[] pixels = new int[image.getWidth() * image.getHeight()];
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    pixels[y * image.getWidth() + x] = image.getPixelRGBA(x, y);
                }
            }
            return dark(pixels);
        } catch (IOException e) {
            VoidReclaimer.LOGGER.debug("Accent mask {} can't be read, its pass is drawn: {}", file, e.toString());
            return false;
        }
    }

    @Override
    public void onResourceManagerReload(ResourceManager resources) {
        dark.clear();
    }
}
