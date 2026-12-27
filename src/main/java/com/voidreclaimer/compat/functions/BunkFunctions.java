package com.voidreclaimer.compat.functions;

import com.voidreclaimer.ship.BunkBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import javax.annotation.Nullable;

/** Lua functions of a Bunk, the same of either half. Read-only: nobody is put to bed or got up by a computer. */
public class BunkFunctions {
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
