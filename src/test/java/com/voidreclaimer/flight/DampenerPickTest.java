package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The dampener frame key's rules (docs/design/ui.md, "Dampener frame key"): what it may pick, and what the look meets. */
class DampenerPickTest {
    @Test
    void aVesselIsPickedOnlyWhileItIsThereAndWithinReach() {
        assertTrue(DampenerPick.allowed(true, 63.9, 64.0), "a vessel inside the reach");
        assertTrue(DampenerPick.allowed(true, 64.0, 64.0), "a vessel at the reach's very edge");
        assertFalse(DampenerPick.allowed(true, 64.1, 64.0), "a vessel past the reach is refused");
        assertFalse(DampenerPick.allowed(false, 0.0, 64.0), "a vessel not there is refused, however near the client says it is");
    }

    @Test
    void theLookMeetsTheNearestFaceOfABoxAhead() {
        Vec3 from = new Vec3(0, 5, 5);
        assertEquals(10.0, DampenerPick.rayHit(from, new Vec3(1, 0, 0), 10, 20, 0, 10, 0, 10), 1e-9, "straight at a face 10 off");
        assertEquals(-1.0, DampenerPick.rayHit(from, new Vec3(-1, 0, 0), 10, 20, 0, 10, 0, 10), 1e-9, "a box behind is missed");
        assertEquals(-1.0, DampenerPick.rayHit(from, new Vec3(0, 0, 1), 10, 20, 0, 10, 0, 10), 1e-9, "a box beside the look is missed");
        assertEquals(-1.0, DampenerPick.rayHit(new Vec3(0, 50, 5), new Vec3(1, 0, 0), 10, 20, 0, 10, 0, 10), 1e-9, "a look past over the box misses");
        assertEquals(0.0, DampenerPick.rayHit(new Vec3(15, 5, 5), new Vec3(0, 1, 0), 10, 20, 0, 10, 0, 10), 1e-9, "from inside, at once");
        Vec3 slant = new Vec3(1, 1, 0).normalize();
        assertEquals(Math.sqrt(200), DampenerPick.rayHit(new Vec3(0, 0, 5), slant, 10, 20, 10, 20, 0, 10), 1e-9, "a slanted look meets the corner");
    }

    @Test
    void aPickedVesselIsKeptToTheKeysReachAndAnyOtherToTheFramesRange() {
        assertEquals(64.0, ShipFrame.range(true, 48.0, 64.0), 1e-9, "a vessel picked with the key");
        assertEquals(48.0, ShipFrame.range(false, 48.0, 64.0), 1e-9, "the ship last on, picked by boarding");
    }

    @Test
    void looseRocksAreNoVessels() {
        assertTrue(DampenerPick.pickable("Launch Test 64"), "a named vessel");
        assertTrue(DampenerPick.pickable(null), "a vessel with no name");
        assertFalse(DampenerPick.pickable("void_reclaimer:towed_rock"), "a towed rock");
        assertFalse(DampenerPick.pickable("void_reclaimer:rock_fragment"), "a piece broken off a rock");
    }

    @Test
    void aPickedFrameSettlesAtTheBrakeRateAndArrivesExactly() {
        Vec3 to = new Vec3(3.0, 0.0, 4.0);
        assertEquals(0.0, new Vec3(0.06, 0.0, 0.08).distanceTo(ShipFrame.approach(Vec3.ZERO, to, 0.1)), 1e-12, "one brake's worth toward the new frame");
        assertEquals(to, ShipFrame.approach(new Vec3(2.95, 0.0, 4.0), to, 0.1), "within a brake's worth, the new frame itself");
        assertEquals(Vec3.ZERO, ShipFrame.approach(new Vec3(0.0, 0.05, 0.0), Vec3.ZERO, 0.1), "deep space picked: settles to rest");
    }

    @Test
    void aPickOfTheVesselCoastedWithKeepsTheCoast() {
        java.util.UUID deck = new java.util.UUID(1L, 2L);
        assertTrue(ShipFrame.keepsCoast(deck, deck, 10), "the vessel coasted with, while the coast runs");
        assertFalse(ShipFrame.keepsCoast(deck, deck, 0), "the coast over");
        assertFalse(ShipFrame.keepsCoast(new java.util.UUID(3L, 4L), deck, 10), "another vessel");
        assertFalse(ShipFrame.keepsCoast(null, deck, 10), "deep space");
    }

    @Test
    void sablesCountAtThePickIsNotBoardingUntilItLapses() {
        java.util.UUID deck = new java.util.UUID(5L, 6L);
        java.util.UUID other = new java.util.UUID(7L, 8L);
        assertTrue(ShipFrame.stale(deck, deck), "the count Sable had at the pick, going on");
        assertFalse(ShipFrame.stale(other, deck), "Sable counting another vessel is boarding");
        assertFalse(ShipFrame.stale(null, deck), "no count");
        assertEquals(deck, ShipFrame.sableAfter(deck, deck), "kept while Sable still counts");
        assertEquals(null, ShipFrame.sableAfter(null, deck), "forgotten once Sable counts nothing");
        assertFalse(ShipFrame.stale(deck, ShipFrame.sableAfter(null, deck)), "the same vessel after a gap is boarding");
    }
}
