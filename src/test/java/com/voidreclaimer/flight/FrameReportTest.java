package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The wording of {@code debug frame} and the frame-speed line (n1130y-debug-frame, n1201d-debug-frame-speeds, n1129f-debug-flight-frame-line). */
class FrameReportTest {
    private static FrameReport.Facts falling(Vec3 sable) {
        return new FrameReport.Facts("Deck", 21, 20L, 0L, new Vec3(12.3, 0.0, 0.0), new Vec3(11.8, 0.0, 0.0), new Vec3(12.4, 0.0, 0.0),
                new Vec3(1.0, 0.0, 0.25), sable, new Vec3(12.3, 0.0, 0.0), 12.4, 0.8);
    }

    @Test
    void theLineSetsTheThreeSpeedsSideBySide() {
        assertEquals("Frame speeds on Deck: read 12.30 b/s, plain 20-tick average 11.80 b/s, Sable's own 12.40 b/s; the fit's share 1.00"
                + " (21 poses over 20 ticks); pull at its middle 0.80 b/s2, so it falls and a plain average lags it 0.40 b/s",
                FrameReport.frameLine(falling(new Vec3(12.4, 0.0, 0.0))));
    }

    @Test
    void aClientHasNoSableSpeedAndAShipWithNoPullDoesNotFall() {
        FrameReport.Facts f = new FrameReport.Facts("Deck", 12, 11L, 0L, new Vec3(0.0, 3.0, 0.0), new Vec3(0.0, 3.0, 0.0), null, Vec3.ZERO, null,
                new Vec3(0.0, 3.0, 0.0), 3.0, 0.0);
        assertEquals("Frame speeds on Deck: read 3.00 b/s, plain 20-tick average 3.00 b/s, Sable's own server only; no fit (12 poses over 11 ticks;"
                + " a fit needs 16); no pull at its middle, so it does not fall", FrameReport.frameLine(f));
    }

    @Test
    void theShareIsTheAxisWhereTheFitAndAverageDifferMost() {
        FrameReport.Facts f = new FrameReport.Facts("Deck", 21, 20L, 0L, Vec3.ZERO, new Vec3(1.0, 5.0, 0.0), new Vec3(1.1, 9.0, 0.0),
                new Vec3(0.9, 0.3, 0.0), null, Vec3.ZERO, 0.0, 0.0);
        assertEquals(0.3, FrameReport.share(f), 1e-9);
    }

    @Test
    void theLagIsThePullOverHalfTheWindow() {
        assertEquals(4.0, FrameReport.lag(8.0, 20L), 1e-9, "8 b/s2 for half of 20 ticks is 4 b/s");
    }

    @Test
    void noFrameAndNoHistorySaySo() {
        FrameReport.Facts none = new FrameReport.Facts(null, 0, 0L, 0L, Vec3.ZERO, Vec3.ZERO, null, Vec3.ZERO, null, Vec3.ZERO, 0.0, 0.0);
        assertEquals(List.of("Frame speeds: no ship's frame"), FrameReport.lines(none));
        FrameReport.Facts fresh = new FrameReport.Facts("Deck", 0, 0L, 0L, Vec3.ZERO, Vec3.ZERO, null, Vec3.ZERO, null, new Vec3(2.0, 0.0, 0.0), 0.0, 0.0);
        assertEquals("Frame speeds on Deck: no poses of it held on this side; the frame flies by 2.00 b/s", FrameReport.frameLine(fresh));
    }

    @Test
    void theFullReadoutHasAxesHistoryAndWhatTheFrameFliesBy() {
        List<String> lines = FrameReport.lines(falling(new Vec3(12.4, 0.0, 0.0)));
        assertEquals(4, lines.size());
        assertEquals("By axis, b/s: read (12.30, 0.00, 0.00), plain average (11.80, 0.00, 0.00), fit (12.40, 0.00, 0.00), Sable's own (12.40, 0.00, 0.00);"
                + " the fit's share (1.00, 0.00, 0.25); read less Sable's 0.10 b/s", lines.get(1));
        assertTrue(lines.get(2).startsWith("Pose history: 21 poses over 20 ticks (window 20, a fit from 16 poses), the newest 0 ticks ago; the longest step"
                + " between poses 12.40 b/s"), lines.get(2));
        assertEquals("The frame flies by 12.30 b/s, the reading", lines.get(3));
        FrameReport.Facts settling = new FrameReport.Facts("Deck", 21, 20L, 1L, new Vec3(12.3, 0.0, 0.0), new Vec3(11.8, 0.0, 0.0), null, Vec3.ZERO, null,
                new Vec3(10.0, 0.0, 0.0), 12.4, 0.0);
        List<String> off = FrameReport.lines(settling);
        assertTrue(off.get(2).contains("the newest 1 tick ago"), off.get(2));
        assertEquals("The frame flies by 10.00 b/s, 2.30 b/s off the reading: a pick with the key settling, or a carried frame coasting", off.get(3));
    }
}
