package com.voidreclaimer.ship.motion;

import com.voidreclaimer.space.OrbitMath;
import java.util.function.DoubleFunction;
import java.util.function.Predicate;
import net.minecraft.world.phys.Vec3;

/**
 * Where an orbit catch-up whose landing is blocked hands its vessel back to live physics, to meet what blocks it as a crash (black holes
 * Phase 5, the crash PR; the owner's n1129k-wake-crash-gap, n1129k-wake-rock-laps and n1129k-wake-buried). The path is looked at back from
 * its end, a step of at most {@link #STEP} blocks at a time, for the last place the hull is clear before what it lands against (the
 * contact), and from there on back for one at least {@link #GAP_BLOCKS} blocks and {@link #GAP_SECONDS} seconds of its path short of it:
 * the vessel goes there, at its path's speed there, and meets the rest live. Only the path's last stretch is looked at: rock it would have
 * passed through further back, or on an earlier lap, is not judged (n1129k-wake-rock-laps). With no clear place on its last
 * {@link #SEARCH_BLOCKS} blocks it is buried, and stays where it woke (n1129k-wake-buried). Pure.
 */
public final class CatchUpCrash {
    private CatchUpCrash() {}

    /** The least gap before the contact, in blocks along the path (n1129k-wake-crash-gap: 2 blocks or 5 ticks, whichever is farther). */
    public static final double GAP_BLOCKS = 2.0;
    /** The least gap before the contact, in seconds of the path's flight: 5 ticks. */
    public static final double GAP_SECONDS = 5 / 20.0;
    /** How far back from its end, along the path, a clear place is looked for (n1129k-wake-buried). */
    public static final double SEARCH_BLOCKS = 256.0;
    /** The most one look moves along the path, in blocks: under half a block, so no wall a block thick lies between two looks. */
    static final double STEP = 0.4;
    /** The most looks one plan takes, whatever the path's speed: past them, it is buried. */
    static final int MOST_LOOKS = 4096;

    /** What the catch-up does with a blocked landing. */
    public sealed interface Plan permits HandBack, Buried, Unloaded {}

    /**
     * Hand it back at second {@code t} of its path, {@code gap} blocks along it short of the contact; at 0 it is not moved, and meets
     * what it would land against live from where it woke.
     */
    public record HandBack(double t, double gap) implements Plan {}

    /** No clear place on the path's last stretch: it stays where it woke. */
    public record Buried() implements Plan {}

    /** A look whose place is not loaded yet, with its middle {@code at}: load it, and plan again. */
    public record Unloaded(Vec3 at) implements Plan {}

    /**
     * The plan for a path whose flight at second {@code t} is {@code flight.apply(t)}, ending at second {@code endsAt} with its landing
     * blocked: {@code loaded} says whether the hull's place with its middle at a point can be read now, and {@code clear} whether the hull
     * is clear there. Its start, where the vessel is, is looked at like any other place.
     */
    public static Plan plan(DoubleFunction<OrbitMath.Flight> flight, double endsAt, Predicate<Vec3> loaded, Predicate<Vec3> clear) {
        double t = endsAt;
        Vec3 here = flight.apply(t).at();
        double back = 0;
        double contact = Double.NaN;
        double gap = 0;
        double clearT = Double.NaN;
        double clearGap = 0;
        for (int n = 0; n < MOST_LOOKS && t > 0; n++) {
            double speed = flight.apply(t).velocity().length();
            double next = speed > 1e-9 ? Math.max(0, t - STEP / speed) : 0;
            Vec3 there = flight.apply(next).at();
            double moved = there.distanceTo(here);
            t = next;
            here = there;
            if (Double.isNaN(contact)) {
                back += moved;
                if (back > SEARCH_BLOCKS) {
                    return new Buried();
                }
            } else {
                gap += moved;
            }
            if (!loaded.test(here)) {
                return new Unloaded(here);
            }
            if (clear.test(here)) {
                if (Double.isNaN(contact)) {
                    contact = t;
                    gap = 0;
                }
                clearT = t;
                clearGap = gap;
                if (gap >= GAP_BLOCKS && contact - t >= GAP_SECONDS) {
                    return new HandBack(t, gap);
                }
            } else if (!Double.isNaN(contact)) {
                // Clear only for a pocket shorter than the gap, with rock behind it too: it goes as far back in the pocket as it can.
                return new HandBack(clearT, clearGap);
            }
        }
        if (Double.isNaN(contact)) {
            return new Buried();
        }
        // Back at its start, or out of looks, short of the gap: as far back as it got.
        return new HandBack(clearT, clearGap);
    }
}
