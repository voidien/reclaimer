package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.machine.GreenhouseBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Greenhouse (CC: Tweaked generic peripheral, oxygen PR 2, 2026-11-19). Read-only: the sun and its water set what it makes. */
public final class GreenhousePeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("greenhouse").toString();
    }

    /** Millibuckets of oxygen it made in its last second: 0 in the dark, short of water, or with its oxygen tank full. */
    @LuaFunction(mainThread = true)
    public final int getOxygenMade(GreenhouseBlockEntity greenhouse) {
        return greenhouse.made();
    }

    /** Millibuckets of oxygen it makes each second in full sun. */
    @LuaFunction(mainThread = true)
    public final int getRate(GreenhouseBlockEntity greenhouse) {
        return greenhouse.rate();
    }

    /** The share of its full output the sun gives it, 0 to 1: the light over its top, its vessel's turn, and Ruined Earth's sky. */
    @LuaFunction(mainThread = true)
    public final double getSunShare(GreenhouseBlockEntity greenhouse) {
        return greenhouse.sun();
    }

    /** How many times as fast it works in the Dyson swarm's mirrored light, water and oxygen both: 1 with no light satellites, up to 1.5 at 500; 1 off Ruined Earth. */
    @LuaFunction(mainThread = true)
    public final double getMirroredLight(GreenhouseBlockEntity greenhouse) {
        return greenhouse.mirroredLight();
    }

    /** Millibuckets of water in its tank. */
    @LuaFunction(mainThread = true)
    public final int getWater(GreenhouseBlockEntity greenhouse) {
        return greenhouse.waterTank().getFluidAmount();
    }

    /** Millibuckets of oxygen in its tank. */
    @LuaFunction(mainThread = true)
    public final int getOxygen(GreenhouseBlockEntity greenhouse) {
        return greenhouse.oxygenTank().getFluidAmount();
    }

    /** The size of each of its two tanks, in millibuckets. */
    @LuaFunction(mainThread = true)
    public final int getCapacity(GreenhouseBlockEntity greenhouse) {
        return greenhouse.capacity();
    }
}
