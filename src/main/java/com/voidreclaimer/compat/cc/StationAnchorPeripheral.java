package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.StationAnchorFunctions;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Station Anchor on a CC: Tweaked computer: {@link StationAnchorFunctions}, and the functions that need CC itself. */
public final class StationAnchorPeripheral extends StationAnchorFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("station_anchor").toString();
    }

    /** The name of the player who built the station (placed its heart), or nil when it has no builder (a machine placed it). */
    @LuaFunction(mainThread = true)
    public final String getBuilder(StationAnchorBlockEntity anchor) {
        return StationSharing.builder(anchor);
    }

    /** The names of the players the station's builder shared its HUD marker with, in the order they were added. */
    @LuaFunction(mainThread = true)
    public final java.util.List<String> sharedWith(StationAnchorBlockEntity anchor) {
        return StationSharing.names(anchor);
    }

    /**
     * Shows the station's HUD marker to the player called {@code name} too, as its builder can at its screen. Returns false when they
     * already see it (on the list, or its builder). Errors for a station with no builder (every player sees it), a player not online,
     * or a computer its builder or an operator did not place.
     */
    @LuaFunction(mainThread = true)
    public final boolean share(StationAnchorBlockEntity anchor, dan200.computercraft.api.peripheral.IComputerAccess computer, String name)
            throws dan200.computercraft.api.lua.LuaException {
        return StationSharing.set(anchor, computer, name, true);
    }

    /**
     * Takes the player called {@code name} off the station's list (online or not). Errors when no one of that name is online or on it,
     * or for a computer its builder or an operator did not place.
     */
    @LuaFunction(mainThread = true)
    public final boolean unshare(StationAnchorBlockEntity anchor, dan200.computercraft.api.peripheral.IComputerAccess computer, String name)
            throws dan200.computercraft.api.lua.LuaException {
        return StationSharing.set(anchor, computer, name, false);
    }
}
