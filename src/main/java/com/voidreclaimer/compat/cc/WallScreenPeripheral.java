package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.shipcam.WallPicture;
import com.voidreclaimer.shipcam.WallScreenBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.Arrays;
import java.util.List;

/** The Wall Screen's own functions beside those of every Video Screen ({@link VideoScreenPeripheral}): the picture it shows while no camera is on. */
public final class WallScreenPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("wall_screen").toString();
    }

    /** The picture the joined screen shows while no camera is on, by name; {@code "off"} for none. */
    @LuaFunction(mainThread = true)
    public final String getPicture(WallScreenBlockEntity screen) {
        return screen.picture().id();
    }

    /** Shows that picture on the joined screen while no camera is on. */
    @LuaFunction(mainThread = true)
    public final void setPicture(WallScreenBlockEntity screen, String name) throws LuaException {
        if (WallPicture.of(name) == null) {
            throw new LuaException("Unknown picture " + name);
        }
        screen.showPicture(name);
    }

    /** The names of every picture. */
    @LuaFunction
    public final List<String> getPictures(WallScreenBlockEntity screen) {
        return Arrays.stream(WallPicture.values()).map(WallPicture::id).toList();
    }
}
