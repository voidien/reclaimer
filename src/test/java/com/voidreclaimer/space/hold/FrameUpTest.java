package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** An up that keeps changing: the way a body faces carried by the smallest turn, and the view's up eased at a capped rate. */
class FrameUpTest {
    private static final double ONE_DEGREE = Math.toRadians(1.0);

    private static Vec3 random(Random random) {
        return new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
    }

    /**
     * A body walks straight ahead once round a sphere, its up away from the centre, carrying its forward at every step: it ends facing
     * the way it began, within a degree, and faced along its walk all the way. Round a great circle tipped at random, in 360 steps and in
     * 37 uneven ones.
     */
    @Test
    void aLapOfASphereEndsFacingTheWayItBegan() {
        Random random = new Random(32);
        for (int lap = 0; lap < 20; lap++) {
            Vec3 normal = random(random);
            Vec3 start = FrameUp.flatten(random(random), normal);
            Vec3 side = normal.cross(start);
            for (int steps : new int[] {360, 37}) {
                Vec3 up = start;
                Vec3 forward = side;
                double worst = 0;
                for (int i = 1; i <= steps; i++) {
                    double at = 2 * Math.PI * i / steps;
                    Vec3 next = start.scale(Math.cos(at)).add(side.scale(Math.sin(at)));
                    forward = FrameUp.carry(up, next, forward);
                    up = next;
                    Vec3 along = side.scale(Math.cos(at)).subtract(start.scale(Math.sin(at)));
                    worst = Math.max(worst, FrameUp.angle(forward, along));
                }
                assertTrue(FrameUp.angle(forward, side) < ONE_DEGREE, "lap " + lap + " in " + steps + " steps ended " + Math.toDegrees(FrameUp.angle(forward, side)) + "° off");
                assertTrue(worst < ONE_DEGREE, "lap " + lap + " in " + steps + " steps strayed " + Math.toDegrees(worst) + "° from its walk");
            }
        }
    }

    /** Facing across the way the up turns, a body keeps facing that way: a turn about its forward doesn't move it. */
    @Test
    void aForwardAlongTheTurnsAxisStaysPut() {
        Vec3 forward = new Vec3(0, 0, 1);
        Vec3 carried = FrameUp.carry(new Vec3(0, 1, 0), new Vec3(1, 1, 0), forward);
        assertTrue(FrameUp.angle(carried, forward) < 1.0e-9, "moved to " + carried);
    }

    /** Carried there and back by the same two ups, a forward comes back where it was; and it always lies flat across the new up. */
    @Test
    void carryingThereAndBackReturnsAndStaysFlat() {
        Random random = new Random(7);
        for (int i = 0; i < 200; i++) {
            Vec3 a = random(random);
            Vec3 b = random(random);
            if (a.dot(b) < -0.99) {
                continue;
            }
            Vec3 forward = FrameUp.flatten(random(random), a);
            Vec3 there = FrameUp.carry(a, b, forward);
            assertEquals(0.0, there.dot(b), 1.0e-9);
            assertEquals(1.0, there.length(), 1.0e-9);
            assertTrue(FrameUp.angle(FrameUp.carry(b, a, there), forward) < 1.0e-6);
        }
    }

    /** Flipped over (ups half a turn apart), a body keeps facing the same way, flat across its new up. */
    @Test
    void aFlipKeepsTheFacing() {
        for (Vec3 forward : new Vec3[] {new Vec3(1, 0, 0), new Vec3(0, 0, 1), new Vec3(1, 0, -1).normalize()}) {
            Vec3 carried = FrameUp.carry(new Vec3(0, 1, 0), new Vec3(0, -1, 0), forward);
            assertTrue(FrameUp.angle(carried, forward) < 1.0e-9, "facing " + forward + " flipped to " + carried);
        }
        Vec3 alongUp = FrameUp.carry(new Vec3(0, 1, 0), new Vec3(0, -1, 0), new Vec3(0, 1, 0));
        assertEquals(0.0, alongUp.y, 1.0e-9);
        assertEquals(1.0, alongUp.length(), 1.0e-9);
    }

    /** The view's up turns no more than the cap a step, along the shortest way, and lands on the target in as many steps as it takes. */
    @Test
    void theViewTurnsAtACappedRate() {
        Random random = new Random(11);
        double cap = Math.toRadians(6);
        for (int i = 0; i < 100; i++) {
            Vec3 from = random(random);
            Vec3 to = random(random);
            double total = FrameUp.angle(from, to);
            int needed = (int) Math.ceil(total / cap - 1.0e-9);
            Vec3 view = from;
            for (int step = 0; step < needed; step++) {
                Vec3 next = FrameUp.toward(view, to, cap, new Vec3(1, 0, 0));
                assertTrue(FrameUp.angle(view, next) <= cap + 1.0e-9, "turned more than the cap");
                assertTrue(FrameUp.angle(next, to) <= FrameUp.angle(view, to) + 1.0e-9, "turned away from the target");
                view = next;
            }
            assertTrue(FrameUp.angle(view, to) < 1.0e-9, "not there after " + needed + " steps");
        }
        Vec3 half = FrameUp.toward(new Vec3(0, 1, 0), new Vec3(0, -1, 0), cap, new Vec3(0, 0, 1));
        assertEquals(cap, FrameUp.angle(new Vec3(0, 1, 0), half), 1.0e-9);
        assertEquals(0.0, half.z, 1.0e-9);
    }
}
