package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.ProbeLauncherFunctions;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;

/** The Probe Launcher on a CC: Tweaked computer: {@link ProbeLauncherFunctions}, and the functions that need CC itself. */
public final class ProbeLauncherPeripheral extends ProbeLauncherFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("probe_launcher").toString();
    }

    /**
     * Asks for this block's events on the calling computer: {@code vr_probe_fired} ({@link CCEventBridge}). False if it was listening already.
     * Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(ProbeLauncherBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(ProbeLauncherBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }

    /** True, or false and why it can't fire now. */
    @LuaFunction(mainThread = true)
    public final MethodResult canFire(ProbeLauncherBlockEntity launcher) {
        String blocked = launcher.blocked();
        return blocked == null ? MethodResult.of(true) : MethodResult.of(false, blocked);
    }

    /** Fires at its target: true, or false and why it didn't. */
    @LuaFunction(mainThread = true)
    public final MethodResult fire(ProbeLauncherBlockEntity launcher) {
        String blocked = launcher.fire(null);
        return blocked == null ? MethodResult.of(true) : MethodResult.of(false, blocked);
    }
}
