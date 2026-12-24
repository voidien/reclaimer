package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The pure rules of {@link DeckRest}: a resting body's place on a ship is given back gently, and never faster than its cap. */
class DeckRestTest {
    @Test
    void aBodyRestsOnlyAtTheSpeedOfAShipUnderWay() {
        Vec3 ship = new Vec3(0.5, 0, 0);
        assertTrue(DeckRest.rests(ship, ship));
        assertFalse(DeckRest.rests(ship.add(0, 0.01, 0), ship), "a body moving on the deck is at rest");
        assertFalse(DeckRest.rests(Vec3.ZERO, Vec3.ZERO), "a ship that lies still holds a body's place");
    }

    @Test
    void theWayBackIsCappedUnderWhatTheServerTakesForHoldingStill() {
        assertEquals(DeckRest.MOST, DeckRest.toward(new Vec3(30, -40, 0)).length(), 1.0E-12);
        assertTrue(DeckRest.MOST < ServerFlightHandler.HOLDING_BY_A_SHIP, "a passenger given its place back would be charged for flying");
        Vec3 small = new Vec3(0.1, 0, 0);
        assertEquals(small.scale(DeckRest.GAIN), DeckRest.toward(small));
    }

    /** One reading taken from a client's copy of a ship that was a tick behind (0.8 blocks at 16 b/s) moves the place by its share alone. */
    @Test
    void aPlaceIsTheMiddleOfItsReadings() {
        Vec3 place = new Vec3(0.8, 0, 0);
        for (int reading = 2; reading <= DeckRest.READINGS; reading++) {
            place = DeckRest.middle(place, Vec3.ZERO, reading);
        }
        assertEquals(0.8 / DeckRest.READINGS, place.x, 1.0E-9);
    }

    @Test
    void aWayBackNobodySeesIsNotWalked() {
        assertEquals(Vec3.ZERO, DeckRest.toward(new Vec3(DeckRest.ENOUGH * 0.9, 0, 0)));
        assertTrue(DeckRest.toward(new Vec3(DeckRest.ENOUGH * 1.1, 0, 0)).x > 0.0);
    }

    /** A creep of 0.2 blocks a second (the one measured) ends under half a block off, without swinging past the place. */
    @Test
    void aSteadyCreepIsHeldWithinHalfABlockAndGivenBack() {
        double off = 0.0;
        Vec3 back = Vec3.ZERO;
        double most = 0.0;
        for (int tick = 0; tick < 1200; tick++) {
            off += 0.2 / 20.0 + DeckRest.toward(back).x;
            back = DeckRest.smoothed(back, new Vec3(-off, 0, 0));
            most = Math.max(most, Math.abs(off));
        }
        assertTrue(most < 0.5, "crept " + most);
        double past = 0.0;
        for (int tick = 0; tick < 400; tick++) {
            off += DeckRest.toward(back).x;
            back = DeckRest.smoothed(back, new Vec3(-off, 0, 0));
            past = Math.max(past, -off);
        }
        assertEquals(0.0, off, 0.01);
        assertTrue(past < 0.05, "swung " + past + " past its place");
    }
}
