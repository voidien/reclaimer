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
     * One Anchor's part of its station's upkeep this tick, when {@code holders} Anchors hold the station together (the owner's
     * answer of 2026-11-12: they share one upkeep). The parts of a tick add up to {@code upkeep} exactly: each pays the whole
     * part, and what does not divide goes one unit each to as many Anchors, a different one first each tick, so over
     * {@code holders} ticks every Anchor has paid the same. {@code index} is the Anchor's place among the holders, from 0.
     */
    public static int share(int upkeep, int holders, int index, long tick) {
        if (upkeep <= 0) {
            return 0;
        }
        if (holders <= 1) {
            return upkeep;
        }
        int turn = (int) Math.floorMod(Math.floorMod(index, holders) + tick, (long) holders);
        return upkeep / holders + (turn < upkeep % holders ? 1 : 0);
    }

    /** An Anchor's part of a shared upkeep as its screen shows it and its warning counts with it: rounded up, so never too hopeful. */
    public static int shareShown(int upkeep, int holders) {
        return upkeep <= 0 ? 0 : holders <= 1 ? upkeep : (upkeep + holders - 1) / holders;
    }

    /** What an Anchor is doing, as its screen, the goggles and its warnings say it: fixed by the hold's rules, so plain numbers. */
    public static final int NOT_A_STATION = 0;
    public static final int HOLDING = 1;
    public static final int SWITCHED_OFF = 2;
    public static final int EMPTY = 3;
    /** Built into a vessel that is not its station (one assembled some other way, a Helm's ship): it can hold nothing. Last, so the four above keep their numbers. */
    public static final int NOT_ITS_STATION = 4;

    /** What an Anchor is doing: nothing in the world, off by its switch, drifting on an empty reserve, or holding. */
    public static int state(boolean assembled, boolean holdSwitch, int stored) {
        return state(false, assembled, holdSwitch, stored);
    }

    /**
     * What an Anchor is doing, as {@link #state(boolean, boolean, int)} says it but for an Anchor built into a vessel that is not a station
     * ({@code aboard} and not {@code assembled}): that one is {@link #NOT_ITS_STATION}, not "not a station yet", as nothing it does can
     * make that vessel a station (n1118g-anchor-not-station).
     */
    public static int state(boolean aboard, boolean assembled, boolean holdSwitch, int stored) {
        return !assembled ? (aboard ? NOT_ITS_STATION : NOT_A_STATION) : !holdSwitch ? SWITCHED_OFF : stored <= 0 ? EMPTY : HOLDING;
    }

    /** The reserve as a whole percent, rounded down but never 0 while anything is left. */
    public static int percent(int stored, int capacity) {
        if (stored <= 0 || capacity <= 0) {
            return 0;
        }
        return (int) Math.max(1L, Math.min(100L, 100L * stored / capacity));
    }

    /** Whether a holding Anchor's reserve is low: under {@code share} of its capacity. A share of 0 is never low. */
    public static boolean low(int stored, int capacity, double share) {
        return share > 0.0 && capacity > 0 && stored < share * capacity;
    }

    /** Whole seconds a reserve lasts at {@code perTick}; -1 when nothing drains it. */
    public static int secondsLeft(int stored, int perTick) {
        return secondsLeft(stored, perTick, 0.0);
    }

    /**
     * Whole seconds a reserve lasts at its {@code upkeep} a tick and what holding its station has cost a tick of late ({@code stopsPerTick},
     * the stops paid over the last second: a black hole's pull, a steady push); -1 when nothing drains it. Near a black hole the stops
     * can be most of it, and the upkeep alone promised hours where there were seconds (black holes Phase 5).
     */
    public static int secondsLeft(int stored, int upkeep, double stopsPerTick) {
        double drain = Math.max(0, upkeep) + Math.max(0.0, stopsPerTick);
        if (!(drain > 0.0)) {
            return -1;
        }
        return (int) Math.min(Integer.MAX_VALUE, Math.floor(Math.max(0, stored) / drain / 20.0));
    }

    /**
     * How a time left is said, the same on the Anchor's screen and in its warning: "seconds" under two minutes, then "minutes", then
     * "hours" (the end of a lang key; the amount is {@link #inUnit}).
     */
    public static String timeUnit(int seconds) {
        return seconds < 120 ? "seconds" : seconds < 7200 ? "minutes" : "hours";
    }

    /** {@code seconds} in the unit {@link #timeUnit} says, whole and rounded down. */
    public static int inUnit(int seconds) {
        return seconds < 120 ? seconds : seconds < 7200 ? seconds / 60 : seconds / 3600;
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

    /**
     * {@code kept}, the speed a stop paid only in part leaves a station, with its part toward a black hole ({@code toward}, a unit vector
     * from the station to the black hole's middle) cut to at most {@code cap} blocks a second: while any charge comes in, a hold that cannot
     * pay brakes the fall to a slow drift (the owner's answer n1129d-bh5-anchor-empty). Its other parts, and a speed away from the black
     * hole, are left as they are. A new vector; {@code kept} is not changed.
     */
    public static Vector3d capFall(Vector3d kept, Vector3d toward, double cap) {
        double in = kept.dot(toward);
        Vector3d capped = new Vector3d(kept);
        if (in > cap) {
            capped.fma(cap - in, toward);
        }
        return capped;
    }

    /** The lang key of the line using an Anchor says for {@code state}: assembled (the default, and every state of a station), not a station yet, or not its station. */
    public static String statusKey(int state) {
        return state == NOT_ITS_STATION ? "message.void_reclaimer.station_anchor.status_not_its_station"
                : state == NOT_A_STATION ? "message.void_reclaimer.station_anchor.status_unassembled" : "message.void_reclaimer.station_anchor.status_assembled";
    }

    /** The wording of {@code debug anchor}'s black hole line ({@code StationAnchorBlockEntity.pullLine}): pure, for unit tests. A time of -1 is one nothing drains. */
    public static String pullWords(String kind, double pull, double distance, double edge, String band, double cost, int share, int secondsLeft, int upkeepOnly) {
        return String.format(java.util.Locale.ROOT, "Black hole %s pulls the station %.2f b/s\u00b2, %.1f blocks out (%.2f r, %s band); holding costs %.1f FE/t"
                + " beyond the upkeep, against this Anchor's share of %d FE/t; the reserve lasts %s with that, %s on the upkeep alone", kind, pull, distance,
                distance / edge, band, cost, share, lasts(secondsLeft), lasts(upkeepOnly));
    }

    /**
     * The wording of {@code debug anchor}'s short-fall line ({@code AnchorHold.shortFallLine}, n1129i-debug-anchor-short-fall): pure, for
     * unit tests. {@code fall} is the speed toward the black hole a stop paid in part kept, {@code cut} what the cap {@code cap} left of it,
     * and {@code placeOff} how far the station's kept place was off it then, NaN with no place kept; either way its place is taken there.
     */
    public static String shortFallWords(long ago, double fall, double cut, double cap, String kind, double x, double y, double z, double distance,
            double placeOff) {
        String place = Double.isNaN(placeOff) ? "no kept place then, one taken where it was"
                : String.format(java.util.Locale.ROOT, "its kept place %.3f blocks off then, taken where it was", placeOff);
        return String.format(java.util.Locale.ROOT, "Short fall cut %d ticks ago: falling in at %.3f b/s toward black hole %s at %.0f %.0f %.0f, %.1f blocks out,"
                + " cut to %.3f b/s (station.anchorShortFallSpeed %.3f); %s", ago, fall, kind, x, y, z, distance, cut, cap, place);
    }

    /** {@code debug anchor}'s short-fall line when the cap has cut no station's fall toward a black hole since the level loaded. */
    public static String noShortFallWords(double cap) {
        return String.format(java.util.Locale.ROOT, "Short fall: none cut since the level loaded (a stop paid in part lets a station fall toward a black hole at"
                + " most %.3f b/s, station.anchorShortFallSpeed)", cap);
    }

    private static String lasts(int seconds) {
        return seconds < 0 ? "for ever" : seconds + " s";
    }
}
