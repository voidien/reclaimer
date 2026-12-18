package com.voidreclaimer.gametest;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Random;
import java.util.function.Function;
import javax.annotation.Nullable;

/**
 * Test infrastructure only: {@code -PgametestShuffle=SEED} (system property {@code void_reclaimer.gametestShuffle};
 * {@code tools/gametest.sh --shuffle SEED}) runs a suite's batches in an order made from the seed (the owner's answer on row
 * {@code n1127e-shuffled-batch-order}). Vanilla keeps the batches in a hash map, so their order depends only on their names and a test
 * that leaves something behind for a later batch shows only when a new batch name happens to reorder them: one new batch on
 * 2026-11-27 broke two tests of other classes. A shuffle finds such a leak on purpose, and the same seed gives the same order again
 * while the set of batches is the same.
 * <p>The same seed also moves the server's first autosave ({@link #firstAutosave}, n1201h-autosave-shuffle): vanilla saves first at tick
 * 6,000 and every 6,000 ticks after, so in the usual run the same tests were always mid-tick when a save came, and a save-in-tick bug (the
 * Sable save gap behind the red CI of 2026-12-01) showed only when a change happened to move a test under it.
 */
public final class GameTestShuffle {
    private GameTestShuffle() {}

    public static final String PROPERTY = "void_reclaimer.gametestShuffle";

    /** The seed {@code property} gives, or none when it is not set. A value that is no whole number is an error, not a run in the usual order. */
    public static OptionalLong seed(@Nullable String property) {
        if (property == null || property.isBlank()) {
            return OptionalLong.empty();
        }
        try {
            return OptionalLong.of(Long.parseLong(property.trim()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("-PgametestShuffle wants a whole number for its seed, not '" + property + "'");
        }
    }

    /**
     * {@code batches} in the order {@code seed} gives: sorted by name first, so the order they came in (a hash map's) counts for nothing,
     * then shuffled by the seed.
     */
    public static <T> List<T> order(Collection<T> batches, Function<T, String> name, long seed) {
        List<T> ordered = new ArrayList<>(batches);
        ordered.sort(Comparator.comparing(name));
        Collections.shuffle(ordered, new Random(seed));
        return ordered;
    }

    /** Vanilla's autosave gap at the GameTest server's tick rate of 20, and the tick of its first autosave: 300 seconds. */
    public static final int AUTOSAVE_INTERVAL = 6000;

    /**
     * The server tick of the first autosave for {@code seed}: from 1 to {@link #AUTOSAVE_INTERVAL}, the same for the same seed. Later
     * autosaves keep vanilla's gap after it, so over runs every tick of the cycle is met. No seed is none: vanilla's tick 6,000 stays.
     */
    public static OptionalInt firstAutosave(OptionalLong seed) {
        if (seed.isEmpty()) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(1 + new Random(seed.getAsLong()).nextInt(AUTOSAVE_INTERVAL));
    }
}
