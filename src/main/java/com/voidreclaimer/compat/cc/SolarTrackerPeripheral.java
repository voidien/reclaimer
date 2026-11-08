package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.machine.SolarOutput;
import com.voidreclaimer.machine.SolarTrackerBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Solar Tracker (CC: Tweaked generic peripheral). Read-only: it has nothing to set. */
public final class SolarTrackerPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("solar_tracker").toString();
    }

    /** The speed it turns the network at (RPM), 0 in the dark. */
    @LuaFunction(mainThread = true)
    public final double getSpeed(SolarTrackerBlockEntity tracker) {
        return tracker.getGeneratedSpeed();
    }

    /** Stress capacity it adds, in SU (capacity per RPM times its speed). */
    @LuaFunction(mainThread = true)
    public final double getStressCapacity(SolarTrackerBlockEntity tracker) {
        return tracker.calculateAddedStressCapacity() * tracker.getGeneratedSpeed();
    }

    /** The effective sky light it turns by, 0 to 15; deep space's sun is 10, full output. */
    @LuaFunction(mainThread = true)
    public final int getSunlight(SolarTrackerBlockEntity tracker) {
        return tracker.light();
    }

    /** The share of its full output the light gives, 0 to 1. */
    @LuaFunction(mainThread = true)
    public final double getOutputShare(SolarTrackerBlockEntity tracker) {
        return SolarOutput.share(tracker.light());
    }
}
