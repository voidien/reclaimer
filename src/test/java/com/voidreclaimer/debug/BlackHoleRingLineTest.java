package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.blackhole.BlackHoleRing;
import com.voidreclaimer.api.relic.RelicShape;
import java.util.List;
import org.junit.jupiter.api.Test;

/** {@code debug blackhole}'s ring line names the core where the generator puts it. */
class BlackHoleRingLineTest {
    @Test
    void aRingedHoleNamesItsPiecesAndTheCoreTheGeneratorBuilds() {
        BlackHoleRing.Ring ring = BlackHoleRing.of(42L, 3, -2, 1000.5, 120.0, -2000.5, 8.0, 1.0);
        assertNotNull(ring);
        BlackHoleRing.Cell core = BlackHoleRing.core(ring);
        assertNotNull(core);
        List<BlackHoleRing.Cell> placed = BlackHoleRing.cells(ring, -100_000, -100_000, 100_000, 100_000);
        assertTrue(placed.stream().anyMatch(c -> c.part().equals(RelicShape.CORE) && c.x() == core.x() && c.y() == core.y() && c.z() == core.z()),
                "the generator's core is where core() says");
        assertEquals("ring of " + ring.pieces().size() + " pieces 32 blocks out, its core at " + core.x() + " " + core.y() + " " + core.z(),
                BlackHoleDebug.ringLine(ring));
    }

    @Test
    void aHoleWithNoRingSaysSo() {
        assertEquals("no ring", BlackHoleDebug.ringLine(BlackHoleRing.of(42L, 3, -2, 0, 0, 0, 8.0, 0.0)));
    }
}
