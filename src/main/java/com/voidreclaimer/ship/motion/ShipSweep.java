package com.voidreclaimer.ship.motion;

import com.voidreclaimer.body.BodyBoxes;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * The first thing a fast ship would meet in one physics step, for the ship layer's sweep. Sable checks for contacts once a step, so a
 * ship that goes further in a step than its own thickness and a wall's can pass straight through the wall. This sweeps the ship's boxes
 * ({@link ShipShape}, turned with the ship) along the step's move against everything in the way, each going its own move, and gives the
 * earliest meeting. Pure, so it is unit tested.
 */
public final class ShipSweep {
    /** Boxes that only touch the swept path still count. */
    private static final double TOUCH = 1.0E-6;

    private ShipSweep() {}

    /** Something a ship could meet in a step: its box, and how far it goes itself in the step (nothing for a block of the world). */
    public record Obstacle(BodyBoxes.Box box, Vector3dc step) {}

    /** The first meeting in a step: how far through it, as a fraction, and which obstacle. */
    public record Hit(double time, int obstacle) {}

    /** The earliest of {@code ship}'s boxes, going {@code step}, meeting any of {@code obstacles}, or empty if none does within the step. */
    public static Optional<Hit> firstHit(List<BodyBoxes.Box> ship, Vector3dc step, List<Obstacle> obstacles) {
        Hit best = null;
        for (BodyBoxes.Box box : ship) {
            AABB swept = box.bounds().expandTowards(step.x(), step.y(), step.z()).inflate(TOUCH);
            for (int i = 0; i < obstacles.size(); i++) {
                Obstacle obstacle = obstacles.get(i);
                AABB theirs = obstacle.box().bounds().expandTowards(obstacle.step().x(), obstacle.step().y(), obstacle.step().z());
                if (!swept.intersects(theirs)) {
                    continue;
                }
                OptionalDouble time = BodyBoxes.firstContact(box, new Vector3d(step).sub(obstacle.step()), obstacle.box());
                if (time.isPresent() && (best == null || time.getAsDouble() < best.time())) {
                    best = new Hit(time.getAsDouble(), i);
                }
            }
        }
        return Optional.ofNullable(best);
    }
}
