package com.voidreclaimer.client.render;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * The HUD Link Mk II's drift line (docs/design/ui.md, "HUD Link Mk II: navigation"): the straight way a body's momentum takes it from its
 * feet, and where it is after {@link #SECONDS}. No pull and no drag is in it: it is where you go if nothing pushes. Pure, so
 * {@code DriftPathTest} checks it.
 */
public final class DriftPath {
    /** The times marked along the line, in seconds. */
    static final int[] SECONDS = {5, 10, 30};
    /** The line starts this far from the feet, in blocks, so it never crosses the body. */
    static final double CLEAR = 1.5;
    /** A mark's text is its distance from the eye over this, in blocks tall: about the same size on screen at any distance. */
    static final double PER_BLOCK = 40.0;
    /** Two marks closer than this to each other as the eye sees them, in radians, would be drawn over each other: the farther has no text. */
    static final double APART = Math.toRadians(1.2);

    /** One marked time: where, in how many seconds, whether its text shows, and which side of the line that stands on. */
    record Stop(Vec3 at, int seconds, boolean text, boolean right) {}

    private DriftPath() {}

    /** The line's two ends for a body with its feet at {@code feet} drifting {@code drift} blocks a second; none when it is too short to see. */
    static List<Vec3> line(Vec3 feet, Vec3 drift) {
        double length = drift.length() * SECONDS[SECONDS.length - 1];
        if (length <= CLEAR) {
            return List.of();
        }
        return List.of(feet.add(drift.normalize().scale(CLEAR)), feet.add(drift.scale(SECONDS[SECONDS.length - 1])));
    }

    /** The marked times seen from {@code eye}, nearest first, their texts on turns right and left; none inside {@link #CLEAR} or past {@code far}. */
    static List<Stop> stops(Vec3 feet, Vec3 drift, Vec3 eye, double far) {
        List<Stop> out = new ArrayList<>(SECONDS.length);
        Vec3 before = null;
        boolean right = true;
        for (int seconds : SECONDS) {
            Vec3 at = feet.add(drift.scale(seconds));
            if (at.distanceTo(feet) <= CLEAR || at.distanceTo(eye) > far) {
                continue;
            }
            Vec3 seen = at.subtract(eye).normalize();
            boolean text = before == null || Math.acos(Math.clamp(seen.dot(before), -1.0, 1.0)) >= APART;
            out.add(new Stop(at, seconds, text, right));
            if (text) {
                before = seen;
                right = !right;
            }
        }
        return out;
    }

    /** How tall a mark's text is at {@code at}, in blocks. */
    static double textSize(Vec3 at, Vec3 eye) {
        return at.distanceTo(eye) / PER_BLOCK;
    }
}
