package com.voidreclaimer.blackhole;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.blackhole.BlackHoleKind;
import com.voidreclaimer.api.blackhole.ExtractorYield;
import com.voidreclaimer.api.blackhole.VesselStanding;
import com.voidreclaimer.api.event.MatterExtractedEvent;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Matter Extractors' pass (black holes Phase 6), once a second in each level: every loaded extractor is read, those that can work are
 * counted by the black hole they work ({@link VesselStanding#hole}), and each earns its share of its kind's yield
 * ({@link ExtractorRules#share}): its depth in the working band, its vessel's standing (orbit {@code blackHoles.extractorOrbitShare},
 * held {@code extractorHeldShare}), the power it has, divided among those on the same black hole. It draws the power it used. What it
 * reads is kept on the extractor ({@link MatterExtractorBlockEntity#reading}) for its line and its CC peripheral, and what it earns
 * comes out in it: its kind's loot table rolled the whole times earned ({@link ExtractorRules#pass}, a part of a roll carried on), and
 * its dust, as a {@link MatterExtractedEvent} listener leaves them. A full extractor pauses and draws nothing. Only loaded extractors work: an extractor's own tick, once a second, puts it in this tick's pass, so
 * one whose chunk is not ticking is not read and does not count against the others (the owner's answer: mines only loaded).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class MatterExtractors {
    /** A pass reads a second's worth. */
    public static final int PASS_TICKS = MatterExtractorBlockEntity.CHECK_TICKS;

    /** The extractors due in this tick's pass, by level: filled by their ticks, emptied at the level tick's end. Server thread only. */
    private static final Map<ResourceKey<Level>, Set<MatterExtractorBlockEntity>> DUE = new HashMap<>();
    /** Every extractor seen ticking, per level, held weakly: for {@link #loaded}, so a debug readout walks no chunks. */
    private static final Map<ResourceKey<Level>, Set<MatterExtractorBlockEntity>> SEEN = new HashMap<>();

    private MatterExtractors() {}

    /**
     * Where an extractor stands: the vessel it is aboard ({@code null} in the open world) and that vessel's standing as the server last
     * judged it (empty while no black hole's pull reaches it, and until its first judged look).
     */
    public record Aboard(@Nullable UUID vessel, Optional<VesselStanding> standing) {
        /** Aboard no vessel. */
        public static final Aboard NOTHING = new Aboard(null, Optional.empty());
    }

    /** How a pass finds where an extractor stands: the real one reads Sable's ship there and the server's judged standing. */
    @FunctionalInterface
    public interface Standings {
        Aboard at(ServerLevel level, BlockPos pos);
    }

    /** The real lookup: the ship whose plot holds the block, and its standing ({@link VesselStanding#of}). */
    public static final Standings REAL = (level, pos) -> {
        UUID vessel = Ships.idAt(level, pos);
        return vessel == null ? Aboard.NOTHING : new Aboard(vessel, VesselStanding.of(level, vessel));
    };

    /** Puts {@code extractor} in its level's pass at the end of this tick. */
    static void due(ServerLevel level, MatterExtractorBlockEntity extractor) {
        DUE.computeIfAbsent(level.dimension(), key -> new LinkedHashSet<>()).add(extractor);
        SEEN.computeIfAbsent(level.dimension(), key -> java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>())).add(extractor);
    }

    /**
     * Every extractor in {@code level} whose own tick has run since it loaded, dropping any removed (broken or unloaded) since: what
     * {@code debug extractor} reads. Server thread only.
     */
    public static List<MatterExtractorBlockEntity> loaded(ServerLevel level) {
        Set<MatterExtractorBlockEntity> seen = SEEN.get(level.dimension());
        if (seen == null) {
            return List.of();
        }
        seen.removeIf(extractor -> extractor.isRemoved() || extractor.getLevel() != level);
        return List.copyOf(seen);
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        long framed = com.voidreclaimer.debug.FrameCost.start();
        levelTick(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.MATTER_EXTRACTORS_ON_CLIENT, framed);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.MATTER_EXTRACTORS, started);
    }

    private static void levelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Set<MatterExtractorBlockEntity> due = DUE.remove(level.dimension());
            if (due != null) {
                pass(level, due, REAL);
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        DUE.clear();
        SEEN.clear();
    }

    /** One that can work, before it is counted with the others on its black hole. */
    private record Candidate(MatterExtractorBlockEntity extractor, VesselStanding standing, ExtractorYield yield, double depthShare,
                             double standingShare, double powerShare, long drawn, double workingBand) {}

    /** How many seconds a pass is worth. */
    private static final double PASS_SECONDS = PASS_TICKS / 20.0;

    /**
     * One pass over {@code extractors} in {@code level}, a second's worth, each read where {@code standings} says it stands: every one
     * gets a fresh {@link ExtractorReading}, and those working draw the power they used. Exposed for GameTests, which stand an extractor
     * where they need it.
     */
    public static void pass(ServerLevel level, Collection<MatterExtractorBlockEntity> extractors, Standings standings) {
        Registry<BlackHoleKind> kinds = level.registryAccess().registryOrThrow(VoidReclaimerRegistries.BLACK_HOLE_KIND);
        long wanted = (long) Config.BLACK_HOLE_EXTRACTOR_ENERGY.get() * PASS_TICKS;
        double orbit = Config.BLACK_HOLE_EXTRACTOR_ORBIT_SHARE.get();
        double held = Config.BLACK_HOLE_EXTRACTOR_HELD_SHARE.get();
        List<Candidate> candidates = new ArrayList<>();
        Map<Long, Integer> working = new HashMap<>();
        for (MatterExtractorBlockEntity extractor : new LinkedHashSet<>(extractors)) {
            if (extractor.isRemoved() || extractor.getLevel() != level) {
                continue;
            }
            Candidate candidate = read(level, extractor, standings, kinds, wanted, orbit, held);
            if (candidate != null) {
                candidates.add(candidate);
                working.merge(candidate.standing().hole(), 1, Integer::sum);
            }
        }
        for (Candidate one : candidates) {
            int sharing = working.getOrDefault(one.standing().hole(), 1);
            double share = ExtractorRules.share(one.depthShare(), one.standingShare(), one.powerShare(), sharing);
            one.extractor().draw(one.drawn());
            one.extractor().setReading(new ExtractorReading(ExtractorReading.Why.WORKING, one.standing().standing(), one.standing().depth(),
                    one.standing().hole(), share, sharing, share * one.yield().rollsPerMinute(), one.workingBand()));
            ExtractorRules.Pass earned = ExtractorRules.pass(one.yield().rollsPerMinute(), one.yield().dustPerMinute(), share, PASS_SECONDS,
                    one.extractor().carriedRolls());
            MatterExtractedEvent event = NeoForge.EVENT_BUS.post(new MatterExtractedEvent(level, one.extractor().getBlockPos(),
                    one.standing().kind(), one.standing().hole(), share,
                    roll(level, one.extractor(), one.yield().lootTable(one.standing().kind()), earned.rolls()), earned.dust()));
            if (event.isCanceled()) {
                one.extractor().earn(level, List.of(), Map.of(), earned.carriedRolls());
            } else {
                one.extractor().earn(level, event.getItems(), event.getDust(), earned.carriedRolls());
            }
        }
    }

    /**
     * {@code rolls} rolls of {@code table} for {@code extractor}, as a chest's loot is rolled, at the extractor: nothing for a table that is
     * not there (a pack that names one it does not have; the server's datapack check says so as it loads).
     */
    static List<net.minecraft.world.item.ItemStack> roll(ServerLevel level, MatterExtractorBlockEntity extractor,
                                                         ResourceKey<net.minecraft.world.level.storage.loot.LootTable> table, int rolls) {
        if (rolls <= 0) {
            return List.of();
        }
        net.minecraft.world.level.storage.loot.LootTable loot = level.getServer().reloadableRegistries().getLootTable(table);
        net.minecraft.world.level.storage.loot.LootParams params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,
                        net.minecraft.world.phys.Vec3.atCenterOf(extractor.getBlockPos()))
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
        List<net.minecraft.world.item.ItemStack> made = new ArrayList<>();
        for (int roll = 0; roll < rolls; roll++) {
            made.addAll(loot.getRandomItems(params));
        }
        return made;
    }

    /** Reads one extractor: a candidate when it can work, otherwise null, its reading set to what stops it. */
    @Nullable
    private static Candidate read(ServerLevel level, MatterExtractorBlockEntity extractor, Standings standings, Registry<BlackHoleKind> kinds,
                                  long wanted, double orbit, double held) {
        if (!extractor.formed()) {
            extractor.setReading(ExtractorReading.stopped(ExtractorReading.Why.NOT_FORMED));
            return null;
        }
        Aboard aboard = standings.at(level, extractor.getBlockPos());
        if (aboard.vessel() == null) {
            extractor.setReading(ExtractorReading.stopped(ExtractorReading.Why.NO_VESSEL));
            return null;
        }
        if (aboard.standing().isEmpty()) {
            extractor.setReading(ExtractorReading.stopped(ExtractorReading.Why.NO_BLACK_HOLE));
            return null;
        }
        VesselStanding standing = aboard.standing().get();
        BlackHoleKind kind = kinds.get(standing.kind());
        double workingBand = kind == null ? Double.NaN : kind.workingBand();
        if (standing.standing() == VesselStanding.Standing.NONE) {
            extractor.setReading(ExtractorReading.stopped(ExtractorReading.Why.NOT_IN_ORBIT_OR_HELD, standing, workingBand));
            return null;
        }
        double standingShare = ExtractorRules.standingShare(standing.standing(), orbit, held);
        if (kind == null || kind.extractor().isEmpty() || !(standingShare > 0.0) || !(kind.extractor().get().rollsPerMinute() > 0.0
                || kind.extractor().get().dustPerMinute().values().stream().anyMatch(perMinute -> perMinute > 0f))) {
            extractor.setReading(ExtractorReading.stopped(ExtractorReading.Why.YIELDS_NOTHING, standing, workingBand));
            return null;
        }
        double depthShare = ExtractorRules.depthShare(standing.depth(), kind.innerBand(), kind.workingBand());
        if (!(depthShare > 0.0)) {
            extractor.setReading(ExtractorReading.stopped(ExtractorReading.Why.OUT_OF_BAND, standing, workingBand));
            return null;
        }
        if (extractor.full(kind.extractor().get())) {
            extractor.setReading(ExtractorReading.stopped(ExtractorReading.Why.FULL, standing, workingBand));
            return null;
        }
        long drawn = Math.min(Math.max(0L, extractor.stored()), wanted);
        double powerShare = ExtractorRules.powerShare(drawn, wanted);
        if (!(powerShare > 0.0)) {
            extractor.setReading(ExtractorReading.stopped(ExtractorReading.Why.UNPOWERED, standing, workingBand));
            return null;
        }
        return new Candidate(extractor, standing, kind.extractor().get(), depthShare, standingShare, powerShare, drawn, workingBand);
    }
}
