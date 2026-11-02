package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.helper.ChargingPadBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Charging Pad (CC: Tweaked generic peripheral). Read-only: a pad does nothing but run. */
public final class ChargingPadPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("charging_pad").toString();
    }

    /** How many drones it charged at its last look, about a second ago. */
    @LuaFunction(mainThread = true)
    public final int getDronesCharging(ChargingPadBlockEntity pad) {
        return pad.dronesCharging();
    }

    /** How far it reaches, in blocks. */
    @LuaFunction(mainThread = true)
    public final double getRange(ChargingPadBlockEntity pad) {
        return pad.range();
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(ChargingPadBlockEntity pad) {
        return pad.storedEnergy();
    }

    /** The size of the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(ChargingPadBlockEntity pad) {
        return pad.energyCapacity();
    }

    /** Forge Energy it uses each tick for each drone it charges. */
    @LuaFunction(mainThread = true)
    public final int getEnergyUse(ChargingPadBlockEntity pad) {
        return pad.energyPerTick();
    }
}
