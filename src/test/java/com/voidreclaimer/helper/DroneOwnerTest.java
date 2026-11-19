package com.voidreclaimer.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class DroneOwnerTest {
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID PLACER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID NEAR = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID STAND_IN = UUID.fromString("00000000-0000-0000-0000-000000000004");

    @Test
    void aPlayersOwnDroneIsTheirsWhoeverElseIsNear() {
        assertEquals(PLAYER, DroneOwner.pick(PLAYER, false, false, NEAR));
        assertEquals(PLAYER, DroneOwner.pick(PLAYER, false, false, null));
    }

    @Test
    void aDroneNoOneReleasesBelongsToNoOne() {
        assertNull(DroneOwner.pick(null, false, false, null));
    }

    @Test
    void aDeployerThatKnowsItsPlacerReleasesTheirDroneEvenWithAnotherPlayerCloser() {
        assertEquals(PLACER, DroneOwner.pick(PLACER, true, true, NEAR));
        assertEquals(PLACER, DroneOwner.pick(PLACER, true, true, null));
    }

    @Test
    void aDeployerThatDoesNotKnowItsPlacerReleasesTheNearestPlayersDroneNotItsOwnStandIn() {
        assertEquals(NEAR, DroneOwner.pick(STAND_IN, true, false, NEAR));
    }

    @Test
    void aDeployerThatDoesNotKnowItsPlacerWithNoPlayerAboutReleasesADroneThatIsNoOnes() {
        assertNull(DroneOwner.pick(STAND_IN, true, false, null));
    }
}
