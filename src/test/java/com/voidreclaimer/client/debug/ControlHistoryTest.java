package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ControlHistoryTest {
    @Test
    void keepsTheLastNAndDumpsThemOldestFirst() {
        ControlHistory history = new ControlHistory(4);
        for (int t = 1; t <= 7; t++) {
            // A view that turns every tick, so no two ticks fold into one line.
            history.record(100 + t, ControlHistory.FORWARD, (byte) 0, t * 10f, 0f, 0f);
        }
        assertEquals(4, history.size());
        assertEquals(104, history.tickAt(0));
        assertEquals(107, history.tickAt(3));
        List<String> lines = history.lines(100);
        assertEquals(5, lines.size(), String.join("\n", lines));
        assertTrue(lines.get(0).contains("the last 4 ticks"), lines.get(0));
        assertTrue(lines.get(1).startsWith("t-3: keys fwd"), lines.get(1));
        assertTrue(lines.get(1).contains("yaw 40.00"), lines.get(1));
        assertTrue(lines.get(4).startsWith("t-0:"), lines.get(4));
        assertTrue(lines.get(4).contains("yaw 70.00 (+10.00)"), lines.get(4));
    }

    @Test
    void aShorterDumpTakesTheNewestTicks() {
        ControlHistory history = new ControlHistory(10);
        for (int t = 0; t < 10; t++) {
            history.record(t, 0, (byte) 0, t, 0f, 0f);
        }
        List<String> lines = history.lines(2);
        assertEquals(3, lines.size(), String.join("\n", lines));
        assertTrue(lines.get(1).startsWith("t-1:") && lines.get(1).contains("yaw 8.00 (+1.00)"), lines.get(1));
        assertTrue(lines.get(2).startsWith("t-0:") && lines.get(2).contains("yaw 9.00 (+1.00)"), lines.get(2));
    }

    @Test
    void repeatedTicksFoldIntoOneLineAndAChangeBreaksTheRun() {
        ControlHistory history = new ControlHistory(20);
        for (int t = 0; t < 5; t++) {
            history.record(t, ControlHistory.JUMP, (byte) 0x50, 0f, 0f, 0f);
        }
        history.record(5, ControlHistory.JUMP | ControlHistory.SNEAK, (byte) 0x50, 0f, 0f, 0f);
        List<String> lines = history.lines(20);
        assertEquals(List.of("t-5: keys jump | flight up+engaged | yaw 0.00 pitch 0.00 roll 0.00",
                "  t-4..t-1: the same for 4 ticks",
                "t-0: keys jump+sneak | flight up+engaged | yaw 0.00 (+0.00) pitch 0.00 (+0.00) roll 0.00 (+0.00)"),
                lines.subList(1, lines.size()));
    }

    @Test
    void aTurnAcrossTheSeamIsSmallAndClearEmptiesIt() {
        ControlHistory history = new ControlHistory(3);
        history.record(1, 0, (byte) 0, 179f, 0f, 0f);
        history.record(2, 0, (byte) 0, -179f, 0f, 0f);
        history.record(3, 0, (byte) 0, 179f, 0f, 0f);
        List<String> lines = history.lines(5);
        assertTrue(lines.get(2).contains("yaw -179.00 (+2.00)"), lines.get(2));
        assertTrue(lines.get(3).contains("yaw 179.00 (-2.00)"), lines.get(3));
        history.clear();
        assertEquals(0, history.size());
        assertEquals(1, history.lines(5).size());
    }
}
