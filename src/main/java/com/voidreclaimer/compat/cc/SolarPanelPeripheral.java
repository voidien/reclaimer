package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.machine.SolarOutput;
import com.voidreclaimer.machine.SolarPanelBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Solar Panel (CC: Tweaked generic peripheral). Read-only: sunlight sets what it makes. */
public final class SolarPanelPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("solar_panel").toString();
    }

    /** Forge Energy it makes each tick in the light it has now. */
    @LuaFunction(mainThread = true)
    public final int getGeneration(SolarPanelBlockEntity panel) {
        return panel.generation();
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(SolarPanelBlockEntity panel) {
        return panel.storedEnergy();
    }

    /** The size of the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(SolarPanelBlockEntity panel) {
        return panel.energyCapacity();
    }

    /** The effective sky light it makes energy by, 0 to 15; deep space's sun is 10, full output. */
    @LuaFunction(mainThread = true)
    public final int getSunlight(SolarPanelBlockEntity panel) {
        return panel.light();
    }

    /** How much its top faces the sky, 0 to 1: 1 off a ship, and less as the ship it is on turns away. */
    @LuaFunction(mainThread = true)
    public final double getFacing(SolarPanelBlockEntity panel) {
        return panel.facing();
    }

    /** The share of its full output the light gives, 0 to 1. */
    @LuaFunction(mainThread = true)
    public final double getOutputShare(SolarPanelBlockEntity panel) {
        return SolarOutput.share(panel.light());
    }
}
