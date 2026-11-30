package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.space.OrbitPath;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The inner band's tears replayed for a vessel that was away (black holes Phase 5, the catch-up's tides), as the live looks do it. */
class TideReplayTest {
    private static final double EDGE = 24;
    private static final double GM = 12.0 * 72 * 72;
    private static final Vec3 CENTRE = new Vec3(34410, 710, 22989);
    private static final OrbitPath.Hole HOLE = new OrbitPath.Hole(CENTRE, GM, EDGE, 2 * EDGE, 20 * EDGE);
    private static final double TEARS = 20;

    /** At its farthest pass, {@code ra} out, on an ellipse whose closest pass is {@code rp}. */
    private static OrbitMath.Flight atFarthest(double rp, double ra) {
        double a = (rp + ra) / 2;
        return new OrbitMath.Flight(CENTRE.add(0, 0, ra), new Vec3(Math.sqrt(GM * (2 / ra - 1 / a)), 0, 0));
    }

    private static TideReplay.Cursor replay(OrbitMath.Flight start, double seconds, double inset, List<TideReplay.Block> blocks) {
        OrbitPath.Path path = OrbitPath.walk(HOLE, start, seconds, OrbitPath.Limits.NONE, inset);
        return new TideReplay.Cursor(HOLE, t -> OrbitMath.advance(GM, CENTRE, start.at(), start.velocity(), t).at(), path.bandWindows(),
                blocks, TEARS);
    }

    private static double period(double rp, double ra) {
        double a = (rp + ra) / 2;
        return 2 * Math.PI * Math.sqrt(a * a * a / GM);
    }

    @Test
    void aPassFromAFarOrbitOwesAboutSevenTearsAsTheFineSumDoes() {
        double rp = 1.67 * EDGE, ra = 10 * EDGE;
        OrbitMath.Flight start = atFarthest(rp, ra);
        TideReplay.Cursor cursor = replay(start, period(rp, ra), 0, List.of(new TideReplay.Block(Vec3.ZERO, 1e9)));
        cursor.run(100_000, i -> true);
        // The same rate summed every thousandth of a second over the lap.
        double fine = 0;
        for (double t = 0; t < period(rp, ra); t += 1e-3) {
            double r = OrbitMath.advance(GM, CENTRE, start.at(), start.velocity(), t).at().distanceTo(CENTRE);
            fine += TEARS * OrbitMath.depth(r, EDGE, 2 * EDGE) * 1e-3;
        }
        assertTrue(fine > 5 && fine < 9, "about seven tears a pass: " + fine);
        assertEquals(fine, cursor.owedAdded(), 0.15 * fine, "the looks a quarter second apart owe what the fine sum does");
    }

    @Test
    void aCircleAtOneAndAHalfRadiiOwesTenTearsASecond() {
        double r = 1.5 * EDGE;
        OrbitMath.Flight start = new OrbitMath.Flight(CENTRE.add(r, 0, 0), new Vec3(0, 0, Math.sqrt(GM / r)));
        TideReplay.Cursor cursor = replay(start, 10, 0, List.of(new TideReplay.Block(Vec3.ZERO, 1e9)));
        cursor.run(100_000, i -> true);
        assertEquals(100, cursor.owedAdded(), 1e-6, "half way through the band, 20 tears a second at the deepest make 10");
    }

    @Test
    void aBlockOnePassCannotPayForHoldsOnEveryPass() {
        double rp = 1.67 * EDGE, ra = 10 * EDGE;
        OrbitMath.Flight start = atFarthest(rp, ra);
        TideReplay.Cursor one = replay(start, period(rp, ra), 0, List.of(new TideReplay.Block(Vec3.ZERO, 1e9)));
        one.run(100_000, i -> true);
        double cost = one.owedAdded() * 1.1;
        TideReplay.Cursor hundred = replay(start, 100 * period(rp, ra), 0, List.of(new TideReplay.Block(Vec3.ZERO, cost)));
        hundred.run(1_000_000, i -> true);
        assertFalse(hundred.broken(0), "a block costing more than a pass owes is broken after 100 passes: nothing is carried between them");
        TideReplay.Cursor softer = replay(start, 3 * period(rp, ra), 0, List.of(new TideReplay.Block(Vec3.ZERO, one.owedAdded() * 0.9)));
        softer.run(1_000_000, i -> true);
        assertTrue(softer.broken(0), "one a pass can pay for is broken");
    }

    @Test
    void aBlockThatLeavesTheBandEachLapIsOwedNothingAcrossTheGap() {
        // A circle 60 b out, its one block 20 b to one side: in the band for part of each lap, out for the rest, inside one long span.
        double r = 60;
        OrbitMath.Flight start = new OrbitMath.Flight(CENTRE.add(r, 0, 0), new Vec3(0, 0, Math.sqrt(GM / r)));
        Vec3 side = new Vec3(-20, 0, 0);
        double lap = 2 * Math.PI * r / Math.sqrt(GM / r);
        TideReplay.Cursor one = replay(start, lap, 25, List.of(new TideReplay.Block(side, 1e9)));
        one.run(100_000, i -> true);
        assertTrue(one.owedAdded() > 0, "it is in the band for part of the lap");
        TideReplay.Cursor twenty = replay(start, 20 * lap, 25, List.of(new TideReplay.Block(side, one.owedAdded() * 1.1)));
        twenty.run(1_000_000, i -> true);
        assertFalse(twenty.broken(0), "out of the band, a look owes nothing after: it holds over 20 laps");
    }

    @Test
    void aLookBreaksAtMostSixtyFourAndDropsTheWholeTearsLeft() {
        double r = 1.5 * EDGE;
        OrbitMath.Flight start = new OrbitMath.Flight(CENTRE.add(r, 0, 0), new Vec3(0, 0, Math.sqrt(GM / r)));
        List<TideReplay.Block> blocks = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            blocks.add(new TideReplay.Block(Vec3.ZERO, 1));
        }
        OrbitPath.Path path = OrbitPath.walk(HOLE, start, 10, OrbitPath.Limits.NONE, 0);
        // 1,000 tears a second at the deepest, half way in: 125 a look.
        TideReplay.Cursor cursor = new TideReplay.Cursor(HOLE, t -> OrbitMath.advance(GM, CENTRE, start.at(), start.velocity(), t).at(),
                path.bandWindows(), blocks, 1000);
        assertEquals(64, cursor.run(1, i -> true), "a look breaks 64 at most");
        assertEquals(64, cursor.run(1, i -> true), "and the 61 whole tears left are dropped, not carried: the next look breaks 64 again");
        assertEquals(64, cursor.run(1, i -> true));
        assertEquals(8, cursor.run(1, i -> true), "the last 8");
    }

    @Test
    void aBlockKeptCostsNothingAndTheNextIsBroken() {
        double r = 1.5 * EDGE;
        OrbitMath.Flight start = new OrbitMath.Flight(CENTRE.add(r, 0, 0), new Vec3(0, 0, Math.sqrt(GM / r)));
        List<TideReplay.Block> blocks = List.of(new TideReplay.Block(new Vec3(-1, 0, 0), 1), new TideReplay.Block(Vec3.ZERO, 1));
        TideReplay.Cursor cursor = replay(start, 0.5, 0, blocks);
        int broken = cursor.run(100, i -> i != 0);
        assertFalse(cursor.broken(0), "the nearest was kept");
        assertTrue(cursor.broken(1) && broken == 1, "and the next was broken with the tears it did not cost");
    }

    @Test
    void aReplayRunALookAtATimeBreaksWhatOneRunDoes() {
        double rp = 1.25 * EDGE, ra = 5 * EDGE;
        OrbitMath.Flight start = atFarthest(rp, ra);
        List<TideReplay.Block> blocks = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            blocks.add(new TideReplay.Block(new Vec3((i % 5) - 2, 0, (i / 5) - 3), 1 + (i % 3)));
        }
        List<Integer> whole = new ArrayList<>();
        replay(start, 3 * period(rp, ra), 4, blocks).run(1_000_000, i -> whole.add(i));
        List<Integer> sliced = new ArrayList<>();
        TideReplay.Cursor cursor = replay(start, 3 * period(rp, ra), 4, blocks);
        while (!cursor.done()) {
            cursor.run(1, i -> sliced.add(i));
        }
        assertTrue(!whole.isEmpty(), "the band breaks some of a hull that dips to 1.25 r");
        assertEquals(whole, sliced, "the same blocks in the same order, a look a call");
    }

    /**
     * The orbit catch-up replays a tick at a time (n1129k-wake-tide-rate): a tick breaks no more than one look may, 64, stopping after the
     * first look that breaks anything, and ticks in a row break what one run does, in the same order, each told its block's distance from
     * the black hole's middle at its look, inside the band.
     */
    @Test
    void aTickBreaksNoMoreThanOneLookAndTicksInARowBreakWhatOneRunDoes() {
        // Its hull, at most 6.5 blocks from its middle, keeps outside the edge at the closest pass.
        double rp = 1.5 * EDGE, ra = 5 * EDGE;
        OrbitMath.Flight start = atFarthest(rp, ra);
        List<TideReplay.Block> blocks = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            blocks.add(new TideReplay.Block(new Vec3((i % 10) - 4.5, (i / 100) - 1, ((i / 10) % 10) - 4.5), 1));
        }
        OrbitPath.Path path = OrbitPath.walk(HOLE, start, 3 * period(rp, ra), OrbitPath.Limits.NONE, 8);
        List<Integer> whole = new ArrayList<>();
        new TideReplay.Cursor(HOLE, t -> OrbitMath.advance(GM, CENTRE, start.at(), start.velocity(), t).at(), path.bandWindows(), blocks, 1000)
                .run(1_000_000, i -> whole.add(i));
        TideReplay.Cursor cursor = new TideReplay.Cursor(HOLE, t -> OrbitMath.advance(GM, CENTRE, start.at(), start.velocity(), t).at(),
                path.bandWindows(), blocks, 1000);
        List<Integer> ticked = new ArrayList<>();
        int ticks = 0;
        int most = 0;
        while (!cursor.done() && ticks < 100_000) {
            int broken = cursor.tick(CatchUpTides.LOOKS, (index, distance) -> {
                assertTrue(distance < HOLE.innerBand() && distance > EDGE, "block " + index + " was torn " + distance + " from the middle");
                return ticked.add(index);
            });
            most = Math.max(most, broken);
            ticks++;
        }
        assertTrue(whole.size() > 64, "the band breaks only " + whole.size() + " blocks, too few to read the cap by");
        assertTrue(most <= 64, "a tick broke " + most + " blocks, more than a look may");
        assertEquals(whole, ticked, "the same blocks in the same order, a tick at a time");
    }
}
