package com.voidreclaimer.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * The spots a running batch holds loaded and the spots a test waits on to load (wait-spot-marks, 2026-12-10). A test that times a wait for
 * a chunk to load (a far shell's chunk, a catch-up's landing, a place a jump has never been) proves nothing when another test of its batch
 * has that chunk loaded already, and it shows only as a race: the catch-up's circle deck never waited in four verifies in a row
 * (2026-11-30), and a far shell test would have met "loaded already" beside another seat test (spots-far-shells). So every area
 * {@link TestAreas} forces is written down as held ({@link #holds}), a test writes down each spot it waits on ({@link #waitsOn}), and the
 * test that writes a spot within {@link #FAR} blocks along x and z of another test's, in the same level, where either is waited on, fails
 * at once, naming both, whichever runs first. Held spots never clash with each other: {@code GameTestSpotsTest} keeps cleared cubes apart.
 * Every batch starts with none ({@code GameTestBatchChunkMixin}, as it lets go of the batch before's chunks), and so does a warm run.
 */
public final class WaitSpots {
    /**
     * Blocks apart, along x and along z, a spot waited on and any other test's spot must be: four chunks. A forced 3 x 3 makes the two
     * chunks round it tick blocks and load, so a test's area readies what lies within about that of it (the catch-up clash of 2026-11-30
     * was 46 blocks off).
     */
    public static final double FAR = 64;

    /** One spot: the test, what it is, its level, where along x and z, and whether the test waits on it to load. */
    record Spot(String test, String what, String level, double x, double z, boolean waits) {
        String at() {
            return String.format(Locale.ROOT, "%s's %s (%.0f, %.0f%s)", test, what, x, z, level.equals(DEEP_SPACE) ? "" : " in " + level);
        }
    }

    private static final String DEEP_SPACE = "void_reclaimer:deep_space";

    /** The spots of one batch, as it runs. */
    static final class Book {
        private final List<Spot> spots = new ArrayList<>();

        /** Writes {@code spot} down, and gives the clash it makes with another test's spot, if any. */
        synchronized Optional<String> mark(Spot spot) {
            Optional<String> clash = clash(spots, spot);
            spots.add(spot);
            return clash;
        }

        synchronized void clear() {
            spots.clear();
        }

        synchronized int size() {
            return spots.size();
        }
    }

    private static final Book BOOK = new Book();

    static {
        WarmRuns.onBegin(BOOK::clear);
    }

    private WaitSpots() {}

    /**
     * The first spot of another test in {@code spots} that clashes with {@code spot}, as a line naming both, or empty: one of the two is
     * waited on, and they lie in one level within {@link #FAR} along x and along z. A test's own spots never clash.
     */
    static Optional<String> clash(List<Spot> spots, Spot spot) {
        for (Spot other : spots) {
            if (other.test().equals(spot.test()) || !other.level().equals(spot.level()) || !(spot.waits() || other.waits())) {
                continue;
            }
            if (Math.abs(other.x() - spot.x()) <= FAR && Math.abs(other.z() - spot.z()) <= FAR) {
                Spot waiting = spot.waits() ? spot : other;
                return Optional.of(String.format(Locale.ROOT, "a wait-spot clash in one batch: %s is within %.0f blocks of %s along x and z,"
                        + " so %s may be loaded before %s waits on it; give one of the tests a spot of its own", spot.at(), FAR, other.at(),
                        waiting.what(), waiting.test()));
            }
        }
        return Optional.empty();
    }

    /** Writes down an area the test holds loaded at {@code pos} in {@code level} ({@link TestAreas} does for each of its areas). */
    public static void holds(GameTestHelper helper, ServerLevel level, BlockPos pos, String what) {
        mark(helper, level, Vec3.atCenterOf(pos), what, false);
    }

    /** Writes down a spot whose chunk the test waits on to load (or checks is not loaded): no other test of the batch may be near it. */
    public static void waitsOn(GameTestHelper helper, ServerLevel level, Vec3 at, String what) {
        mark(helper, level, at, what, true);
    }

    /** As {@link #waitsOn(GameTestHelper, ServerLevel, Vec3, String)}, for a block. */
    public static void waitsOn(GameTestHelper helper, ServerLevel level, BlockPos pos, String what) {
        waitsOn(helper, level, Vec3.atCenterOf(pos), what);
    }

    private static void mark(GameTestHelper helper, ServerLevel level, Vec3 at, String what, boolean waits) {
        BOOK.mark(new Spot(helper.testInfo.getTestName(), what, level.dimension().location().toString(), at.x, at.z, waits))
                .ifPresent(helper::fail);
    }

    /** Forgets every spot: a new batch is starting, and the last one's chunks are let go of. */
    public static void batchStarts() {
        BOOK.clear();
    }
}
