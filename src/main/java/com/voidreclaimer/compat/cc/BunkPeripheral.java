package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.BunkBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import javax.annotation.Nullable;

/** Lua functions of a Bunk (CC: Tweaked generic peripheral), the same of either half. Read-only: nobody is put to bed or got up by a computer. */
public final class BunkPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("bunk").toString();
    }

    /** The name of whoever lies in it, or nil. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getOccupant(BunkBlockEntity bunk) {
        return bunk.occupant() == null ? null : bunk.occupant().getGameProfile().getName();
    }

    /** Whether it charges the body in it. */
    @LuaFunction(mainThread = true)
    public final boolean isCharging(BunkBlockEntity bunk) {
        return bunk.charge() > 0f;
    }
}
