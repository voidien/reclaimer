package com.voidreclaimer.machine;

/**
 * The Steam Turbine's tick, config-free so it can be unit tested: it melts the ice it holds into its water tank while there is room,
 * lights a piece of fuel only when it has water to boil, and turns while a piece burns and the tank holds a tick's water. Fuel
 * waits, unburnt, while the tank is dry, so running out of ice wastes nothing.
 */
public final class SteamRules {
    private SteamRules() {}

    /**
     * What one tick leaves.
     *
     * @param water     water in the tank afterwards, in mB
     * @param burning   ticks left on the piece of fuel burning
     * @param tookIce   whether one ice item was melted (take it from the slot)
     * @param tookFuel  whether one piece of fuel was lit (take it from the slot)
     * @param running   whether it turned this tick
     */
    public record Tick(int water, int burning, boolean tookIce, boolean tookFuel, boolean running) {}

    /**
     * @param water        water in the tank now, in mB
     * @param capacity     the tank's size, in mB
     * @param burning      ticks left on the piece burning now
     * @param iceWater     the water the next ice item melts to, in mB, or 0 when there is none
     * @param hasFuel      whether a piece of fuel waits in its slot
     * @param waterPerTick the water it boils each tick it turns, in mB
     * @param fuelTicks    how long one piece of fuel burns, in ticks
     */
    public static Tick step(int water, int capacity, int burning, int iceWater, boolean hasFuel, int waterPerTick, int fuelTicks) {
        water = Math.max(0, Math.min(capacity, water));
        burning = Math.max(0, burning);
        boolean tookIce = false;
        if (iceWater > 0 && water + iceWater <= capacity) {
            water += iceWater;
            tookIce = true;
        }
        boolean wet = water >= Math.max(1, waterPerTick);
        boolean tookFuel = false;
        if (burning == 0 && hasFuel && wet && fuelTicks > 0) {
            burning = fuelTicks;
            tookFuel = true;
        }
        boolean running = burning > 0 && wet;
        if (running) {
            burning--;
            water -= Math.max(1, waterPerTick);
        }
        return new Tick(water, burning, tookIce, tookFuel, running);
    }
}
