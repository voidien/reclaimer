package com.voidreclaimer.compat.functions;

import com.voidreclaimer.shipcam.WallPicture;
import com.voidreclaimer.shipcam.WallScreenBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.Arrays;
import java.util.List;

/** The Wall Screen's own functions beside those of every Video Screen ({@code VideoScreenPeripheral}): the picture it shows while no camera is on. */
public class WallScreenFunctions {
    /** The picture the joined screen shows while no camera is on, by name; {@code "off"} for none. */
    @LuaFunction(mainThread = true)
    public final String getPicture(WallScreenBlockEntity screen) {
        return screen.picture().id();
    }

    /** The names of every picture. */
    @LuaFunction
    public final List<String> getPictures(WallScreenBlockEntity screen) {
        return Arrays.stream(WallPicture.values()).map(WallPicture::id).toList();
    }
}
