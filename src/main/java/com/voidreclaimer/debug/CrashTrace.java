package com.voidreclaimer.debug;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;

/**
 * One ship's last {@link #TICKS} ticks in which the crash check ({@code ship/ShipCrash}) had something to look at: its speed changed by
 * {@link #SHARE} of the safe speed or more, or the sweep of fast ships stopped it. For each: the change (speed and spin), what the sweep
 * made of it, the gate it is held against, every hull block that lost more than the gate and what it met (how fast it was closing on it
 * before and now, how much of that the stop rule counts), and what broke. Pure, so it can be tested. {@code /void_reclaimer debug crash}
 * prints it.
 */
public final class CrashTrace {
    /** How many ticks are kept. */
    public static final int TICKS = 40;
    /** How many hull blocks one tick keeps and prints; the rest are only counted. */
    public static final int BLOCKS = 12;
    /** A tick is kept when the ship's speed changed by this share of the safe speed, or by more. */
    public static final double SHARE = 0.25;

    /**
     * A hull block that lost more speed than the gate, and what it found along the way it lost it. {@code met} is null when it found
     * nothing within reach. {@code stop} is what the stop rule counts of its loss, {@code counted} that after the sweep's cap and the
     * touch test. {@code touching} is false when its box touched no block of what it met (i150), so it counted nothing.
     */
    public record Block(String own, double lost, @Nullable String met, double closingBefore, double closingNow, double stop, double counted,
            boolean counts, boolean touching) {}

    /** One tick. Filled in as the check goes: the change first, then each block, then the result. */
    public static final class Tick {
        public final long tick;
        /** How much the ship's own speed changed, and its spin's at the far side of its box, in blocks a second. */
        public final double speed;
        public final double spin;
        /** The safe speed: a change past it is looked at. */
        public final double gate;
        /** How fast the sweep of fast ships says it closed on what it stopped it against; NaN if it stopped it against nothing. */
        public final double closed;
        /** How far past its blocks it looked for what it hit, in blocks. */
        public final double reach;
        public final List<Block> blocks = new ArrayList<>();
        /** The hull blocks that lost more than the gate, kept or not. */
        public int over;
        /** The blocks that really stopped against something; the fastest one's stop is the crash speed. */
        public int contacts;
        public double crash;
        public double mass;
        public double hardest;
        /** The most blocks this speed may break, and how many the speed and mass break at most, of how many it reached. */
        public int most;
        public int limit;
        public int targets;
        public final List<String> broke = new ArrayList<>();
        public final List<String> kept = new ArrayList<>();

        public Tick(long tick, double speed, double spin, double gate, double closed, double reach) {
            this.tick = tick;
            this.speed = speed;
            this.spin = spin;
            this.gate = gate;
            this.closed = closed;
            this.reach = reach;
        }

        /** The change of speed, speed and spin together, as the check takes it before the sweep's cap. */
        public double change() {
            return speed + spin;
        }

        /** What the gate is held against: the change, or how fast the sweep says it closed if that is less. */
        public double considered() {
            return Double.isNaN(closed) ? change() : Math.min(change(), closed);
        }

        /** Whether the check went on to look for what it hit. */
        public boolean passed() {
            return considered() > gate;
        }

        /** Nothing but a change under the gate: no sweep stop, no look. */
        public boolean quiet() {
            return !passed() && Double.isNaN(closed);
        }

        public void block(Block block) {
            if (blocks.size() < BLOCKS) {
                blocks.add(block);
            }
        }
    }

    private final Deque<Tick> ticks = new ArrayDeque<>();

    public void record(Tick tick) {
        ticks.addLast(tick);
        while (ticks.size() > TICKS) {
            ticks.removeFirst();
        }
    }

    public List<Tick> ticks() {
        return List.copyOf(ticks);
    }

    /** The whole trace as lines, for chat and the log: a run of ticks that changed too little to look at is one line. */
    public List<String> lines(String name) {
        List<String> lines = new ArrayList<>();
        if (ticks.isEmpty()) {
            lines.add("Crash of " + name + ": no tick kept, its speed has not changed by a quarter of the safe speed nor been stopped by the sweep");
            return lines;
        }
        lines.add(String.format(Locale.ROOT, "Crash of %s: %d %s kept, from tick %d to tick %d, a change of speed over %.1f b/s is looked at", name,
                ticks.size(), ticks.size() == 1 ? "tick" : "ticks", ticks.peekFirst().tick, ticks.peekLast().tick, ticks.peekLast().gate));
        List<Tick> quiet = new ArrayList<>();
        for (Tick tick : ticks) {
            if (tick.quiet()) {
                quiet.add(tick);
                continue;
            }
            quietLine(quiet, lines);
            lines.addAll(tickLines(tick));
        }
        quietLine(quiet, lines);
        lines.add(totals());
        return lines;
    }

    /** Counts over the kept ticks. */
    public String totals() {
        int passed = 0;
        int contacts = 0;
        int broke = 0;
        int kept = 0;
        double most = 0.0;
        for (Tick tick : ticks) {
            passed += tick.passed() ? 1 : 0;
            contacts += tick.contacts;
            broke += tick.broke.size();
            kept += tick.kept.size();
            most = Math.max(most, tick.crash);
        }
        return String.format(Locale.ROOT, "In all: %d of %d ticks went on to look for what it hit, %d contacts, %d blocks broke%s, the hardest hit counted %.1f b/s",
                passed, ticks.size(), contacts, broke, kept > 0 ? " and " + kept + " were kept" : "", most);
    }

    private static List<String> tickLines(Tick tick) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder(String.format(Locale.ROOT, "  tick %d: changed %.1f b/s (speed %.1f, spin %.1f)", tick.tick, tick.change(),
                tick.speed, tick.spin));
        if (!Double.isNaN(tick.closed)) {
            line.append(String.format(Locale.ROOT, ", the sweep says it closed at %.1f so %.1f counts", tick.closed, tick.considered()));
        }
        if (!tick.passed()) {
            lines.add(line.append(String.format(Locale.ROOT, ", under the gate %.1f", tick.gate)).toString());
            return lines;
        }
        line.append(String.format(Locale.ROOT, ", over the gate %.1f; looked %.1f blocks past its own: %d %s lost more than that", tick.gate, tick.reach,
                tick.over, tick.over == 1 ? "hull block" : "hull blocks"));
        lines.add(line.toString());
        for (Block block : tick.blocks) {
            lines.add(blockLine(block));
        }
        if (tick.over > tick.blocks.size()) {
            lines.add("    and " + (tick.over - tick.blocks.size()) + " more hull blocks");
        }
        if (tick.contacts == 0) {
            lines.add("    no block really stopped against anything: nothing broke");
            return lines;
        }
        StringBuilder result = new StringBuilder(String.format(Locale.ROOT, "    result: %d %s, crash speed %.1f b/s, mass %.1f, hardness up to %.2f, "
                        + "may break %d of the %d blocks reached (%d at most at this speed)", tick.contacts, tick.contacts == 1 ? "contact" : "contacts",
                tick.crash, tick.mass, tick.hardest, tick.limit, tick.targets, tick.most));
        result.append("; broke ").append(tick.broke.isEmpty() ? "nothing" : String.join(", ", tick.broke));
        if (!tick.kept.isEmpty()) {
            result.append("; kept by an addon: ").append(String.join(", ", tick.kept));
        }
        lines.add(result.toString());
        return lines;
    }

    private static String blockLine(Block block) {
        if (block.met() == null) {
            return String.format(Locale.ROOT, "    hull block at %s lost %.1f: met nothing within reach", block.own(), block.lost());
        }
        if (!block.touching()) {
            return String.format(Locale.ROOT, "    hull block at %s lost %.1f: met %s, closing %.1f before and %.1f now, the stop rule counts %.1f,"
                    + " but its box touches no block of it, no contact", block.own(), block.lost(), block.met(), block.closingBefore(),
                    block.closingNow(), block.stop());
        }
        return String.format(Locale.ROOT, "    hull block at %s lost %.1f: met %s, closing %.1f before and %.1f now, the stop rule counts %.1f%s, %s", block.own(),
                block.lost(), block.met(), block.closingBefore(), block.closingNow(), block.stop(),
                Math.abs(block.counted() - block.stop()) > 1.0E-3 ? String.format(Locale.ROOT, " (%.1f after the sweep's cap)", block.counted()) : "",
                block.counts() ? "counts as a contact" : "under the gate, no contact");
    }

    private static void quietLine(List<Tick> quiet, List<String> lines) {
        if (quiet.isEmpty()) {
            return;
        }
        double low = Double.MAX_VALUE;
        double high = 0.0;
        for (Tick tick : quiet) {
            low = Math.min(low, tick.change());
            high = Math.max(high, tick.change());
        }
        Tick first = quiet.get(0);
        String changes = high - low < 0.05 ? String.format(Locale.ROOT, "%.1f", high) : String.format(Locale.ROOT, "%.1f to %.1f", low, high);
        lines.add(String.format(Locale.ROOT, "  tick %d%s: %d %s, changed %s b/s, under the gate %.1f", first.tick,
                quiet.size() == 1 ? "" : " to " + quiet.get(quiet.size() - 1).tick, quiet.size(), quiet.size() == 1 ? "tick" : "ticks", changes, first.gate));
        quiet.clear();
    }
}
