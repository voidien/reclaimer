package com.voidreclaimer.client.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HeldStuckTest {
    private static final Vec3 SPOT = new Vec3(1745.748, -305.458, -3721.626);

    private static HeldStuck.Watch after(int ticks, boolean pressed, Vec3 feet) {
        HeldStuck.Watch watch = null;
        for (int i = 0; i <= ticks; i++) {
            watch = HeldStuck.step(watch, pressed, feet);
        }
        return watch;
    }

    @Test
    void aBodyStillUnderItsKeysIsToldAfterThreeSeconds() {
        assertFalse(HeldStuck.says(after(HeldStuck.AFTER - 1, true, SPOT)), "not before three seconds");
        assertTrue(HeldStuck.says(after(HeldStuck.AFTER, true, SPOT)), "at three seconds");
    }

    @Test
    void theLineComesAgainBeforeTheActionBarDropsIt() {
        assertFalse(HeldStuck.says(after(HeldStuck.AFTER + 1, true, SPOT)), "not every tick");
        assertTrue(HeldStuck.says(after(HeldStuck.AFTER + HeldStuck.AGAIN, true, SPOT)), "again while it goes on");
        assertTrue(HeldStuck.AGAIN <= 60, "the action bar keeps a line 60 ticks");
    }

    @Test
    void noKeysNoLine() {
        assertNull(after(200, false, SPOT), "a body standing with no key pressed is not stuck");
    }

    @Test
    void aBodyNotHeldIsNotWatched() {
        assertNull(after(200, true, null));
    }

    @Test
    void lettingTheKeysGoStartsTheCountAgain() {
        HeldStuck.Watch watch = after(HeldStuck.AFTER - 1, true, SPOT);
        watch = HeldStuck.step(watch, false, SPOT);
        watch = HeldStuck.step(watch, true, SPOT);
        assertEquals(0, watch.ticks());
    }

    @Test
    void aWalkingBodyIsNeverTold() {
        HeldStuck.Watch watch = null;
        Vec3 feet = SPOT;
        for (int i = 0; i < 400; i++) {
            feet = feet.add(0.06, 0, 0);
            watch = HeldStuck.step(watch, true, feet);
            assertFalse(HeldStuck.says(watch), "tick " + i);
        }
    }

    @Test
    void aTremblingBodyIsStillStuck() {
        HeldStuck.Watch watch = null;
        boolean said = false;
        for (int i = 0; i <= HeldStuck.AFTER; i++) {
            watch = HeldStuck.step(watch, true, SPOT.add(i % 2 == 0 ? 0.001 : -0.001, 0, 0));
            said |= HeldStuck.says(watch);
        }
        assertTrue(said, "a thousandth of a block each way is not a move");
    }

    @Test
    void withTheSwitchOffTheLineNamesTheSwitchNotSpace() {
        assertEquals(HeldStuck.ROCK, HeldStuck.key(true, false));
        assertEquals(HeldStuck.SHIP, HeldStuck.key(false, false));
        assertEquals(HeldStuck.ROCK_OFF, HeldStuck.key(true, true));
        assertEquals(HeldStuck.SHIP_OFF, HeldStuck.key(false, true));
    }

    @Test
    void aHoldTakingAFlyingBodyIsToldAtOnce() {
        assertTrue(HeldStuck.takesFlying(true, true), "it flew a tick ago and is held now");
        assertFalse(HeldStuck.takesFlying(false, true), "a body that was not flying and is held (a Mech on its boots) is not told");
        assertFalse(HeldStuck.takesFlying(true, false), "a flying body that is not held is not told");
        assertFalse(HeldStuck.takesFlying(false, false));
    }
}
