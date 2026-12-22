package com.voidreclaimer.energy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.energy.BodyCharge.Given;
import com.voidreclaimer.energy.BodyCharge.Now;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class BodyChargeTest {
    @Test
    void aDarkBodyTakesTheWholeRateAndTheBlockPaysForIt() {
        assertEquals(new Given(1.5f, 15), BodyCharge.share(1.5, 0.0, 50.0, 10.0, 1000));
        assertEquals(new Given(3f, 30), BodyCharge.share(3.0, 0.0, 50.0, 10.0, 1000));
    }

    @Test
    void theBlockMakesUpOnlyWhatTheSunDoesNotGive() {
        assertEquals(new Given(0.5f, 5), BodyCharge.share(1.5, 1.0, 50.0, 10.0, 1000));
        assertEquals(Given.NONE, BodyCharge.share(1.5, 1.5, 50.0, 10.0, 1000), "added to a sun as strong");
        assertEquals(Given.NONE, BodyCharge.share(1.5, 4.0, 50.0, 10.0, 1000), "a stronger sun took from the body");
    }

    @Test
    void aFullBodyTakesOnlyItsRoom() {
        assertEquals(new Given(0.25f, 3), BodyCharge.share(1.5, 0.0, 0.25, 10.0, 1000), "a part of a Forge Energy is paid as a whole one");
        assertEquals(Given.NONE, BodyCharge.share(1.5, 0.0, 0.0, 10.0, 1000));
    }

    @Test
    void aBlockShortOfPowerGivesWhatItCanPayFor() {
        assertEquals(new Given(0.5f, 5, true), BodyCharge.share(1.5, 0.0, 50.0, 10.0, 5));
        assertEquals(Given.NONE, BodyCharge.share(1.5, 0.0, 50.0, 10.0, 0), "charged on nothing");
        assertEquals(new Given(1.5f, 0), BodyCharge.share(1.5, 0.0, 50.0, 0.0, 0), "a free charge wants no power");
    }

    @Test
    void aBodyKeepsTheBlockThatChargesItUntilItStops() {
        BlockPos helm = new BlockPos(1, 2, 3);
        BlockPos other = new BlockPos(4, 5, 6);
        Now now = new Now(1.5f, helm, 1_000L);
        assertTrue(now.open(helm, 1_020L, 1.5f), "its own block could not charge it again");
        assertFalse(now.open(other, 1_020L, 9f), "two blocks charged it in one second");
        assertTrue(now.open(other, 1_021L, 1.5f), "a block that stopped still holds the body");
        assertTrue(Now.NONE.open(other, 0L, 1.5f));
    }

    @Test
    void aBlockShortOfPowerGivesWayOnlyToOneThatGivesMore() {
        BlockPos empty = new BlockPos(1, 2, 3);
        BlockPos other = new BlockPos(4, 5, 6);
        Now trickle = Now.of(BodyCharge.share(6.0, 0.0, 50.0, 10.0, 20), empty, 1_000L);
        assertEquals(2f, trickle.perSecond());
        assertTrue(trickle.open(other, 1_010L, 6f), "a trickle holds the body off a full pad");
        assertFalse(trickle.open(other, 1_010L, 2f), "two trickles take turns at one body");
        assertTrue(trickle.open(empty, 1_010L, 1f), "a trickle lost its body to nothing");
        Now last = Now.of(BodyCharge.share(6.0, 0.0, 0.5, 10.0, 1_000), empty, 1_000L);
        assertFalse(last.open(other, 1_010L, 6f), "a small charge that filled the body counted as short of power");
    }

    @Test
    void aChargeNotGivenAgainWithinASecondIsOver() {
        Now now = new Now(1.5f, BlockPos.ZERO, 1_000L);
        assertFalse(now.over(1_000L + BodyCharge.LOOK_TICKS), "over before its block's next look");
        assertTrue(now.over(1_001L + BodyCharge.LOOK_TICKS));
        assertTrue(now.over(999L), "a charge from the future was kept");
        assertFalse(Now.NONE.over(5_000L), "no charge has nothing to end");
    }

    @Test
    void aParkedBodyComesOutOfLowPowerAtTheRestartShareAndNotBefore() {
        assertTrue(BodyCharge.restarted(new EnergyData(4.9f, 100f, true), 0.05).lowPower());
        assertEquals(new EnergyData(5f, 100f, false), BodyCharge.restarted(new EnergyData(5f, 100f, true), 0.05));
        assertFalse(BodyCharge.restarted(new EnergyData(1f, 100f, false), 0.05).lowPower(), "a charge put a body into low power");
    }

    @Test
    void aParkedBodyIsReadInWhatItsCoreHolds() {
        EnergyData fresh = new EnergyData(100f, 100f, false);
        assertEquals(new EnergyData(100f, 250f, false), BodyCharge.fitted(fresh, 250f), "a bigger core has no room");
        assertEquals(new EnergyData(60f, 60f, false), BodyCharge.fitted(fresh, 60f), "a smaller core holds more than it can");
        assertEquals(new EnergyData(0f, 250f, true), BodyCharge.fitted(new EnergyData(0f, 100f, true), 250f), "it lost its low power");
    }
}
