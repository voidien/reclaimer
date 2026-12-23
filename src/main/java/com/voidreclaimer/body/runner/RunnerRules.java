package com.voidreclaimer.body.runner;

import net.minecraft.world.phys.Vec3;

/** The numbers a Runner's trip goes by (pure). */
public final class RunnerRules {
    /** The shortest a leg takes, in ticks: out of its cradle, however near its home. */
    public static final int SHORTEST_LEG = 20;
    /** How high over the straight way the bot's path arches: this share of the way, up to {@link #HIGHEST_ARCH} blocks. */
    private static final double ARCH = 0.15;
    private static final double HIGHEST_ARCH = 2.0;

    private RunnerRules() {}

    /** How long a leg of {@code distance} blocks takes at {@code speed} blocks a tick; never longer than one of {@code range} blocks. */
    public static int legTicks(double distance, double speed, double range) {
        return Math.max(SHORTEST_LEG, (int) Math.ceil(Math.min(distance, range) / speed));
    }

    /** How many of an item to fetch for a body that has {@code have}: up to one full stack, never more. */
    public static int wanted(int have, int stackSize) {
        return Math.max(0, stackSize - have);
    }

    /**
     * Whether a stack of {@code count} may go home when the body has {@code have} of the item in all: always, unless the item is one it also
     * {@code brings}, of which a full stack stays. Without this the bot would carry the same stack to and fro.
     */
    public static boolean spare(boolean brings, int have, int count, int stackSize) {
        return !brings || have - count >= stackSize;
    }

    /** How far along its leg the bot is at {@code now}, 0 to 1, slow at both ends. */
    public static double along(long left, long arrives, double now) {
        if (arrives <= left) {
            return 1.0;
        }
        double t = Math.max(0.0, Math.min(1.0, (now - left) / (arrives - left)));
        return t * t * (3.0 - 2.0 * t);
    }

    /** Where the bot is {@code along} the way from {@code from} to {@code to}, on an arch over the straight line. */
    public static Vec3 at(Vec3 from, Vec3 to, double along) {
        double arch = Math.min(HIGHEST_ARCH, from.distanceTo(to) * ARCH);
        return from.lerp(to, along).add(0.0, arch * Math.sin(Math.PI * along), 0.0);
    }
}
