package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.machine.HeaterBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Heater (CC: Tweaked generic peripheral). Read-only: fuel and power go in through pipes and cables. */
public final class HeaterPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("heater").toString();
    }

    /** "cold", "heated" or "superheated": what a Basin above it gets. */
    @LuaFunction(mainThread = true)
    public final String getHeat(HeaterBlockEntity heater) {
        return switch (heater.heat()) {
            case SEETHING -> "superheated";
            case FADING, KINDLED -> "heated";
            case NONE, SMOULDERING -> "cold";
        };
    }

    /** Pieces of fuel waiting in its slot. */
    @LuaFunction(mainThread = true)
    public final int getFuel(HeaterBlockEntity heater) {
        return heater.fuel().getStackInSlot(0).getCount();
    }

    /** Ticks left on the piece burning now. */
    @LuaFunction(mainThread = true)
    public final int getBurnTicks(HeaterBlockEntity heater) {
        return heater.burningTicks();
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(HeaterBlockEntity heater) {
        return heater.storedEnergy();
    }

    /** The size of the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(HeaterBlockEntity heater) {
        return heater.energyCapacity();
    }
}
