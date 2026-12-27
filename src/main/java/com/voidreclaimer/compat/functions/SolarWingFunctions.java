package com.voidreclaimer.compat.functions;

import com.voidreclaimer.machine.SolarWingBlock;
import com.voidreclaimer.machine.SolarWingBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;

/** Lua functions of the Folded Solar Wing, beside a Solar Panel's own, which read it too. */
public class SolarWingFunctions {
    /** Whether it is out, or on its way out. */
    @LuaFunction(mainThread = true)
    public final boolean isOpen(SolarWingBlockEntity wing) {
        return wing.isOpen();
    }

    /** How far out it is now, 0 folded to 1 all the way; it makes power only at 1. */
    @LuaFunction(mainThread = true)
    public final double getOpenness(SolarWingBlockEntity wing) {
        return wing.getLevel() == null ? 0 : wing.opennessAt(wing.getLevel().getGameTime(), 0f);
    }

    /** Whether it has the room to unfold. */
    @LuaFunction(mainThread = true)
    public final boolean hasRoom(SolarWingBlockEntity wing) {
        return wing.isOpen() || wing.blocked() == null;
    }

    /** How many wings move as one with it, itself among them. */
    @LuaFunction(mainThread = true)
    public final int getWings(SolarWingBlockEntity wing) {
        return SolarWingBlock.row(wing.getLevel(), wing.getBlockPos()).size();
    }
}
