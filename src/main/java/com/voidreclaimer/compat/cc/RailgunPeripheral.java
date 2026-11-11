package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.railgun.CargoRailgunBlockEntity;
import com.voidreclaimer.railgun.RailgunEnd;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.Map;
import net.minecraft.core.BlockPos;

/** Lua functions of the Cargo Railgun and the Railgun Catcher (CC: Tweaked generic peripheral). */
public final class RailgunPeripheral implements GenericPeripheral {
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

    /** How many of its slots hold something. */
    @LuaFunction(mainThread = true)
    public final int getLoad(RailgunEnd end) {
        return end.load();
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(RailgunEnd end) {
        return end.storedEnergy();
    }

    /** How much the buffer holds. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(RailgunEnd end) {
        return end.energyCapacity();
    }

    /** How far a railgun reaches now, in blocks. */
    @LuaFunction(mainThread = true)
    public final double getRange(CargoRailgunBlockEntity gun) {
        return gun.range();
    }

    /** Where a railgun's Catcher is, as {@code x}, {@code y} and {@code z}, or nothing. */
    @LuaFunction(mainThread = true)
    public final Map<String, Integer> getTarget(CargoRailgunBlockEntity gun) {
        if (gun.target() == null) {
            return null;
        }
        BlockPos at = gun.target().catcher().pos();
        return Map.of("x", at.getX(), "y", at.getY(), "z", at.getZ());
    }
}
