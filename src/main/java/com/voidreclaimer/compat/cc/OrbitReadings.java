package com.voidreclaimer.compat.cc;

import com.voidreclaimer.space.OrbitMath;
import java.util.LinkedHashMap;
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
     * {@code period}: they are infinite, which Lua is better off told as nothing.
     */
    public static Map<String, Object> row(String kind, Vec3 centre, double edge, double reach, OrbitMath.Elements orbit) {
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
        out.put("escapeSpeed", orbit.escapeSpeed());
        out.put("bound", orbit.bound());
        out.put("eccentricity", orbit.eccentricity());
        out.put("periapsis", orbit.periapsis());
        if (orbit.bound()) {
            out.put("semiMajorAxis", orbit.semiMajorAxis());
            out.put("apoapsis", orbit.apoapsis());
            out.put("period", orbit.period());
        }
        return out;
    }
}
