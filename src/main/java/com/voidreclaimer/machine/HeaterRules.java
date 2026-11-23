package com.voidreclaimer.machine;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;

/**
 * One tick of a Heater, config-free so it can be unit-tested. Forge Energy comes first: with enough for this tick it superheats and
 * the fuel waits. Without it, burning fuel heats, and a new piece is taken when the last one runs out. Create's Basin reads the
 * result as a Blaze Burner's heat: anything above Smouldering is heated, Seething is superheated.
 *
 * <p>Power that is too little for a tick is used up and superheats nothing (the owner's answer of 2026-11-23,
 * n1123f-heater-steady-choices). Kept, it added up to one superheated tick every few: a Heater on one Solar Panel (10 FE a tick
 * for 40) flipped between Seething and cold five times a second. Now a Heater fed less than it needs stays on its fuel, or cold.
 */
public final class HeaterRules {
    private HeaterRules() {}

    /**
     * What a tick leaves.
     *
     * @param fuelTicks ticks left on the piece of fuel burning now
     * @param energy    Forge Energy left
     * @param tookFuel  whether a new piece of fuel was taken this tick
     * @param heat      the heat for this tick
     */
    public record Tick(int fuelTicks, int energy, boolean tookFuel, HeatLevel heat) {}

    /** Ticks the Heater's reading of what it is given runs over: one second. */
    public static final int INCOME_TICKS = 20;

    /**
     * Whether a Heater should say it is short of power: it is given some, and less than a tick of superheat takes.
     *
     * @param incomePerTick the Forge Energy it took a tick, over the last {@link #INCOME_TICKS}
     */
    public static boolean shortOfPower(int incomePerTick, int fePerTick) {
        return incomePerTick > 0 && incomePerTick < fePerTick;
    }

    public static Tick step(int fuelTicks, int energy, boolean fuelWaiting, int fePerTick, int ticksPerFuel) {
        if (fePerTick > 0 && energy >= fePerTick) {
            return new Tick(fuelTicks, energy - fePerTick, false, HeatLevel.SEETHING);
        }
        int left = fePerTick > 0 ? 0 : energy;
        if (fuelTicks > 0) {
            return new Tick(fuelTicks - 1, left, false, HeatLevel.KINDLED);
        }
        if (fuelWaiting && ticksPerFuel > 0) {
            return new Tick(ticksPerFuel - 1, left, true, HeatLevel.KINDLED);
        }
        return new Tick(0, left, false, HeatLevel.NONE);
    }
}
