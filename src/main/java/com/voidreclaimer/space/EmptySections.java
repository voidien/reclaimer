package com.voidreclaimer.space;

import com.voidreclaimer.mixin.LevelChunkSectionAccessor;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;

/**
 * Deep space chunk saves leave out the sections that hold nothing: a chunk there is 254 sections tall and nearly all of them are air,
 * and packing them all took about a millisecond of the server thread for each chunk saved (i026). Vanilla would load a section the save
 * left out as air with the plains biome, so loading gives each one back its biome, the one the generator made it with.
 *
 * <p>A section is left out only when it is all air and holds nothing but that biome, so loading it again gives the same section. A
 * section with light still writes its light, and loading gives it the same biome. Worlds saved before this wrote every section and
 * load as they always did. An unmodded game opening a newer world sees the left-out sections as plains.
 */
public final class EmptySections {
    private EmptySections() {}

    /** The biome every left-out section of this level has, or null where saves leave nothing out. */
    @Nullable
    public static Holder<Biome> leftOutBiome(ServerLevel level) {
        if (!level.dimension().equals(ModDimensions.DEEP_SPACE)) {
            return null;
        }
        return level.getChunkSource().getGenerator() instanceof BarrenChunkGenerator barren ? barren.settings().getBiome() : null;
    }

    /** Whether a save may leave this section out: all air, and only {@code biome}. */
    public static boolean leavesOut(LevelChunkSection section, Holder<Biome> biome) {
        return section.hasOnlyAir() && !section.getBiomes().maybeHas(held -> !held.equals(biome));
    }

    /** After a load: each section the save wrote no biomes for gets the level's biome back. {@code saved} is the save's section list. */
    public static void restore(ServerLevel level, ChunkAccess chunk, ListTag saved) {
        Holder<Biome> biome = leftOutBiome(level);
        if (biome == null) {
            return;
        }
        Set<Integer> written = new HashSet<>();
        for (int i = 0; i < saved.size(); i++) {
            if (saved.getCompound(i).contains("biomes", 10)) {
                written.add((int) saved.getCompound(i).getByte("Y"));
            }
        }
        LevelChunkSection[] sections = chunk.getSections();
        var ids = level.registryAccess().registryOrThrow(Registries.BIOME).asHolderIdMap();
        for (int index = 0; index < sections.length; index++) {
            if (!written.contains(chunk.getSectionYFromSectionIndex(index))) {
                ((LevelChunkSectionAccessor) sections[index]).void_reclaimer$setBiomes(
                        new PalettedContainer<>(ids, biome, PalettedContainer.Strategy.SECTION_BIOMES));
            }
        }
    }
}
