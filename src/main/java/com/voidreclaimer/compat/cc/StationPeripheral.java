package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.StationFunctions;
import com.voidreclaimer.station.StationCoreBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Station Core on a CC: Tweaked computer: {@link StationFunctions}, and the functions that need CC itself. */
public final class StationPeripheral extends StationFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("station_core").toString();
    }

    /** The name of the player who built the station (placed its heart), or nil when it has no builder (a machine placed it). */
    @LuaFunction(mainThread = true)
    public final String getBuilder(StationCoreBlockEntity core) {
        return StationSharing.builder(core);
    }

    /** The names of the players the station's builder shared its HUD marker with, in the order they were added. */
    @LuaFunction(mainThread = true)
    public final java.util.List<String> sharedWith(StationCoreBlockEntity core) {
        return StationSharing.names(core);
    }

    /**
     * Shows the station's HUD marker to the player called {@code name} too, as its builder can at its screen. Returns false when they
     * already see it (on the list, or its builder). Errors for a station with no builder (every player sees it), a player not online,
     * or a computer its builder or an operator did not place.
     */
    @LuaFunction(mainThread = true)
    public final boolean share(StationCoreBlockEntity core, dan200.computercraft.api.peripheral.IComputerAccess computer, String name)
            throws dan200.computercraft.api.lua.LuaException {
        return StationSharing.set(core, computer, name, true);
    }

    /**
     * Takes the player called {@code name} off the station's list (online or not). Errors when no one of that name is online or on it,
     * or for a computer its builder or an operator did not place.
     */
    @LuaFunction(mainThread = true)
    public final boolean unshare(StationCoreBlockEntity core, dan200.computercraft.api.peripheral.IComputerAccess computer, String name)
            throws dan200.computercraft.api.lua.LuaException {
        return StationSharing.set(core, computer, name, false);
    }
}
