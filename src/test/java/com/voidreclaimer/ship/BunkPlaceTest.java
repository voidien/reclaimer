package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Where a body lies in a Bunk ({@link BunkPlace}). */
class BunkPlaceTest {
    @Test
    void aBodyLiesOnItsBackWithItsHeadToThePillow() {
        for (Direction head : Direction.Plane.HORIZONTAL) {
            Vector3f up = BunkPlace.turn(head).transform(new Vector3f(0, 1, 0));
            Vector3f front = BunkPlace.turn(head).transform(new Vector3f(0, 0, 1));
            assertEquals(0f, up.distance(head.step()), 1e-5f, head + ": its head points to " + up);
            assertEquals(0f, front.distance(new Vector3f(0, 1, 0)), 1e-5f, head + ": its front faces " + front);
        }
    }

    @Test
    void theEyesAreOverThePillowAndTheFeetDownTheBed() {
        for (Direction head : Direction.Plane.HORIZONTAL) {
            Vec3 way = Vec3.atLowerCornerOf(head.getNormal());
            Vec3 eyes = BunkPlace.eyes(head, 1.8, 1.62, 0.6);
            Vec3 feet = BunkPlace.feet(head, 1.8, 0.6);
            assertTrue(eyes.dot(way) > 0.0 && eyes.dot(way) < 0.3125, head + ": the eyes are " + eyes.dot(way) + " to the pillow's side");
            assertEquals(-1.5, feet.dot(way), 1e-9, "a Mech's feet end at the foot's far edge");
            assertTrue(eyes.y > BunkPlace.MATTRESS && eyes.y < 1.0, "the eyes are " + eyes.y + " up");
        }
    }

    @Test
    void aMechFitsAndABiggerBodyDoesNot() {
        assertTrue(BunkPlace.fits(1.8));
        assertFalse(BunkPlace.fits(2.16));
    }
}
