package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** {@code link dockgate}'s lines (the backlog's n1120f-dock-readout). */
class DockGateReadoutTest {
    private static final DockGateReadout.Side MECH = new DockGateReadout.Side("void_reclaimer:mech", 120.04, 150, 2);
    private static final DockGateReadout.Side SHIP = new DockGateReadout.Side("void_reclaimer:ship", 800, 1_000, 1);
    private static final DockGateReadout.Side WHOLE = new DockGateReadout.Side("void_reclaimer:ship", 920, 1_000, 2);

    @Test
    void noFrameNearIsTwoLines() {
        assertEquals(List.of("Dev's dock: flies the main body, nothing docked in it", "  no parked frame of theirs within 64 blocks in this level"),
                DockGateReadout.lines("Dev", false, false, null));
    }

    @Test
    void aRefusalInFlightShowsTheGapSpeedStatsAndTheGatesNo() {
        DockGateReadout.Frame frame = new DockGateReadout.Frame("1a2b3c4d", true, 1.234, 2, 3.5, 2, MECH, SHIP, WHOLE, "speeds_differ");
        assertEquals(List.of(
                "Dev's dock: flies the main body, nothing docked in it",
                "  frame 1a2b3c4d, the one the key picks",
                "  gap 1.23 blocks (the most 2.00), speed against it 3.50 blocks a second (the most 2.00)",
                "  the body: void_reclaimer:mech, mass 120.0 of 150.0, core tier 2",
                "  the frame: void_reclaimer:ship, mass 800.0 of 1000.0, core tier 1",
                "  the whole: void_reclaimer:ship, mass 920.0 of 1000.0, core tier 2",
                "  the gate: refused, speeds_differ"), DockGateReadout.lines("Dev", false, false, frame));
    }

    @Test
    void aFrameTheKeyPassesAndAGateThatGoesSaySo() {
        DockGateReadout.Frame frame = new DockGateReadout.Frame("1a2b3c4d", false, 9, 2, 0, 2, MECH, SHIP, WHOLE, null);
        List<String> lines = DockGateReadout.lines("Dev", false, false, frame);
        assertEquals("  frame 1a2b3c4d, the nearest of theirs (the key picks none)", lines.get(1));
        assertEquals("  the gate: would dock (an addon may still say no)", lines.get(6));
    }

    @Test
    void aShellAndADockedBodyEachSayWhatTheKeyDoes() {
        assertEquals("Dev's dock: flies a shell, so nothing docks until it wakes", DockGateReadout.lines("Dev", true, false, null).get(0));
        assertEquals("Dev's dock: a body is docked in it already, so the key undocks", DockGateReadout.lines("Dev", false, true, null).get(0));
    }
}
