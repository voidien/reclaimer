package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.machine.SolarWingBlock;
import com.voidreclaimer.machine.SolarWingBlockEntity;
import com.voidreclaimer.machine.SolarWingRules;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Folded Solar Wing (CC: Tweaked generic peripheral), beside a Solar Panel's own, which read it too. */
public final class SolarWingPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("folded_solar_wing").toString();
    }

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

    /** Unfolds or folds it and the wings beside it; an error with what is in its own way when it has no room. */
    @LuaFunction(mainThread = true)
    public final void setOpen(SolarWingBlockEntity wing, boolean open) throws LuaException {
        SolarWingBlockEntity.Blocked blocked = open && !wing.isOpen() ? wing.blocked() : null;
        wing.move(open);
        if (blocked != null) {
            throw new LuaException("no room to unfold: " + blocked.what().getString() + " stands " + blocked.out() + " blocks out of " + SolarWingRules.LENGTH);
        }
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
