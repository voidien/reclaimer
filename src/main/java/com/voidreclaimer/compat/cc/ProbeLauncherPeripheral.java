package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.probe.ProbeMath;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.Map;
import net.minecraft.core.BlockPos;

/** Lua functions of the Probe Launcher (CC: Tweaked generic peripheral). */
public final class ProbeLauncherPeripheral implements GenericPeripheral {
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

    /** How far it fires now, in blocks. */
    @LuaFunction(mainThread = true)
    public final double getRange(ProbeLauncherBlockEntity launcher) {
        return launcher.range();
    }

    /** How many coils are fitted. */
    @LuaFunction(mainThread = true)
    public final int getCoils(ProbeLauncherBlockEntity launcher) {
        return launcher.coilCount();
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(ProbeLauncherBlockEntity launcher) {
        return launcher.storedEnergy();
    }

    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(ProbeLauncherBlockEntity launcher) {
        return launcher.energyCapacity();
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

    /** Whether it ignores its target and fires as far as it can the way it faces. */
    @LuaFunction(mainThread = true)
    public final boolean isBlind(ProbeLauncherBlockEntity launcher) {
        return launcher.blind();
    }

    @LuaFunction(mainThread = true)
    public final void setBlind(ProbeLauncherBlockEntity launcher, boolean blind) {
        launcher.setBlind(blind);
    }

    /** Which way it faces: {@code compass} from 0 for north clockwise, and {@code elevation}, both in degrees. */
    @LuaFunction(mainThread = true)
    public final Map<String, Integer> getHeading(ProbeLauncherBlockEntity launcher) {
        var heading = launcher.heading();
        return Map.of("compass", ProbeMath.compass(heading.x, heading.z), "elevation", ProbeMath.elevation(heading.y));
    }

    /** Where it is aimed, or nothing. */
    @LuaFunction(mainThread = true)
    public final Map<String, Integer> getTarget(ProbeLauncherBlockEntity launcher) {
        BlockPos target = launcher.target();
        return target == null ? null : Map.of("x", target.getX(), "y", target.getY(), "z", target.getZ());
    }

    /** Aims it at a place. */
    @LuaFunction(mainThread = true)
    public final void setTarget(ProbeLauncherBlockEntity launcher, int x, int y, int z) {
        launcher.setTarget(new BlockPos(x, y, z));
    }
}
