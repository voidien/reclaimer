package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.railgun.CargoRailgunBlockEntity;
import com.voidreclaimer.railgun.RailgunEnd;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.Map;
import net.minecraft.core.BlockPos;

/** Lua functions of the Cargo Railgun and the Railgun Catcher (CC: Tweaked generic peripheral). */
public final class RailgunPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("railgun").toString();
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
