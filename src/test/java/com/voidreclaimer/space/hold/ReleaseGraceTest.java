package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ryanhcode.sable.companion.math.Pose3d;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * After a let-go, a packet back along the frame's carry, within its reach, is spared vanilla's "too quick" check in one tick of the first
 * few, and nothing else is. The carry is the frame's alone, never the walk the client claimed in it.
 */
class ReleaseGraceTest {
    /** A frame carrying the feet at 100 b/s towards -z: its client's packets lag behind, towards +z. */
    private static final ReleaseGrace.Mark AT_100_BPS = new ReleaseGrace.Mark(1_000L, new Vec3(0, 0, -5.0));
    /** The config's default slack ({@code gravity.letGoSlack}). */
    private static final double SLACK = 4.0;

    @Test
    void aGapBackAlongTheCarryWithinItsReachIsSparedForTheGrace() {
        for (int after = 0; after <= ReleaseGrace.TICKS; after++) {
            assertTrue(allows(AT_100_BPS, 1_000L + after, new Vec3(0, 0, 15.0)), "15 back at 100 b/s, " + after + " ticks on");
        }
        assertTrue(allows(AT_100_BPS, 1_000L, new Vec3(0, 0, 50.0 + SLACK)), "right at the reach and its slack");
        assertTrue(allows(AT_100_BPS, 1_000L, new Vec3(SLACK, 0, 30.0)), "the slack across the carry");
    }

    @Test
    void aGapTheOtherWayOrAcrossIsNotSpared() {
        assertFalse(allows(AT_100_BPS, 1_000L, new Vec3(0, 0, -15.0)), "ahead along the carry, not back");
        assertFalse(allows(AT_100_BPS, 1_000L, new Vec3(15.0, 0, 0)), "square across the carry");
        assertFalse(allows(AT_100_BPS, 1_000L, new Vec3(SLACK + 0.01, 0, 30.0)), "over the slack across it");
    }

    @Test
    void aSparedTickUsesTheGraceUp() {
        ReleaseGrace.Mark spent = ReleaseGrace.spent(AT_100_BPS, 1_003L);
        assertTrue(allows(spent, 1_003L, new Vec3(0, 0, 15.0)), "another packet of the tick that spared one");
        assertFalse(allows(spent, 1_004L, new Vec3(0, 0, 15.0)), "a packet of a later tick");
        assertEquals(spent, ReleaseGrace.spent(spent, 1_004L), "a later tick doesn't open it again");
    }

    @Test
    void aLaterPacketABiggerGapOrNoLetGoIsCheckedAsBefore() {
        assertFalse(allows(AT_100_BPS, 1_000L + ReleaseGrace.TICKS + 1, new Vec3(0, 0, 15.0)), "past the grace");
        assertFalse(allows(AT_100_BPS, 1_000L, new Vec3(0, 0, 50.0 + SLACK + 0.01)), "over the reach");
        assertFalse(allows(AT_100_BPS, 999L, new Vec3(0, 0, 15.0)), "a packet before the let-go");
        assertFalse(allows(new ReleaseGrace.Mark(1_000L, Vec3.ZERO), 1_000L, new Vec3(0, 0, 5.0)), "a let-go at no carry");
        assertFalse(allows(null, 1_000L, Vec3.ZERO), "never let go");
        assertFalse(allows(AT_100_BPS, 1_000L, new Vec3(0, 0, Double.NaN)), "a NaN gap");
        assertFalse(allows(new ReleaseGrace.Mark(1_000L, new Vec3(0, 0, Double.NaN)), 1_000L, new Vec3(0, 0, 1.0)), "a NaN carry");
    }

    @Test
    void theCarryIsTheFramesAloneWhateverTheFeetWalked() {
        // Measured at the feet of the last placing, under the pose then and the pose now: a walk since moves neither point.
        Vec3 lastFeet = new Vec3(2.0, 0.0, 0.0);
        Vec3 lastWorld = at(0.0).transformPosition(lastFeet);
        Vec3 moving = ReleaseGrace.frameCarry(at(1.5), lastFeet, lastWorld, 1L);
        assertEquals(0.0, moving.subtract(1.5, 0, 0).length(), 1.0E-9, "a frame that moved 1.5 carried 1.5: " + moving);
        assertEquals(0.0, ReleaseGrace.frameCarry(at(0.0), lastFeet, lastWorld, 1L).length(), 1.0E-9, "a still frame carries none");
        assertEquals(0.75, ReleaseGrace.frameCarry(at(1.5), lastFeet, lastWorld, 2L).x, 1.0E-9, "two ticks since the last placing");
    }

    @Test
    void theSlackIsTheOneGiven() {
        Vec3 off = new Vec3(6.0, 0, 30.0);
        assertFalse(allows(AT_100_BPS, 1_000L, off), "6 off the line at the default slack");
        assertTrue(ReleaseGrace.allows(AT_100_BPS, 1_000L, off, 6.0), "6 off the line at a slack of 6");
        assertTrue(ReleaseGrace.allows(AT_100_BPS, 1_000L, new Vec3(0, 0, 30.0), 0.0), "right on the line at no slack");
    }

    private static boolean allows(ReleaseGrace.Mark mark, long now, Vec3 gap) {
        return ReleaseGrace.allows(mark, now, gap, SLACK);
    }

    private static Pose3d at(double x) {
        return new Pose3d(new Vector3d(x, 0.0, 0.0), new Quaterniond(), new Vector3d(), new Vector3d(1.0, 1.0, 1.0));
    }
}
