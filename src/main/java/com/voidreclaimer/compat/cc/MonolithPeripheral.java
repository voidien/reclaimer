package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.MonolithFunctions;
import com.voidreclaimer.monolith.MonolithBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;

/** The Data Monolith on a CC: Tweaked computer: {@link MonolithFunctions}, and the functions that need CC itself. */
public final class MonolithPeripheral extends MonolithFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("data_monolith").toString();
    }

    /**
     * Asks for this block's events on the calling computer: {@code vr_monolith_raised}, {@code vr_house_built}, {@code vr_villager_arrived} and {@code vr_tribute} ({@link CCEventBridge}). False if it was
     * listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(MonolithBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(MonolithBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }
}
