package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class FrameCostTest {
    private static final double EPS = 1.0E-9;

    @AfterEach
    void stop() {
        FrameCost.cancel();
    }

    /** Two frames of 10 and 20 ms: "big" runs twice in the first and not at all in the second, "small" once in each. */
    private static FrameCost.Tally twoFrames() {
        FrameCost.Tally tally = new FrameCost.Tally();
        tally.add("big", 300_000L);
        tally.add("big", 100_000L);
        tally.add("small", 50_000L);
        tally.addOurs(450_000L);
        tally.endFrame(10_000_000L, 4_000_000L);
        tally.add("small", 150_000L);
        tally.addOurs(150_000L);
        tally.endFrame(20_000_000L, 6_000_000L);
        return tally;
    }

    @Test
    void aPathsMeanIsOverEveryFrameItsWorstIsItsSlowestFrameAndItsShareIsOfTheWholeFrame() {
        List<FrameCost.Row> rows = twoFrames().rows();
        assertEquals(2, rows.size());
        FrameCost.Row big = rows.get(0);
        assertEquals("big", big.name());
        assertEquals(200.0, big.meanMicros(), EPS, "400 µs in two frames");
        assertEquals(400.0, big.worstMicros(), EPS, "both calls of the first frame");
        assertEquals(1.0, big.callsPerFrame(), EPS);
        assertEquals(200.0 / 15_000.0, big.share(), EPS, "its mean over the whole frame's mean of 15 ms");
        FrameCost.Row small = rows.get(1);
        assertEquals(100.0, small.meanMicros(), EPS);
        assertEquals(150.0, small.worstMicros(), EPS);
        assertEquals(300.0, twoFrames().oursMeanMicros(), EPS);
    }

    @Test
    void theLargestMeanComesFirstThenTheWorstFrameThenTheName() {
        FrameCost.Tally tally = new FrameCost.Tally();
        tally.add("c", 1_000L);
        tally.add("b", 1_000L);
        tally.add("a", 2_000L);
        tally.endFrame(5_000_000L, 0L);
        tally.add("c", 1_000L);
        tally.add("b", 1_000L);
        tally.endFrame(5_000_000L, 0L);
        tally.add("d", 2_000L);
        tally.endFrame(5_000_000L, 0L);
        // a, b and c each have 2 µs in all; c's and b's worst frame is 1 µs, a's and d's 2 µs; d has the same mean as a.
        tally.add("e", 9_000L);
        tally.endFrame(5_000_000L, 0L);
        assertEquals(List.of("e", "a", "d", "b", "c"), tally.rows().stream().map(FrameCost.Row::name).toList());
    }

    @Test
    void aTickHandlerRunInHalfTheFramesHasHalfACallAFrame() {
        FrameCost.Tally tally = new FrameCost.Tally();
        tally.add("tick", 20_000L);
        tally.endFrame(8_000_000L, 0L);
        tally.endFrame(8_000_000L, 0L);
        FrameCost.Row tick = tally.rows().get(0);
        assertEquals(0.5, tick.callsPerFrame(), EPS);
        assertEquals(10.0, tick.meanMicros(), EPS);
        assertEquals(20.0, tick.worstMicros(), EPS);
    }

    @Test
    void theFileHasEveryPathAndNamesTheOnesThatDidNotRun() {
        assertEquals(List.of(
                "Frame cost over 2 frames (66.7 a second): the whole frame 15.00 ms mean, 20.00 ms worst; the game's drawing of it 5.00 ms mean,"
                        + " 6.00 ms worst; ours 300.0 µs mean (2.00% of the frame), 450.0 µs worst, in 2 paths",
                "  big: 200.0 µs mean, 400.0 µs worst, 1.00 calls a frame, 1.33% of the frame",
                "  small: 100.0 µs mean, 150.0 µs worst, 1.00 calls a frame, 0.67% of the frame",
                "Not run in these frames (2): idle, asleep",
                "The game's drawing of a frame: 4.00 ms median, 6.00 ms at the 99th percentile, 0 of 2 frames over twice the median",
                "Each frame's drawing, µs, in order: 4000 6000"), twoFrames().lines(List.of("small", "idle", "big", "asleep"), -1));
    }

    @Test
    void theDrawingsMedianAndNinetyNinthPercentileAreByNearestRankAndAHitchIsOverTwiceTheMedian() {
        FrameCost.Tally tally = new FrameCost.Tally();
        for (int i = 1; i <= 100; i++) {
            tally.endFrame(16_000_000L, i == 50 ? 30_000_000L : i * 100_000L);
        }
        // Drawings 0.1 to 10.0 ms but the 50th, 30 ms: sorted, the 50th is 5.1 ms and the 99th 10.0 ms.
        assertEquals(5_100_000L, tally.renderAt(0.5));
        assertEquals(10_000_000L, tally.renderAt(0.99));
        assertEquals("The game's drawing of a frame: 5.10 ms median, 10.00 ms at the 99th percentile, 1 of 100 frames over twice the median",
                tally.spread().get(0));
        assertTrue(tally.spread().get(1).startsWith("Each frame's drawing, µs, in order: 100 200 300"), tally.spread().get(1));
        assertEquals(0L, new FrameCost.Tally().renderAt(0.5));
    }

    @Test
    void chatKeepsItsLinesWithoutTheSpread() {
        assertTrue(twoFrames().lines(List.of("small"), 1).stream().noneMatch(line -> line.startsWith("Each frame")));
    }

    @Test
    void chatHasTheLargestPathsAndCountsTheRest() {
        assertEquals(List.of(
                "Frame cost over 2 frames (66.7 a second): the whole frame 15.00 ms mean, 20.00 ms worst; the game's drawing of it 5.00 ms mean,"
                        + " 6.00 ms worst; ours 300.0 µs mean (2.00% of the frame), 450.0 µs worst, in 2 paths",
                "  big: 200.0 µs mean, 400.0 µs worst, 1.00 calls a frame, 1.33% of the frame",
                "  ... and 1 more that ran",
                "Not run in these frames: 2 of the 4 covered"), twoFrames().lines(List.of("small", "idle", "big", "asleep"), 1));
    }

    @Test
    void aTinyShareKeepsThreeDecimals() {
        FrameCost.Tally tally = new FrameCost.Tally();
        tally.add("tiny", 5_000L);
        tally.endFrame(10_000_000L, 0L);
        assertEquals("tiny: 5.0 µs mean, 5.0 µs worst, 1.00 calls a frame, 0.050% of the frame", FrameCost.Tally.line(tally.rows().get(0)));
    }

    @Test
    void anEmptyTallySaysNothingRan() {
        assertEquals(List.of("Frame cost over 0 frames (0.0 a second): the whole frame 0.00 ms mean, 0.00 ms worst; the game's drawing of it 0.00 ms"
                + " mean, 0.00 ms worst; ours 0.0 µs mean (0.000% of the frame), 0.0 µs worst, in 0 paths", "Not run in these frames (1): x"),
                new FrameCost.Tally().lines(List.of("x"), -1));
    }

    @Test
    void nothingIsTimedOutsideAMeasurementAndAPathInsideAnotherCountsOnceInOurs() {
        FrameCost.cancel();
        long before = FrameCost.timed();
        assertEquals(FrameCost.OFF, FrameCost.start(), "no measurement: nothing is timed");
        List<FrameCost.Tally> reports = new ArrayList<>();
        assertNull(FrameCost.begin(2, reports::add));
        assertNotNull(FrameCost.begin(5, reports::add), "only one runs at a time");
        assertEquals(FrameCost.OFF, FrameCost.start(), "a measurement starts with the next frame");
        FrameCost.frame(1_000L, 0L);
        long outer = FrameCost.start();
        long inner = FrameCost.start();
        assertTrue(inner != FrameCost.OFF);
        FrameCost.end("inner", inner);
        FrameCost.end("outer", outer);
        FrameCost.frame(2_000L, 500L);
        assertTrue(reports.isEmpty(), "one frame of two");
        FrameCost.frame(4_000L, 700L);
        assertEquals(1, reports.size());
        FrameCost.Tally tally = reports.get(0);
        assertEquals(2, tally.frames());
        FrameCost.Row outerRow = tally.rows().stream().filter(row -> row.name().equals("outer")).findFirst().orElseThrow();
        FrameCost.Row innerRow = tally.rows().stream().filter(row -> row.name().equals("inner")).findFirst().orElseThrow();
        assertEquals(0.5, outerRow.callsPerFrame(), EPS);
        assertTrue(outerRow.meanMicros() >= innerRow.meanMicros());
        assertEquals(outerRow.meanMicros(), tally.oursMeanMicros(), EPS, "ours is the outer path's time alone, not the inner one's again");
        assertTrue(tally.heading().contains("the game's drawing of it 0.00 ms mean"), tally.heading());
        assertEquals(FrameCost.OFF, FrameCost.start(), "the measurement is over");
        assertFalse(FrameCost.running());
        assertEquals(before + 2, FrameCost.timed());
    }

    @Test
    void anotherThreadIsNotTimed() throws InterruptedException {
        assertNull(FrameCost.begin(10, tally -> {}));
        FrameCost.frame(1_000L, 0L);
        AtomicLong seen = new AtomicLong();
        Thread other = new Thread(() -> seen.set(FrameCost.start()));
        other.start();
        other.join();
        assertEquals(FrameCost.OFF, seen.get());
        assertTrue(FrameCost.start() != FrameCost.OFF, "the thread that asked is timed");
    }

    @Test
    void theFlywheelLineNamesTheBackendAndSaysWhetherItsRotorsAreTimed() {
        FrameCost.FlywheelBackend indirect = new FrameCost.FlywheelBackend("flywheel:indirect", true);
        FrameCost.FlywheelBackend off = new FrameCost.FlywheelBackend("flywheel:off", false);

        String drawing = FrameCost.flywheelLine(indirect, indirect);
        assertTrue(drawing.startsWith("Flywheel backend: flywheel:indirect, at the run's start and end ("), drawing);
        assertTrue(drawing.contains("where Flywheel draws them"), "the rotors' renderer still draws where Flywheel cannot: " + drawing);
        assertTrue(drawing.contains("count in the frame's whole time"), "the visuals' cost is in the frame, not free: " + drawing);
        assertFalse(drawing.contains("own threads"), "Flywheel's draw calls run on the client's thread: " + drawing);
        assertTrue(drawing.contains("/flywheel backend flywheel:off"), "says how to time the renderers: " + drawing);
        FrameCost.FlywheelBackend instancing = new FrameCost.FlywheelBackend("flywheel:instancing", true);
        assertTrue(FrameCost.flywheelLine(instancing, instancing).startsWith("Flywheel backend: flywheel:instancing,"));

        String plain = FrameCost.flywheelLine(off, off);
        assertTrue(plain.startsWith("Flywheel backend: flywheel:off, at the run's start and end (off:"), plain);
        assertTrue(plain.contains("timed here") && !plain.contains("not timed"), plain);

        String absent = FrameCost.flywheelLine(FrameCost.FlywheelBackend.ABSENT, FrameCost.FlywheelBackend.ABSENT);
        assertTrue(absent.startsWith("Flywheel backend: not loaded ("), absent);
        assertFalse(absent.contains("not timed"), absent);

        for (String line : List.of(drawing, plain, absent)) {
            assertFalse(line.matches(".*Create's (own )?kinetics[^;]*timed here.*"), "only our own code is timed, never Create's: " + line);
        }
        assertTrue(plain.contains("Create's own kinetics count only in the whole frame"), plain);
    }

    @Test
    void aBackendSwitchedDuringTheRunNamesBothEnds() {
        FrameCost.FlywheelBackend indirect = new FrameCost.FlywheelBackend("flywheel:indirect", true);
        FrameCost.FlywheelBackend off = new FrameCost.FlywheelBackend("flywheel:off", false);
        String switched = FrameCost.flywheelLine(indirect, off);
        assertTrue(switched.startsWith("Flywheel backend: flywheel:indirect at the run's start, flywheel:off at its end ("), switched);
        assertTrue(switched.contains("switched during the run"), switched);
        assertTrue(FrameCost.flywheelLine(off, indirect).startsWith("Flywheel backend: flywheel:off at the run's start, flywheel:indirect"),
                "the start comes first");
        assertTrue(FrameCost.flywheelLine(FrameCost.FlywheelBackend.ABSENT, off).startsWith("Flywheel backend: not loaded at the run's start,"));
    }

    @Test
    void theHeadSaysWhatDrawsTheFrameBesidesUs() {
        FrameCost.FlywheelBackend indirect = new FrameCost.FlywheelBackend("flywheel:indirect", true);
        FrameCost.FlywheelBackend off = new FrameCost.FlywheelBackend("flywheel:off", false);
        List<String> both = List.of("modernfix", "ferritecore");
        List<String> head = FrameCost.drawnBy(both, both, indirect, off);
        assertEquals(List.of("Performance mods loaded: modernfix, ferritecore", FrameCost.flywheelLine(indirect, off)), head,
                "the mods, then Flywheel's backend at the start and the end, in that order");
        assertEquals("Performance mods loaded: none; not loaded: modernfix, ferritecore", FrameCost.drawnBy(both, List.of(), off, off).get(0));
    }

    @Test
    void anAbsentPerformanceModIsNamedWithWhy() {
        List<String> expected = List.of("sodium", "modernfix", "ferritecore", "immediatelyfast");
        assertEquals("Performance mods loaded: modernfix, ferritecore, immediatelyfast; not loaded: sodium (the client run unpacks it"
                + " from its wrapper jar: unpackSodium, docs/toolchain.md)",
                FrameCost.drawnBy(expected, List.of("modernfix", "ferritecore", "immediatelyfast"), FrameCost.FlywheelBackend.ABSENT,
                        FrameCost.FlywheelBackend.ABSENT).get(0),
                "a missing mod is said, not only left out of the list");
    }
}
