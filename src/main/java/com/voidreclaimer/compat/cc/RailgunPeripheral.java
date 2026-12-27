package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.RailgunFunctions;
import com.voidreclaimer.railgun.CargoRailgunBlockEntity;
import com.voidreclaimer.railgun.RailgunEnd;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;

/** The Cargo Railgun and the Railgun Catcher on a CC: Tweaked computer: {@link RailgunFunctions}, and the functions that need CC itself. */
public final class RailgunPeripheral extends RailgunFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("railgun").toString();
    }

    /**
     * Asks for this block's events on the calling computer ({@link CCEventBridge}): a railgun's {@code vr_railgun_fired}, a Catcher's
     * {@code vr_railgun_arrived}. False if it was listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(RailgunEnd end, IComputerAccess computer) {
        return ListeningComputers.listen(end, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(RailgunEnd end, IComputerAccess computer) {
        return ListeningComputers.stop(end, computer);
    }

    /** True, or false and why it can't fire now. */
    @LuaFunction(mainThread = true)
    public final MethodResult canFire(CargoRailgunBlockEntity gun) {
        String blocked = gun.blocked();
        return blocked == null ? MethodResult.of(true) : MethodResult.of(false, blocked);
    }

    /** Fires all it holds at its Catcher: true, or false and why it didn't. */
    @LuaFunction(mainThread = true)
    public final MethodResult fire(CargoRailgunBlockEntity gun) {
        String blocked = gun.fire();
        return blocked == null ? MethodResult.of(true) : MethodResult.of(false, blocked);
    }
}
