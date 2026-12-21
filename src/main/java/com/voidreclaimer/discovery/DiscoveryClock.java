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
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * A level's discovery clock, saved with the level: each entry's next start (game time), the runs under way, and the rocks an ended run
 * could not find because Sable had put them away with their chunk ({@link Orphan}), each kept as a drifting rock when it loads again
 * ({@link RockBodies#finishOrphans}). An id no pack has any more keeps its row as saved, and is never started (CLAUDE.md,
 * extensibility rule 9); should the pack come back, its row counts on.
 */
public final class DiscoveryClock extends SavedData {
    private static final String NAME = VoidReclaimer.MOD_ID + "_discoveries";

    /** The most rocks kept waiting to load; past it the oldest is let go, left as it is (a still ship under its run's name). */
    public static final int MOST_ORPHANS = 1024;

    /**
     * A rock of an ended run (a comet's head, a shower's rock) that was not loaded when the run ended: the Sable id of its body. When it
     * loads again it is kept, renamed a drifting rock, never removed (n1220b-q-orphan-load-rule).
     */
    public record Orphan(UUID ship) {
        public static final Codec<Orphan> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("ship").forGetter(Orphan::ship)
        ).apply(instance, Orphan::new));
    }

    /** What is saved. A save from before the rocks were kept reads with none. */
    public record Saved(Map<ResourceLocation, Long> next, List<DiscoveryRun> runs, List<Orphan> orphans) {
        public static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.unboundedMap(ModCodecs.ID, Codec.LONG).optionalFieldOf("next", Map.of()).forGetter(Saved::next),
                DiscoveryRun.CODEC.listOf().optionalFieldOf("runs", List.of()).forGetter(Saved::runs),
                Orphan.CODEC.listOf().optionalFieldOf("orphans", List.of()).forGetter(Saved::orphans)
        ).apply(instance, Saved::new));

        public Saved(Map<ResourceLocation, Long> next, List<DiscoveryRun> runs) {
            this(next, runs, List.of());
        }
    }

    /** Each entry's next start; {@link DiscoverySchedule#NEVER} for one that comes only by command. */
    final Map<ResourceLocation, Long> next = new LinkedHashMap<>();
    final List<DiscoveryRun> runs = new ArrayList<>();
    final List<Orphan> orphans = new ArrayList<>();

    /** Rocks of runs that Sable removed for good this session, each till its run's end asks ({@link #tookGone}). Not saved. */
    private final java.util.Set<UUID> gone = new java.util.HashSet<>();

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

    /** The rocks of ended runs waiting to load, oldest first, read only. */
    public List<Orphan> orphans() {
        return List.copyOf(orphans);
    }

    /**
     * Keeps {@code ship}, a rock its run could not find as it ended, until it loads; once only (a second call keeps the first row). Past
     * {@link #MOST_ORPHANS} the oldest is let go.
     */
    public void orphan(UUID ship) {
        if (orphans.stream().anyMatch(row -> row.ship().equals(ship))) {
            return;
        }
        orphans.add(new Orphan(ship));
        while (orphans.size() > MOST_ORPHANS) {
            orphans.remove(0);
        }
        setDirty();
    }

    /** Sable removed {@code ship}, a run's rock, for good (mined away, or by a command): it never loads again. */
    void removedForGood(UUID ship) {
        gone.add(ship);
    }

    /** Whether {@code ship} was removed for good this session ({@link #removedForGood}); asked once, as its run ends, and then forgotten. */
    boolean tookGone(UUID ship) {
        return gone.remove(ship);
    }

    /** Lets go of {@code ship}'s row, if it has one, unfinished: for a test that made one. */
    public void forgetOrphan(UUID ship) {
        if (orphans.removeIf(row -> row.ship().equals(ship))) {
            setDirty();
        }
    }

    /** Lets go of {@code row}, finished. */
    void finished(Orphan row) {
        if (orphans.remove(row)) {
            setDirty();
        }
    }

    public Saved saved() {
        return new Saved(new LinkedHashMap<>(next), List.copyOf(runs), List.copyOf(orphans));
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
                    clock.orphans.addAll(saved.orphans());
                });
        return clock;
    }
}
