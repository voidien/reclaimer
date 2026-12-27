package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.MagClampFunctions;
import com.voidreclaimer.ship.MagClampBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;

/** The Mag Clamp on a CC: Tweaked computer: {@link MagClampFunctions}, and the functions that need CC itself. */
public final class MagClampPeripheral extends MagClampFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("mag_clamp").toString();
    }

    /**
     * Asks for this clamp's events on the calling computer: {@code vr_mag_locked} with the held vessel's id, and {@code vr_mag_let_go} with
     * the reason and the vessel's id ({@link CCEventBridge}). False if it was listening already. Not kept over a restart of the computer or
     * the server.
     */
    @LuaFunction
    public final boolean listen(MagClampBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(MagClampBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }
}
