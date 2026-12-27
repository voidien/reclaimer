package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.PylonFunctions;
import com.voidreclaimer.shield.PylonBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;

/** The Climate Shield pylon on a CC: Tweaked computer: {@link PylonFunctions}, and the functions that need CC itself. */
public final class PylonPeripheral extends PylonFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("shield_pylon").toString();
    }

    /**
     * Asks for this block's events on the calling computer: {@code vr_pylon_charged} ({@link CCEventBridge}). False if it was
     * listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(PylonBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(PylonBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }
}
