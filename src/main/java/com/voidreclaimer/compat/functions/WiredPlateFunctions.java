package com.voidreclaimer.compat.functions;

import com.voidreclaimer.hull.WiredPlateBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;

/** Lua functions of the Wired Hull Plate: how much power it holds, to see a hull's wiring fill and drain. */
public class WiredPlateFunctions {
    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(WiredPlateBlockEntity plate) {
        return plate.storedEnergy();
    }

    /** The size of the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(WiredPlateBlockEntity plate) {
        return plate.energyCapacity();
    }

    /** The most Forge Energy it hands on to each touching block in one step (4 ticks). */
    @LuaFunction(mainThread = true)
    public final int getEnergyPerStep(WiredPlateBlockEntity plate) {
        return plate.energyPerStep();
    }
}
