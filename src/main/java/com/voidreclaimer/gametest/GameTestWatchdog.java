package com.voidreclaimer.gametest;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;

/**
 * Ends a GameTest server that has run past its limit, from inside the JVM. {@code tools/gametest.sh} bounds a run and kills its
 * server afterwards, but a wrapper that was stopped or killed (a tool's timeout, a closed terminal) leaves the JVM running outside the
 * test lock, still holding the world's session lock, and a server stuck in a deadlock or in a collector that never quite runs out of
 * memory costs several cores until someone notices ({@code -XX:+ExitOnOutOfMemoryError} covers an error that is thrown). At the limit
 * this prints every thread's stack, then halts with status 124, as {@code timeout} does; Gradle reports that as a failed run.
 *
 * <p>The limit is {@code -PgametestMaxSeconds} (build.gradle passes it on as {@link #PROPERTY}); 0 is none, and the warm server
 * ({@link WarmRuns}), which stays up on purpose, has none. It is counted from the JVM's start, not from the mod's loading 15 to 20 s
 * later, so it stays close to {@code tools/gametest.sh}'s own clock; the dump's first line says when it fired and when the JVM began,
 * in the log's own clock, to set against the log's lines.
 */
public final class GameTestWatchdog {
    public static final String PROPERTY = "void_reclaimer.gametestMaxSeconds";
    /** The status of a run that ran past its limit: the one {@code timeout} gives. */
    public static final int EXIT_STATUS = 124;
    /** How long the dump may take before the JVM is halted without it: a JVM in a collector storm may not reach a safepoint. */
    private static final long DUMP_SECONDS = 15;
    private static final long POLL_MILLIS = 1000;

    private GameTestWatchdog() {}

    /** The limit from the property's value in seconds: none given is no limit (0); below 0 or not a number is an error. */
    static long limitSeconds(String value) {
        if (value == null || value.isBlank()) {
            return 0L;
        }
        long seconds = Long.parseLong(value.strip());
        if (seconds < 0) {
            throw new IllegalArgumentException("a limit must not be below 0: " + value);
        }
        return seconds;
    }

    /** Whether a run that began at {@code startNanos} has used up its limit at {@code nowNanos}; no limit (0) never does. */
    static boolean expired(long startNanos, long nowNanos, long limitSeconds) {
        return limitSeconds > 0 && nowNanos - startNanos >= limitSeconds * 1_000_000_000L;
    }

    /**
     * The {@link System#nanoTime} at which a JVM that began at {@code jvmStartMillis} (wall clock) began, read at {@code nowNanos} and
     * {@code nowMillis}: the watch counts from there. A start not known (0 or below) or later than now counts from now.
     */
    static long startNanos(long nowNanos, long nowMillis, long jvmStartMillis) {
        if (jvmStartMillis <= 0 || jvmStartMillis > nowMillis) {
            return nowNanos;
        }
        return nowNanos - (nowMillis - jvmStartMillis) * 1_000_000L;
    }

    /** The dump's first line: the limit, when it fired and when the JVM began, as {@code HH:mm:ss} in the log's own clock. */
    static String header(long limitSeconds, LocalTime now, LocalTime began) {
        DateTimeFormatter clock = DateTimeFormatter.ofPattern("HH:mm:ss");
        return "VR_WATCHDOG at " + now.format(clock) + ": the GameTest server ran " + limitSeconds + " s (since the JVM began at "
                + began.format(clock) + ") without ending; thread dump, then halt";
    }

    /** Starts the watch on the GameTest server, if the build gave it a limit. */
    public static void start() {
        long limit = limitSeconds(System.getProperty(PROPERTY));
        if (limit == 0 || WarmRuns.on()) {
            return;
        }
        long jvmStart = jvmStartMillis();
        long begun = startNanos(System.nanoTime(), System.currentTimeMillis(), jvmStart);
        LocalTime began = LocalTime.ofInstant(Instant.ofEpochMilli(jvmStart > 0 ? jvmStart : System.currentTimeMillis()), ZoneId.systemDefault());
        Thread dog = new Thread(() -> {
            if (watch(begun, limit, System::nanoTime, GameTestWatchdog::sleep)) {
                haltWithDump(limit, began);
            }
        }, "void_reclaimer-gametest-watchdog");
        dog.setDaemon(true);
        dog.start();
    }

    /**
     * Waits until the limit is used up, which it says by returning true. False when there is no limit, or when a sleep reports it was
     * cut short (an interrupt): the watch ends then rather than spinning on a thread whose sleeps all fail at once.
     */
    static boolean watch(long startNanos, long limitSeconds, LongSupplier nanos, BooleanSupplier sleep) {
        if (limitSeconds <= 0) {
            return false;
        }
        while (!expired(startNanos, nanos.getAsLong(), limitSeconds)) {
            if (!sleep.getAsBoolean()) {
                return false;
            }
        }
        return true;
    }

    /** When this JVM began, by the wall clock; 0 if the runtime can't say. */
    private static long jvmStartMillis() {
        try {
            return ManagementFactory.getRuntimeMXBean().getStartTime();
        } catch (RuntimeException | LinkageError e) {
            return 0L;
        }
    }

    /** Sleeps one poll; false if the thread was interrupted. */
    private static boolean sleep() {
        try {
            Thread.sleep(POLL_MILLIS);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static void haltWithDump(long limitSeconds, LocalTime began) {
        Thread killer = new Thread(() -> {
            try {
                Thread.sleep(DUMP_SECONDS * 1000);
            } catch (InterruptedException ignored) {
                // The halt below comes anyway.
            }
            Runtime.getRuntime().halt(EXIT_STATUS);
        }, "void_reclaimer-gametest-watchdog-killer");
        killer.setDaemon(true);
        killer.start();
        LocalTime now = LocalTime.now().truncatedTo(ChronoUnit.SECONDS);
        StringBuilder dump = new StringBuilder(header(limitSeconds, now, began)).append('\n');
        for (Map.Entry<Thread, StackTraceElement[]> thread : Thread.getAllStackTraces().entrySet()) {
            dump.append('"').append(thread.getKey().getName()).append("\" ").append(thread.getKey().getState()).append('\n');
            for (StackTraceElement frame : thread.getValue()) {
                dump.append("    at ").append(frame).append('\n');
            }
        }
        // The file descriptor itself, not System.err: the game wraps that in its logger, and a server stuck inside logging would hold the dump.
        PrintStream err = new PrintStream(new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8);
        err.println(dump);
        err.flush();
        Runtime.getRuntime().halt(EXIT_STATUS);
    }
}
