package com.voidreclaimer.ship.jump;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** When a coast after a jump is told its hull's speed again (jump-keeps-crew). */
class JumpedCrewTest {
    @Test
    void aCoastIsToldOnlyASpeedThatChangedAndNotEveryTick() {
        Vec3 coast = new Vec3(0, 0, 6);
        assertTrue(JumpedCrew.tells(JumpedCrew.EVERY, coast, new Vec3(0, 0, 6.3)), "the pilot steers");
        assertTrue(JumpedCrew.tells(JumpedCrew.EVERY, coast, Vec3.ZERO), "the pilot stops the ship");
        assertFalse(JumpedCrew.tells(JumpedCrew.EVERY - 1, coast, Vec3.ZERO), "told a moment ago");
        assertFalse(JumpedCrew.tells(100, coast, new Vec3(0.1, 0, 6)), "the ship flies on as it did");
    }
}
