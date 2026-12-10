package com.voidreclaimer.gametest.blackholes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The spots of the catch-up GameTests' flights (n1130y-catchup-spots, 2026-12-10). Every test of a batch of
 * {@code BlackHoleCatchUpGameTests} flies a deck round the one black hole near spawn on a spot chosen by hand, and twice a spot clash broke
 * one as a race: a deck built on another's, and a deck whose player held another's landing loaded, so that landing never waited
 * (catchup-test-spot-clear, 2026-11-30). So each test writes down where its flight starts and where it is planned to land, and the test
 * that writes down a spot too near another test's of the same batch fails at once, naming both. The tests of a batch all run, so
 * whichever writes second fails, whatever order they run in.
 *
 * <p>Two distances: any two spots of two tests stay {@link #NEAR} apart, so no deck is built or lands on or by another; and a landing
 * the test needs to wait for (one whose test checks that it waited, as the deck on its circle does) stays {@link #FAR} from every other
 * spot along x and z, at any height, so nothing else loads its chunks first. The batch's thirty-odd spots round one small black hole
 * cannot all be {@link #FAR} apart, nor need to be: a landing that loads early only matters to a test that times the wait.
 */
final class CatchUpSpots {
    /** Blocks apart, along each axis, any two tests' spots must be: two chunks, well past a deck's 5 x 5 and its touching check. */
    static final double NEAR = 32;
    /**
     * Blocks apart, along x and along z, a landing that must wait and any other test's spot must be: four chunks. A forced 3 x 3 makes two
     * more chunks round it tick blocks, so a deck's chunks, its player or a held landing ready what lies within about that of them (the
     * clash of 2026-11-30 was 46 blocks off).
     */
    static final double FAR = 64;

    /** One spot a test wrote down: what it is ("start", "planned landing"), where, and whether its test needs it to wait to load. */
    record Mark(String test, String what, double x, double y, double z, boolean waits) {
        String at() {
            return String.format(Locale.ROOT, "%s's %s (%.0f, %.0f, %.0f)", test, what, x, y, z);
        }
    }

    private final Map<String, List<Mark>> batches = new HashMap<>();

    /**
     * The first spot of another test in {@code marks} too near {@code mark}, as a line naming both, or empty. A test's own spots never
     * clash: its start and its landing may lie together.
     */
    static Optional<String> clash(List<Mark> marks, Mark mark) {
        for (Mark other : marks) {
            if (other.test().equals(mark.test())) {
                continue;
            }
            double dx = Math.abs(other.x() - mark.x());
            double dz = Math.abs(other.z() - mark.z());
            if ((mark.waits() || other.waits()) && dx <= FAR && dz <= FAR) {
                Mark waiting = mark.waits() ? mark : other;
                return Optional.of(String.format(Locale.ROOT, "%s is within %.0f blocks of %s along x and z: the chunks of one can ready"
                        + " %s's landing before it waits; give one of the tests a spot of its own", mark.at(), FAR, other.at(), waiting.test()));
            }
            if (dx <= NEAR && dz <= NEAR && Math.abs(other.y() - mark.y()) <= NEAR) {
                return Optional.of(String.format(Locale.ROOT, "%s is within %.0f blocks of %s: their decks can meet;"
                        + " give one of the tests a spot of its own", mark.at(), NEAR, other.at()));
            }
        }
        return Optional.empty();
    }

    /** Writes {@code mark} down in {@code batch}, and gives the clash it makes with another test's spot there, if any. */
    synchronized Optional<String> mark(String batch, Mark mark) {
        List<Mark> marks = batches.computeIfAbsent(batch, key -> new ArrayList<>());
        Optional<String> clash = clash(marks, mark);
        marks.add(mark);
        return clash;
    }

    /** Forgets every spot, as a batch ends or a warm run begins. */
    synchronized void clear() {
        batches.clear();
    }
}
