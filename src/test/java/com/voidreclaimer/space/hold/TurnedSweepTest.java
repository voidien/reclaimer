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

    /** {@link #deck} with a wall of whole blocks, {@code high} blocks tall, from x = 2 on. */
    private static List<AABB> deckWithStep(int high) {
        List<AABB> blocks = deck();
        for (int x = 2; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                blocks.add(new AABB(x, 1, z, x + 1, 1 + high, z + 1));
            }
        }
        return blocks;
    }

    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    /** A walking tick toward +X, pressed onto the deck as a held body is. */
    private static final Vec3 WALK = new Vec3(0.2, -0.08, 0.0);

    /** Where a body leaning {@code degrees} toward +X stands on the deck, {@code back} short of the wall at x = 2. */
    private static Vec3 standing(List<AABB> blocks, double degrees, double x) {
        Vec3 up = leaning(degrees);
        Vec3 feet = new Vec3(x, 1.0, 0.5).add(up.scale(0.3));
        return feet.add(BodyBoxes.straight(List.of(TurnedSweep.bodyBox(up, feet, WIDTH, HEIGHT)), blocks.stream().map(BodyBoxes.Box::of).toList(),
                new Vec3(0.0, -1.0, 0.0)).move());
    }

    /** Walks toward +X for {@code ticks}, pressed onto the deck, stepping up to {@code step}; returns the feet. */
    private static Vec3 walk(List<AABB> blocks, double degrees, double step, int ticks) {
        Vec3 up = leaning(degrees);
        // A steep lean toward the wall starts further back, so its head is clear of it, and walks that much longer.
        boolean steep = Math.abs(degrees) > 35;
        Vec3 feet = standing(blocks, degrees, steep ? 0.0 : 1.2);
        Vec3 stood = UP;
        for (int tick = 0; tick < ticks + (steep ? 6 : 0); tick++) {
            TurnedSweep.Swept swept = TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, blocks, List.of(), WALK, step, stood, false);
            feet = feet.add(swept.move());
            stood = swept.ground();
        }
        return feet;
    }

    @Test
    void aLeaningBodyClimbsAStepWhicheverWayItLeans() {
        for (double degrees : new double[] {10, -10, 30, -30, -42, -48}) {
            Vec3 feet = walk(deckWithStep(1), degrees, 1.2, 8);
            // A steep lean away from the step puts its feet on the step's edge first, its box behind them.
            assertTrue(feet.x > (degrees < -35 ? 2.0 : 2.3) && feet.y > 1.9, degrees + " degrees: it is on the step: " + feet);
            Vec3 none = walk(deckWithStep(1), degrees, 0.0, 8);
            assertTrue(none.x < 2.0 && none.y < 1.5, degrees + " degrees: with no step height it stays below: " + none);
            Vec3 high = walk(deckWithStep(2), degrees, 1.2, 8);
            assertTrue(high.x < 2.0 && high.y < 1.5, degrees + " degrees: two blocks are no step: " + high);
        }
        // Leaning over 40 degrees toward a step, neither way up lands the box on its feet (it comes down with its side on the step's
        // edge): it does not step, but slides up the edge on that side, with or without a step height, and gets there later.
        for (double degrees : new double[] {42, 48}) {
            Vec3 feet = Vec3.ZERO;
            for (int ticks = 8; ticks <= 44 && !(feet.x > 2.3 && feet.y > 1.9); ticks += 2) {
                feet = walk(deckWithStep(1), degrees, 1.2, ticks);
            }
            assertTrue(feet.x > 2.3 && feet.x < 5.0 && feet.y > 1.9, degrees + " degrees: it gets onto the step in the end: " + feet);
        }
    }

    @Test
    void aStepsClimbIsNoSpeedAndABodyInTheAirDoesNotStep() {
        Vec3 up = leaning(10);
        List<AABB> blocks = deckWithStep(1);
        Vec3 feet = standing(blocks, 10, 1.2);
        TurnedSweep.Swept stepped = null;
        for (int tick = 0; tick < 4 && (stepped == null || stepped.move().y < 0.5); tick++) {
            stepped = TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, blocks, List.of(), WALK, 1.2, UP, false);
            feet = feet.add(stepped.move());
        }
        assertTrue(stepped.move().y > 0.9 && stepped.grounded(), "it rose a block and landed: " + stepped.move());
        assertEquals(0.0, Math.min(Math.abs(stepped.speed().y), Math.abs(stepped.speed().dot(up))), EPS, "the climb is no speed the way it went");
        assertTrue(stepped.speed().x > 0.1, "it keeps its walk");
        Vec3 inAir = standing(blocks, 10, 1.45).add(0.0, 0.5, 0.0);
        Vec3 rising = new Vec3(0.2, 0.1, 0.0);
        assertEquals(TurnedSweep.sweep(up, inAir, WIDTH, HEIGHT, blocks, rising).move(),
                TurnedSweep.sweep(up, inAir, WIDTH, HEIGHT, blocks, List.of(), rising, 1.2, null, false).move(), "a body in the air does not step");
    }

    @Test
    void theServerTakesAStepsClaimWhole() {
        for (double degrees : new double[] {10, -10, 30, -30}) {
            Vec3 up = leaning(degrees);
            List<AABB> blocks = deckWithStep(1);
            Vec3 feet = standing(blocks, degrees, 1.2);
            Vec3 claimed = Vec3.ZERO;
            for (int tick = 0; tick < 6 && claimed.y < 0.5; tick++) {
                feet = feet.add(claimed);
                claimed = TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, blocks, List.of(), WALK, 1.2, UP, false).move();
            }
            assertTrue(claimed.y > 0.5, degrees + " degrees: a step was taken: " + claimed);
            Vec3 straight = TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, blocks, claimed).move();
            if (degrees > 0) {
                // Leaning toward the step, its box overhangs the edge (leaning away, a straight sweep slides up the corner and gets near).
                assertTrue(straight.distanceTo(claimed) > 0.05, degrees + " degrees: a straight sweep of the step's move catches on the step: " + straight);
            }
            // The server may not know the face the client stood on: with it and without it.
            for (Vec3 stood : new Vec3[] {UP, null}) {
                Vec3 taken = TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, blocks, List.of(), claimed, 1.2, stood, true).move();
                assertEquals(0.0, taken.distanceTo(claimed), 1.0E-6, degrees + " degrees: the claim is taken whole: " + taken + " against " + claimed);
            }
            // A claim through a wall too high to step is still stopped.
            Vec3 stopped = TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, deckWithStep(3), List.of(), new Vec3(0.6, 1.0, 0.0), 1.2, UP, true).move();
            assertTrue(feet.x + stopped.x < 2.0, degrees + " degrees: a wall is no step: " + stopped);
        }
    }

    @Test
    void aJumpAgainstAStepKeepsItsRise() {
        for (double degrees : new double[] {10, -10, 0.001}) {
            Vec3 up = leaning(degrees);
            List<AABB> blocks = deckWithStep(1);
            Vec3 feet = standing(blocks, degrees, 1.2);
            for (int tick = 0; tick < 6; tick++) {
                feet = feet.add(TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, blocks, WALK).move());
            }
            Vec3 jump = new Vec3(0.3, 0.42, 0.0);
            TurnedSweep.Swept plain = TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, blocks, jump);
            TurnedSweep.Swept jumped = TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, blocks, List.of(), jump, 1.2, UP, false);
            assertTrue(plain.hitAcross(), degrees + " degrees: the jump meets the step: " + plain.move());
            assertEquals(plain.move(), jumped.move(), degrees + " degrees: a body going up does not step");
            assertEquals(plain.speed(), jumped.speed(), degrees + " degrees: and keeps its speed up");
        }
    }

    @Test
    void aClaimThatRisesMoreThanAStepIsNotWalkedAsOne() {
        Vec3 up = leaning(10);
        List<AABB> blocks = deckWithStep(1);
        Vec3 feet = standing(blocks, 10, 1.2);
        Vec3 walked = Vec3.ZERO;
        for (int tick = 0; tick < 6 && walked.x > -1 && TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, blocks, WALK).move().x > 0.01; tick++) {
            feet = feet.add(TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, blocks, WALK).move());
        }
        // Up a block and a half and over the step in one claim, with a step of 1.2: a straight sweep slides up the step's side.
        Vec3 claim = new Vec3(0.6, 1.5, 0.0);
        Vec3 taken = TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, blocks, List.of(), claim, 1.2, UP, true).move();
        assertEquals(TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, blocks, claim).move(), taken, "it is the plain move");
        assertTrue(taken.x < 0.3, "and does not get over the step: " + taken);
    }

    @Test
    void everyLegOfAStepStaysAmongTheBlocksGatheredForIt() {
        java.util.Random random = new java.util.Random(7);
        List<AABB> blocks = new ArrayList<>(deck());
        // A cave of scattered blocks over the deck, ceilings and ledges at every height a step's legs could reach.
        for (int i = 0; i < 160; i++) {
            int x = random.nextInt(9) - 4;
            int y = 1 + random.nextInt(6);
            int z = random.nextInt(3) - 1;
            if (Math.abs(x) > 1 || y > 3) {
                blocks.add(new AABB(x, y, z, x + 1, y + 1, z + 1));
            }
        }
        int stepped = 0;
        for (int i = 0; i < 4000; i++) {
            Vec3 up = leaning(random.nextDouble() * 80 - 40);
            Vec3 feet = new Vec3(random.nextDouble() - 0.5, 1.05 + random.nextDouble() * 0.6, 0.5);
            Vec3 velocity = new Vec3(random.nextDouble() * 9 - 4.5, random.nextDouble() * 6 - 4.5, 0.0);
            boolean claim = random.nextBoolean();
            double step = random.nextBoolean() ? 0.6 : 1.2;
            AABB reach = TurnedSweep.reach(TurnedSweep.bodyBox(up, feet, WIDTH, HEIGHT).bounds(), velocity, step);
            List<AABB> gathered = blocks.stream().filter(reach::intersects).toList();
            TurnedSweep.Swept among = TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, gathered, List.of(), velocity, step, UP, claim);
            TurnedSweep.Swept all = TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, blocks, List.of(), velocity, step, UP, claim);
            assertEquals(all.move(), among.move(), "lean " + up + ", feet " + feet + ", move " + velocity + ", claim " + claim + ", step " + step);
            if (all.move().distanceTo(TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, blocks, velocity).move()) > 1.0E-6) {
                stepped++;
            }
        }
        assertTrue(stepped > 50, "steps were taken often enough to show anything: " + stepped);
    }

    /** A hull box over the feet and a nose box ahead of it toward +X, each 1 across and 0.5 tall, standing on the deck at y = 1. */
    private static List<BodyBoxes.Box> longBody(double x) {
        Vector3d half = new Vector3d(0.5, 0.25, 0.5);
        return List.of(new BodyBoxes.Box("hull", new Vector3d(x, 1.25, 0.5), half, new org.joml.Quaterniond()),
                new BodyBoxes.Box("nose", new Vector3d(x + 2.0, 1.25, 0.5), half, new org.joml.Quaterniond()));
    }

    @Test
    void aBodyOfOneBoxMovesAsTheBoxDoes() {
        // The list's sweep is the same sweep: the body's one box by its width and height, to the last bit, with a step and without.
        List<AABB> blocks = deckWithStep(1);
        for (double degrees : new double[] {0.0, 20.0, -20.0}) {
            Vec3 up = leaning(degrees);
            Vec3 feet = standing(blocks, degrees, 1.2);
            for (double step : new double[] {0.0, 0.6, 1.1}) {
                TurnedSweep.Swept one = TurnedSweep.sweep(up, feet, WIDTH, HEIGHT, blocks, List.of(), WALK, step, UP, false);
                TurnedSweep.Swept many = TurnedSweep.sweep(up, List.of(TurnedSweep.bodyBox(up, feet, WIDTH, HEIGHT)), blocks, List.of(), WALK, step,
                        UP, false);
                assertEquals(one, many, degrees + " degrees, step " + step);
            }
        }
    }

    @Test
    void aLongBodyStopsWhereItsNoseMeetsAWall() {
        // The hull is at x = -1.5; the nose, 2 ahead, reaches x = 1; the wall is at x = 2. So the body moves 1 and no further.
        List<AABB> blocks = deckWithStep(2);
        List<BodyBoxes.Box> body = longBody(-1.5);
        Vec3 moved = Vec3.ZERO;
        boolean hit = false;
        for (int tick = 0; tick < 12; tick++) {
            TurnedSweep.Swept swept = TurnedSweep.sweep(UP, TurnedSweep.shifted(body, moved), blocks, List.of(), WALK, 0.0, UP, false);
            moved = moved.add(swept.move());
            hit |= swept.hitAcross();
            assertTrue(swept.grounded(), "it stays on the deck");
        }
        assertEquals(1.0, moved.x, 1.0E-6);
        assertEquals(0.0, moved.y, 1.0E-6);
        assertTrue(hit);
        // The hull alone walks on under where the nose was stopped.
        TurnedSweep.Swept hull = TurnedSweep.sweep(UP, TurnedSweep.shifted(body.subList(0, 1), moved), blocks, List.of(), WALK, 0.0, UP, false);
        assertEquals(WALK.x, hull.move().x, EPS);
    }

    @Test
    void aLongBodyClimbsAStepAsOne() {
        // A slab-high step: the whole body rises with its nose, and ends standing on the step and the deck's level above it.
        List<AABB> blocks = deck();
        for (int z = -4; z <= 4; z++) {
            blocks.add(new AABB(2, 1, z, 5, 1.5, z + 1));
        }
        List<BodyBoxes.Box> body = longBody(-1.5);
        Vec3 moved = Vec3.ZERO;
        Vec3 stood = UP;
        for (int tick = 0; tick < 12; tick++) {
            TurnedSweep.Swept swept = TurnedSweep.sweep(UP, TurnedSweep.shifted(body, moved), blocks, List.of(), WALK, 0.6, stood, false);
            moved = moved.add(swept.move());
            stood = swept.ground();
        }
        assertEquals(0.5, moved.y, 1.0E-6);
        assertTrue(moved.x > 2.0, "it went on over the step: " + moved.x);
        // With no step allowed it stops at the slab as at a wall.
        TurnedSweep.Swept flat = TurnedSweep.sweep(UP, TurnedSweep.shifted(body, new Vec3(1.0, 0.0, 0.0)), blocks, List.of(), WALK, 0.0, UP, false);
        assertEquals(0.0, flat.move().x, 1.0E-6);
    }

    @Test
    void aLongBodyStandsWhereAnyBoxOfItRests() {
        // Hull past the deck's edge at x = 5, nose... the other way round: the hull is over the void, the nose still over the deck.
        List<BodyBoxes.Box> body = List.of(longBody(6.0).get(0), longBody(2.0).get(1));
        assertTrue(TurnedSweep.stands(UP, body, deck(), 0.05));
        assertFalse(TurnedSweep.stands(UP, body.subList(0, 1), deck(), 0.05));
        assertFalse(TurnedSweep.stands(UP, TurnedSweep.shifted(body, new Vec3(0.0, 0.5, 0.0)), deck(), 0.05));
    }
}
