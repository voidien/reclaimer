package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePostPhysicsTickEvent;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePrePhysicsTickEvent;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * How much of each server tick Sable's physics takes: the time between its pre- and post-physics events (its public API, no mixin), against
 * the whole tick, over the last {@link Window#SIZE} ticks. The spike that decides whether to keep Sable starts from this; see
 * {@code /void_reclaimer debug shipcost}. It times only the physics step: Sable's other work (ships' chunks, entities against ships) is in
 * the rest of the tick, which a profiler splits further.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipCost {
    /** The last ticks, as pure numbers so the sums can be unit tested. */
    public static final class Window {
        public static final int SIZE = 200;
        private final long[] tick = new long[SIZE];
        private final long[] physics = new long[SIZE];
        private final int[] steps = new int[SIZE];
        private int next;
        private int count;

        public void add(long tickNanos, long physicsNanos, int physicsSteps) {
            tick[next] = tickNanos;
            physics[next] = physicsNanos;
            steps[next] = physicsSteps;
            next = (next + 1) % SIZE;
            count = Math.min(SIZE, count + 1);
        }

        public int count() {
            return count;
        }

        /** Sable's physics, ms a tick, the mean over the last {@code ticks} ticks added (all of them when fewer, 0 when none). */
        public double physicsMeanOfLast(int ticks) {
            int n = Math.min(ticks, count);
            if (n <= 0) {
                return 0.0;
            }
            long sum = 0;
            for (int i = 1; i <= n; i++) {
                sum += physics[Math.floorMod(next - i, SIZE)];
            }
            return sum / 1.0E6 / n;
        }

        public Summary summary() {
            if (count == 0) {
                return new Summary(0, 0.0, 0.0, 0.0, 0.0, 0.0);
            }
            long tickSum = 0;
            long tickMax = 0;
            long physicsSum = 0;
            long physicsMax = 0;
            long stepSum = 0;
            for (int i = 0; i < count; i++) {
                tickSum += tick[i];
                tickMax = Math.max(tickMax, tick[i]);
                physicsSum += physics[i];
                physicsMax = Math.max(physicsMax, physics[i]);
                stepSum += steps[i];
            }
            return new Summary(count, tickSum / 1.0E6 / count, tickMax / 1.0E6, physicsSum / 1.0E6 / count, physicsMax / 1.0E6, stepSum / (double) count);
        }
    }

    /** Milliseconds: the mean and slowest tick, the mean and slowest physics in a tick, and physics steps a tick. */
    public record Summary(int ticks, double tickMean, double tickMax, double physicsMean, double physicsMax, double stepsPerTick) {
        /** The physics' share of the tick, 0 to 1. */
        public double share() {
            return tickMean <= 0.0 ? 0.0 : Math.min(1.0, physicsMean / tickMean);
        }
    }

    private static final Window WINDOW = new Window();
    /** The ship layer's own time each tick ({@code ship.motion}), kept apart: its tick column is the layer's time. */
    private static final Window LAYER = new Window();
    private static long tickStart;
    /** Sable may step its physics off the server thread, so its times arrive through atomics. */
    private static final AtomicLong PHYSICS_START = new AtomicLong();
    private static final AtomicLong PHYSICS_THIS_TICK = new AtomicLong();
    private static final AtomicInteger STEPS_THIS_TICK = new AtomicInteger();

    private ShipCost() {}

    @SubscribeEvent
    static void onTickStart(ServerTickEvent.Pre event) {
        tickStart = System.nanoTime();
        PHYSICS_THIS_TICK.set(0);
        STEPS_THIS_TICK.set(0);
    }

    @SubscribeEvent
    static void onTickEnd(ServerTickEvent.Post event) {
        if (tickStart != 0) {
            synchronized (WINDOW) {
                WINDOW.add(System.nanoTime() - tickStart, PHYSICS_THIS_TICK.get(), STEPS_THIS_TICK.get());
                LAYER.add(com.voidreclaimer.ship.motion.ShipLayer.takeSpentNanos(), 0, 0);
            }
        }
    }

    /** Last of every handler before the step, and first after it, so the ship layer's own work isn't counted as Sable's. */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    static void onPhysicsStart(ForgeSablePrePhysicsTickEvent event) {
        PHYSICS_START.set(System.nanoTime());
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST)
    static void onPhysicsEnd(ForgeSablePostPhysicsTickEvent event) {
        long start = PHYSICS_START.get();
        if (start != 0) {
            PHYSICS_THIS_TICK.addAndGet(System.nanoTime() - start);
            STEPS_THIS_TICK.incrementAndGet();
        }
    }

    /** Sable's physics, ms a tick, the mean over the last {@code ticks} server ticks (at most {@link Window#SIZE}). */
    public static double physicsMeanOfLast(int ticks) {
        synchronized (WINDOW) {
            return WINDOW.physicsMeanOfLast(ticks);
        }
    }

    public static Summary summary() {
        synchronized (WINDOW) {
            return WINDOW.summary();
        }
    }

    /** The readout: the window's times, and every loaded ship in every level with its blocks, the biggest first. */
    public static List<String> lines(MinecraftServer server) {
        Summary s = summary();
        List<String> out = new ArrayList<>();
        Summary layer;
        synchronized (WINDOW) {
            layer = LAYER.summary();
        }
        out.add(String.format(Locale.ROOT, "Ship cost over the last %d ticks: tick %.2f ms mean, %.2f max; Sable physics %.2f ms mean, %.2f max, %.0f%% of the tick, %.1f steps a tick; the ship layer %.3f ms mean, %.3f max",
                s.ticks(), s.tickMean(), s.tickMax(), s.physicsMean(), s.physicsMax(), s.share() * 100, s.stepsPerTick(), layer.tickMean(), layer.tickMax()));
        List<String[]> ships = new ArrayList<>();
        long total = 0;
        for (ServerLevel level : server.getAllLevels()) {
            SubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) {
                continue;
            }
            for (var sub : container.getAllSubLevels()) {
                if (sub instanceof ServerSubLevel ship && !ship.isRemoved()) {
                    long blocks = blocks(ship);
                    total += blocks;
                    var at = ship.logicalPose().position();
                    ships.add(new String[] {String.valueOf(blocks), level.dimension().location().getPath(), ship.getName() == null ? ship.getUniqueId().toString().substring(0, 8) : ship.getName(),
                            String.format(Locale.ROOT, "%.1f %.1f %.1f", at.x(), at.y(), at.z())});
                }
            }
        }
        ships.sort(Comparator.comparingLong((String[] row) -> Long.parseLong(row[0])).reversed());
        out.add(String.format(Locale.ROOT, "Ships loaded: %d, %d blocks in all", ships.size(), total));
        for (String[] row : ships.subList(0, Math.min(8, ships.size()))) {
            out.add(String.format(Locale.ROOT, "  %s blocks: %s in %s at %s", row[0], row[2], row[1], row[3]));
        }
        return out;
    }

    /** The blocks of a ship that are not air, counted in its loaded plot chunks. */
    private static long blocks(ServerSubLevel ship) {
        long count = 0;
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            LevelChunk chunk = holder.getChunk();
            if (chunk == null) {
                continue;
            }
            for (LevelChunkSection section : chunk.getSections()) {
                if (section.hasOnlyAir()) {
                    continue;
                }
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            if (!section.getBlockState(x, y, z).isAir()) {
                                count++;
                            }
                        }
                    }
                }
            }
        }
        return count;
    }
}
