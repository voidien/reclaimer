package com.voidreclaimer.client.render.holo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** A hologram model's texture is looked up in the packs once, not every frame, and looked up again after a resource reload. */
class HoloModelTexturesTest {
    private static final ResourceLocation GLOW = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "textures/holo/glow.png");
    private static final ResourceLocation PROBE = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "entity/mining_probe");
    private static final ResourceLocation BARE = ResourceLocation.fromNamespaceAndPath("other", "entity/bare");

    private final List<ResourceLocation> asked = new ArrayList<>();

    private Predicate<ResourceLocation> packsHolding(Set<ResourceLocation> files) {
        return file -> {
            asked.add(file);
            return files.contains(file);
        };
    }

    @Test
    void aModelWithItsOwnTextureIsDrawnWithIt() {
        HoloModelTextures textures = new HoloModelTextures();
        ResourceLocation own = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "textures/entity/mining_probe.png");
        assertEquals(own, textures.texture(PROBE, GLOW, packsHolding(Set.of(own))));
        assertEquals(GLOW, textures.texture(BARE, GLOW, packsHolding(Set.of(own))), "no texture of its own: the glow");
    }

    @Test
    void theFramesBetweenReloadsAskThePacksOnce() {
        HoloModelTextures textures = new HoloModelTextures();
        Predicate<ResourceLocation> packs = packsHolding(Set.of(HoloModelTextures.file(PROBE)));
        for (int frame = 0; frame < 20; frame++) {
            assertEquals(HoloModelTextures.file(PROBE), textures.texture(PROBE, GLOW, packs), "frame " + frame);
            assertEquals(GLOW, textures.texture(BARE, GLOW, packs), "frame " + frame);
        }
        assertEquals(List.of(HoloModelTextures.file(PROBE), HoloModelTextures.file(BARE)), asked, "each model's file asked about once");
    }

    @Test
    void aReloadAsksAgainAndSeesANewPack() {
        HoloModelTextures textures = new HoloModelTextures();
        assertEquals(GLOW, textures.texture(PROBE, GLOW, packsHolding(Set.of())));
        textures.onResourceManagerReload(null);
        assertEquals(HoloModelTextures.file(PROBE), textures.texture(PROBE, GLOW, packsHolding(Set.of(HoloModelTextures.file(PROBE)))),
                "a pack with the texture was added");
        textures.onResourceManagerReload(null);
        assertEquals(GLOW, textures.texture(PROBE, GLOW, packsHolding(Set.of())), "and taken away again");
        assertEquals(3, asked.size(), "asked once after each reload");
    }
}
