package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.DockingClampFunctions;
import com.voidreclaimer.station.DockingClampBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.Map;
import javax.annotation.Nullable;

/** The Docking Clamp on a CC: Tweaked computer: {@link DockingClampFunctions}, and the functions that need CC itself. */
public final class DockingClampPeripheral extends DockingClampFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("docking_clamp").toString();
    }

    /**
     * Asks for this clamp's events. The calling computer gets {@code vr_docked} and {@code vr_undocked}, each with the ship's name
     * ({@link CCEventBridge}). False if it was listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(DockingClampBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen}. For the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(DockingClampBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }

    /** What a pipe fills aboard. As {@link DockFillLua#reading}, or nil with no ship docked. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getFilling(DockingClampBlockEntity clamp) {
        return DockFillLua.reading(clamp);
    }
}
