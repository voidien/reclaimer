package com.voidreclaimer.hull;

/**
 * A block whose Forge Energy evens out with the touching blocks of this kind by how full each is ({@link WirePower#byFill}): a wired hull
 * plate or conduit and a Hull Battery. Each hands on only downhill, so a battery fills the plates it touches to its own share and the
 * plates fill it to theirs, and no power is traded back and forth. Neither offers the other power as it does a lamp, and neither takes it
 * from the other through its Forge Energy capability.
 */
public interface SharedCharge {
    /** Forge Energy it holds. */
    int storedEnergy();

    /** The most it holds. */
    int energyCapacity();

    /** Takes {@code amount} in, or out when it is less than 0, and marks it to be saved. */
    void changeStored(int amount);

    /**
     * Evens {@code from} out with {@code to} by how full each is, downhill only and at most {@code rate}; returns what moved.
     */
    static int even(SharedCharge from, SharedCharge to, int rate) {
        int moved = WirePower.byFill(from.storedEnergy(), from.energyCapacity(), to.storedEnergy(), to.energyCapacity(), rate);
        if (moved > 0) {
            from.changeStored(-moved);
            to.changeStored(moved);
        }
        return moved;
    }
}
