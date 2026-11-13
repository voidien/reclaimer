package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ship.DockingApproach;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The words of {@code debug dock} ({@link DockDebug#approachLines}): the way in, read the way a script's {@code getApproach()} reads it. */
class DockDebugTest {
    private static DockingApproach approach(boolean powered, boolean faceClear, double yaw, Status refused) {
        return new DockingApproach("DockAhead", 3.5, 0.8, new double[] {0.8, -0.2, 0}, yaw, 1.25, 10.0, powered, faceClear, refused, Vec3.ZERO);
    }

    @Test
    void aReadyApproachSaysItIsReady() {
        List<String> lines = DockDebug.approachLines(approach(true, true, 3, Status.IDLE));
        assertEquals(4, lines.size(), lines.toString());
        assertEquals("Approach to \"DockAhead\": 3.5 blocks from the clamp's face, closing at 0.8 b/s", lines.get(0));
        assertEquals("  drift (forward, right, up): 0.8, -0.2, 0 b/s", lines.get(1));
        assertEquals("  heading 3 degrees off a quarter turn, up 1.3 degrees off level; the clamp takes up to 10", lines.get(2));
        assertEquals("  clamp powered, face clear: ready, it takes the ship if it touches", lines.get(3));
    }

    @Test
    void anApproachThatIsNotReadySaysWhy() {
        assertTrue(DockDebug.approachLines(approach(false, true, 3, Status.IDLE)).get(3).endsWith("unpowered, face clear: not ready"));
        assertTrue(DockDebug.approachLines(approach(true, false, 3, Status.IDLE)).get(3).contains("face taken: not ready"));
        assertTrue(DockDebug.approachLines(approach(true, true, 30, Status.IDLE)).get(3).endsWith("not ready"));
    }

    @Test
    void aRefusalAddsALine() {
        List<String> lines = DockDebug.approachLines(approach(true, true, 30, Status.MISALIGNED));
        assertEquals("  it turned this ship away just now: not lined up", lines.get(4));
        assertEquals("  it turned this ship away just now: its face or a landing cell is taken",
                DockDebug.approachLines(approach(true, true, 3, Status.BLOCKED)).get(4));
    }

    @Test
    void noClampInRangeSaysSo() {
        assertEquals("No free Docking Clamp on another vessel within 64 blocks of this Helm's ship (config ship.dockingRange); debug clamp says why a clamp is left out",
                DockDebug.noClamp(64.0));
        assertTrue(DockDebug.approachLines(new DockingApproach("", 1, 0, new double[3], 0, 0, 10, true, true, Status.IDLE, Vec3.ZERO)).get(0)
                .startsWith("Approach to an unnamed station: "));
    }

    /** The range in the words is the configured one, not the default: a config of 200 says 200. */
    @Test
    void theRangeInTheWordsIsTheConfiguredOne() {
        assertTrue(DockDebug.noClamp(200.0).contains("within 200 blocks"), DockDebug.noClamp(200.0));
        assertTrue(DockDebug.noClamp(12.5).contains("within 12 blocks"), DockDebug.noClamp(12.5));
    }

    /** What the words promise is what the finder does: a free clamp on another vessel, so the words name both. */
    @Test
    void theWordsNameWhatTheFinderWants() {
        String words = DockDebug.noClamp(64.0);
        assertTrue(words.contains("free") && words.contains("another vessel"), words);
    }
}
