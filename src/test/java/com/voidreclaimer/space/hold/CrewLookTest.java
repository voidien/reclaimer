package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * A crossing's look on its own client ({@link CrewLook}): the view the player has at its hold's next tick, measured by the hull's
 * orientation the exact turn started from, so a turn the mouse made while the word waited is kept (the reviewer of reheld-crew-look).
 */
class CrewLookTest {
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    /** The hull's orientation the turn starts from: off every axis, so a look measured by any other is off too. */
    private static final Quaterniond FROM = new Quaterniond().rotateY(Math.toRadians(35)).rotateX(Math.toRadians(20)).rotateZ(Math.toRadians(25));

    private static Hold hold() {
        return new Hold(new UUID(1L, 2L), Direction.UP, 0.08, Vec3.ZERO);
    }

    private static Vec3 world(Quaterniond orientation, Vec3 inFrame) {
        Vector3d turned = orientation.transform(new Vector3d(inFrame.x, inFrame.y, inFrame.z));
        return new Vec3(turned.x, turned.y, turned.z);
    }

    /** The basis the hold's look is measured in (as {@code Holds.lookBasis} reads it once the look is carried). */
    private static FrameLook.Basis basis(Hold hold) {
        return FrameLook.basis(hold.up, hold.lookUp);
    }

    private static double degrees(Vec3 a, Vec3 b) {
        return Math.toDegrees(Math.atan2(a.cross(b).length(), a.dot(b)));
    }

    @Test
    void theViewAtTheTickIsMeasuredByTheTurnsStart() {
        Hold hold = hold();
        assertTrue(CrewLook.hear(hold, FROM, false));
        // Where it looked in the ship's frame when the word was sent...
        Vec3 inFrame = new Vec3(0.3, -0.4, 0.866).normalize();
        Vec3 view = world(FROM, inFrame);
        assertTrue(CrewLook.take(hold, view, 10.0f, UP, true, false));
        assertNotNull(hold.look);
        assertNull(hold.lookFrom, "taken once");
        double off = degrees(inFrame, FrameLook.look(basis(hold), hold.look.yaw(), hold.look.pitch()));
        assertTrue(off < 0.01, "the look in the frame is " + off + "° off where it looked");
    }

    /** A view the mouse turned while the hold's word waited for its ship (vanilla turns it then) ends up turned: nothing snaps it back. */
    @Test
    void aViewTurnedWhileTheWordWaitedStaysTurned() {
        Hold hold = hold();
        Vec3 atTheTurn = world(FROM, new Vec3(0.0, 0.0, 1.0));
        CrewLook.hear(hold, FROM, false);
        Vector3d mouse = new Vector3d(atTheTurn.x, atTheTurn.y, atTheTurn.z).rotateY(Math.toRadians(90));
        Vec3 turned = new Vec3(mouse.x, mouse.y, mouse.z);
        assertTrue(degrees(atTheTurn, turned) > 45.0, "the mouse turned it");
        CrewLook.take(hold, turned, 0.0f, UP, true, false);
        Vec3 inWorld = world(FROM, FrameLook.look(basis(hold), hold.look.yaw(), hold.look.pitch()));
        assertTrue(degrees(turned, inWorld) < 0.01, "the hold's look, by the turn's start, is " + degrees(turned, inWorld) + "° off the turned view");
    }

    @Test
    void aHoldWithALookKeepsItExactly() {
        Hold hold = hold();
        FrameLook.Angles mine = new FrameLook.Angles(-72.5f, 31.0f);
        hold.look = mine;
        assertFalse(CrewLook.hear(hold, FROM, false), "its mouse turned it: no word is kept");
        assertNull(hold.lookFrom);
        hold.lookFrom = new Quaterniond(FROM);
        assertFalse(CrewLook.take(hold, new Vec3(1.0, 0.0, 0.0), 0.0f, UP, true, false));
        assertSame(mine, hold.look, "its own look stays as it was");
        assertNull(hold.lookFrom);
    }

    @Test
    void aRiderOrAFlyerIsLeftAloneAndTheWordForgotten() {
        Hold riding = hold();
        assertFalse(CrewLook.hear(riding, FROM, true), "a rider hears none");
        assertNull(riding.lookFrom);
        riding.lookFrom = new Quaterniond(FROM);
        assertFalse(CrewLook.take(riding, new Vec3(0.0, 0.0, 1.0), 0.0f, UP, true, true));
        assertNull(riding.look);
        assertNull(riding.lookFrom, "forgotten, not taken later by a pose the hull left");
        Hold flying = hold();
        CrewLook.hear(flying, FROM, false);
        assertFalse(CrewLook.take(flying, new Vec3(0.0, 0.0, 1.0), 0.0f, UP, false, false));
        assertNull(flying.look);
        assertNull(flying.lookFrom);
    }

    @Test
    void noWordNoLook() {
        Hold hold = hold();
        assertFalse(CrewLook.hear(hold, null, false));
        assertFalse(CrewLook.take(hold, new Vec3(0.0, 0.0, 1.0), 0.0f, UP, true, false));
        assertNull(hold.look);
        hold.lookFrom = new Quaterniond(FROM);
        assertFalse(CrewLook.take(hold, Vec3.ZERO, 0.0f, UP, true, false), "a zero view is no way to look");
        assertNull(hold.look);
    }

    @Test
    void aLookMeasuredInTheFrameIsAUnitVector() {
        Vec3 in = CrewLook.inFrame(FROM, new Vec3(0.0, 3.0, 4.0));
        assertEquals(1.0, in.length(), 1.0E-9);
    }

    /**
     * A hold that goes over to another face of the same ship before its next tick ({@code Holds.keepLook}, as a whole word that moves it
     * there makes a new hold) takes the crossing's word not yet taken with it: it is the ship's orientation, whatever the face.
     */
    @Test
    void aWaitingWordGoesOverToAnotherFaceOfTheSameShip() {
        Hold from = hold();
        CrewLook.hear(from, FROM, false);
        Hold to = new Hold(from.ship, Direction.NORTH, 0.08, Vec3.ZERO);
        Holds.keepLook(from, to, 7);
        assertNotNull(to.lookFrom, "the new face's hold lost the word, so the turn would not be taken out");
        assertTrue(to.lookFrom.equals(FROM, 1.0E-12), "the word went over changed: " + to.lookFrom);
        assertNull(to.look, "no look yet: the next tick takes it");
    }

    /** A hold whose mouse turned a look hands that look over, and no word: a stale one would be taken over its look later. */
    @Test
    void aLookGoesOverWithNoWord() {
        Hold from = hold();
        from.look = new FrameLook.Angles(-72.5f, 31.0f);
        from.lookFrom = new Quaterniond(FROM);
        Hold to = new Hold(from.ship, Direction.NORTH, 0.08, Vec3.ZERO);
        to.lookFrom = new Quaterniond(FROM);
        Holds.keepLook(from, to, 7);
        assertNotNull(to.look, "the look did not go over");
        assertNull(to.lookFrom, "a word went over with a look");
    }

    /** Another ship's hold starts with nothing of the old one's. */
    @Test
    void anotherShipsHoldTakesNothing() {
        Hold from = hold();
        CrewLook.hear(from, FROM, false);
        Hold to = new Hold(new UUID(3L, 4L), Direction.UP, 0.08, Vec3.ZERO);
        Holds.keepLook(from, to, 7);
        assertNull(to.lookFrom, "another ship's hold took this ship's word");
        Hold looked = hold();
        looked.look = new FrameLook.Angles(10.0f, 5.0f);
        Hold other = new Hold(new UUID(3L, 4L), Direction.UP, 0.08, Vec3.ZERO);
        Holds.keepLook(looked, other, 7);
        assertNull(other.look, "another ship's hold took this ship's look");
        assertNull(other.lookFrom);
    }
}
