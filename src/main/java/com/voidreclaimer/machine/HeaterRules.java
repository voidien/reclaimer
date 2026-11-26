package com.voidreclaimer.machine;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;

/**
 * One tick of a Heater, config-free so it can be unit-tested. Forge Energy comes first: with enough for this tick it superheats and
 * the fuel waits. Without it, burning fuel heats, and a new piece is taken when the last one runs out and heat is asked for. Create's Basin reads the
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

    /**
     * Whether a use gives the waiting fuel back: an empty hand, with some fuel waiting (the owner's answer of 2026-11-26,
     * n1126a-heater-fuel-back). The piece burning stays. Any other hand reads the Heater.
     */
    public static boolean givesFuelBack(boolean handEmpty, int waiting) {
        return handEmpty && waiting > 0;
    }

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

    /**
     * Whether a fan {@code distance} blocks from the Heater, with the Heater on the line it faces ({@code facesHeater}), turning ({@code speed}
     * not 0) and with a current {@code maxDistance} long, blows through it. The current ends at the block that stops it, so the Heater may be
     * that one block past its length.
     */
    public static boolean fanBlowsThrough(int distance, boolean facesHeater, float speed, float maxDistance) {
        return facesHeater && speed != 0f && distance >= 1 && distance <= Math.ceil(maxDistance) + 1;
    }

    /**
     * One tick. {@code heatAsked} is whether anything wants the heat (a Basin with something in it stands on the Heater, or a fan blows through it, {@link #fanBlowsThrough}): a piece of fuel
     * is taken only then, since a Heater with nothing above it burned its whole stack for nothing (the owner's answer of 2026-11-25, row
     * n1125b-heater-idle-burn). A piece already lit burns out either way, and power superheats as before.
     */
    public static Tick step(int fuelTicks, int energy, boolean fuelWaiting, boolean heatAsked, int fePerTick, int ticksPerFuel) {
        if (fePerTick > 0 && energy >= fePerTick) {
            return new Tick(fuelTicks, energy - fePerTick, false, HeatLevel.SEETHING);
        }
        int left = fePerTick > 0 ? 0 : energy;
        if (fuelTicks > 0) {
            return new Tick(fuelTicks - 1, left, false, HeatLevel.KINDLED);
        }
        if (fuelWaiting && heatAsked && ticksPerFuel > 0) {
            return new Tick(ticksPerFuel - 1, left, true, HeatLevel.KINDLED);
        }
        return new Tick(0, left, false, HeatLevel.NONE);
    }
}
