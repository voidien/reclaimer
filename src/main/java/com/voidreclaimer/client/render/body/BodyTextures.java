package com.voidreclaimer.client.render.body;

import com.mojang.blaze3d.platform.NativeImage;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.Casing;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.FastColor;

/**
 * Body and section textures with a casing material painted into their casing swatch (the top-left 16x16 of each art texture,
 * which the casing bones sample), and whole models' textures with their paint layer in the player's colour over them. Built on first
 * use, one dynamic texture per art texture and casing or colour, and thrown away when resources reload. A painted body is so drawn in one
 * pass like any other, wherever it is drawn.
 */
public final class BodyTextures implements ResourceManagerReloadListener {
    public static final BodyTextures INSTANCE = new BodyTextures();

    /** Painted skins kept at once: far more colours than are ever in sight, and a bound on what bodies in odd colours can take up. */
    private static final int PAINTED = 64;

    private final Map<String, ResourceLocation> cache = new HashMap<>();
    private final PaintSlots<Coloured> slots = new PaintSlots<>(PAINTED);
    /** Paint layers that could not be read, so a body does not try again every frame. */
    private final Set<ResourceLocation> unreadable = new HashSet<>();

    private record Coloured(ResourceLocation texture, ResourceLocation paint, int colour) {}

    private BodyTextures() {}

    /** Art texture of a body rig or a part: {@code textures/entity/body/NAME.png}. */
    public static ResourceLocation art(ResourceLocation name) {
        return name.withPath(path -> "textures/entity/body/" + path + ".png");
    }

    /** The accent mask of a part: white where the player's accent colour is applied. */
    public static ResourceLocation accent(String name) {
        return VoidReclaimer.id("textures/entity/body/" + name + "_accent.png");
    }

    /**
     * The art texture {@code name} with the casing's material in its swatch. Falls back to the plain art texture when the
     * casing has no texture or a file can't be read.
     */
    public ResourceLocation painted(ResourceLocation name, RegistryAccess access, ResourceKey<Casing> casingKey) {
        ResourceLocation art = art(name);
        Optional<ResourceLocation> swatch = access.registry(VoidReclaimerRegistries.CASING)
                .flatMap(registry -> registry.getOptional(casingKey)).flatMap(Casing::texture);
        if (swatch.isEmpty()) {
            return art;
        }
        String key = name + "|" + swatch.get();
        ResourceLocation cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        ResourceLocation built = build(art, swatch.get(), key);
        cache.put(key, built);
        return built;
    }

    /**
     * A whole model's texture with its paint layer in {@code tint} ({@link com.voidreclaimer.body.Cosmetics#tint}) over it; its plain
     * texture with no colour or no layer, or when a file can't be read.
     */
    public ResourceLocation coloured(BodyRigSpec spec, int tint) {
        if (spec.paint().isEmpty() || tint == com.voidreclaimer.body.Cosmetics.NO_TINT) {
            return spec.texture();
        }
        Coloured key = new Coloured(spec.texture(), spec.paint().get(), tint);
        int slot = slots.find(key);
        if (slot >= 0) {
            return slotId(slot);
        }
        if (unreadable.contains(key.paint())) {
            return spec.texture();
        }
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        try (NativeImage base = read(resources, key.texture()); NativeImage paint = read(resources, key.paint())) {
            // An image's pixels are ABGR.
            int[] out = BodyLook.paintOver(pixels(base), base.getWidth(), pixels(paint), paint.getWidth(), FastColor.ABGR32.fromArgb32(tint));
            ResourceLocation id = slotId(slots.take(key));
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image(out, base.getWidth(), base.getHeight())));
            return id;
        } catch (IOException e) {
            VoidReclaimer.LOGGER.warn("Could not lay the paint layer {} over {}: {}", key.paint(), key.texture(), e.toString());
            unreadable.add(key.paint());
            return spec.texture();
        }
    }

    private static ResourceLocation slotId(int slot) {
        return VoidReclaimer.id("dynamic/body_paint/" + slot);
    }

    private static NativeImage image(int[] pixels, int width, int height) {
        NativeImage image = new NativeImage(width, height, false);
        for (int i = 0; i < pixels.length; i++) {
            image.setPixelRGBA(i % width, i / width, pixels[i]);
        }
        return image;
    }

    private ResourceLocation build(ResourceLocation art, ResourceLocation swatchTexture, String key) {
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        ResourceLocation swatchFile = swatchTexture.withPath(path -> "textures/" + path + ".png");
        try (NativeImage base = read(resources, art); NativeImage swatch = read(resources, swatchFile)) {
            int[] out = BodyLook.paintCasing(pixels(base), base.getWidth(), pixels(swatch), swatch.getWidth());
            ResourceLocation id = VoidReclaimer.id("dynamic/body/" + Integer.toHexString(key.hashCode()) + "_" + art.getPath().hashCode());
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image(out, base.getWidth(), base.getHeight())));
            return id;
        } catch (IOException e) {
            VoidReclaimer.LOGGER.warn("Could not paint casing {} into {}: {}", swatchTexture, art, e.toString());
            return art;
        }
    }

    private static NativeImage read(ResourceManager resources, ResourceLocation file) throws IOException {
        try (InputStream in = resources.getResourceOrThrow(file).open()) {
            return NativeImage.read(in);
        }
    }

    private static int[] pixels(NativeImage image) {
        int[] out = new int[image.getWidth() * image.getHeight()];
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                out[y * image.getWidth() + x] = image.getPixelRGBA(x, y);
            }
        }
        return out;
    }

    @Override
    public void onResourceManagerReload(ResourceManager resources) {
        var textures = Minecraft.getInstance().getTextureManager();
        cache.values().forEach(textures::release);
        cache.clear();
        for (int slot = 0; slot < slots.count(); slot++) {
            textures.release(slotId(slot));
        }
        slots.clear();
        unreadable.clear();
    }
}
