package com.voidreclaimer.space;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerRO;

/**
 * Whether a chunk holds any biome with ambient particles (the Nether's ash and spores; a datapack may give any biome some). The client
 * looks up the biome at hundreds of random spots a tick only to find those particles, and none of our biomes has any, so a client level
 * with no such biome in any chunk it has loaded skips the look-up ({@code mixin/AmbientBiomesMixin}; the pack profile of 2026-12-16
 * measured it at 0.2 to 0.3 ms a frame in every scene).
 */
public final class AmbientBiomes {

    private AmbientBiomes() {}

    /** Whether this biome spawns ambient particles. */
    public static boolean hasParticles(Holder<Biome> biome) {
        return biome.value().getAmbientParticle().isPresent();
    }

    /** Whether any cell of a section's biomes may have ambient particles (a palette's check: never a false "no"). */
    public static boolean anyIn(PalettedContainerRO<Holder<Biome>> biomes) {
        return biomes.maybeHas(AmbientBiomes::hasParticles);
    }

    /** Whether any section of a chunk may have a biome with ambient particles. */
    public static boolean anyIn(ChunkAccess chunk) {
        for (LevelChunkSection section : chunk.getSections()) {
            if (anyIn(section.getBiomes())) return true;
        }
        return false;
    }
}
