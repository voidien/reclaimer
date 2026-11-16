package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class CrashTraceTest {
    private static final double GATE = 20.0;

    /** A tick whose speed changed by {@code change}, the sweep stopping nothing. */
    private static CrashTrace.Tick tick(long at, double change) {
        return new CrashTrace.Tick(at, change, 0.0, GATE, Double.NaN, 2.0);
    }

    private static CrashTrace.Block block(String own, double lost, String met) {
        return new CrashTrace.Block(own, lost, met, 30.0, 0.0, 30.0, 30.0, true, true);
    }

    private static boolean has(List<String> lines, String text) {
        return lines.stream().anyMatch(line -> line.contains(text));
    }

    @Test
    void anEmptyTraceSaysSoInOneLine() {
        List<String> lines = new CrashTrace().lines("deck");
        assertEquals(1, lines.size());
        assertTrue(lines.get(0).contains("no tick kept"), lines.get(0));
    }

    @Test
    void itKeepsOnlyTheLastTicks() {
        CrashTrace trace = new CrashTrace();
        for (int i = 0; i < CrashTrace.TICKS + 10; i++) {
            trace.record(tick(100 + i, 8.0));
        }
        List<CrashTrace.Tick> ticks = trace.ticks();
        assertEquals(CrashTrace.TICKS, ticks.size());
        assertEquals(110, ticks.get(0).tick, "the oldest ten went");
    }

    @Test
    void aRunOfSmallChangesIsOneLine() {
        CrashTrace trace = new CrashTrace();
        for (int i = 0; i < 5; i++) {
            trace.record(tick(100 + i, 8.0 + i * 0.5));
        }
        List<String> lines = trace.lines("deck");
        assertEquals(3, lines.size(), "the heading, the run and the totals: " + lines);
        assertTrue(lines.get(1).contains("tick 100 to 104: 5 ticks, changed 8.0 to 10.0 b/s, under the gate 20.0"), lines.get(1));
    }

    @Test
    void aSmallChangeAlongsideABigOneKeepsItsPlace() {
        CrashTrace trace = new CrashTrace();
        trace.record(tick(100, 8.0));
        trace.record(tick(101, 8.0));
        CrashTrace.Tick hit = tick(102, 60.0);
        hit.over = 1;
        hit.block(block("1.5, 2.5, 3.5", 40.0, "the world's block at 1.5, 4.5, 3.5"));
        trace.record(hit);
        trace.record(tick(103, 9.0));
        List<String> lines = trace.lines("deck");
        int first = indexOf(lines, "tick 100 to 101: 2 ticks");
        int big = indexOf(lines, "tick 102: changed 60.0");
        int last = indexOf(lines, "tick 103: 1 tick, changed 9.0");
        assertTrue(first >= 0 && big > first && last > big, "in order: " + lines);
    }

    private static int indexOf(List<String> lines, String text) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).contains(text)) {
                return i;
            }
        }
        return -1;
    }

    @Test
    void aContactSaysWhatItMetAndWhatBroke() {
        CrashTrace trace = new CrashTrace();
        CrashTrace.Tick hit = tick(200, 60.0);
        hit.over = 1;
        hit.block(block("1.5, 2.5, 3.5", 55.0, "the world's block at 1.5, 4.5, 3.5"));
        hit.contacts = 1;
        hit.crash = 30.0;
        hit.mass = 12.0;
        hit.hardest = 0.3;
        hit.most = 4;
        hit.limit = 2;
        hit.targets = 6;
        hit.broke.add("1, 4, 3 glass");
        hit.broke.add("2, 4, 3 glass");
        trace.record(hit);
        List<String> lines = trace.lines("deck");
        assertTrue(has(lines, "hull block at 1.5, 2.5, 3.5 lost 55.0: met the world's block at 1.5, 4.5, 3.5, closing 30.0 before and 0.0 now"), lines.toString());
        assertTrue(has(lines, "counts as a contact"), lines.toString());
        assertFalse(has(lines, "after the sweep's cap"), "the sweep cut nothing here, so the line does not mention it: " + lines);
        assertTrue(has(lines, "result: 1 contact, crash speed 30.0 b/s, mass 12.0"), lines.toString());
        assertTrue(has(lines, "may break 2 of the 6 blocks reached (4 at most at this speed); broke 1, 4, 3 glass, 2, 4, 3 glass"), lines.toString());
        assertTrue(trace.totals().contains("1 contacts, 2 blocks broke"), trace.totals());
    }

    @Test
    void aBlockThatMetNothingSaysThat() {
        CrashTrace trace = new CrashTrace();
        CrashTrace.Tick hit = tick(200, 60.0);
        hit.over = 1;
        hit.block(new CrashTrace.Block("1.5, 2.5, 3.5", 40.0, null, 0.0, 0.0, 0.0, 0.0, false, true));
        trace.record(hit);
        List<String> lines = trace.lines("deck");
        assertTrue(has(lines, "lost 40.0: met nothing within reach"), lines.toString());
        assertTrue(has(lines, "no block really stopped against anything: nothing broke"), lines.toString());
    }

    @Test
    void aBlockKeptByAnAddonIsTold() {
        CrashTrace trace = new CrashTrace();
        CrashTrace.Tick hit = tick(200, 60.0);
        hit.over = 1;
        hit.block(block("1.5, 2.5, 3.5", 55.0, "the world's block at 1.5, 4.5, 3.5"));
        hit.contacts = 1;
        hit.crash = 30.0;
        hit.kept.add("1, 4, 3 bedrock");
        trace.record(hit);
        List<String> lines = trace.lines("deck");
        assertTrue(has(lines, "broke nothing; kept by an addon: 1, 4, 3 bedrock"), lines.toString());
        assertTrue(trace.totals().contains("0 blocks broke and 1 were kept"), trace.totals());
    }

    @Test
    void aStopTheSweepCutShortSaysBothNumbers() {
        // The stop rule counts 55 of the block's loss, but the sweep says the ship closed at 30: 30 is what counts.
        CrashTrace.Tick hit = tick(200, 60.0);
        hit.over = 1;
        hit.block(new CrashTrace.Block("1.5, 2.5, 3.5", 55.0, "the world's block at 1.5, 4.5, 3.5", 55.0, 0.0, 55.0, 30.0, true, true));
        hit.contacts = 1;
        CrashTrace trace = new CrashTrace();
        trace.record(hit);
        List<String> lines = trace.lines("deck");
        assertTrue(has(lines, "the stop rule counts 55.0 (30.0 after the sweep's cap), counts as a contact"), lines.toString());
    }

    @Test
    void aBlockWhoseBoxTouchedNothingSaysSoAndNotTheStopRule() {
        // Braked from 24 to a dead stop 0.8 short of a wall (i150): the stop rule counts 24, the touch test drops it.
        CrashTrace.Tick hit = tick(200, 60.0);
        hit.over = 1;
        hit.block(new CrashTrace.Block("1.5, 2.5, 3.5", 24.0, "the world's block at 1.5, 4.5, 3.5", 24.0, 0.0, 24.0, 0.0, false, false));
        CrashTrace trace = new CrashTrace();
        trace.record(hit);
        List<String> lines = trace.lines("deck");
        assertTrue(has(lines, "the stop rule counts 24.0, but its box touches no block of it, no contact"), lines.toString());
        assertFalse(has(lines, "after the sweep's cap"), lines.toString());
    }

    @Test
    void onlyTheFirstBlocksAreKeptAndTheRestAreCounted() {
        CrashTrace.Tick hit = tick(200, 60.0);
        for (int i = 0; i < CrashTrace.BLOCKS + 3; i++) {
            hit.over++;
            hit.block(block(i + ", 0, 0", 40.0, "the world's block at " + i + ", 1, 0"));
        }
        assertEquals(CrashTrace.BLOCKS, hit.blocks.size());
        hit.contacts = 1;
        CrashTrace trace = new CrashTrace();
        trace.record(hit);
        List<String> lines = trace.lines("deck");
        assertTrue(has(lines, "15 hull blocks lost more than that"), lines.toString());
        assertTrue(has(lines, "and 3 more hull blocks"), lines.toString());
        assertEquals(CrashTrace.BLOCKS, lines.stream().filter(line -> line.contains("hull block at ")).count());
    }

    @Test
    void theSweepsCapIsWhatTheGateIsHeldAgainst() {
        // A bounce: the speed changed by 60 but the sweep says it closed at 12, so no more than 12 counts.
        CrashTrace.Tick bounce = new CrashTrace.Tick(300, 50.0, 10.0, GATE, 12.0, 2.0);
        assertEquals(60.0, bounce.change(), 1.0E-9);
        assertEquals(12.0, bounce.considered(), 1.0E-9);
        assertFalse(bounce.passed());
        assertFalse(bounce.quiet(), "the sweep stopped it, so it is not a quiet tick");
        // The sweep closed faster than the ship changed: the change counts.
        CrashTrace.Tick slow = new CrashTrace.Tick(301, 30.0, 0.0, GATE, 90.0, 2.0);
        assertEquals(30.0, slow.considered(), 1.0E-9);
        assertTrue(slow.passed());
        // Not stopped by the sweep: the change counts as it is.
        CrashTrace.Tick plain = tick(302, 25.0);
        assertEquals(25.0, plain.considered(), 1.0E-9);
        assertTrue(plain.passed());
        assertFalse(plain.quiet());
        assertTrue(tick(303, 8.0).quiet());
    }

    @Test
    void aTickUnderTheGateSaysWhyNothingWasLookedAt() {
        CrashTrace trace = new CrashTrace();
        trace.record(new CrashTrace.Tick(400, 50.0, 10.0, GATE, 12.0, 2.0));
        List<String> lines = trace.lines("deck");
        assertTrue(has(lines, "the sweep says it closed at 12.0 so 12.0 counts, under the gate 20.0"), lines.toString());
        assertFalse(has(lines, "hull block"), lines.toString());
    }

    @Test
    void theTotalsCountOnlyWhatWasLookedAt() {
        CrashTrace trace = new CrashTrace();
        trace.record(tick(1, 8.0));
        CrashTrace.Tick hit = tick(2, 60.0);
        hit.contacts = 2;
        hit.crash = 45.0;
        hit.broke.add("a");
        trace.record(hit);
        String totals = trace.totals();
        assertTrue(totals.contains("1 of 2 ticks went on to look"), totals);
        assertTrue(totals.contains("2 contacts, 1 blocks broke"), totals);
        assertTrue(totals.contains("the hardest hit counted 45.0 b/s"), totals);
    }
}
