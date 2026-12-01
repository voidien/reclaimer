package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.body.BodyBoxes.Box;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * The set-down's sweep ({@code Holds.setDownClear}, an Uplink's wake on a turned deck) goes a coarse step at a time and then back finely
 * ({@code Holds.lift} with a coarse step): it must find the lift and the gap the fine sweep all the way finds, for a body that starts in
 * a deck and leaves it along a line, where the boxes are in the deck for one stretch of the sweep and clear after it.
 */
class SetDownSweepTest {
    private static final double COARSE = 12 * 0.02;

    /** A deck of unit blocks {@code wide} square from (x0, y, z0), one block thick. */
    private static List<Box> deck(int x0, int y, int z0, int wide) {
        List<Box> blocks = new ArrayList<>();
        for (int x = x0; x < x0 + wide; x++) {
            for (int z = z0; z < z0 + wide; z++) {
                blocks.add(Box.of(new AABB(x, y, z, x + 1, y + 1, z + 1)));
            }
        }
        return blocks;
    }

    /** A box of half-sizes {@code half} about {@code middle}, turned by {@code turn}. */
    private static Box box(Vec3 middle, Vector3d half, Quaterniond turn) {
        return new Box("", new Vector3d(middle.x, middle.y, middle.z), half, turn);
    }

    @Test
    void aCoarseSweepFindsTheLiftAndGapTheFineSweepFinds() {
        Random random = new Random(1201L);
        List<Box> blocks = deck(-6, 0, -6, 12);
        for (int run = 0; run < 400; run++) {
            // One to five boxes, each with its middle in the deck, some long and turned: a Titan's saucer, a Frigate's wing.
            List<Box> body = new ArrayList<>();
            int count = 1 + random.nextInt(5);
            for (int at = 0; at < count; at++) {
                Vec3 middle = new Vec3(random.nextDouble() * 8.0 - 4.0, random.nextDouble(), random.nextDouble() * 8.0 - 4.0);
                Vector3d half = new Vector3d(0.1 + random.nextDouble() * 3.0, 0.1 + random.nextDouble() * 4.0, 0.1 + random.nextDouble() * 3.0);
                Quaterniond turn = random.nextBoolean() ? new Quaterniond()
                        : new Quaterniond().rotateXYZ(random.nextDouble() * 0.6, random.nextDouble() * 6.3, random.nextDouble() * 0.6);
                body.add(box(middle, half, turn));
            }
            // Out of the deck along its up or down, or a slant off them, as a turned ship's up is.
            Vec3 up = new Vec3(random.nextDouble() * 0.8 - 0.4, random.nextBoolean() ? 1.0 : -1.0, random.nextDouble() * 0.8 - 0.4).normalize();
            Holds.Lift fine = Holds.lift(body, blocks, up, false, 20.0);
            Holds.Lift coarse = Holds.lift(body, blocks, up, false, 20.0, COARSE);
            assertTrue(fine.clear(), "run " + run + ": the fine sweep found no clear lift within 20 blocks");
            assertEquals(fine.clear(), coarse.clear(), "run " + run + ": clear");
            assertEquals(fine.lift(), coarse.lift(), 1.0E-9, "run " + run + ": the lift");
            assertEquals(fine.gap(), coarse.gap(), 1.0E-12, "run " + run + ": the gap");
        }
    }

    @Test
    void aBodyAlreadyClearIsNotMoved() {
        List<Box> blocks = deck(-6, 0, -6, 12);
        List<Box> body = List.of(Box.of(new AABB(-0.3, 1.5, -0.3, 0.3, 3.3, 0.3)));
        Holds.Lift coarse = Holds.lift(body, blocks, new Vec3(0.0, 1.0, 0.0), false, 20.0, COARSE);
        assertTrue(coarse.clear());
        assertEquals(0.0, coarse.lift(), 0.0);
    }

    @Test
    void aBodyThatCannotClearWithinTheMostIsNotLifted() {
        List<Box> blocks = deck(-6, 0, -6, 12);
        // Four blocks tall from its feet in the deck, swept at most two.
        List<Box> body = List.of(Box.of(new AABB(-0.3, 0.5, -0.3, 0.3, 4.5, 0.3)));
        Holds.Lift coarse = Holds.lift(body, blocks, new Vec3(0.0, -1.0, 0.0), false, 2.0, COARSE);
        assertEquals(false, coarse.clear());
        assertEquals(0.0, coarse.lift(), 0.0);
    }
}
