package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.SolarWingFunctions;
import com.voidreclaimer.machine.SolarWingBlockEntity;
import com.voidreclaimer.machine.SolarWingRules;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Folded Solar Wing on a CC: Tweaked computer: {@link SolarWingFunctions}, and the functions that need CC itself. */
public final class SolarWingPeripheral extends SolarWingFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("folded_solar_wing").toString();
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
}
