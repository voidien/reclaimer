package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.monolith.MonolithBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Data Monolith (CC: Tweaked generic peripheral). Read-only: its tributes come out through any inventory peripheral. */
public final class MonolithPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("data_monolith").toString();
    }

    /** Whether it has power. */
    @LuaFunction(mainThread = true)
    public final boolean isOnline(MonolithBlockEntity monolith) {
        return monolith.isLit();
    }

    /** The sector it calls villagers to, numbered from 0. */
    @LuaFunction(mainThread = true)
    public final int getSector(MonolithBlockEntity monolith) {
        return monolith.sector();
    }

    /** Whether its whole shape has been filled. */
    @LuaFunction(mainThread = true)
    public final boolean isRaised(MonolithBlockEntity monolith) {
        return monolith.raised();
    }

    /** How far the villagers here trust you, from 0 to 100. */
    @LuaFunction(mainThread = true)
    public final int getTrust(MonolithBlockEntity monolith) {
        return monolith.trust();
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(MonolithBlockEntity monolith) {
        return monolith.storedEnergy();
    }

    /** The size of the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(MonolithBlockEntity monolith) {
        return monolith.energyCapacity();
    }

    /** Forge Energy it uses each tick while it runs. */
    @LuaFunction(mainThread = true)
    public final int getEnergyUse(MonolithBlockEntity monolith) {
        return monolith.energyPerTick();
    }
}
