package com.voidreclaimer.ship.jump;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.link.SignalMath;
import java.util.List;
import org.junit.jupiter.api.Test;

class JumpMathTest {
    private static final JumpMath MATH = new JumpMath(1_000.0, 1.0, 200L, 2_000_000L);
    private static final SignalMath SIGNAL = new SignalMath(256.0, 2_048.0, List.of(4_096.0, 16_384.0, 262_144.0, 1_048_576.0), 0.2, 4.0, 0.4);

    @Test
    void theRangeIsARelaysReachAtTheTierNeverUnderTheLeast() {
        assertEquals(2_048.0 + 4_096.0 + 16_384.0 + 262_144.0, MATH.range(SIGNAL, 3), 1e-9, "tier 3: a relay's reach there");
        SignalMath short_ = new SignalMath(256.0, 100.0, List.of(), 0.2, 4.0, 0.4);
        assertEquals(1_000.0, MATH.range(short_, 3), 1e-9, "never under the least range");
    }

    @Test
    void aJumpCostsMassTimesDistanceRoundedUp() {
        assertEquals(1_000_000L, MATH.cost(100.0, 10_000.0));
        assertEquals(2L, MATH.cost(1.5, 1.0), "rounded up");
        assertEquals(0L, MATH.cost(100.0, 0.0));
        assertEquals(0L, MATH.cost(-5.0, 100.0), "no mass, no cost");
        assertEquals(Long.MAX_VALUE, MATH.cost(1e300, 1e300), "held to the most a long holds");
        assertEquals(Long.MAX_VALUE, MATH.cost(Double.POSITIVE_INFINITY, 0.0), "a hull not weighed yet: more than any drive holds, however near");
    }

    @Test
    void drivesOnOneVesselPoolTheirChargeAndRate() {
        assertEquals(6_000_000L, MATH.pooledBuffer(3));
        assertEquals(600L, MATH.pooledRate(3));
        assertEquals(0L, MATH.pooledRate(0));
    }

    @Test
    void aLongJumpTakesMinutesToCharge() {
        assertEquals(5_000L, MATH.ticksToCharge(1_000_000L, 0L, 1), "a shuttle's 10,000 blocks: 250 seconds on one drive");
        assertEquals(2_500L, MATH.ticksToCharge(1_000_000L, 500_000L, 1), "half held already");
        assertEquals(0L, MATH.ticksToCharge(1_000L, 5_000L, 1), "held already");
        assertEquals(1L, MATH.ticksToCharge(1L, 0L, 1), "a part tick rounds up");
        assertEquals(Long.MAX_VALUE, MATH.ticksToCharge(1_000L, 0L, 0), "no drive never charges");
    }
}
