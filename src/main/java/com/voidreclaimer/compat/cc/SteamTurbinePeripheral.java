package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.machine.SteamTurbineBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Steam Turbine (CC: Tweaked generic peripheral). Read-only: ice and fuel go in through funnels and hoppers. */
public final class SteamTurbinePeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("steam_turbine").toString();
    }

    /** Whether it is boiling, and so turning, now. */
    @LuaFunction(mainThread = true)
    public final boolean isRunning(SteamTurbineBlockEntity turbine) {
        return turbine.running();
    }

    /** The speed it turns the network at (RPM), 0 while it stands still. */
    @LuaFunction(mainThread = true)
    public final double getSpeed(SteamTurbineBlockEntity turbine) {
        return turbine.getGeneratedSpeed();
    }

    /** Stress capacity it adds, in SU (capacity per RPM times its speed). */
    @LuaFunction(mainThread = true)
    public final double getStressCapacity(SteamTurbineBlockEntity turbine) {
        return turbine.calculateAddedStressCapacity() * turbine.getGeneratedSpeed();
    }

    /** Water in its tank, in mB. */
    @LuaFunction(mainThread = true)
    public final int getWater(SteamTurbineBlockEntity turbine) {
        return turbine.water();
    }

    /** The tank's size, in mB. */
    @LuaFunction(mainThread = true)
    public final int getWaterCapacity(SteamTurbineBlockEntity turbine) {
        return turbine.waterCapacity();
    }

    /** Ice items waiting to melt. */
    @LuaFunction(mainThread = true)
    public final int getIce(SteamTurbineBlockEntity turbine) {
        return turbine.inventory().getStackInSlot(SteamTurbineBlockEntity.ICE).getCount();
    }

    /** Pieces of fuel waiting. */
    @LuaFunction(mainThread = true)
    public final int getFuel(SteamTurbineBlockEntity turbine) {
        return turbine.inventory().getStackInSlot(SteamTurbineBlockEntity.FUEL).getCount();
    }

    /** Ticks left on the piece of fuel burning now. */
    @LuaFunction(mainThread = true)
    public final int getBurnTicks(SteamTurbineBlockEntity turbine) {
        return turbine.burningTicks();
    }
}
