package com.voidreclaimer.ship;

/**
 * How a ship's thruster looks while it fires (engine-plumes, the owner's pick of 2026-12-19): how hard it burns, in {@link #STEPS} steps, as
 * the server says, and on a client the plume and the nozzle's heat that follow it. Pure sums; {@code client/render/ThrusterPlumeRenderer}
 * draws them. A thruster holds one: its server half says when clients must hear, its client half eases what is drawn.
 */
public final class EngineLook {
    /** A thruster that shows how it fires. */
    public interface Shown {
        EngineLook look();

        /** The kind of plume it has. */
        EnginePlume plume();
    }

    /** Steps of strength a client is told: more would be told more often and look no different. */
    public static final int STEPS = 5;
    /** A thruster's share of its full force under which nothing is seen: a hold's smallest nudges. */
    static final double LEAST = 0.01;
    /** Ticks a thruster keeps the look of its strongest step before clients hear of a weaker one: one that pulses sends nothing. */
    static final int LINGER = 6;
    /** Ticks between two things clients are told. */
    static final int APART = 3;
    /** Seconds the plume takes to come up and to die, and the nozzle to heat and to cool. */
    static final float RISE = 0.12f, DIE = 0.25f, HEAT = 1.5f, COOL = 4.0f;

    // The server's half.
    private int told;
    private long toldAt = -APART;
    private long strongAt;
    // The client's half.
    private int step;
    private float plume;
    private float heat;
    private double at = Double.NaN;

    /** The step a thruster firing at {@code share} of its full force shows: 0 for none. */
    public static int step(double share) {
        return !(share >= LEAST) ? 0 : Math.min(STEPS, (int) Math.ceil(share * STEPS - 1.0E-6));
    }

    /** On the server, once a tick: whether clients must hear that it fires at {@code now}, a step. Their answer is {@link #told}. */
    public boolean tell(int now, long time) {
        if (now >= told) {
            strongAt = time;
        }
        if (now == told || time - toldAt < APART || now < told && time - strongAt < LINGER) {
            return false;
        }
        told = now;
        toldAt = time;
        strongAt = time;
        return true;
    }

    /** The step clients are told, which goes in the block's update. */
    public int told() {
        return told;
    }

    /** On a client: what the server said. */
    public void hear(int step) {
        this.step = Math.max(0, Math.min(STEPS, step));
    }

    /** On a client: moves the plume and the heat on to {@code now}, in game ticks. A look not drawn for a while catches up at once. */
    public void advance(double now) {
        float seconds = Double.isNaN(at) || now < at ? 0.0f : (float) ((now - at) / 20.0);
        at = now;
        float wanted = step / (float) STEPS;
        plume = toward(plume, wanted, seconds / (wanted > plume ? RISE : DIE));
        heat = toward(heat, wanted, seconds / (wanted > heat ? HEAT : COOL));
    }

    private static float toward(float from, float to, float by) {
        return from < to ? Math.min(to, from + by) : Math.max(to, from - by);
    }

    /** How strong the plume is drawn, 0 to 1. */
    public float plume() {
        return plume;
    }

    /** How hot the nozzle is drawn, 0 to 1. */
    public float heat() {
        return heat;
    }

    /** Whether there is anything to draw, or will be. */
    public boolean seen() {
        return step > 0 || plume > 0.0f || heat > 0.0f;
    }
}
