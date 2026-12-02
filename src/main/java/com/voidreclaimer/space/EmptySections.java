package com.voidreclaimer.space;

import com.voidreclaimer.mixin.LevelChunkSectionAccessor;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Deep space chunk saves leave out the sections that hold nothing: a chunk there is 254 sections tall and nearly all of them are air,
 * and packing them all took about a millisecond of the server thread for each chunk saved (i026). Vanilla would load a section the save
 * left out as air with the plains biome, so the save names the biome it left out ({@link #MARK}) and loading gives each one back.
 *
 * <p>A section is left out only when it is all plain {@code minecraft:air} (not cave air, void air or a modded air-like block, which
 * would come back as plain air) and, in a chunk that has its biomes, holds nothing but that biome, so loading it again gives the same
 * section. A section with light still writes its light, and loading gives it the same biome. Only a save with the mark is restored,
 * whatever the level's generator is now: worlds saved before this wrote every section and load as they always did. An unmodded game
 * opening a newer world sees the left-out sections as plains.
 *
 * <p>A chunk saved before it has its biomes ({@link #beforeBiomes}: in practice one saved at {@code structure_starts}, as a chunk the
 * game only looked at as it loaded the ones round it unloads) still holds the plains every new section starts with, so the biome rule
 * would leave nothing out and the save wrote all 254 empty sections. Such a chunk leaves out every section of plain air whatever its
 * biome: the load gives those sections the marked biome rather than plains, and nothing reads a chunk's biomes before the biomes step
 * sets every section's anew ({@link BarrenChunkGenerator#createBiomes}), so the chunk it goes on to become is the same.
 */
public final class EmptySections {
    /** The chunk tag key naming the biome of the sections this save left out; only a save that has it is restored. */
    public static final String MARK = "void_reclaimer:left_out";

    /** {@link #leftOutBiome} per level: a save asks once for each of a chunk's 254 sections, and a level's generator never changes. */
    private static final Map<ServerLevel, Optional<Holder<Biome>>> LEFT_OUT = Collections.synchronizedMap(new WeakHashMap<>());

    private EmptySections() {}

    /** The biome every left-out section of this level has, or null where saves leave nothing out. */
    @Nullable
    public static Holder<Biome> leftOutBiome(ServerLevel level) {
        return LEFT_OUT.computeIfAbsent(level, EmptySections::findLeftOutBiome).orElse(null);
    }

    private static Optional<Holder<Biome>> findLeftOutBiome(ServerLevel level) {
        if (!level.dimension().equals(ModDimensions.DEEP_SPACE)) {
            return Optional.empty();
        }
        return level.getChunkSource().getGenerator() instanceof BarrenChunkGenerator barren
                ? Optional.of(barren.settings().getBiome()) : Optional.empty();
    }

    /** Whether a save may leave this section out: all plain air, and only {@code biome}. */
    public static boolean leavesOut(LevelChunkSection section, Holder<Biome> biome) {
        return plainAir(section) && !section.getBiomes().maybeHas(held -> !held.equals(biome));
    }

    /**
     * Whether a save of {@code chunk} may leave this section of it out: all plain air, and only {@code biome} unless the chunk has not
     * had its biomes yet (then any biome, which the biomes step overwrites).
     */
    public static boolean leavesOut(ChunkAccess chunk, LevelChunkSection section, Holder<Biome> biome) {
        return beforeBiomes(chunk) ? plainAir(section) : leavesOut(section, biome);
    }

    /** Whether {@code chunk} is saved before the biomes step, which sets the biome of every section it has. */
    public static boolean beforeBiomes(ChunkAccess chunk) {
        return !chunk.getPersistedStatus().isOrAfter(ChunkStatus.BIOMES);
    }

    /** All plain {@code minecraft:air}: not cave air, void air or a modded air-like block, which would come back as plain air. */
    private static boolean plainAir(LevelChunkSection section) {
        return section.hasOnlyAir() && !section.getStates().maybeHas(state -> !state.is(Blocks.AIR));
    }

    /** At the end of a save of this level: marks the chunk tag with the biome its left-out sections have, if saves leave any out. */
    public static void mark(ServerLevel level, CompoundTag tag) {
        Holder<Biome> biome = leftOutBiome(level);
        if (biome != null) {
            biome.unwrapKey().ifPresent(key -> tag.putString(MARK, key.location().toString()));
        }
    }

    /**
     * After a load: if the save has the mark, each section it wrote no biomes for gets the marked biome back. A save without the mark,
     * or with a biome no longer registered, loads as vanilla loads it.
     */
    public static void restore(ServerLevel level, ChunkAccess chunk, CompoundTag tag) {
        ResourceLocation id = tag.contains(MARK, Tag.TAG_STRING) ? ResourceLocation.tryParse(tag.getString(MARK)) : null;
        if (id == null) {
            return;
        }
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        Holder<Biome> biome = biomes.getHolder(ResourceKey.create(Registries.BIOME, id)).orElse(null);
        if (biome == null) {
            return;
        }
        ListTag saved = tag.getList("sections", Tag.TAG_COMPOUND);
        Set<Integer> written = new HashSet<>();
        for (int i = 0; i < saved.size(); i++) {
            if (saved.getCompound(i).contains("biomes", 10)) {
                written.add((int) saved.getCompound(i).getByte("Y"));
            }
        }
        LevelChunkSection[] sections = chunk.getSections();
        var ids = biomes.asHolderIdMap();
        for (int index = 0; index < sections.length; index++) {
            if (!written.contains(chunk.getSectionYFromSectionIndex(index))) {
                ((LevelChunkSectionAccessor) sections[index]).void_reclaimer$setBiomes(
                        new PalettedContainer<>(ids, biome, PalettedContainer.Strategy.SECTION_BIOMES));
            }
        }
    }
}
