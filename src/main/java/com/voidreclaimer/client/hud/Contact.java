package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.screen.Kit;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.world.phys.Vec3;

/**
 * One contact of the HUD Link Mk II (docs/design/ui.md, "HUD Link Mk II: navigation"): how fast it closes and when it would hit, read from
 * where it was against the eyes over the last {@link #WINDOW} ticks. This client's copy of a vessel jitters from tick to tick, so one
 * tick's step says little. The sums are pure, for {@code ContactTest}.
 */
final class Contact {
    /** Ticks a contact's movement is measured over: half a second. */
    static final int WINDOW = 10;
    /** Under this many seconds to impact a contact is red, and under {@link #CAUTION_SECONDS} amber (the owner's page, n1215b-contacts-show). */
    static final double CRITICAL_SECONDS = 10.0;
    static final double CAUTION_SECONDS = 30.0;
    /** A closing or opening speed under this, in blocks a second, is not shown. */
    static final double STILL = 0.1;

    private final Deque<Vec3> offsets = new ArrayDeque<>(WINDOW + 1);

    /** This tick's way from the eyes to the contact's middle. */
    void see(Vec3 offset) {
        offsets.addLast(offset);
        if (offsets.size() > WINDOW + 1) {
            offsets.removeFirst();
        }
    }

    /** How the contact moves against the eyes, in blocks a second: none until it was seen twice. */
    Vec3 velocity() {
        int ticks = offsets.size() - 1;
        return ticks < 1 ? Vec3.ZERO : offsets.getLast().subtract(offsets.getFirst()).scale(20.0 / ticks);
    }

    /** How fast the way {@code offset} long shrinks at {@code velocity}, in blocks a second: over 0 closing, under 0 opening. */
    static double closing(Vec3 offset, Vec3 velocity) {
        double distance = offset.length();
        return distance < 1e-6 ? 0.0 : -offset.dot(velocity) / distance;
    }

    /**
     * Seconds until something at {@code offset}, moving at {@code velocity} against the eyes, comes within {@code room} blocks: 0 inside it
     * already, infinite when it passes farther off or goes away.
     */
    static double seconds(Vec3 offset, Vec3 velocity, double room) {
        double c = offset.lengthSqr() - room * room;
        if (c <= 0.0) {
            return 0.0;
        }
        double a = velocity.lengthSqr();
        double b = offset.dot(velocity);
        double under = b * b - a * c;
        if (a < 1e-9 || b >= 0.0 || under < 0.0) {
            return Double.POSITIVE_INFINITY;
        }
        return (-b - Math.sqrt(under)) / a;
    }

    /** Green with time to spare or no impact coming, amber under 30 seconds to it, red under 10. */
    static int colour(double seconds) {
        return seconds < CRITICAL_SECONDS ? Kit.CRITICAL : seconds < CAUTION_SECONDS ? Kit.CAUTION : Kit.OK;
    }
}
