package com.voidreclaimer.client.debug;

import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The gravity overlay's graph (row {@code n1207a-gravity-readout}): the total pull, as a share of normal gravity, one value a client tick
 * for the last {@link #TICKS} ticks, oldest first. A fixed ring of doubles written in place, so a tick allocates nothing. No game classes,
 * so it is unit tested; with it, where a direction points as the camera sees it ({@link #onScreen}), for the overlay's dial.
 */
public final class GravityGraph {
    /** Ten seconds of ticks. */
    public static final int TICKS = 200;

    private final double[] values;
    private int filled;
    private int next;

    public GravityGraph() {
        this(TICKS);
    }

    GravityGraph(int capacity) {
        values = new double[capacity];
    }

    /** Adds this tick's value, the oldest going once it is full. */
    public void add(double value) {
        values[next] = value;
        next = (next + 1) % values.length;
        filled = Math.min(values.length, filled + 1);
    }

    /** How many values it holds. */
    public int size() {
        return filled;
    }

    /** The {@code i}th value kept, 0 the oldest. */
    public double get(int i) {
        if (i < 0 || i >= filled) {
            throw new IndexOutOfBoundsException(i);
        }
        int oldest = filled < values.length ? 0 : next;
        return values[(oldest + i) % values.length];
    }

    /** The highest value kept, and never under {@code floor}: the graph's top, so a quiet trace is not blown up to fill it. */
    public double top(double floor) {
        double top = floor;
        for (int i = 0; i < filled; i++) {
            top = Math.max(top, values[i]);
        }
        return top;
    }

    /** Forgets every value. */
    public void clear() {
        filled = 0;
        next = 0;
    }

    /**
     * Where a unit direction points as the camera sees it: {@code [right, down, away]}, right and down in the screen's plane (so a pull
     * straight down the screen is {@code [0, 1, ...]}), away along the view. Pure.
     */
    public static double[] onScreen(Vec3 direction, Vector3f left, Vector3f up, Vector3f look) {
        double right = -(direction.x * left.x() + direction.y * left.y() + direction.z * left.z());
        double down = -(direction.x * up.x() + direction.y * up.y() + direction.z * up.z());
        double away = direction.x * look.x() + direction.y * look.y() + direction.z * look.z();
        return new double[] {right, down, away};
    }
}
