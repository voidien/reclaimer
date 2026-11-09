package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.body.BodyBoxes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** A held body's move with an up off its face's axis (plan step 3.2): its box turned to that up, through the turned-box backend. */
class TurnedSweepTest {
    private static final double EPS = 1.0E-9;
    private static final double WIDTH = 0.6;
    private static final double HEIGHT = 1.8;

    /** A level deck of whole blocks, its top at y = 1. */
    private static List<AABB> deck() {
        List<AABB> blocks = new ArrayList<>();
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                blocks.add(new AABB(x, 0, z, x + 1, 1, z + 1));
            }
        }
        return blocks;
    }

    /** {@code degrees} off +Y, leaning toward +X. */
    private static Vec3 leaning(double degrees) {
        double r = Math.toRadians(degrees);
        return new Vec3(Math.sin(r), Math.cos(r), 0.0);
    }

    @Test
    void anUpOnItsFacesAxisKeepsThePlaneSweep() {
        assertTrue(TurnedSweep.onAxis(new Vec3(0, 1, 0), Direction.UP));
        assertTrue(TurnedSweep.onAxis(new Vec3(0, 0, -1), Direction.NORTH));
        assertFalse(TurnedSweep.onAxis(new Vec3(0, -1, 0), Direction.UP), "the other way along the axis");
        assertFalse(TurnedSweep.onAxis(leaning(0.01), Direction.UP), "a hundredth of a degree off");
    }

    @Test
    void anUprightBoxIsThePlaneSweepsBox() {
        Vec3 feet = new Vec3(2.25, 1.0, -0.5);
        for (Direction face : Direction.values()) {
            AABB plane = FrameSweep.bodyBox(face, feet, WIDTH, HEIGHT);
            AABB turned = TurnedSweep.bodyBox(HoldRule.axis(face), feet, WIDTH, HEIGHT).bounds();
            for (Direction.Axis axis : Direction.Axis.values()) {
                assertEquals(plane.min(axis), turned.min(axis), EPS, face + " " + axis + " min");
                assertEquals(plane.max(axis), turned.max(axis), EPS, face + " " + axis + " max");
            }
        }
    }

    @Test
    void aLeaningBoxStandsOnItsFeetAlongItsUp() {
        Vec3 up = leaning(30);
        Vec3 feet = new Vec3(0.5, 1.0, 0.5);
        BodyBoxes.Box box = TurnedSweep.bodyBox(up, feet, WIDTH, HEIGHT);
        Vec3 middle = feet.add(up.scale(HEIGHT / 2.0));
        assertEquals(0.0, new Vector3d(middle.x, middle.y, middle.z).sub(box.middle()).length(), EPS, "its middle is half its height up");
        Vector3d ownUp = box.turn().transform(new Vector3d(0, 1, 0));
        assertEquals(0.0, ownUp.sub(up.x, up.y, up.z).length(), EPS, "its own up is the hold's");
        assertEquals(1.0, TurnedSweep.turnTo(new Vec3(0, -1, 0)).transform(new Vector3d(0, 1, 0)).y * -1.0, EPS, "straight down turns too");
    }

    @Test
    void aLeaningBodyLandsOnTheDeckAndLosesItsFall() {
        Vec3 up = leaning(30);
        Vec3 velocity = up.scale(-2.0);
        TurnedSweep.Swept swept = TurnedSweep.sweep(up, new Vec3(0.5, 2.5, 0.5), WIDTH, HEIGHT, deck(), velocity);
        assertTrue(swept.grounded() && swept.hitUp() && !swept.hitAcross(), "landed: " + swept);
        assertTrue(swept.move().length() < 2.0 - 1.0E-6, "the deck stopped it: " + swept.move());
        assertEquals(0.0, swept.speed().y, EPS, "it keeps nothing into the deck: " + swept.speed());
        assertTrue(swept.speed().x < -1.0E-3, "and slides on along the deck the way it leant: " + swept.speed());
    }

    @Test
    void aBodyPressedOntoTheFaceItStandsOnDoesNotSlide() {
        Vec3 up = leaning(30);
        TurnedSweep.Swept landed = TurnedSweep.sweep(up, new Vec3(0.5, 2.5, 0.5), WIDTH, HEIGHT, deck(), up.scale(-2.0));
        assertTrue(landed.ground() != null && landed.ground().distanceTo(new Vec3(0, 1, 0)) < EPS, "it stands on the deck's top: " + landed);
        Vec3 resting = new Vec3(0.5, 2.5, 0.5).add(landed.move());
        // Pulled along the face it stands on, not along its own up: the deck takes all of it, so nothing is left to slide with.
        TurnedSweep.Swept pressed = TurnedSweep.sweep(up, resting, WIDTH, HEIGHT, deck(), landed.ground().scale(-0.08));
        assertTrue(pressed.grounded(), "pressed onto the deck, it still stands: " + pressed);
        assertEquals(0.0, pressed.move().length(), 1.0E-6, "it moved: " + pressed.move());
        assertEquals(0.0, pressed.speed().length(), 1.0E-6, "it kept a speed to slide with: " + pressed.speed());
        TurnedSweep.Swept free = TurnedSweep.sweep(up, resting.add(up), WIDTH, HEIGHT, deck(), new Vec3(0.1, 0, 0));
        assertTrue(free.ground() == null && !free.grounded(), "meeting nothing, it stands on nothing: " + free);
    }

    @Test
    void aWallAcrossItsUpIsNoGround() {
        Vec3 up = leaning(10);
        List<AABB> wall = new ArrayList<>();
        for (int y = 1; y <= 4; y++) {
            for (int z = -2; z <= 2; z++) {
                wall.add(new AABB(3, y, z, 4, y + 1, z + 1));
            }
        }
        TurnedSweep.Swept swept = TurnedSweep.sweep(up, new Vec3(0.5, 1.5, 0.5), WIDTH, HEIGHT, wall, new Vec3(4.0, 0.0, 0.0));
        assertTrue(swept.hitAcross() && !swept.grounded() && !swept.hitUp(), "a wall: " + swept);
        assertEquals(0.0, swept.speed().x, EPS, "its speed into the wall is gone");

        TurnedSweep.Swept free = TurnedSweep.sweep(up, new Vec3(0.5, 1.5, 0.5), WIDTH, HEIGHT, wall, new Vec3(0.5, 0.0, 0.0));
        assertTrue(!free.grounded() && !free.hitUp() && !free.hitAcross(), "met nothing: " + free);
        assertEquals(0.5, free.move().x, EPS);
    }

    @Test
    void aBodyStandsOnlyWhereItsDownMeetsTheDeck() {
        Vec3 up = leaning(30);
        Vec3 feet = new Vec3(0.5, 2.5, 0.5);
        TurnedSweep.Swept landed = TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, deck(), up.scale(-2.0));
        Vec3 resting = feet.add(landed.move());
        assertTrue(TurnedSweep.stands(up, resting, WIDTH, HEIGHT, deck(), 0.01), "resting on the deck");
        assertFalse(TurnedSweep.stands(up, resting.add(up.scale(0.5)), WIDTH, HEIGHT, deck(), 0.01), "half a block above it");
    }

    @Test
    void turningOnTheDeckPushesItUpOrNotAtAll() {
        Vec3 feet = new Vec3(0.5, 1.0, 0.5);
        Optional<Vec3> push = TurnedSweep.turnPush(new Vec3(0, 1, 0), leaning(30), feet, WIDTH, HEIGHT, deck());
        assertTrue(push.isPresent() && push.get().y > 1.0E-3, "a corner that dips into the deck is pushed out of it: " + push);
        Optional<Vec3> clear = TurnedSweep.turnPush(new Vec3(0, 1, 0), leaning(30), feet.add(0, 2, 0), WIDTH, HEIGHT, deck());
        assertEquals(Optional.of(Vec3.ZERO), clear, "nothing in the way up in the air");
    }
}
