package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SweepTraceTest {
    private static SweepTrace.Step open(long tick, int index) {
        SweepTrace.Step step = new SweepTrace.Step(tick, index, 200.0);
        step.fast = true;
        step.passes = 1;
        step.micros = 6;
        return step;
    }

    @Test
    void itKeepsOnlyTheLastSteps() {
        SweepTrace trace = new SweepTrace();
        for (int i = 0; i < SweepTrace.STEPS + 10; i++) {
            trace.record(open(100 + i / 2, i % 2));
        }
        List<SweepTrace.Step> steps = trace.steps();
        assertEquals(SweepTrace.STEPS, steps.size());
        assertEquals(105, steps.get(0).tick, "the oldest ten went");
    }

    @Test
    void aRunOfOpenSpaceIsOneLineAndAMeetingIsItsOwn() {
        SweepTrace trace = new SweepTrace();
        for (int i = 0; i < 6; i++) {
            trace.record(open(100 + i / 2, i % 2));
        }
        SweepTrace.Step met = open(103, 0);
        met.worldBoxes = 3;
        met.passes = 2;
        met.events.add(new SweepTrace.Slowed(1, "the world", 0.43, 0.44));
        met.unchanged = 1;
        met.share = 0.44;
        met.held = 112.0;
        met.given = 112.0;
        trace.record(met);
        SweepTrace.Step stop = open(103, 1);
        stop.events.add(new SweepTrace.Stopped(1, "the world", 199.6, 199.6));
        stop.after = 0.4;
        trace.record(stop);
        trace.record(open(104, 0));
        List<String> lines = trace.lines("deck", 2);
        String text = String.join("\n", lines);
        assertEquals(6, lines.size(), text);
        assertTrue(lines.get(0).contains("9 steps kept, from tick 100.0 to tick 104.0, Sable 2 steps a tick"), text);
        assertTrue(lines.get(1).contains("tick 100.0 to tick 102.1: 6 steps, nothing met, 200.0 b/s, 1 pass"), text);
        assertTrue(lines.get(2).contains("pass 1 met the world 0.43 through, goes 0.440 of its step; 1 met with no change; 2 passes"), text);
        assertTrue(lines.get(2).contains("after: 112.0 held back, 112.0 given back, a contact took 0.0"), text);
        assertTrue(lines.get(3).contains("pass 1 stopped against the world, closing 199.6, lost 199.6") && lines.get(3).contains("set out at 0.4"), text);
        assertTrue(lines.get(4).contains("tick 104.0: 1 step, nothing met"), text);
        assertTrue(lines.get(5).contains("9 fast, slowed 1 (to 0.440 of a step at least), stopped 1, pushed 0, 1 met with no change, passes up to 2"), text);
    }

    @Test
    void aShipPushedByAFastOneIsKeptThoughSlow() {
        SweepTrace trace = new SweepTrace();
        SweepTrace.Step pushed = new SweepTrace.Step(50, 1, 0.0);
        pushed.events.add(new SweepTrace.Pushed(1, "rammer", 100.0));
        trace.record(pushed);
        String text = String.join("\n", trace.lines("hit", 2));
        assertTrue(text.contains("tick 50.1: 0.0 b/s, not fast; pass 1 pushed by rammer, 100.0"), text);
        assertTrue(text.contains("0 fast, slowed 0 (to 1.000 of a step at least), stopped 0, pushed 1"), text);
    }

    @Test
    void passesRunningOutAreNeverAQuietStep() {
        SweepTrace trace = new SweepTrace();
        SweepTrace.Step out = open(60, 0);
        out.passes = 8;
        out.ranOut = true;
        trace.record(out);
        List<String> lines = trace.lines("deck", 2);
        String text = String.join("\n", lines);
        assertTrue(lines.get(1).contains("tick 60.0: 200.0 b/s") && lines.get(1).contains("8 passes") && lines.get(1).contains("RAN OUT of passes still changing"), text);
        assertTrue(lines.get(2).contains("RAN OUT of passes in 1 steps"), text);
    }

    /** n1117a-sweep-turn-lines and n1117a-sweep-branch: a turn stop is its own line, with the spin it changed, its energy and the way it was done. */
    @Test
    void aTurnStopSaysWhatItChangedAndWhichWayItWasDone() {
        SweepTrace trace = new SweepTrace();
        SweepTrace.Step weighed = open(70, 0);
        weighed.events.add(new SweepTrace.Turned(1, "the world", 8.9, Math.toRadians(-90.0), 0.0, Math.toRadians(30.0), 812.0, 301.5, 5.4, true, true, false));
        trace.record(weighed);
        SweepTrace.Step smallest = open(70, 1);
        smallest.events.add(new SweepTrace.Turned(1, "the world", 2.0, 0.0, Math.toRadians(12.0), 0.0, Double.NaN, Double.NaN, 0.04, false, false, true));
        trace.record(smallest);
        List<String> lines = trace.lines("deck", 2);
        String text = String.join("\n", lines);
        assertTrue(lines.get(1).contains("pass 1 turn-stopped against the world, closing 8.9, spin changed by x -90.0, y 0.0, z 30.0 °/s, turning energy 812.0 to 301.5"), text);
        assertTrue(lines.get(1).contains("weighed by its inertia (the smallest change would have added energy), its furthest block swung 5.4 b/s: looked at again, under the crash's gate"), text);
        assertTrue(lines.get(2).contains("spin changed by x 0.0, y 12.0, z 0.0 °/s; the smallest change of spin, its furthest block swung 0.0 b/s: settled, counts as a turn stop for the crash"), text);
        assertTrue(!lines.get(2).contains("turning energy"), "no energy without a mass tracker: " + text);
        assertTrue(lines.get(3).contains("2 turn stops"), text);
    }

    private static final double STEP = 1.0 / 40.0;
    private static final double SAFE = 5.0 / 6.0;

    /** A fast step with its reason left: Sable's two steps a tick, the safe step of the speed limit, {@code spin} rad/s at {@code reach} blocks. */
    private static SweepTrace.Step explained(long tick, int index, double speed, double spin, double reach) {
        SweepTrace.Step step = new SweepTrace.Step(tick, index, speed);
        step.fast = true;
        step.passes = 1;
        step.seconds = STEP;
        step.safeStep = SAFE;
        step.spin = spin;
        step.reach = reach;
        step.reachMeasured = true;
        step.ownBoxes = 4;
        step.pieces = 9;
        return step;
    }

    /** n1116z-debug-sweep-why: a ship swept for its speed says so, with how far the step takes it past what is safe. */
    @Test
    void aShipSweptForItsSpeedSaysSo() {
        SweepTrace.Step step = explained(80, 1, 200.0, 0.0, 6.0);
        assertTrue(step.bySpeed() && !step.byTurnAlone() && !step.afterAStop());
        String why = step.why();
        assertTrue(why.startsWith("fast by its speed: 200.0 b/s goes 5.00 blocks a step, past the 0.83 that is safe"), why);
        assertTrue(!why.contains("its spin"), "a ship that does not turn has no spin to tell of: " + why);
        assertTrue(why.endsWith("its 4 boxes are swept as 9 pieces"), why);
    }

    /** A spin-gravity ring sits still and is swept every step: its furthest block is what is fast. */
    @Test
    void aShipSweptForItsTurnAloneSaysSoAndWhatItsFurthestBlockDoes() {
        SweepTrace.Step step = explained(80, 1, 0.4, 3.0, 20.0);
        assertTrue(!step.bySpeed() && step.byTurnAlone() && !step.afterAStop());
        String why = step.why();
        assertTrue(why.startsWith("fast by its turn alone: its speed 0.4 b/s goes 0.01 blocks a step, under the 0.83 that is safe, but its spin 3.00 rad/s "
                + "at a reach of 20.0 blocks moves its furthest block 60.0 b/s, 1.51 blocks a step with its speed"), why);
    }

    @Test
    void aShipFastByBothSaysItsSpeedFirstAndWhatItsTurnAdds() {
        SweepTrace.Step step = explained(80, 1, 100.0, 2.0, 10.0);
        step.reachMeasured = false;
        assertTrue(step.bySpeed() && !step.byTurnAlone());
        assertTrue(step.why().contains("; its spin 2.00 rad/s at a reach of 10.0 blocks at most adds up to 20.0 b/s at its furthest block"), step.why());
    }

    @Test
    void aShipSlowAtTheStartAndSweptOnlyAfterAStopSaysThat() {
        SweepTrace.Step step = explained(80, 1, 1.0, 0.2, 5.0);
        assertTrue(!step.bySpeed() && !step.byTurnAlone() && step.afterAStop());
        assertTrue(step.why().startsWith("swept after a stop changed its speed: it set out at 1.0 b/s and turned its furthest block 1.0 b/s, 0.05 blocks a step, "
                + "under the 0.83 that is safe"), step.why());
    }

    @Test
    void justUnderTheSafeStepIsNotFastAndOnePieceIsNotPlural() {
        SweepTrace.Step step = explained(80, 1, 33.0, 0.0, 0.0);
        assertTrue(!step.bySpeed() && !step.byTurnAlone() && step.afterAStop(), "0.825 blocks a step is not past the 0.83 that is safe");
        SweepTrace.Step over = explained(80, 1, 34.0, 0.0, 0.0);
        assertTrue(over.bySpeed(), "0.85 blocks a step is");
        step.ownBoxes = 1;
        step.pieces = 1;
        assertTrue(step.why().endsWith("its 1 box is swept as 1 piece"), step.why());
    }

    @Test
    void aStepTheSweepNeverTookHasNoReason() {
        SweepTrace.Step pushed = new SweepTrace.Step(50, 1, 0.0);
        pushed.events.add(new SweepTrace.Pushed(1, "rammer", 100.0));
        assertTrue(!pushed.explained() && pushed.why() == null && !pushed.bySpeed() && !pushed.byTurnAlone() && !pushed.afterAStop());
        SweepTrace.Step fastNoReason = open(51, 0);
        assertTrue(!fastNoReason.explained(), "a fast step with no seconds left has no reason either");
    }

    /** The reason is one line after the head, of the last fast step, with how the kept steps divide; a ring is "by its turn alone" in all of them. */
    @Test
    void theTraceSaysWhyAfterItsHeadAndCountsHowTheFastStepsDivide() {
        SweepTrace trace = new SweepTrace();
        trace.record(explained(90, 0, 150.0, 0.0, 4.0));
        trace.record(explained(90, 1, 0.2, 3.0, 20.0));
        trace.record(explained(91, 0, 0.2, 3.0, 20.0));
        trace.record(explained(91, 1, 2.0, 0.1, 5.0));
        SweepTrace.Step pushed = new SweepTrace.Step(92, 0, 0.0);
        pushed.events.add(new SweepTrace.Pushed(1, "rammer", 5.0));
        trace.record(pushed);
        List<String> lines = trace.lines("ring", 2);
        String text = String.join("\n", lines);
        assertTrue(lines.get(0).contains("5 steps kept"), text);
        assertTrue(lines.get(1).startsWith("  Why it is swept (tick 91.1): swept after a stop changed its speed"), text);
        assertTrue(lines.get(1).endsWith("of the 4 fast steps kept, 1 fast by speed, 2 by turn alone, 1 only after a stop"), text);
        assertTrue(lines.get(2).startsWith("  tick 90.0 to tick 91.1: 4 steps, nothing met"), "the steps follow the reason: " + text);
    }

    @Test
    void anEmptyTraceSaysSo() {
        assertTrue(new SweepTrace().lines("deck", 2).get(0).contains("no fast step kept"));
    }
}
