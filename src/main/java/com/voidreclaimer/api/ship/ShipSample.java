package com.voidreclaimer.api.ship;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;

/**
 * One tick of a ship's exact motion on the server, after that tick's physics ({@link ShipMotion}). Places in the world; speeds in blocks
 * and radians a second along and about the world's axes, as Sable gives them.
 *
 * @param tick         the level's game tick it was taken at
 * @param position     the ship's place, as Sable keeps it
 * @param orientation  its turn
 * @param centreOfMass its centre of mass in the world
 * @param linear       its speed
 * @param angular      its turning
 */
public record ShipSample(long tick, Vec3 position, Quaterniondc orientation, Vec3 centreOfMass, Vec3 linear, Vec3 angular) {
    /** Neither moving nor turning at all: how Sable leaves a ship it has put to sleep. */
    public boolean still() {
        return linear.lengthSqr() == 0.0 && angular.lengthSqr() == 0.0;
    }
}
