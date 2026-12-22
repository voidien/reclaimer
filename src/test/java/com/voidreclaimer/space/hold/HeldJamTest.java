package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The Mech of the replay of 2026-11-24, pinned on its first rock (world vrfirst6): the rock's real blocks around its feet, read from the
 * world, and the up `debug held` gave. Its box, leaning 39 degrees off the face that held it, rests in a slot one block wide. The feet are where
 * today's Mech (0.6 by 1.8) comes to rest from the replay's (1745.748, -305.458, -3721.626), where that one (0.72 by 2.16) was jammed.
 */
class HeldJamTest {
    private static final double WIDTH = 0.6;
    private static final double HEIGHT = 1.8;
    private static final Vec3 UP = new Vec3(-0.537, 0.775, 0.332).normalize();
    private static final Vec3 FEET = new Vec3(1745.9572296093193, -305.75996079557063, -3721.688489865089);
    /** y, z, and the blocks from x 1742 to 1747: '#' rock, '.' nothing. */
    private static final String[][] ROCK = {
            {"-307", "-3723", "..####"},
            {"-307", "-3722", "....##"},
            {"-307", "-3721", "...###"},
            {"-307", "-3720", "...###"},
            {"-307", "-3719", "....##"},
            {"-306", "-3723", "...###"},
            {"-306", "-3722", ".....#"},
            {"-306", "-3721", "...###"},
            {"-306", "-3720", "....##"},
            {"-306", "-3719", ".....#"},
            {"-305", "-3723", "...###"},
            {"-305", "-3722", "....##"},
            {"-305", "-3721", ".....#"},
            {"-305", "-3720", ".....#"},
            {"-304", "-3723", "....##"},
            {"-304", "-3722", "....##"},
            {"-304", "-3721", ".....#"},
            {"-303", "-3723", ".....#"},
            {"-303", "-3722", ".....#"},
    };

    private static List<AABB> rock() {
        List<AABB> blocks = new ArrayList<>();
        for (String[] row : ROCK) {
            int y = Integer.parseInt(row[0]);
            int z = Integer.parseInt(row[1]);
            for (int i = 0; i < row[2].length(); i++) {
                if (row[2].charAt(i) == '#') {
                    blocks.add(new AABB(1742 + i, y, z, 1743 + i, y + 1, z + 1));
                }
            }
        }
        return blocks;
    }

    /** Jammed in the slot, it stands: before, nothing it met counted as ground, so it was in the air for good and could not walk. */
    @Test
    void aBoxJammedInASlotStands() {
        List<AABB> rock = rock();
        TurnedSweep.Swept fall = TurnedSweep.sweep(UP, FEET, WIDTH, HEIGHT, rock, UP.scale(-0.2));
        assertTrue(-fall.move().dot(UP) < 0.002, "it is stopped whole: " + fall.move());
        assertTrue(fall.grounded(), "stopped whole going down, it stands");
        assertEquals(UP, fall.ground(), "on its own up");
        assertTrue(fall.speed().dot(UP) >= -1.0E-12, "and keeps no speed downward: " + fall.speed());
        assertTrue(TurnedSweep.stands(UP, FEET, WIDTH, HEIGHT, rock, 0.01), "the standing probe agrees");
    }

    /** The way out is still open: it moves west, the way the rock's face looks, and up. */
    @Test
    void theJammedBoxCanStillLeave() {
        List<AABB> rock = rock();
        assertEquals(new Vec3(-0.2, 0, 0), TurnedSweep.sweep(UP, FEET, WIDTH, HEIGHT, rock, new Vec3(-0.2, 0, 0)).move());
        TurnedSweep.Swept rise = TurnedSweep.sweep(UP, FEET, WIDTH, HEIGHT, rock, UP.scale(0.2));
        assertEquals(UP.scale(0.2), rise.move());
        assertFalse(rise.grounded(), "rising, it does not stand");
    }

    /** A wall facing west (-X), its face 57.5 degrees off this up: too steep to stand on, and leaning away from a box pushed at it. */
    private static List<AABB> wall() {
        List<AABB> wall = new ArrayList<>();
        for (int y = -4; y <= 8; y++) {
            for (int z = -2; z <= 2; z++) {
                wall.add(new AABB(1, y, z, 2, y + 1, z + 1));
            }
        }
        return wall;
    }

    /** The feet of a box brought against the wall. */
    private static Vec3 atTheWall(List<AABB> wall) {
        Vec3 feet = new Vec3(0.2, 0.0, 0.5);
        return feet.add(TurnedSweep.sweep(UP, feet, WIDTH, HEIGHT, wall, new Vec3(1, 0, 0)).move());
    }

    /** A box sliding down one steep face is not jammed: it goes on down, and does not stand. */
    @Test
    void aSlideDownASteepFaceIsNotAJam() {
        List<AABB> wall = wall();
        TurnedSweep.Swept slide = TurnedSweep.sweep(UP, atTheWall(wall), WIDTH, HEIGHT, wall, UP.scale(-0.5));
        assertTrue(slide.hitAcross(), "it meets the wall: " + slide.move());
        assertFalse(slide.grounded(), "it slides: " + slide.move());
        assertTrue(-slide.move().dot(UP) > 0.1, "and goes down: " + slide.move());
    }

    /** Settled in the slot after a long fall, with no rounding short of contact, it stands by the move and by the probe alike. */
    @Test
    void settledInTheSlotItStandsBothWays() {
        List<AABB> rock = rock();
        Vec3 feet = FEET;
        for (int i = 0; i < 40; i++) {
            feet = feet.add(TurnedSweep.sweep(UP, feet, WIDTH, HEIGHT, rock, UP.scale(-0.2)).move());
        }
        assertTrue(FEET.distanceTo(feet) < 0.01, "it was at rest already: " + feet);
        assertTrue(TurnedSweep.sweep(UP, feet, WIDTH, HEIGHT, rock, UP.scale(-0.016)).grounded(), "the client's move, the pull alone");
        assertTrue(TurnedSweep.stands(UP, feet, WIDTH, HEIGHT, rock, 0.01), "the server's probe");
        assertTrue(TurnedSweep.sweep(UP, feet, WIDTH, HEIGHT, rock, UP.scale(-0.0016)).grounded(), "a worn rock's pull, a tenth of that");
        // The sweep a body really moves by takes a step (Holds.turnedSweep, worldSweep): in the air, and as one that stood last tick.
        assertTrue(TurnedSweep.sweep(UP, feet, WIDTH, HEIGHT, rock, List.of(), UP.scale(-0.016), 0.6, null, false).grounded(),
                "the stepping sweep, from the air");
        assertTrue(TurnedSweep.sweep(UP, feet, WIDTH, HEIGHT, rock, List.of(), UP.scale(-0.016), 0.6, UP, false).grounded(),
                "the stepping sweep, having stood");
    }

    /** Pushed into a steep face that leans away with a little fall in the move, the box slides up it and does not stand: no climbing. */
    @Test
    void aWalkIntoASteepFaceDoesNotStand() {
        List<AABB> wall = wall();
        Vec3 feet = atTheWall(wall);
        Vec3 across = new Vec3(1, 0, 0).subtract(UP.scale(UP.x)).normalize();
        double rose = 0.0;
        for (int i = 0; i < 100; i++) {
            TurnedSweep.Swept walk = TurnedSweep.sweep(UP, feet, WIDTH, HEIGHT, wall, across.scale(0.1).add(UP.scale(-0.0019)));
            assertFalse(walk.grounded(), "tick " + i + ": against a face too steep to stand on, it does not stand");
            feet = feet.add(walk.move());
            rose += walk.move().dot(UP);
            // What the pull would do to a body that does not stand, a tick's fall.
            feet = feet.add(TurnedSweep.sweep(UP, feet, WIDTH, HEIGHT, wall, UP.scale(-0.08)).move());
        }
        assertTrue(rose > 0.0, "the push does take it up the face, tick by tick: " + rose);
    }

    /** The weakest pull against one steep face is no jam: a worn rock's 0.0016 a tick still slides, and does not stand. */
    @Test
    void aWeakPullAgainstASteepFaceDoesNotStand() {
        List<AABB> wall = wall();
        Vec3 feet = atTheWall(wall);
        TurnedSweep.Swept slide = TurnedSweep.sweep(UP, feet, WIDTH, HEIGHT, wall, UP.scale(-0.0016));
        assertTrue(slide.hitAcross(), "it meets the wall: " + slide.move());
        assertFalse(slide.grounded(), "it slides");
        assertFalse(TurnedSweep.stands(UP, feet, WIDTH, HEIGHT, wall, 0.01), "and the probe agrees");
    }
}
