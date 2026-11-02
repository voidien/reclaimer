package com.voidreclaimer.gametest;

import java.util.Arrays;
import java.util.Locale;

/**
 * Picks GameTests by name for {@code ./gradlew runGameTestServer -PgametestFilter=<terms>}. Terms are separated by
 * commas; a test runs when its class name or method name contains any term, ignoring case. A test that spans a restart
 * only makes sense in its place in {@code tools/restart-test.sh}, so it runs only when a term names its phase.
 */
public final class GameTestFilter {
    public static final String PROPERTY = "void_reclaimer.gametestFilter";
    public static final String SKIP_SAVES_PROPERTY = "void_reclaimer.gametestSkipChunkSaves";
    public static final String TICK_RATE_PROPERTY = "void_reclaimer.gametestTickRate";
    private static final String BEFORE_RESTART = "beforerestart";
    private static final String AFTER_RESTART = "afterrestart";
    private static final boolean SKIP_SAVES = skipsChunkSaves(Boolean.getBoolean(SKIP_SAVES_PROPERTY), System.getProperty(PROPERTY));
    private static final long TICK_NANOS = tickNanos(System.getProperty(TICK_RATE_PROPERTY));

    private GameTestFilter() {}

    /** Whether the test should be registered, with {@code filter} possibly null or blank for a full run. */
    public static boolean registers(String filter, String className, String methodName) {
        String method = methodName.toLowerCase(Locale.ROOT);
        boolean none = filter == null || filter.isBlank();
        if (method.endsWith(BEFORE_RESTART) || method.endsWith(AFTER_RESTART)) {
            return !none && Arrays.stream(filter.split(",")).map(term -> term.strip().toLowerCase(Locale.ROOT)).anyMatch(method::equals);
        }
        return none || matches(filter, className, methodName);
    }

    /** Whether this run writes no chunks and ends at its summary (GameTestChunkSaveMixin, GameTestQuickExitMixin). */
    public static boolean skipsChunkSaves() {
        return SKIP_SAVES;
    }

    /** How long a tick of this run lasts, or 0 for as fast as it can go, which is how a GameTest server runs (GameTestChunkTasksMixin). */
    public static long tickNanos() {
        return TICK_NANOS;
    }

    /** A rate in ticks a second, as {@code tools/gametest.sh --tick-rate} gives it. A rate nobody can have meant stops the run. */
    static long tickNanos(String rate) {
        if (rate == null || rate.isBlank()) {
            return 0L;
        }
        int perSecond = Integer.parseInt(rate.strip());
        if (perSecond <= 0) {
            throw new IllegalArgumentException("a tick rate must be above 0: " + rate);
        }
        return 1_000_000_000L / perSecond;
    }

    /** Whether this JVM is a GameTest run at all: the build sets the property, to true or false, only on those. */
    public static boolean isTestRun() {
        return System.getProperty(SKIP_SAVES_PROPERTY) != null;
    }

    /**
     * Whether each batch of tests lets go of the chunks the last one forced (GameTestBatchChunkMixin). Not for a test that spans a
     * restart: what is forced is part of what it saves, and it asks for its own chunks.
     */
    public static boolean releasesChunks() {
        return isTestRun() && releasesChunks(System.getProperty(PROPERTY));
    }

    static boolean releasesChunks(String filter) {
        return filter == null || !filter.toLowerCase(Locale.ROOT).contains("restart");
    }

    /** A test that spans a restart needs the real save, however the run was asked for. */
    static boolean skipsChunkSaves(boolean asked, String filter) {
        return asked && (filter == null || !filter.toLowerCase(Locale.ROOT).contains("restart"));
    }

    public static boolean matches(String filter, String className, String methodName) {
        String cls = className.toLowerCase(Locale.ROOT);
        String method = methodName.toLowerCase(Locale.ROOT);
        return Arrays.stream(filter.split(","))
                .map(term -> term.strip().toLowerCase(Locale.ROOT))
                .filter(term -> !term.isEmpty())
                .anyMatch(term -> cls.contains(term) || method.contains(term));
    }
}
