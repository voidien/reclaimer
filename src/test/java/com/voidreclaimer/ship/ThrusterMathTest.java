package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ThrusterMathTest {
    private static final double EPS = 1.0E-9;

    @Test
    void redstoneSignalIsTheThrottle() {
        assertEquals(0.0, ThrusterMath.throttle(0), EPS);
        assertEquals(1.0, ThrusterMath.throttle(15), EPS);
        assertEquals(1.0 / 3.0, ThrusterMath.throttle(5), EPS);
        assertEquals(1.0, ThrusterMath.throttle(99), EPS, "clamped high");
        assertEquals(0.0, ThrusterMath.throttle(-1), EPS, "clamped low");
    }

    @Test
    void forceScalesWithFuelThrottleAndSpin() {
        assertEquals(400.0, ThrusterMath.chemicalForce(400, 1, 1, 1), EPS);
        assertEquals(200.0, ThrusterMath.chemicalForce(400, 0.5, 1, 1), EPS);
        assertEquals(100.0, ThrusterMath.chemicalForce(400, 1, 0.25, 1), EPS);
        assertEquals(200.0, ThrusterMath.chemicalForce(400, 1, 1, 0.5), EPS);
    }

    @Test
    void aFasterShaftDoesNotPushHarderThanFullSpin() {
        assertEquals(400.0, ThrusterMath.chemicalForce(400, 1, 1, 4.0), EPS);
        assertEquals(2.0, ThrusterMath.burn(2, 1, 4.0), EPS, "nor does it burn more");
    }

    @Test
    void noThrottleOrNoSpinMeansNoForceAndNoBurn() {
        assertEquals(0.0, ThrusterMath.chemicalForce(400, 1, 0, 1), EPS);
        assertEquals(0.0, ThrusterMath.chemicalForce(400, 1, 1, 0), EPS);
        assertEquals(0.0, ThrusterMath.burn(2, 0, 1), EPS);
        assertEquals(0.0, ThrusterMath.burn(2, 1, 0), EPS);
    }

    @Test
    void burnFollowsTheThrottle() {
        assertTrue(ThrusterMath.burn(2, 0.5, 1) < ThrusterMath.burn(2, 1, 1));
        assertEquals(1.0, ThrusterMath.burn(2, 0.5, 1), EPS);
    }

    @Test
    void anIonThrusterDrawsAndPushesByThrottle() {
        ThrusterMath.IonDraw full = ThrusterMath.ionDraw(60, 80, 1.0, 1000, 1.0);
        assertEquals(60.0, full.force(), EPS);
        assertEquals(80, full.energy());
        ThrusterMath.IonDraw half = ThrusterMath.ionDraw(60, 80, 0.5, 1000, 1.0);
        assertEquals(30.0, half.force(), EPS);
        assertEquals(40, half.energy());
    }

    @Test
    void aShortBufferGivesAProportionalPush() {
        ThrusterMath.IonDraw low = ThrusterMath.ionDraw(60, 80, 1.0, 20, 1.0);
        assertEquals(15.0, low.force(), EPS);
        assertEquals(20, low.energy());
    }

    @Test
    void anIonThrusterDoesNothingWithoutPowerOrThrottle() {
        assertEquals(new ThrusterMath.IonDraw(0.0, 0), ThrusterMath.ionDraw(60, 80, 1.0, 0, 1.0));
        assertEquals(new ThrusterMath.IonDraw(0.0, 0), ThrusterMath.ionDraw(60, 80, 0.0, 1000, 1.0));
        assertEquals(new ThrusterMath.IonDraw(0.0, 0), ThrusterMath.ionDraw(60, 0, 1.0, 1000, 1.0), "a zero draw config turns it off");
    }

    @Test
    void airCutsTheDrawWithThePush() {
        ThrusterMath.IonDraw inAir = ThrusterMath.ionDraw(60, 80, 1.0, 1000, 0.2);
        assertEquals(12.0, inAir.force(), EPS);
        assertEquals(16, inAir.energy(), "a fifth of the push for a fifth of the energy");
        ThrusterMath.IonDraw thin = ThrusterMath.ionDraw(60, 80, 0.5, 1000, 0.6);
        assertEquals(18.0, thin.force(), EPS);
        assertEquals(24, thin.energy());
        ThrusterMath.IonDraw shortInAir = ThrusterMath.ionDraw(60, 80, 1.0, 8, 0.2);
        assertEquals(6.0, shortInAir.force(), EPS, "a short buffer in air still gives a proportional push");
        assertEquals(8, shortInAir.energy());
        assertEquals(new ThrusterMath.IonDraw(0.0, 0), ThrusterMath.ionDraw(60, 80, 1.0, 1000, 0.0), "no share left: no push, no draw");
    }

    @Test
    void airWeakensAnIonThrusterFromFullInSpaceToItsShareInFullAir() {
        assertEquals(1.0, ThrusterMath.airShare(0.0, 0.2), EPS, "space");
        assertEquals(0.2, ThrusterMath.airShare(1.0, 0.2), EPS, "full air");
        assertEquals(0.6, ThrusterMath.airShare(0.5, 0.2), EPS, "half air, as on a Ruined Earth not yet restored");
        assertEquals(0.2, ThrusterMath.airShare(3.0, 0.2), EPS, "thicker than full is no weaker");
        assertEquals(1.0, ThrusterMath.airShare(-1.0, 0.2), EPS, "no less than vacuum");
        assertEquals(1.0, ThrusterMath.airShare(Double.NaN, 0.2), EPS, "an unreadable pressure is space, never a NaN force");
        assertEquals(1.0, ThrusterMath.airShare(1.0, 1.0), EPS, "a share of 1 turns the weakening off");
        assertEquals(0.0, ThrusterMath.airShare(1.0, 0.0), EPS);
    }
}
