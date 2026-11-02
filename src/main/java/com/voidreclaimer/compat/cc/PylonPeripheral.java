package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.shield.PylonBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of a Climate Shield pylon (CC: Tweaked generic peripheral). Read-only. */
public final class PylonPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("shield_pylon").toString();
    }

    /** Whether its whole shape has been filled. */
    @LuaFunction(mainThread = true)
    public final boolean isRaised(PylonBlockEntity pylon) {
        return pylon.raised();
    }

    /** The corner sector it stands in, numbered from 0. */
    @LuaFunction(mainThread = true)
    public final int getSector(PylonBlockEntity pylon) {
        return pylon.sector();
    }
}
