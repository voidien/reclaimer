package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * {@code debug slowticks [ms] [seconds]} (read only; the owner's ask of 2026-12-11, after a freeze on the T14 that no tick report caught):
 * for the seconds given, a sampler thread looks at the server thread every {@link #SAMPLE_MS} ms and, while a tick has run past
 * {@code ms} or the next tick is that late to start (a stall between ticks: chunk work, saves), takes its stack. At the end it says how
 * many slow ticks and stalls there were and the worst, and which frames the samples were in most ({@link SlowTickStacks}); the worst
 * tick's most common stack goes to the log. Nothing is changed; with it off, two field writes a tick.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SlowTicks {
    public static final int DEFAULT_MS = 50;
    public static final int DEFAULT_SECONDS = 60;
    public static final int MAX_SECONDS = 1800;
    /** Milliseconds between the sampler's looks. */
    public static final int SAMPLE_MS = 2;
    /** The most samples kept, so a long freeze cannot fill the memory. */
    private static final int MOST_SAMPLES = 20_000;
    /** A tick's own budget: the next is due this long after the last began. */
    private static final long TICK_NANOS = 50_000_000L;
    /** Frames of the worst tick's stack written to the log. */
    private static final int LOG_FRAMES = 30;

    private static volatile boolean inTick;
    private static volatile long beganAt;
    private static volatile long endedAt;
    @Nullable
    private static volatile Watch watch;

    private SlowTicks() {}

    /** A watch running: its source, threshold, end, and what it has seen so far. */
    private static final class Watch {
        final CommandSourceStack source;
        final long overNanos;
        final long untilNanos;
        final Thread server;
        final List<StackTraceElement[]> samples = new ArrayList<>();
        final List<StackTraceElement[]> thisTick = new ArrayList<>();
        int slowTicks;
        int stalls;
        long worstNanos;
        long worstStallNanos;
        long worstTick = -1;
        List<StackTraceElement[]> worstSamples = List.of();
        volatile boolean stopped;

        Watch(CommandSourceStack source, long overNanos, long untilNanos, Thread server) {
            this.source = source;
            this.overNanos = overNanos;
            this.untilNanos = untilNanos;
            this.server = server;
        }
    }

    /** Starts a watch of {@code seconds} for ticks over {@code ms}, ending any running one first. */
    public static int start(CommandSourceStack source, int ms, int seconds) {
        MinecraftServer server = source.getServer();
        stop(source.getServer(), false);
        Watch w = new Watch(source, ms * 1_000_000L, System.nanoTime() + seconds * 1_000_000_000L, server.getRunningThread());
        watch = w;
        Thread sampler = new Thread(() -> sample(w), "VR slow-tick sampler");
        sampler.setDaemon(true);
        sampler.start();
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Watching for ticks over %d ms, and stalls of as long between ticks, for %d s: the report comes then (debug slowticks stop ends it sooner)",
                ms, seconds)), false);
        return 1;
    }

    /** Ends the running watch now and reports it; says so when none runs. */
    public static int stop(CommandSourceStack source) {
        if (watch == null) {
            source.sendFailure(Component.literal("No slow-tick watch is running"));
            return 0;
        }
        stop(source.getServer(), true);
        return 1;
    }

    private static void stop(MinecraftServer server, boolean report) {
        Watch w = watch;
        if (w == null) {
            return;
        }
        watch = null;
        w.stopped = true;
        if (report) {
            server.execute(() -> report(w));
        }
    }

    private static void sample(Watch w) {
        while (!w.stopped) {
            long now = System.nanoTime();
            if (now > w.untilNanos) {
                stopFromSampler(w);
                return;
            }
            boolean late = inTick ? now - beganAt > w.overNanos : stalled(now, beganAt, endedAt, w.overNanos);
            if (late) {
                StackTraceElement[] stack = w.server.getStackTrace();
                synchronized (w) {
                    if (w.samples.size() < MOST_SAMPLES) {
                        w.samples.add(stack);
                        w.thisTick.add(stack);
                    }
                }
            }
            try {
                Thread.sleep(SAMPLE_MS);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    /**
     * Whether the server, between ticks at {@code now} (the last began at {@code began} and ended at {@code ended}), has stalled for over
     * {@code over}: that long since the last ended, and the next that late past its own start (a tick's {@link #TICK_NANOS} after the
     * last began), so neither the wait for the next tick's time nor a catch-up straight after a slow tick counts.
     */
    static boolean stalled(long now, long began, long ended, long over) {
        return ended > 0 && now - ended > over && now - began > TICK_NANOS + over;
    }

    private static void stopFromSampler(Watch w) {
        if (watch == w) {
            watch = null;
            w.stopped = true;
            w.source.getServer().execute(() -> report(w));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onTickStart(ServerTickEvent.Pre event) {
        long now = System.nanoTime();
        Watch w = watch;
        if (w != null && endedAt > 0) {
            if (stalled(now, beganAt, endedAt, w.overNanos)) {
                synchronized (w) {
                    w.stalls++;
                    w.worstStallNanos = Math.max(w.worstStallNanos, now - endedAt);
                    w.thisTick.clear();
                }
            }
        }
        beganAt = now;
        inTick = true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onTickEnd(ServerTickEvent.Post event) {
        long now = System.nanoTime();
        inTick = false;
        endedAt = now;
        Watch w = watch;
        if (w == null) {
            return;
        }
        long took = now - beganAt;
        synchronized (w) {
            if (took > w.overNanos) {
                w.slowTicks++;
                if (took > w.worstNanos) {
                    w.worstNanos = took;
                    w.worstTick = event.getServer().overworld().getGameTime();
                    w.worstSamples = List.copyOf(w.thisTick);
                }
            }
            w.thisTick.clear();
        }
    }

    private static void report(Watch w) {
        List<StackTraceElement[]> samples;
        synchronized (w) {
            samples = List.copyOf(w.samples);
        }
        List<String> lines = new ArrayList<>();
        lines.add(String.format(Locale.ROOT, "Slow ticks (over %d ms): %d, the worst %.0f ms at game tick %d; stalls between ticks: %d, the worst %.0f ms; %d samples, one each %d ms",
                w.overNanos / 1_000_000, w.slowTicks, w.worstNanos / 1e6, w.worstTick, w.stalls, w.worstStallNanos / 1e6, samples.size(), SAMPLE_MS));
        if (!samples.isEmpty()) {
            lines.add("Where the thread was: " + String.join(", ", SlowTickStacks.top(samples, false, 5)));
            lines.add("In whose code (ours, Sable's, Create's, Minecraft's): " + String.join(", ", SlowTickStacks.top(samples, true, 5)));
        }
        for (String line : lines) {
            w.source.sendSuccess(() -> Component.literal(line).withStyle(ChatFormatting.GRAY), false);
            VoidReclaimer.LOGGER.info("[slowticks] {}", line);
        }
        if (!w.worstSamples.isEmpty()) {
            StackTraceElement[] stack = w.worstSamples.get(w.worstSamples.size() / 2);
            StringBuilder trace = new StringBuilder("[slowticks] the worst tick, a sample from its middle:");
            for (int i = 0; i < Math.min(LOG_FRAMES, stack.length); i++) {
                trace.append("\n    at ").append(stack[i]);
            }
            VoidReclaimer.LOGGER.info(trace.toString());
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        Watch w = watch;
        if (w != null) {
            w.stopped = true;
        }
        watch = null;
        inTick = false;
        endedAt = 0;
    }
}
