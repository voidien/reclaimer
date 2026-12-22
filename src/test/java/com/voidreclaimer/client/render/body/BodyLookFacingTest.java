package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Which way a body's model faces (Colossus PR 4): a heavy body's heading while it turns with its weight, an upright walker included. */
class BodyLookFacingTest {
    private static final float HEADING = 30f;
    private static final float VIEW = 120f;
    private static final float BODY = 95f;

    @Test
    void anUprightBodyTurningWithItsWeightFacesItsHeadingNotItsView() {
        assertEquals(HEADING, BodyLook.facingYaw(false, true, HEADING, VIEW, BODY), "a Colossus in flight shows where it points");
    }

    @Test
    void aFlyerTurningWithItsWeightFacesItsHeading() {
        assertEquals(HEADING, BodyLook.facingYaw(true, true, HEADING, VIEW, BODY));
    }

    @Test
    void anUprightBodyNotTurningFacesItsOwnBodyTurnAsTheMechDoes() {
        assertEquals(BODY, BodyLook.facingYaw(false, false, HEADING, VIEW, BODY), "on foot, or a Mech, as vanilla eases the body");
    }

    @Test
    void aFlyerNotTurningFacesItsView() {
        assertEquals(VIEW, BodyLook.facingYaw(true, false, HEADING, VIEW, BODY));
    }

    @Test
    void theColossusAndTheMechAreUprightAndTheFlyersPitch() {
        assertEquals(false, BodyLook.pitches(com.voidreclaimer.VoidReclaimer.id("colossus")));
        assertEquals(false, BodyLook.pitches(com.voidreclaimer.VoidReclaimer.id("mech")));
        assertEquals(true, BodyLook.pitches(com.voidreclaimer.VoidReclaimer.id("shuttle")));
    }
}
