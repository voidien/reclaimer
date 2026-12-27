package com.voidreclaimer.compat.functions;

import com.voidreclaimer.hull.HullBatteryBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;

/** Lua functions of the Hull Battery: how much power a vessel has stored, to watch it fill and drain. */
public class HullBatteryFunctions {
    /** Forge Energy stored. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(HullBatteryBlockEntity battery) {
        return battery.storedEnergy();
    }

    /** The most it stores. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(HullBatteryBlockEntity battery) {
        return battery.energyCapacity();
    }

    /** The most Forge Energy it takes in from one source, or hands to each touching block, in a tick. */
    @LuaFunction(mainThread = true)
    public final int getTransferRate(HullBatteryBlockEntity battery) {
        return battery.transferRate();
    }
}
