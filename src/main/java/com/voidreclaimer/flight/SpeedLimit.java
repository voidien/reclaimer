package com.voidreclaimer.flight;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/**
 * The sums of the speed limit near vessels ({@link InteriorSpeedLimit}; the owner's answer of 2026-12-13, n1213a-q-interior-speed): a
 * flight step's velocity held to a limit measured from a frame, the vessel's speed where the body is. Pure, for the unit test.
 * <p>Thrust cannot take the body past the limit; a body already faster (a push, a jump, a frame it just took up) loses at most
 * {@code brake} a tick, the dampener's rate, until it is down to the limit. Speeds in blocks a tick.
 */
public final class SpeedLimit {
    private SpeedLimit() {}

    /**
     * The velocity a flight step leaves ({@code after}), held to {@code limit} from {@code frame}: no faster from it than the limit, or
     * than the body went from it before the step ({@code before}) less {@code brake}, whichever is more. The direction stays the step's.
     * A limit of 0 or less holds nothing.
     */
    public static Vec3 held(Vec3 before, Vec3 after, Vec3 frame, double limit, double brake) {
        return frame.add(heldRelative(before.subtract(frame), after.subtract(frame), limit, brake));
    }

    /** {@link #held} with both velocities already measured from the frame. */
    public static Vec3 heldRelative(Vec3 before, Vec3 after, double limit, double brake) {
        if (limit <= 0.0) {
            return after;
        }
        double speed = after.length();
        double allowed = allowed(before.length(), limit, brake);
        return speed > allowed ? after.scale(allowed / speed) : after;
    }

    /** The most a body going {@code before} from its frame may go after a step: the limit, or {@code before} less a tick's brake. */
    public static double allowed(double before, double limit, double brake) {
        return Math.max(limit, before - Math.max(0.0, brake));
    }

    /** Whether the limit holds the body this step: the step would leave it faster from its frame than {@code limit} (0 or less: never). */
    public static boolean holds(Vec3 after, Vec3 frame, double limit) {
        return limit > 0.0 && after.subtract(frame).lengthSqr() > limit * limit;
    }

    /** Whether a body {@code distance} blocks from a vessel's bounds (0 inside them) counts as inside, given {@code margin} blocks. */
    public static boolean inside(double distance, double margin) {
        return distance <= margin;
    }

    /**
     * Why the limit applies or not, for {@code debug flight}: {@code perSecond} the config's limit, {@code ship} the frame's vessel (null
     * for none), {@code rock} whether it is a loose or drifting rock, {@code distance} how far the body is from its bounds.
     */
    public static String reason(double perSecond, @Nullable String ship, boolean rock, double distance, double margin) {
        if (perSecond <= 0.0) {
            return "does not apply: interiorSpeedLimit is 0 in the config";
        }
        if (ship == null) {
            return "does not apply: no vessel's frame";
        }
        if (rock) {
            return "does not apply: the frame's " + ship + " is a rock, not a vessel or station";
        }
        if (!inside(distance, margin)) {
            return String.format(Locale.ROOT, "does not apply: %.1f blocks outside the bounds of %s (it starts %.1f blocks out)", distance, ship, margin);
        }
        return String.format(Locale.ROOT, "applies: inside the bounds of %s, thrust stops at %.1f b/s from it", ship, perSecond);
    }
}
