package com.voidreclaimer.space.hold;

import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * A body held in a ship's frame: where its feet are and how fast it moves, in the ship's own coordinates, and which way is up there.
 * Never saved: a hold is worked out again from what holds the body. The diagnostics are what the spike measures.
 */
public final class Hold {
    public final UUID ship;
    public final Direction up;
    /** The pull toward the surface, in blocks per tick squared. */
    public double pull;
    /** The feet, in the ship's plot coordinates. */
    public Vec3 feet;
    /** The speed relative to the ship, in its plot coordinates, blocks per tick. */
    public Vec3 velocity = Vec3.ZERO;
    public boolean grounded;
    /** A held item or orb the frame has moved this tick: its own move is skipped until the tick ends. */
    boolean movedThisTick;
    /** Taken by the hold rule ({@link Holds#decide}), which also lets it go; a test's hold is its own to end. */
    public boolean byRule;
    /** A walk across up, blocks per tick in the ship's coordinates, or zero: while it is set the body moves so, and grips otherwise. */
    public Vec3 walk = Vec3.ZERO;
    /** How far it has fallen along down since it last stood, and how far it has walked, for its steps' sounds. */
    double localFall;
    double walked;
    double nextStep = 1.0;
    /** The speed it was last given in the world: anything that changes it after (a knock, a push) is added to its speed in the frame. */
    Vec3 writtenSpeed = Vec3.ZERO;
    /** Where it was placed in the world last, and the tick before: its real speed, which leaving the frame keeps. */
    Vec3 lastWorld;
    Vec3 worldSpeed = Vec3.ZERO;

    /** The furthest it was from where the frame puts it: after its own tick, after its level's tick, and after the server's tick. */
    public double driftAfterTick;
    public double driftAfterLevel;
    public double driftAfterServer;
    /** Ticks Sable said it was tracking the body, and ticks Sable had given it a speed of its own to inherit. */
    public int trackedTicks;
    public int inheritedTicks;
    public int ticks;

    Hold(UUID ship, Direction up, double pull, Vec3 feet) {
        this.ship = ship;
        this.up = up;
        this.pull = pull;
        this.feet = feet;
    }

    /** A unit vector along up, in the ship's coordinates. */
    public Vec3 upVector() {
        return new Vec3(up.getStepX(), up.getStepY(), up.getStepZ());
    }

    /** Its real speed in the world last tick, the frame's motion included. */
    public Vec3 worldSpeed() {
        return worldSpeed;
    }
}
