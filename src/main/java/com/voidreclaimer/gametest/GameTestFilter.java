package com.voidreclaimer.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Picks GameTests by name for {@code ./gradlew runGameTestServer -PgametestFilter=<terms>}. Terms are separated by
 * commas; a test runs when its class name or method name contains any term, ignoring case. A test that spans a restart
 * only makes sense in its place in {@code tools/restart-test.sh}, so it runs only when a term names its phase. A benchmark (a method
 * ending {@code Bench}, such as {@code ShipCostBench}) measures rather than checks and takes minutes, so it runs only when a term names
 * it or is {@code bench}: never in a full run or CI.
 */
public final class GameTestFilter {
    public static final String PROPERTY = "void_reclaimer.gametestFilter";
    public static final String SKIP_SAVES_PROPERTY = "void_reclaimer.gametestSkipChunkSaves";
    public static final String TICK_RATE_PROPERTY = "void_reclaimer.gametestTickRate";
    public static final String CHUNK_DELAY_PROPERTY = "void_reclaimer.gametestChunkDelay";
    public static final String ENTITY_DELAY_PROPERTY = "void_reclaimer.gametestEntityDelay";
    public static final String LANE_PROPERTY = "void_reclaimer.gametestLane";
    /** The batch of a {@code @GameTest} that names none (the annotation's own default). */
    public static final String DEFAULT_BATCH = "defaultBatch";
    private static final String BEFORE_RESTART = "beforerestart";
    private static final String AFTER_RESTART = "afterrestart";
    private static final String BENCH = "bench";
    private static final boolean SKIP_SAVES = skipsChunkSaves(Boolean.getBoolean(SKIP_SAVES_PROPERTY), System.getProperty(PROPERTY));
    private static final long TICK_NANOS = tickNanos(System.getProperty(TICK_RATE_PROPERTY));
    private static final int CHUNK_DELAY = chunkDelay(System.getProperty(CHUNK_DELAY_PROPERTY));
    private static final int ENTITY_DELAY = chunkDelay(System.getProperty(ENTITY_DELAY_PROPERTY));

    private GameTestFilter() {}

    /** Whether the test should be registered, with {@code filter} possibly null or blank for a full run. */
    public static boolean registers(String filter, String className, String methodName) {
        String method = methodName.toLowerCase(Locale.ROOT);
        boolean none = filter == null || filter.isBlank();
        if (method.endsWith(BEFORE_RESTART) || method.endsWith(AFTER_RESTART)) {
            return !none && Arrays.stream(filter.split(",")).map(term -> term.strip().toLowerCase(Locale.ROOT)).anyMatch(method::equals);
        }
        if (method.endsWith(BENCH)) {
            return !none && Arrays.stream(filter.split(",")).map(term -> term.strip().toLowerCase(Locale.ROOT)).anyMatch(term -> term.equals(method) || term.equals(BENCH));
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

    /** How many ticks this run holds chunks back, or 0 (GameTestChunkDelayMixin, GameTestPlotDelayMixin). */
    public static int chunkDelay() {
        return CHUNK_DELAY;
    }

    /**
     * How many ticks this run holds a world chunk's block entities back from ticking after they are first asked to, or 0
     * (GameTestPlotDelayMixin; {@code tools/gametest.sh --entity-delay}): as a chunk whose entities are still loading on the IO worker,
     * which a busy runner shows for hundreds of ticks, though the level already says it ticks entities.
     */
    public static int entityDelay() {
        return ENTITY_DELAY;
    }

    /** Whether the chunk tasks of tick {@code tick} wait for a later one (GameTestChunkDelayMixin). Always false unless a run asks. */
    public static boolean chunkTasksWait(int tick) {
        return chunkTasksWait(CHUNK_DELAY, tick);
    }

    static boolean chunkTasksWait(int delay, int tick) {
        return delay > 1 && tick % delay != 0;
    }

    /** A delay in ticks, as {@code tools/gametest.sh --chunk-delay} gives it. As with a tick rate, one nobody can have meant stops the run. */
    static int chunkDelay(String ticks) {
        if (ticks == null || ticks.isBlank()) {
            return 0;
        }
        int delay = Integer.parseInt(ticks.strip());
        if (delay <= 0) {
            throw new IllegalArgumentException("a chunk delay must be above 0: " + ticks);
        }
        return delay;
    }

    /** Whether this JVM is a GameTest run at all: the build sets the property, to true or false, only on those. */
    public static boolean isTestRun() {
        return System.getProperty(SKIP_SAVES_PROPERTY) != null;
    }

    /**
     * Whether {@code ChunkMap} leaves this chunk unsaved (GameTestChunkSaveMixin): every chunk on a run that skips saves, and on any other
     * GameTest run a chunk still being generated ({@code whole} false), which no test touches and the generator makes again the same way.
     * Never in a player's game, which is no test run: {@code TestHooksOffInANormalGameTest} checks it.
     *
     * <p>A whole chunk a test named with {@link #keepSaving} is saved even on a run that skips saves, so an in-process reload
     * ({@code VesselReloads}) reads back what the test set in it, not what the generator makes.
     */
    public static boolean skipsChunkSave(boolean whole, long chunk) {
        return skipsChunkSave(SKIP_SAVES, isTestRun(), whole, KEPT.contains(chunk));
    }

    static boolean skipsChunkSave(boolean skipsSaves, boolean testRun, boolean whole, boolean kept) {
        return skipsSaves && !(whole && kept) || testRun && !whole;
    }

    /** The chunks (by {@code ChunkPos.toLong()}, in any level) saved even on a run that skips saves: a test reloads them in process. */
    private static final java.util.Set<Long> KEPT = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * Saves the chunk at {@code chunk} from now to the end of the run, on a run that skips saves too (the known issue
     * gametest-reload-world-chunk, fixed 2026-12-19): call it before letting go of the chunk for an in-process reload. Kept for the run, as
     * a later reload of the same spot wants it again and one chunk's writes cost nothing; a position in any level, as a test's spot is apart.
     */
    public static void keepSaving(long chunk) {
        KEPT.add(chunk);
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

    /**
     * The terms of {@code filter} that pick none of the tests this suite registered, each test given as its class and method name. Such a
     * term, naming a test of the other suite or misspelled, was left out without a word while another term ran its tests: a fault run
     * named a test that never ran (2026-11-30). The run logs each one ({@code VR_FILTER_NO_MATCH}), {@code tools/gametest.sh} fails
     * on it and {@code tools/fault.py}'s baseline stops (n1130l-filter-term-matches-nothing). A blank filter has none.
     */
    public static List<String> unmatched(String filter, Collection<Map.Entry<String, String>> tests) {
        List<String> none = new ArrayList<>();
        if (filter == null || filter.isBlank()) {
            return none;
        }
        for (String raw : filter.split(",")) {
            String term = raw.strip();
            if (!term.isEmpty() && tests.stream().noneMatch(test -> registers(term, test.getKey(), test.getValue()))) {
                none.add(term);
            }
        }
        return none;
    }

    public static boolean matches(String filter, String className, String methodName) {
        String cls = className.toLowerCase(Locale.ROOT);
        String method = methodName.toLowerCase(Locale.ROOT);
        return Arrays.stream(filter.split(","))
                .map(term -> term.strip().toLowerCase(Locale.ROOT))
                .filter(term -> !term.isEmpty())
                .anyMatch(term -> cls.contains(term) || method.contains(term));
    }

    /**
     * Whether a test belongs to this run's lane. A lane is {@code "N/M"}: the Nth of M parts that a full run is cut into, to run side by
     * side in as many checkouts (the restart tests of {@code tools/ci-local.sh} already run so). Null or blank is the whole suite.
     * A batch is kept whole: its tests (and its {@code @BeforeBatch} and {@code @AfterBatch}, which share its config values and its
     * order) all fall to one lane, by the batch's name. The tests of the default batch, which are many and run side by side anyway, fall
     * to a lane by their class, so the lanes are about even. The lane is the same on every run and every machine: a hash of the key.
     */
    public static boolean inLane(String lane, String batch, String className) {
        if (lane == null || lane.isBlank()) {
            return true;
        }
        int[] parts = parseLane(lane);
        String key = batch == null || batch.isBlank() || batch.equals(DEFAULT_BATCH) ? className : batch;
        return laneOf(key, parts[1]) == parts[0];
    }

    /** {@code "N/M"} as {N, M}. A lane nobody can have meant stops the run, as a bad tick rate does. */
    static int[] parseLane(String lane) {
        String[] parts = lane.strip().split("/");
        try {
            if (parts.length == 2) {
                int index = Integer.parseInt(parts[0].strip());
                int of = Integer.parseInt(parts[1].strip());
                if (index >= 1 && index <= of) {
                    return new int[] {index, of};
                }
            }
        } catch (NumberFormatException ignored) {
            // falls through to the message
        }
        throw new IllegalArgumentException("a lane is N/M with N from 1 to M: " + lane);
    }

    /**
     * The lane, 1 to {@code lanes}, that a key falls to: {@link String#hashCode} is fixed by the language, so the cut is the same on every
     * JVM. Over the suite's own names (2026-11-24) two lanes held 1,017 and 1,063 of 2,080 tests, three held 655, 679 and 746.
     */
    static int laneOf(String key, int lanes) {
        return Math.floorMod(key.hashCode(), lanes) + 1;
    }
}
