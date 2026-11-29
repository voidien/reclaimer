package com.voidreclaimer.compat.cc;

import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.space.OrbitRules;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

/**
 * What the Helm tells a computer of the orbit its vessel is on (item 14 of the CC track), as the plain table Lua gets. No CC class here,
 * so the names and the rules can be unit tested. The maths is {@link OrbitMath#elements}; this only names it.
 */
public final class OrbitReadings {
    private OrbitReadings() {}

    /**
     * The table for a vessel on {@code orbit} round the black hole of {@code kind} whose middle is at {@code centre}, with its edge
     * {@code edge} blocks out and its pull reaching {@code reach} blocks: the black hole's own {@code x}, {@code y}, {@code z},
     * {@code kind}, {@code edge} and {@code reach}, as {@code getBlackHoles()} gives them, and the orbit's {@code distance} (from the
     * middle, here to the vessel), {@code speed}, {@code radialSpeed}, {@code circularSpeed}, {@code escapeSpeed}, {@code bound},
     * {@code eccentricity} and {@code periapsis}. An orbit that is not bound has no {@code semiMajorAxis}, {@code apoapsis} or
     * {@code period}: they are infinite, which Lua is better off told as nothing. Since black holes Phase 5 (n1129d-bh5-reach) {@code bound}
     * also asks that the farthest pass lie within the reach, and {@code escapeSpeed} is the speed that, straight out, just reaches it; an
     * orbit that would come round were the pull everywhere but goes past the reach is not bound and keeps those three, so a script sees how
     * far past. Then Phase 5's reading of it ({@link OrbitRules}): the
     * {@code band} the vessel is in ({@code "inside"}, {@code "inner"}, {@code "working"}, {@code "outer"} or {@code "beyond"}), the
     * black hole's {@code innerBand} and {@code workingBand}, how far the closest pass lies outside the inner band ({@code periapsisMargin},
     * under 0 inside it) and whether the orbit {@code staysInReach} (bound, its farthest pass within the reach); the three distances in
     * blocks and again in edge radii ({@code innerBandR}, {@code workingBandR}, {@code periapsisMarginR}). {@code staysInReach} and
     * {@code bound} say the same since the reach counts in both.
     */
    public static Map<String, Object> row(String kind, Vec3 centre, double edge, double reach, double innerBand, double workingBand,
            OrbitMath.Elements orbit) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("x", centre.x);
        out.put("y", centre.y);
        out.put("z", centre.z);
        out.put("kind", kind);
        out.put("edge", edge);
        out.put("reach", reach);
        out.put("distance", orbit.distance());
        out.put("speed", orbit.speed());
        out.put("radialSpeed", orbit.radialSpeed());
        out.put("circularSpeed", orbit.circularSpeed());
        // The reach cuts both off (the owner's answer n1129d-bh5-reach): nothing pulls past it. The pull's strength is the circle's speed
        // squared times the distance (v^2 = GM / r).
        double gm = orbit.circularSpeed() * orbit.circularSpeed() * orbit.distance();
        out.put("escapeSpeed", OrbitMath.escapeSpeed(gm, orbit.distance(), reach));
        out.put("bound", OrbitMath.boundWithin(orbit, reach));
        out.put("eccentricity", orbit.eccentricity());
        out.put("periapsis", orbit.periapsis());
        if (orbit.bound()) {
            out.put("semiMajorAxis", orbit.semiMajorAxis());
            out.put("apoapsis", orbit.apoapsis());
            out.put("period", orbit.period());
        }
        OrbitRules.Verdict verdict = OrbitRules.judge(orbit, innerBand, reach);
        out.put("band", OrbitRules.band(orbit.distance(), edge, innerBand, workingBand, reach).name().toLowerCase(Locale.ROOT));
        out.put("innerBand", innerBand);
        out.put("innerBandR", radii(innerBand, edge));
        out.put("workingBand", workingBand);
        out.put("workingBandR", radii(workingBand, edge));
        out.put("periapsisMargin", verdict.periapsisMargin());
        out.put("periapsisMarginR", radii(verdict.periapsisMargin(), edge));
        out.put("staysInReach", !verdict.leavesReach());
        return out;
    }

    /** {@code blocks} in edge radii; 0 for a black hole with no edge, which none has. */
    static double radii(double blocks, double edge) {
        return edge > 0.0 ? blocks / edge : 0.0;
    }
}
