package com.voidreclaimer.ship.jump;

import com.voidreclaimer.Config;
import com.voidreclaimer.link.SignalMath;

/**
 * The jump drive's numbers (the Jump Drive page, rows {@code n1119l-jump-range} and {@code n1119l-jump-charge}): how far a vessel may
 * jump, what a jump costs and how fast the drives on it charge. Pure: the config is read once into the record ({@link #fromConfig}).
 *
 * <p>Range goes by the Dyson tier as a Relay's reach does: a relay's range at that tier ({@link SignalMath}), never under
 * {@code leastRange}. A jump costs FE by the mass that goes (the vessel's and that of every hull joined to it) times the distance, {@code fePerMassBlock} for each unit of mass carried a
 * block; the drives on one vessel pool their charge, each filling at most {@code chargeRate} FE a tick, so a long jump takes minutes.
 *
 * @param leastRange     blocks any drive reaches, whatever the Dyson tier
 * @param fePerMassBlock FE for each unit of Sable mass carried one block
 * @param chargeRate     FE a tick one drive takes at most
 * @param buffer         FE one drive holds
 */
public record JumpMath(double leastRange, double fePerMassBlock, long chargeRate, long buffer) {
    public static JumpMath fromConfig() {
        return new JumpMath(Config.JUMP_LEAST_RANGE.get(), Config.JUMP_FE_PER_MASS_BLOCK.get(), Config.JUMP_CHARGE_RATE.get(), Config.JUMP_BUFFER.get());
    }

    /** How far a jump may go at {@code dysonTier}: a Relay's reach there, never under {@link #leastRange}. */
    public double range(SignalMath signal, int dysonTier) {
        return Math.max(leastRange, signal.relayRange(dysonTier));
    }

    /**
     * What a jump of {@code distance} blocks costs when {@code mass} goes, in FE, rounded up; nothing for no distance. An infinite mass,
     * one not known yet, costs more than any drive holds, however short the way.
     */
    public long cost(double mass, double distance) {
        if (mass == Double.POSITIVE_INFINITY) {
            return Long.MAX_VALUE;
        }
        double fe = Math.max(0.0, mass) * Math.max(0.0, distance) * fePerMassBlock;
        return fe >= Long.MAX_VALUE ? Long.MAX_VALUE : (long) Math.ceil(fe);
    }

    /** How much {@code drives} drives on one vessel hold together. */
    public long pooledBuffer(int drives) {
        return Math.multiplyExact((long) Math.max(0, drives), buffer);
    }

    /** How fast {@code drives} drives on one vessel charge together, FE a tick. */
    public long pooledRate(int drives) {
        return Math.multiplyExact((long) Math.max(0, drives), chargeRate);
    }

    /** Ticks for {@code drives} drives, charging at their best, to gather {@code fe} from {@code held}; 0 once they hold it. */
    public long ticksToCharge(long fe, long held, int drives) {
        long rate = pooledRate(drives);
        long wanted = Math.max(0L, fe - held);
        if (wanted == 0L) {
            return 0L;
        }
        return rate <= 0L ? Long.MAX_VALUE : (wanted + rate - 1) / rate;
    }
}
