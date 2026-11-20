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

    @Test
    void anEmptyTraceSaysSo() {
        assertTrue(new SweepTrace().lines("deck", 2).get(0).contains("no fast step kept"));
    }
}
