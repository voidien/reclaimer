package com.voidreclaimer.space;

import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Where a player arriving at the deep space spawn appears, so two players never start inside each other (the owner's answer
 * {@code n1211w-q-mp-spawn-spread}): the spawn itself when no other player is within {@code spacing} blocks of it, else the
 * first place on square rings round it, {@code spacing} apart in the horizontal plane, that no other player is that near.
 * Pure, so it is tested without a world.
 */
public final class SpawnSpread {
    /** Rings searched round the spawn: 8 rings hold 288 places besides the spawn. */
    public static final int RINGS = 8;

    private SpawnSpread() {}

    /** The place for an arriving player, given where the other players in deep space stand; the spawn when {@code spacing} is 0. */
    public static Vec3 place(Vec3 spawn, double spacing, List<Vec3> others) {
        if (spacing <= 0.0) {
            return spawn;
        }
        int places = (2 * RINGS + 1) * (2 * RINGS + 1);
        for (int i = 0; i < places; i++) {
            Vec3 at = slot(spawn, spacing, i);
            if (free(at, spacing, others)) {
                return at;
            }
        }
        // Every place taken (a crowd of 289): back to the spawn, as before the spread.
        return spawn;
    }

    /**
     * The {@code index}th place: 0 is the spawn; then ring 1's 8 places, ring 2's 16 and so on, each ring walked along its rows
     * from its north-west corner, so the order never changes.
     */
    static Vec3 slot(Vec3 spawn, double spacing, int index) {
        if (index <= 0) {
            return spawn;
        }
        int ring = 1;
        int before = 1;
        while (index >= before + 8 * ring) {
            before += 8 * ring;
            ring++;
        }
        int k = index - before;
        for (int dz = -ring; dz <= ring; dz++) {
            for (int dx = -ring; dx <= ring; dx++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                    continue;
                }
                if (k-- == 0) {
                    return spawn.add(dx * spacing, 0.0, dz * spacing);
                }
            }
        }
        throw new IllegalStateException("no place " + index);
    }

    private static boolean free(Vec3 at, double spacing, List<Vec3> others) {
        double most = spacing * spacing;
        for (Vec3 other : others) {
            if (other.distanceToSqr(at) < most) {
                return false;
            }
        }
        return true;
    }
}
