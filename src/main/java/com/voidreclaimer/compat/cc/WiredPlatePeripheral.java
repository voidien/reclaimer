package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.WiredPlateBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Wired Hull Plate (CC: Tweaked generic peripheral): how much power it holds, to see a hull's wiring fill and drain. */
public final class WiredPlatePeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("wired_plate").toString();
    }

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
