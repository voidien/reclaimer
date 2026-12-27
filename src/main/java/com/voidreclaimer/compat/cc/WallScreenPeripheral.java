package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.WallScreenFunctions;
import com.voidreclaimer.shipcam.WallPicture;
import com.voidreclaimer.shipcam.WallScreenBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Wall Screen on a CC: Tweaked computer: {@link WallScreenFunctions}, and the functions that need CC itself. */
public final class WallScreenPeripheral extends WallScreenFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("wall_screen").toString();
    }

    /** Shows that picture on the joined screen while no camera is on. */
    @LuaFunction(mainThread = true)
    public final void setPicture(WallScreenBlockEntity screen, String name) throws LuaException {
        if (WallPicture.of(name) == null) {
            throw new LuaException("Unknown picture " + name);
        }
        screen.showPicture(name);
    }
}
