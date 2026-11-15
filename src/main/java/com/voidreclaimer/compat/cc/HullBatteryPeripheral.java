package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.HullBatteryBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Hull Battery (CC: Tweaked generic peripheral): how much power a vessel has stored, to watch it fill and drain. */
public final class HullBatteryPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("hull_battery").toString();
    }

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
