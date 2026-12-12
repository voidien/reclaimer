package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The play-test recorder's reason for each let-go grace decision says what {@link ReleaseGrace#allows} decided, and why. */
class ReleaseGraceWhyTest {
    /** Let go at tick 1000 from a frame carrying the feet 1.5 blocks a tick along -z (30 b/s): the reach back is 15 blocks along +z. */
    private static final ReleaseGrace.Mark AT_30_BPS = new ReleaseGrace.Mark(1_000L, new Vec3(0, 0, -1.5));
    private static final double SLACK = 1.0;

    @Test
    void eachRefusalNamesItsReason() {
        assertEquals("spared", ReleaseGrace.why(AT_30_BPS, 1_002L, new Vec3(0, 0, 12.0), SLACK));
        assertEquals("no_let_go", ReleaseGrace.why(null, 1_002L, new Vec3(0, 0, 12.0), SLACK));
        assertEquals("out_of_window", ReleaseGrace.why(AT_30_BPS, 1_000L + ReleaseGrace.TICKS + 1, new Vec3(0, 0, 12.0), SLACK));
        assertEquals("out_of_window", ReleaseGrace.why(AT_30_BPS, 999L, new Vec3(0, 0, 12.0), SLACK));
        assertEquals("used_up", ReleaseGrace.why(ReleaseGrace.spent(AT_30_BPS, 1_002L), 1_003L, new Vec3(0, 0, 12.0), SLACK));
        assertEquals("no_carry", ReleaseGrace.why(new ReleaseGrace.Mark(1_000L, Vec3.ZERO), 1_002L, new Vec3(0, 0, 12.0), SLACK));
        assertEquals("over_bound", ReleaseGrace.why(AT_30_BPS, 1_002L, new Vec3(0, 0, 17.0), SLACK));
        assertEquals("not_back_along", ReleaseGrace.why(AT_30_BPS, 1_002L, new Vec3(0, 0, -16.0), SLACK));
        assertEquals("not_back_along", ReleaseGrace.why(AT_30_BPS, 1_002L, new Vec3(12.0, 0, 6.0), SLACK));
        assertEquals("not_back_along", ReleaseGrace.why(AT_30_BPS, 1_002L, new Vec3(Double.NaN, 0, 6.0), SLACK));
    }

    @Test
    void itSaysSparedExactlyWhenTheGraceSpares() {
        ReleaseGrace.Mark spent = ReleaseGrace.spent(AT_30_BPS, 1_004L);
        for (ReleaseGrace.Mark mark : new ReleaseGrace.Mark[] {AT_30_BPS, spent, new ReleaseGrace.Mark(1_000L, new Vec3(0.7, -0.2, 0.4)), null}) {
            for (long now = 998L; now <= 1_000L + ReleaseGrace.TICKS + 2; now++) {
                for (double x = -18.0; x <= 18.0; x += 1.5) {
                    for (double z = -18.0; z <= 18.0; z += 0.75) {
                        Vec3 gap = new Vec3(x, x * 0.1, z);
                        assertEquals(ReleaseGrace.allows(mark, now, gap, SLACK), "spared".equals(ReleaseGrace.why(mark, now, gap, SLACK)),
                                "mark " + mark + ", tick " + now + ", gap " + gap);
                    }
                }
            }
        }
    }
}
