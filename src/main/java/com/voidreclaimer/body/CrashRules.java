package com.voidreclaimer.body;

import com.voidreclaimer.flight.GForce;

/**
 * How hard a crash is, in blocks a second along what was hit. Pure, so it can be unit tested. The owner's numbers: harm grows with the
 * square of the speed over the one whose impact spike is G-force's instant limit ({@link #hurtsFrom}), as energy does, so a clip is a
 * scratch and a head-on hit at top speed takes a body's whole health; blocks break only over the safe speed, growing the same way.
 */
public final class CrashRules {
    /** The speed where a block of hardness 1 starts to go, for a body of {@link #PLAIN_MASS}, over the safe speed. */
    private static final double BREAKING_SPEED = 10.0;
    private static final double PLAIN_MASS = 10.0;
    private static final double TICKS_PER_SECOND = 20.0;

    private CrashRules() {}

    /**
     * The speed a crash harms a body from, in blocks a second: the one whose impact spike ({@link GForce#impact}) is G-force's instant
     * {@code limit} in g (2.4 at 30 g), or {@code safe} when that limit is 0 or less, which turns the instant rule off.
     */
    public static double hurtsFrom(double limit, double safe) {
        return limit > 0.0 ? GForce.speedForImpact(limit) * TICKS_PER_SECOND : safe;
    }

    /** The share of a body's health a hit takes: 0 to the safe speed, then growing to {@code atTop} at the body's top speed, and on past it. */
    public static double healthShare(double speed, double topSpeed, double safe, double atTop) {
        if (speed <= safe) {
            return 0.0;
        }
        // A body that can barely move isn't made of glass: it goes by the safe speed.
        double over = (speed - safe) / Math.max(topSpeed - safe, safe);
        return over * over * atTop;
    }

    /**
     * How much of a speed went into something: what was lost along the way it was going, in the same units. A body speeding up, or turning
     * off to the side, has lost nothing to anything.
     */
    public static double speedLost(double beforeX, double beforeY, double beforeZ, double nowX, double nowY, double nowZ) {
        double before = Math.sqrt(beforeX * beforeX + beforeY * beforeY + beforeZ * beforeZ);
        if (before <= 0.0) {
            return 0.0;
        }
        double kept = (nowX * beforeX + nowY * beforeY + nowZ * beforeZ) / before;
        return Math.max(0.0, before - kept);
    }

    /**
     * At most this share of its closing speed may be left toward what a ship met for the meeting to be a stop: "about zero" in the owner's
     * rule (2026-11-06). A ship slowing by more than this in a tick only by its own braking is rare, and then only at low speeds.
     */
    public static final double STOP_SHARE = 0.25;

    /**
     * The speed a ship lost against a block it met, if that was a real stop, and 0 if it wasn't: the owner's rule of 2026-11-06, "real stop
     * only". It counts only when the ship was closing on the block, {@code closingBefore} &gt; 0, and its speed toward it dropped to about
     * zero or reversed. Both are speeds toward the block, relative to it when it is on another ship. Thrust away from a block, dust drag and
     * braking short of a wall leave the ship going on toward it, or never closing on it, and break nothing. A bounce counts as a dead stop.
     */
    public static double stopSpeed(double closingBefore, double closingNow) {
        if (!(closingBefore > 0.0) || !(closingNow <= STOP_SHARE * closingBefore)) {
            return 0.0;
        }
        return closingBefore - Math.max(0.0, closingNow);
    }

    /** The stamp of a body no crash has hurt yet. */
    public static final long NEVER_HURT = -1L;
    /**
     * How long after a crash that hurt the {@code crashed} hint condition holds, in ticks: ten seconds, so the hint comes up with the hit
     * still fresh, and a card already on show (a hint shows one at a time) has the time to end first.
     */
    public static final int HURT_HINT_TICKS = 200;

    /** Whether a crash that hurt at server tick {@code stamp} ({@link #NEVER_HURT} for none) was within {@link #HURT_HINT_TICKS} of {@code now}. */
    public static boolean hurtRecently(long stamp, long now) {
        return stamp != NEVER_HURT && now >= stamp && now - stamp <= HURT_HINT_TICKS;
    }

    /** Blocks of the {@code simulated} mod that hold a constraint between ships, in {@code void_reclaimer:crash_proof}. */
    public static final java.util.List<String> HOLDS_A_CONSTRAINT = java.util.List.of("docking_connector", "paired_docking_connector", "merging_glue",
            "physics_assembler", "rope_connector", "rope_winch", "swivel_bearing", "swivel_bearing_link_block");

    /** The hardest block a hit breaks. Mass counts for less than speed: its square root. */
    public static double hardness(double speed, double mass, double safe) {
        if (speed <= safe) {
            return -1.0;
        }
        double over = (speed - safe) / BREAKING_SPEED;
        return over * over * heft(mass);
    }

    /** The speed a hit needs to break a block as hard as {@code hardness}: the inverse of {@link #hardness}. */
    public static double speedFor(double hardness, double mass, double safe) {
        return safe + BREAKING_SPEED * Math.sqrt(Math.max(hardness, 0.0) / heft(mass));
    }

    /** How many blocks a hit breaks at most, however many it reaches. */
    public static int blocks(double speed, double mass, double safe, int most) {
        return speed <= safe ? 0 : Math.min(most, (int) Math.ceil((speed - safe) * heft(mass)));
    }

    /**
     * The most blocks a ship's hit at {@code speed} may break: {@code most}, and past {@code morePast} more in step with the speed, twice as
     * fast twice as many (the owner's answer of 2026-11-05: a hit over 150 blocks a second breaks more than 32).
     */
    public static int mostForShip(double speed, int most, double morePast) {
        return speed <= morePast ? most : (int) Math.min(Integer.MAX_VALUE, Math.floor(most * speed / morePast));
    }

    private static double heft(double mass) {
        return Math.sqrt(Math.max(mass, 0.0) / PLAIN_MASS);
    }
}
