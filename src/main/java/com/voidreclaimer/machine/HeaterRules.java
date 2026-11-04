package com.voidreclaimer.machine;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;

/**
 * One tick of a Heater, config-free so it can be unit-tested. Forge Energy comes first: with enough for this tick it superheats and
 * the fuel waits. Without it, burning fuel heats, and a new piece is taken when the last one runs out. Create's Basin reads the
 * result as a Blaze Burner's heat: anything above Smouldering is heated, Seething is superheated.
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

    public static Tick step(int fuelTicks, int energy, boolean fuelWaiting, int fePerTick, int ticksPerFuel) {
        if (fePerTick > 0 && energy >= fePerTick) {
            return new Tick(fuelTicks, energy - fePerTick, false, HeatLevel.SEETHING);
        }
        if (fuelTicks > 0) {
            return new Tick(fuelTicks - 1, energy, false, HeatLevel.KINDLED);
        }
        if (fuelWaiting && ticksPerFuel > 0) {
            return new Tick(ticksPerFuel - 1, energy, true, HeatLevel.KINDLED);
        }
        return new Tick(0, energy, false, HeatLevel.NONE);
    }
}
