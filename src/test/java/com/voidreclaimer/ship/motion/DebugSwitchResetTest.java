package com.voidreclaimer.ship.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

/** The ship layer's debug switches last while their server runs: a world opened next starts as it ships (approved idea i114). */
class DebugSwitchResetTest {
    @Test
    void aStoppedServerPutsTheSwitchesBack() {
        try {
            ShipSweeper.setPasses(1);
            ShipSpeedLimit.measuring = true;
            ShipSweeper.onServerStopped(null);
            ShipSpeedLimit.onServerStopped(null);
            assertEquals(ShipSweeper.PASSES, ShipSweeper.passes(), "the sweep's passes");
            assertFalse(ShipSpeedLimit.measuring, "the speed limit's bench switch");
        } finally {
            ShipSweeper.setPasses(0);
            ShipSpeedLimit.measuring = false;
        }
    }
}
