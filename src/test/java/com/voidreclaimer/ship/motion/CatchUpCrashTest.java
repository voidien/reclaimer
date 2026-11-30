package com.voidreclaimer.ship.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.space.OrbitMath;
import java.util.function.DoubleFunction;
import java.util.function.Predicate;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Where a blocked catch-up hands its vessel back to meet what blocks it live ({@link CatchUpCrash}), on straight paths along +x. */
class CatchUpCrashTest {
    private static final Predicate<Vec3> ALL_LOADED = at -> true;

    /** A path from x = 0 along +x at {@code speed} blocks a second. */
    private static DoubleFunction<OrbitMath.Flight> line(double speed) {
        return t -> new OrbitMath.Flight(new Vec3(speed * t, 0, 0), new Vec3(speed, 0, 0));
    }

    @Test
    void aFastVesselIsHandedBackFiveTicksShortOfWhatItMeets() {
        // At 10 blocks a second, 5 ticks are 2.5 blocks, more than the 2 blocks of the gap.
        CatchUpCrash.Plan plan = CatchUpCrash.plan(line(10), 10, ALL_LOADED, at -> at.x < 90);
        CatchUpCrash.HandBack back = assertInstanceOf(CatchUpCrash.HandBack.class, plan);
        double x = 10 * back.t();
        // The contact is the last clear look before x = 90, up to a look's 0.4 blocks short of it; the gap, up to a look over 2.5.
        assertTrue(x <= 90 - 2.5 + 1e-9 && x >= 90 - 2.5 - 0.8 - 1e-9, "handed back at x = " + x);
        assertTrue(back.gap() >= 2.5 - 1e-9 && back.gap() < 2.5 + 0.4, "a gap of " + back.gap());
    }

    @Test
    void aSlowVesselIsHandedBackTwoBlocksShortOfWhatItMeets() {
        // At 2 blocks a second, 5 ticks are half a block: the 2 blocks are the farther.
        CatchUpCrash.HandBack back = assertInstanceOf(CatchUpCrash.HandBack.class, CatchUpCrash.plan(line(2), 50, ALL_LOADED, at -> at.x < 90));
        double x = 2 * back.t();
        assertTrue(x <= 88 + 1e-9 && x >= 88 - 0.8 - 1e-9, "handed back at x = " + x);
        assertTrue(back.gap() >= 2 - 1e-9, "a gap of " + back.gap());
    }

    @Test
    void aLandingWithNoClearPlaceOnItsLast256BlocksIsBuried() {
        // 300 blocks of path, all rock past x = 20: the last 280 blocks are buried.
        assertInstanceOf(CatchUpCrash.Buried.class, CatchUpCrash.plan(line(10), 30, ALL_LOADED, at -> at.x < 20));
        // Rock only past x = 50: its edge is 250 blocks back from the end, inside the stretch looked at.
        CatchUpCrash.HandBack back = assertInstanceOf(CatchUpCrash.HandBack.class, CatchUpCrash.plan(line(10), 30, ALL_LOADED, at -> at.x < 50));
        assertTrue(10 * back.t() <= 47.5 + 1e-9, "handed back at x = " + 10 * back.t());
        // Rock round its own place as well: nothing on the path is clear.
        assertInstanceOf(CatchUpCrash.Buried.class, CatchUpCrash.plan(line(10), 5, ALL_LOADED, at -> false));
    }

    @Test
    void aPlaceNotLoadedYetIsAskedForAndNotJudged() {
        CatchUpCrash.Unloaded wait = assertInstanceOf(CatchUpCrash.Unloaded.class,
                CatchUpCrash.plan(line(10), 10, at -> at.x > 88.5, at -> at.x < 90));
        assertTrue(wait.at().x <= 88.5, "asked for x = " + wait.at().x);
    }

    @Test
    void aPocketShorterThanTheGapHandsItBackAsFarInAsItGoes() {
        // Rock from x = 99.5 on, and a wall under half a block thick at 97: the looks are close enough not to pass it by.
        CatchUpCrash.HandBack back = assertInstanceOf(CatchUpCrash.HandBack.class,
                CatchUpCrash.plan(line(10), 10, ALL_LOADED, at -> at.x < 99.5 && !(at.x >= 97.0 && at.x <= 97.45)));
        double x = 10 * back.t();
        assertTrue(x > 97.45 && x <= 97.45 + 0.4 + 1e-9, "handed back at x = " + x + ", in the pocket");
        assertTrue(back.gap() < 2, "a gap of " + back.gap());
    }

    @Test
    void whatLiesNearerThanTheGapFromItsStartIsMetFromWhereItWoke() {
        CatchUpCrash.HandBack back = assertInstanceOf(CatchUpCrash.HandBack.class, CatchUpCrash.plan(line(10), 2, ALL_LOADED, at -> at.x < 1));
        assertEquals(0, back.t(), 1e-12, "not moved");
    }

    @Test
    void noLookStepsFurtherThanTheStep() {
        // Rock everywhere, so every look is made back to the start: none strides more than 0.4 blocks, under the thinnest wall.
        double[] widest = {0};
        double[] last = {Double.NaN};
        CatchUpCrash.plan(line(37), 4, ALL_LOADED, at -> {
            if (!Double.isNaN(last[0])) {
                widest[0] = Math.max(widest[0], Math.abs(last[0] - at.x));
            }
            last[0] = at.x;
            return false;
        });
        assertTrue(widest[0] <= 0.4 + 1e-9, "a step of " + widest[0] + " blocks");
    }
}
