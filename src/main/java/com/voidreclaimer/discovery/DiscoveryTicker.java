package com.voidreclaimer.discovery;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.api.event.DiscoveryEndEvent;
import com.voidreclaimer.api.event.DiscoveryStartEvent;
import com.voidreclaimer.replicator.Replicator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Runs each level's discoveries, once a second: ends the runs whose time is up, gives the others their second, and starts each entry of
 * this dimension once its time comes, near a player who may see it. An entry whose time comes with no such player here, or one already
 * under way, waits a new gap. Each entry is a file in {@code void_reclaimer:discovery}; this only keeps time and calls the entry's type.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DiscoveryTicker {
    private static final int EVERY_TICKS = DiscoverySchedule.TICKS_A_SECOND;

    private DiscoveryTicker() {}

    public static Registry<Discovery> registry(ServerLevel level) {
        return level.registryAccess().registryOrThrow(VoidReclaimerRegistries.DISCOVERY);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY_TICKS == 0) {
            for (ServerLevel level : event.getServer().getAllLevels()) {
                second(level);
            }
        }
    }

    /** One second of {@code level}'s discoveries. */
    public static void second(ServerLevel level) {
        Registry<Discovery> registry = registry(level);
        boolean here = registry.stream().anyMatch(entry -> entry.dimensions().contains(level.dimension()));
        if (!here && !hasClock(level)) {
            return;
        }
        DiscoveryClock clock = DiscoveryClock.of(level);
        RockBodies.finishOrphans(level, clock); // Even with discoveries off: these runs are over.
        if (!Config.DISCOVERY_ENABLED.get()) {
            endAll(level);
            DiscoverySky.clear(level);
            return;
        }
        long now = level.getGameTime();
        for (DiscoveryRun run : List.copyOf(clock.runs)) {
            Optional<Discovery> entry = registry.getOptional(run.entry());
            if (entry.isEmpty()) {
                continue; // Its file has gone: kept as saved, untouched.
            }
            if (now >= run.endTick()) {
                end(level, run, entry.get());
            } else {
                entry.get().settings().second(level, run, entry.get());
                DiscoveryFinds.note(level, run, entry.get());
                clock.setDirty();
            }
        }
        for (var holder : registry.entrySet()) {
            ResourceLocation id = holder.getKey().location();
            Discovery entry = holder.getValue();
            if (!entry.dimensions().contains(level.dimension())) {
                continue;
            }
            Long next = clock.next.get(id);
            if (DiscoverySchedule.replan(next, entry.everySeconds(), Config.DISCOVERY_RATE_SCALE.get())) {
                clock.next.put(id, plan(level, entry, now));
                clock.setDirty();
            } else if (DiscoverySchedule.due(next, now)) {
                List<ServerPlayer> eligible = eligible(level, entry);
                if (!running(clock, id) && !eligible.isEmpty()) {
                    start(level, id, entry, eligible.get(level.getRandom().nextInt(eligible.size())).position());
                }
                clock.next.put(id, plan(level, entry, now));
                clock.setDirty();
            }
        }
        DiscoverySky.update(level, clock);
    }

    private static boolean hasClock(ServerLevel level) {
        return DiscoveryClock.existing(level) != null;
    }

    /** The game time {@code entry} comes next, planned at {@code now}. */
    static long plan(ServerLevel level, Discovery entry, long now) {
        long gap = DiscoverySchedule.gapTicks(entry.everySeconds(), entry.jitter(), Config.DISCOVERY_RATE_SCALE.get(), level.getRandom().nextDouble());
        return gap == DiscoverySchedule.NEVER ? DiscoverySchedule.NEVER : now + gap;
    }

    private static boolean running(DiscoveryClock clock, ResourceLocation id) {
        return clock.runs.stream().anyMatch(run -> run.entry().equals(id));
    }

    /** The players in {@code level} who may see {@code entry}: alive, not spectating, and past its milestone. */
    public static List<ServerPlayer> eligible(ServerLevel level, Discovery entry) {
        return level.players().stream()
                .filter(player -> player.isAlive() && !player.isSpectator())
                .filter(player -> entry.milestone().map(milestone -> Replicator.data(player)
                        .isUnlocked(ResourceKey.create(VoidReclaimerRegistries.MILESTONE, milestone))).orElse(true))
                .toList();
    }

    /**
     * Starts {@code id} now near {@code near}, for the clock or a command. Empty if there is no such entry, it is not of this dimension, or a
     * listener cancelled it; else the run.
     */
    public static Optional<DiscoveryRun> start(ServerLevel level, ResourceLocation id, Vec3 near) {
        return registry(level).getOptional(id).filter(entry -> entry.dimensions().contains(level.dimension()))
                .flatMap(entry -> start(level, id, entry, near));
    }

    private static Optional<DiscoveryRun> start(ServerLevel level, ResourceLocation id, Discovery entry, Vec3 near) {
        RandomSource random = level.getRandom();
        DiscoveryStartEvent event = new DiscoveryStartEvent(level, id, entry, entry.settings().spot(level, near, random));
        if (NeoForge.EVENT_BUS.post(event).isCanceled()) {
            return Optional.empty();
        }
        long now = level.getGameTime();
        DiscoveryRun run = new DiscoveryRun(id, now, DiscoverySchedule.endTick(now, entry.durationSeconds()), event.getSpot(), random.nextLong(), new CompoundTag());
        CompoundTag state = entry.settings().start(level, run, entry, random);
        DiscoveryRun started = run.withState(state == null ? new CompoundTag() : state);
        DiscoveryClock clock = DiscoveryClock.of(level);
        clock.runs.add(started);
        clock.setDirty();
        DiscoveryFinds.note(level, started, entry);
        DiscoverySky.update(level, clock);
        return Optional.of(started);
    }

    /** Ends every run under way in {@code level} whose entry is still known, for a command or the config. The number ended. */
    public static int endAll(ServerLevel level) {
        Registry<Discovery> registry = registry(level);
        int ended = 0;
        for (DiscoveryRun run : List.copyOf(DiscoveryClock.of(level).runs)) {
            Optional<Discovery> entry = registry.getOptional(run.entry());
            if (entry.isPresent()) {
                end(level, run, entry.get());
                ended++;
            }
        }
        return ended;
    }

    private static void end(ServerLevel level, DiscoveryRun run, Discovery entry) {
        DiscoveryClock clock = DiscoveryClock.of(level);
        clock.runs.remove(run);
        clock.setDirty();
        entry.settings().end(level, run, entry);
        NeoForge.EVENT_BUS.post(new DiscoveryEndEvent(level, run, entry));
        DiscoverySky.update(level, clock);
    }

    /** The soonest planned start in {@code level}, by entry id, among the entries still known here. */
    public static Optional<Map.Entry<ResourceLocation, Long>> soonest(ServerLevel level) {
        Registry<Discovery> registry = registry(level);
        return DiscoveryClock.of(level).next().entrySet().stream()
                .filter(row -> row.getValue() != DiscoverySchedule.NEVER && registry.containsKey(row.getKey()))
                .min(Map.Entry.comparingByValue());
    }
}
