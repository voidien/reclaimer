package com.voidreclaimer.link;

import com.voidreclaimer.energy.EnergyData;

/** What an Uplink Seat gives the main body while the mind is away. Pure, for tests. */
public final class SeatCharge {
    private static final float TICKS_PER_SECOND = 20f;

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

    /** {@code energy} after {@code ticks} in a seat at {@code perSecond}. It never lowers a charge, and a clock that went back gives nothing. */
    public static EnergyData after(EnergyData energy, long ticks, double perSecond) {
        if (ticks <= 0 || energy.energy() >= energy.capacity()) {
            return energy;
        }
        float gained = (float) (perSecond * ticks / TICKS_PER_SECOND);
        return new EnergyData(Math.min(energy.capacity(), energy.energy() + gained), energy.capacity(), energy.lowPower());
    }
}
