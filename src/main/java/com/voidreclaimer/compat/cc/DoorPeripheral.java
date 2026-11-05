package com.voidreclaimer.compat.cc;

import com.voidreclaimer.hull.HullDoors;
import dan200.computercraft.api.lua.LuaFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Lua functions of the Hull Door and Hull Hatch (a capability peripheral; the Sliding Hatch has its own, {@link SlidingHatchPeripheral}). A script opens and closes them as a hand
 * would, but never against a redstone signal that holds one open; {@link #isPowered()} says when that is.
 */
public final class DoorPeripheral extends SpawnTravelPeripherals.AtBlock {
    public DoorPeripheral(Level level, BlockPos pos) {
        super(level, pos, "hull_door");
    }

    /** Whether it is open. */
    @LuaFunction(mainThread = true)
    public final boolean isOpen() {
        return HullDoors.isOpen(level, pos);
    }

    /** Opens it; false if it was open already or redstone holds it. */
    @LuaFunction(mainThread = true)
    public final boolean open() {
        return HullDoors.setOpen(level, pos, true);
    }

    /** Closes it; false if it was closed already or redstone holds it open. */
    @LuaFunction(mainThread = true)
    public final boolean close() {
        return HullDoors.setOpen(level, pos, false);
    }

    /** Opens it if closed, closes it if open; false if redstone holds it. */
    @LuaFunction(mainThread = true)
    public final boolean toggle() {
        return HullDoors.setOpen(level, pos, !isOpen());
    }

    /** Whether a redstone signal holds it open, which a script can't override. */
    @LuaFunction(mainThread = true)
    public final boolean isPowered() {
        return HullDoors.isPowered(level, pos);
    }
}
