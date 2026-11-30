package com.voidreclaimer.blackhole;

import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.space.OrbitPath;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.IntPredicate;
import net.minecraft.world.phys.Vec3;

/**
 * What a black hole's inner band would have torn off a vessel while it was away, replayed as the live looks do it ({@link BlackHoleTides}:
 * a look every quarter of a second, its tears owed by the depth of the vessel's nearest block, spent nearest block first by
 * {@link TideMath#spend}, at most {@link BlackHoleTides#MOST} broken a look). Each span the path spends in the band is replayed from its
 * start, with nothing owed carried from one span to the next, as a live vessel leaving the band carries none: a hard block a pass cannot
 * pay for holds on every pass. The vessel keeps its orientation while away (n1129j-catchup-spin: only its place moves), so each block
 * stays at its offset from the middle. A cursor, so the catch-up can replay one look a tick. Pure (black holes Phase 5, the catch-up's
 * tides, n1129j-catchup-unsafe: losses and all).
 */
public final class TideReplay {
    private TideReplay() {}

    /** The live looks' spacing, in seconds: every {@link BlackHoleTides#EVERY} ticks. */
    static final double LOOK = BlackHoleTides.EVERY / 20.0;
    /** How many blocks in line a look asks at most, as the live look does. */
    static final int ASKED = 4 * BlackHoleTides.MOST;

    /** One block of the vessel: its middle's offset from the vessel's middle, in world axes, and its cost in tears ({@link TideMath#cost}). */
    public record Block(Vec3 offset, double cost) {}

    /** What breaks a block a look's tears pay for. */
    @FunctionalInterface
    public interface Breaks {
        /**
         * Breaks block {@code index} (by its place in the vessel's blocks), whose middle lies {@code distance} from the black hole's at
         * the look: false means it was kept (an addon kept it), which costs nothing, and the next is tried.
         */
        boolean test(int index, double distance);
    }

    /** A replay in progress, which goes on from where it stopped. */
    public static final class Cursor {
        private final OrbitPath.Hole hole;
        private final DoubleFunction<Vec3> middleAt;
        private final List<OrbitPath.Window> windows;
        private final List<Block> blocks;
        private final boolean[] gone;
        private final double perSecond;
        private int window;
        private int look;
        private double owed;
        private double owedAdded;

        /**
         * A replay round {@code hole} of the path whose middle is at {@code middleAt.apply(seconds)}, over its spans in the band
         * ({@code windows}, in order), of a vessel of {@code blocks}, at {@code perSecond} tears a second at the deepest.
         */
        public Cursor(OrbitPath.Hole hole, DoubleFunction<Vec3> middleAt, List<OrbitPath.Window> windows, List<Block> blocks, double perSecond) {
            this.hole = hole;
            this.middleAt = middleAt;
            this.windows = List.copyOf(windows);
            this.blocks = List.copyOf(blocks);
            this.gone = new boolean[blocks.size()];
            this.perSecond = perSecond;
        }

        /** Whether every look has been replayed. */
        public boolean done() {
            return window >= windows.size();
        }

        /** Every tear owed so far, spent or not: what the band would have done, for a readout. */
        public double owedAdded() {
            return owedAdded;
        }

        /** Whether block {@code index} has been broken. */
        public boolean broken(int index) {
            return gone[index];
        }

        /**
         * Replays at most {@code looks} more looks, asking {@code breaks} to break each block the owed can pay for (by its index in the
         * vessel's blocks): false means it was kept (an addon kept it), which costs nothing, and the next is tried. Returns how many
         * were broken.
         */
        public int run(int looks, IntPredicate breaks) {
            return run(looks, (index, distance) -> breaks.test(index));
        }

        /** As {@link #run(int, IntPredicate)}, telling {@code breaks} how far each block lies from the black hole at its look. */
        public int run(int looks, Breaks breaks) {
            int broken = 0;
            for (int n = 0; n < looks && !done(); n++) {
                OrbitPath.Window span = windows.get(window);
                double at = span.from() + look * LOOK;
                if (at >= span.to()) {
                    // The span is over: as a live vessel leaving the band, it carries nothing owed to the next.
                    window++;
                    look = 0;
                    owed = 0;
                    n--;
                    continue;
                }
                broken += lookAt(middleAt.apply(at), breaks);
                look++;
            }
            return broken;
        }

        /**
         * One tick of the orbit catch-up's replay (the owner's n1129k-wake-tide-rate: no more blocks a tick than a live look breaks):
         * looks until one breaks anything, or {@code looks} have been looked at, whichever is first; looks that break nothing (outside the
         * band, or owing too little yet) cost no blocks. At most {@link BlackHoleTides#MOST} broken. Returns how many were broken.
         */
        public int tick(int looks, Breaks breaks) {
            int broken = 0;
            for (int n = 0; n < looks && broken == 0 && !done(); n++) {
                broken += run(1, breaks);
            }
            return broken;
        }

        private int lookAt(Vec3 middle, Breaks breaks) {
            List<double[]> inBand = new ArrayList<>();
            for (int i = 0; i < blocks.size(); i++) {
                if (gone[i]) {
                    continue;
                }
                double distance = middle.add(blocks.get(i).offset()).distanceTo(hole.centre());
                if (distance < hole.innerBand()) {
                    inBand.add(new double[] {distance, i});
                }
            }
            if (inBand.isEmpty()) {
                owed = 0;
                return 0;
            }
            inBand.sort(Comparator.comparingDouble(one -> one[0]));
            double added = perSecond * OrbitMath.depth(inBand.get(0)[0], hole.edge(), hole.innerBand()) * LOOK;
            owed += added;
            owedAdded += added;
            int[] broken = {0};
            TideMath.Spent spent = TideMath.spend(owed, Math.min(inBand.size(), ASKED), i -> blocks.get((int) inBand.get(i)[1]).cost(), i -> {
                int index = (int) inBand.get(i)[1];
                if (!breaks.test(index, inBand.get(i)[0])) {
                    return false;
                }
                gone[index] = true;
                broken[0]++;
                return true;
            }, BlackHoleTides.MOST, () -> false);
            owed = spent.owed();
            return broken[0];
        }
    }
}
