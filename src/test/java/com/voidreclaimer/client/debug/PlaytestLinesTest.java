package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PlaytestLinesTest {
    private static final long MS = 1_000_000L;

    @Test
    void theHeaderIsWhatTheReportReads() {
        assertEquals("t_ms,player,fps,frame_ms_max,x,y,z,speed_bps,held,corrections,ping_ms", PlaytestLines.HEADER);
    }

    @Test
    void filesAreNamedByWhenRecordingBegan() {
        String stamp = PlaytestLines.stamp(LocalDateTime.of(2026, 12, 12, 9, 5, 7));
        assertEquals("20261212-090507", stamp);
        assertEquals("20261212-090507-client.csv", PlaytestLines.csvName(stamp));
        assertEquals("20261212-090507-client-events.jsonl", PlaytestLines.eventsName(stamp));
    }

    @Test
    void leavingAWorldBundlesOnlyWhenEveryGameIsRecordedAndThisOneWas() {
        assertTrue(PlaytestLines.bundleOnLeave(true, true));
        assertFalse(PlaytestLines.bundleOnLeave(true, false));
        assertFalse(PlaytestLines.bundleOnLeave(false, true));
        assertFalse(PlaytestLines.bundleOnLeave(false, false));
    }

    @Test
    void aRowHasOneCellPerColumn() {
        String row = PlaytestLines.row(1765530000123L, "Ada", new PlaytestSecond.Numbers(59.94, 33.333, 12.345, 2), 10.0, -64.5, 3.14159, true, 42);
        assertEquals("1765530000123,Ada,59.9,33.3,10.00,-64.50,3.14,12.35,1,2,42", row);
        assertEquals(PlaytestLines.HEADER.split(",").length, row.split(",").length);
    }

    @Test
    void aNameWithACommaIsQuoted() {
        assertEquals("\"a,\"\"b\"\"\"", PlaytestLines.csv("a,\"b\""));
        assertEquals("Ada", PlaytestLines.csv("Ada"));
    }

    @Test
    void anEventIsOneJsonObject() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("gap", 4.25);
        data.put("held", false);
        data.put("n", 3);
        data.put("text", "snap \"here\"\nnow");
        assertEquals("{\"t\":5,\"tick\":120,\"player\":\"Ada\",\"type\":\"correction\",\"data\":{\"gap\":4.25,\"held\":false,\"n\":3,"
                + "\"text\":\"snap \\\"here\\\"\\nnow\"}}", PlaytestLines.event(5L, 120L, "Ada", "correction", data));
    }

    @Test
    void aMarkWithNoTextKeepsAnEmptyText() {
        assertEquals("{\"t\":1,\"tick\":2,\"player\":\"Ada\",\"type\":\"mark\",\"data\":{\"text\":\"\"}}",
                PlaytestLines.event(1L, 2L, "Ada", "mark", Map.of("text", "")));
    }

    @Test
    void numbersLoseTrailingZerosAndNonFiniteIsNull() {
        assertEquals("12", PlaytestLines.number(12.0));
        assertEquals("0.125", PlaytestLines.number(0.125));
        assertEquals("0", PlaytestLines.number(-0.0001));
        assertEquals("{\"t\":0,\"tick\":0,\"player\":\"\",\"type\":\"x\",\"data\":{\"v\":null}}",
                PlaytestLines.event(0L, 0L, "", "x", Map.of("v", Double.NaN)));
    }

    @Test
    void aSecondCountsFramesAndItsLongestGap() {
        PlaytestSecond second = new PlaytestSecond();
        second.frame(0L);
        for (int i = 1; i <= 50; i++) {
            second.frame(i * 20 * MS);
        }
        assertTrue(second.due(1000 * MS));
        assertFalse(second.due(999 * MS));
        // One frame of 300 ms in the next second: the longest, and fewer frames.
        PlaytestSecond.Numbers first = second.close(1000 * MS);
        assertEquals(50.0, first.fps(), 1e-9);
        assertEquals(20.0, first.frameMsMax(), 1e-9);
        second.frame(1300 * MS);
        for (int i = 1; i <= 35; i++) {
            second.frame((1300 + i * 20) * MS);
        }
        PlaytestSecond.Numbers next = second.close(2000 * MS);
        assertEquals(36.0, next.fps(), 1e-9);
        assertEquals(300.0, next.frameMsMax(), 1e-9);
    }

    @Test
    void aSecondsSpeedIsTheMeanOfItsTicksAndCorrectionsStartAgain() {
        PlaytestSecond second = new PlaytestSecond();
        second.frame(0L);
        second.moved(0.5);
        second.moved(1.5);
        second.correction();
        second.correction();
        second.frame(1000 * MS);
        PlaytestSecond.Numbers numbers = second.close(1000 * MS);
        // 1 block a tick on average is 20 blocks a second.
        assertEquals(20.0, numbers.speedBps(), 1e-9);
        assertEquals(2, numbers.corrections());
        second.frame(2000 * MS);
        PlaytestSecond.Numbers quiet = second.close(2000 * MS);
        assertEquals(0.0, quiet.speedBps(), 1e-9);
        assertEquals(0, quiet.corrections());
    }

    @Test
    void aLetGoCarriesWhereTheClientLetGoAndItsVelocityInBlocksASecondAndAGrabOnlyThatItIsHeld() {
        String letGo = PlaytestLines.event(1L, 2L, "Alex", "held", PlaytestLines.heldData(false, 10.5, 200.0, -3.25, 2.75, 0.0, -0.5));
        assertEquals("{\"t\":1,\"tick\":2,\"player\":\"Alex\",\"type\":\"held\",\"data\":{\"held\":false,\"x\":10.5,\"y\":200,"
                + "\"z\":-3.25,\"vx\":55,\"vy\":0,\"vz\":-10}}", letGo);
        assertEquals(Map.of("held", true), PlaytestLines.heldData(true, 10.5, 200.0, -3.25, 2.75, 0.0, -0.5));
    }

    @Test
    void aLetGoIsFollowedAtFiveAndTwentyTicksOnly() {
        assertTrue(PlaytestLines.letGoAfter(5));
        assertTrue(PlaytestLines.letGoAfter(20));
        assertFalse(PlaytestLines.letGoAfter(0));
        assertFalse(PlaytestLines.letGoAfter(6));
        assertFalse(PlaytestLines.letGoAfter(21));
    }
}
