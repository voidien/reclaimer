package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The Mk II's drift marks (docs/design/ui.md, "HUD Link Mk II: navigation"): which way each points, against what, and when they show. */
class DriftLayerTest {
    @Test
    void oneMarkIsWhereTheBodyDriftsAndTheOtherTheWayToStop() {
        Vec3 eyes = new Vec3(500, 80, -40);
        List<MarkSource.Mark> marks = DriftLayer.marks(eyes, new Vec3(0, -4, 0));
        assertEquals(2, marks.size());
        assertEquals(MarkerShape.PROGRADE, marks.get(0).shape());
        assertEquals(new Vec3(0, -1, 0), marks.get(0).at().subtract(eyes), "where it drifts");
        assertEquals(MarkerShape.RETROGRADE, marks.get(1).shape());
        assertEquals(new Vec3(0, 1, 0), marks.get(1).at().subtract(eyes), "the way to thrust to stop");
    }

    @Test
    void theDriftIsAgainstTheVesselThatFramesTheBodyInBlocksASecond() {
        Vec3 drift = DriftLayer.drift(new Vec3(0.5, 0.1, 0), new Vec3(0.5, 0, 0));
        assertEquals(0, drift.x, 1e-9, "keeping up with the vessel is no drift");
        assertEquals(2, drift.y, 1e-9, "a tenth of a block a tick is 2 blocks a second");
    }

    @Test
    void shownOnlyWithAnArLinkOnABodyThatFliesFastEnough() {
        assertTrue(DriftLayer.shown(true, false, false, 0.1));
        assertFalse(DriftLayer.shown(false, false, false, 5), "no Link that draws AR");
        assertFalse(DriftLayer.shown(true, true, false, 5), "the debug screen over it");
        assertFalse(DriftLayer.shown(true, false, true, 5), "seated, standing or held");
        assertFalse(DriftLayer.shown(true, false, false, 0.09), "too slow to point anywhere");
    }

    @Test
    void theyAreDrawnWhereTheyPoint() {
        assertFalse(new DriftLayer().apart());
    }
}
