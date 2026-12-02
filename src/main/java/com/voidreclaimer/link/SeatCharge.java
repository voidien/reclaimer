package com.voidreclaimer.link;

import com.voidreclaimer.energy.EnergyData;

/** What an Uplink Seat gives the main body while the mind is away. Pure, for tests. */
public final class SeatCharge {
    private static final float TICKS_PER_SECOND = 20f;
    /** How often a seat checks that its link still holds it as standing ({@code UplinkSeatBlockEntity}'s tick, {@link Links#seatFound}). */
    public static final int CHECK_TICKS = 20;
    /**
     * How long a loss may be only a move: a seat a ship takes along is gone from its place and found again at its next check, within
     * {@link #CHECK_TICKS}. Two checks, for slack: a loss younger than this is not told at the wake (L125).
     */
    public static final long MAY_BE_MOVED_TICKS = 2L * CHECK_TICKS;

    private SeatCharge() {}

    /**
     * How many ticks a link has charged at {@code now}: from {@code since} to the seat's loss at {@code seatEnd} (0 while it stands, and
     * a loss time still to come counts as standing), or to {@code now}.
     */
    public static long ticks(long since, long seatEnd, long now) {
        long end = seatEnd > 0 ? Math.min(seatEnd, now) : now;
        return end - since;
    }

    /** The time to note for a seat lost at game time {@code now}: 0 means the seat stands, so a loss in the very first tick is put at 1. */
    public static long lostAt(long now) {
        return Math.max(1L, now);
    }

    /**
     * Whether a wake at {@code now} tells the player their seat was lost, for a link whose seat was noted lost at {@code seatEnd} (0 while
     * it stands): only a loss at least {@link #MAY_BE_MOVED_TICKS} old, since a younger one may be a ship taking the seat along. A clock
     * that went back tells nothing.
     */
    public static boolean toldLost(long seatEnd, long now) {
        return seatEnd > 0 && now - seatEnd >= MAY_BE_MOVED_TICKS;
    }

    /** {@code energy} after {@code ticks} in a seat at {@code perSecond}. It never lowers a charge, and a clock that went back gives nothing. */
    public static EnergyData after(EnergyData energy, long ticks, double perSecond) {
        if (ticks <= 0 || energy.energy() >= energy.capacity()) {
            return energy;
        }
        float gained = (float) (perSecond * ticks / TICKS_PER_SECOND);
        return new EnergyData(Math.min(energy.capacity(), energy.energy() + gained), energy.capacity(), energy.lowPower());
    }
}
