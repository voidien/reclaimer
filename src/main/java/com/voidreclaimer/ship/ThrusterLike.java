package com.voidreclaimer.ship;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** What the Helm needs from any thruster block entity: where it pushes from and to, and a throttle it can set. */
public interface ThrusterLike {
    BlockPos getBlockPos();

    /**
     * Where it pushes from (ship frame): its block's middle. A multiblock pushes from the middle of its whole cube, not from the block
     * that holds it, so the Helm's lever arms are measured from there.
     */
    default Vec3 pushPoint() {
        return Vec3.atCenterOf(getBlockPos());
    }

    /** The way it pushes the ship (ship frame): away from its nozzle. */
    Direction pushDirection();

    /** Force at full throttle, with what it has right now (fuel, power, spin). */
    double maxForce();

    /** The force it pushes with right now (0 when not firing). */
    double force();

    /**
     * A throttle set by a Helm this tick, 0 to 1, which beats redstone until the next tick. Set every tick while a pilot
     * sits; a thruster that is not told anything falls back to redstone.
     */
    void setCommandedThrottle(double throttle);

    /**
     * Whether a computer has set its power ({@code setPower}) and holds it: then it is the computer's, and a Helm flies the ship with the
     * other thrusters, leaving it out of its sums (the owner's answer {@code n1214e-q-thr-helm}).
     */
    default boolean computerHeld() {
        return false;
    }
}
