package com.voidreclaimer.link;

/** When a relay runs on the Forge Energy it holds. Pure, so it can be unit tested. */
public final class RelayPower {
    /**
     * A dark relay waits for this many ticks of energy, so a supply just short of what it uses gives a few seconds on and a few off, and
     * not a block that flips every other tick.
     */
    public static final int RESTART_TICKS = 20;

    private RelayPower() {}

    /** Whether a relay holding {@code stored} runs this tick. No buffer can wait for more than it holds. */
    public static boolean runs(int stored, boolean lit, int perTick, int buffer) {
        return stored >= Math.min(lit ? perTick : perTick * RESTART_TICKS, buffer);
    }

    /** What a relay that ran this tick has left. */
    public static int after(int stored, int perTick) {
        return Math.max(0, stored - perTick);
    }

    /**
     * Whether a relay holding {@code stored} can send one modem message that costs {@code cost}. A message is paid from the buffer but never
     * takes the energy for the relay's next tick of its own upkeep, so a chatty script cannot put out a relay a ship's link depends on (a dark
     * relay waits {@link #RESTART_TICKS} ticks of energy to light again). A buffer too small to hold the cost and a tick can always pay when
     * it is full. A cost of 0 is free and always sent.
     */
    public static boolean canSend(int stored, int cost, int perTick, int buffer) {
        if (cost <= 0) {
            return true;
        }
        return cost <= buffer && stored - cost >= Math.min(perTick, buffer - cost);
    }
}
