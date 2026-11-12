package com.voidreclaimer.station;

import org.joml.Matrix3dc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * The numbers of a Station Anchor's hold (the owner's answers of 2026-11-05): what it costs to stand, what a hit costs, and how
 * much of a hit gets through a reserve that can't pay for all of it. Pure: no game or Sable state.
 */
public final class AnchorRules {
    private AnchorRules() {}

    /**
     * Forge Energy a holding Anchor uses each tick: {@code base} always, and more for a station over {@code max} blocks, by how far
     * over it is ({@code overDrain} times the share over: at twice the limit and 4, five times the base).
     */
    public static int upkeep(int base, int blocks, int max, double overDrain) {
        if (base <= 0) {
            return 0;
        }
        double over = max <= 0 ? 0.0 : Math.max(0, blocks - max) / (double) max;
        return (int) Math.min(Integer.MAX_VALUE, Math.ceil(base * (1.0 + Math.max(0.0, overDrain) * over)));
    }

    /**
     * Slots open in an Anchor's chest (the owner's answer of 2026-11-06): {@code start} for a station not yet built, one more for
     * each {@code blocksPerSlot} blocks of it, never over {@code max}.
     */
    public static int chestSlots(int blocks, int start, int max, int blocksPerSlot) {
        long grown = (long) Math.max(1, start) + Math.max(0, blocks) / Math.max(1, blocksPerSlot);
        return (int) Math.max(1L, Math.min(grown, Math.max(1, max)));
    }

    /**
     * The energy of a station's motion: half its mass times its speed squared, plus the same of its turning. {@code turning} and
     * {@code inertia} are in the station's own frame.
     */
    public static double energy(double mass, Vector3dc speed, Vector3dc turning, Matrix3dc inertia) {
        return 0.5 * mass * speed.lengthSquared() + 0.5 * turning.dot(inertia.transform(turning, new Vector3d()));
    }

    /**
     * Forge Energy to take {@code energy} of motion out of a station, rounded down: a hit costs by its energy, so twice as fast costs
     * four times as much, and one step's part of a unit is carried to the next ({@link #whole}).
     */
    public static long cost(double energy, double fePerEnergy) {
        return whole(exactCost(energy, fePerEnergy));
    }

    /**
     * {@link #cost} before it is rounded down, never negative. An energy that is no number (a station with no size to turn) costs
     * nothing; one without end costs without end.
     */
    public static double exactCost(double energy, double fePerEnergy) {
        double cost = Math.max(0.0, energy) * Math.max(0.0, fePerEnergy);
        return Double.isNaN(cost) ? 0.0 : cost;
    }

    /** The whole Forge Energy of an exact cost, rounded down; the rest is carried to the station's next stop ({@link AnchorHold}). */
    public static long whole(double cost) {
        return cost >= Long.MAX_VALUE ? Long.MAX_VALUE : (long) Math.floor(Math.max(0.0, cost));
    }

    /**
     * The share of its speeds a station keeps when {@code paid} of a stop's {@code cost} was paid: none when all of it was, and
     * otherwise what the energy left over moves it at (energy goes by speed squared).
     */
    public static double left(long cost, long paid) {
        if (cost <= 0 || paid >= cost) {
            return 0.0;
        }
        return Math.sqrt(1.0 - Math.max(0L, paid) / (double) cost);
    }
}
