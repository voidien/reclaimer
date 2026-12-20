package com.voidreclaimer.discovery;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * A level's discovery clock, saved with the level: each entry's next start (game time) and the runs under way. An id no pack has any more
 * keeps its row as saved, and is never started (CLAUDE.md, extensibility rule 9); should the pack come back, its row counts on.
 */
public final class DiscoveryClock extends SavedData {
    private static final String NAME = VoidReclaimer.MOD_ID + "_discoveries";

    /** What is saved. */
    public record Saved(Map<ResourceLocation, Long> next, List<DiscoveryRun> runs) {
        public static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.unboundedMap(ModCodecs.ID, Codec.LONG).optionalFieldOf("next", Map.of()).forGetter(Saved::next),
                DiscoveryRun.CODEC.listOf().optionalFieldOf("runs", List.of()).forGetter(Saved::runs)
        ).apply(instance, Saved::new));
    }

    /** Each entry's next start; {@link DiscoverySchedule#NEVER} for one that comes only by command. */
    final Map<ResourceLocation, Long> next = new LinkedHashMap<>();
    final List<DiscoveryRun> runs = new ArrayList<>();

    private static final SavedData.Factory<DiscoveryClock> FACTORY = new SavedData.Factory<>(DiscoveryClock::new, DiscoveryClock::load, null);

    public static DiscoveryClock of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** The level's clock if it has one, saved or made this session; null if not, without making one. */
    @javax.annotation.Nullable
    public static DiscoveryClock existing(ServerLevel level) {
        return level.getDataStorage().get(FACTORY, NAME);
    }

    /** The next starts, read only. */
    public Map<ResourceLocation, Long> next() {
        return java.util.Collections.unmodifiableMap(next);
    }

    /** Plans {@code id}'s next start for game time {@code tick}, known to a pack or not: for a command or a test. */
    public void plan(ResourceLocation id, long tick) {
        next.put(id, tick);
        setDirty();
    }

    /** Forgets {@code id}'s row: for a test that made one. */
    public void forget(ResourceLocation id) {
        if (next.remove(id) != null) {
            setDirty();
        }
    }

    /** The runs under way, read only. */
    public List<DiscoveryRun> runs() {
        return List.copyOf(runs);
    }

    public Saved saved() {
        return new Saved(new LinkedHashMap<>(next), List.copyOf(runs));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("clock", Saved.CODEC.encodeStart(NbtOps.INSTANCE, saved()).getOrThrow());
        return tag;
    }

    static DiscoveryClock load(CompoundTag tag, HolderLookup.Provider registries) {
        DiscoveryClock clock = new DiscoveryClock();
        Saved.CODEC.parse(NbtOps.INSTANCE, tag.getCompound("clock"))
                .resultOrPartial(error -> VoidReclaimer.LOGGER.warn("Some of the saved discovery clock can't be read: {}", error))
                .ifPresent(saved -> {
                    clock.next.putAll(saved.next());
                    clock.runs.addAll(saved.runs());
                });
        return clock;
    }
}
