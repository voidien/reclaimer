package com.voidreclaimer.compat.cc;

import com.voidreclaimer.hull.DoorGroups;
import com.voidreclaimer.hull.HullDoors;
import com.voidreclaimer.hull.SlidingHatches;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Lua functions of the Sliding Hatch (a capability peripheral): the door it is part of, opened, shut, partway or at a speed (the owner's
 * ask of 2026-11-04). Never against a redstone signal, which holds the door fully open.
 */
public final class SlidingHatchPeripheral extends SpawnTravelPeripherals.AtBlock {
    public SlidingHatchPeripheral(Level level, BlockPos pos) {
        super(level, pos, "sliding_hatch");
    }

    /** Whether its door is open at all, partway or more. */
    @LuaFunction(mainThread = true)
    public final boolean isOpen() {
        return HullDoors.isOpen(level, pos);
    }

    /** Opens the door fully; false if it was so already or redstone holds it. */
    @LuaFunction(mainThread = true)
    public final boolean open() {
        return HullDoors.setOpen(level, pos, true);
    }

    /** Shuts the door; false if it was shut already or redstone holds it open. */
    @LuaFunction(mainThread = true)
    public final boolean close() {
        return HullDoors.setOpen(level, pos, false);
    }

    /** Shuts the door if it is open at all, opens it fully if shut; false if redstone holds it. */
    @LuaFunction(mainThread = true)
    public final boolean toggle() {
        return HullDoors.setOpen(level, pos, !isOpen());
    }

    /** Whether a redstone signal at any block of the door holds it open, which a script can't override. */
    @LuaFunction(mainThread = true)
    public final boolean isPowered() {
        return HullDoors.isPowered(level, pos);
    }

    /** How far open the door is going, from 0 shut to 1 open. */
    @LuaFunction(mainThread = true)
    public final double getOpenness() {
        return SlidingHatches.target(level, pos);
    }

    /**
     * Sends the door partway, from 0 shut to 1 open; the blocks its panels clear let things through, a whole block at a time from the
     * side away from the wall. False if it is there already or redstone holds it.
     */
    @LuaFunction(mainThread = true)
    public final boolean setOpenness(double openness) {
        return !HullDoors.isPowered(level, pos) && SlidingHatches.setOpenness(level, pos, DoorGroups.openness(openness), null);
    }

    /** Whether its panels are still on their way. */
    @LuaFunction(mainThread = true)
    public final boolean isMoving() {
        return SlidingHatches.isMoving(level, pos);
    }

    /** The door's speed, as a share of the usual. */
    @LuaFunction(mainThread = true)
    public final double getSpeed() {
        return SlidingHatches.speed(level, pos);
    }

    /** Sets the door's speed, from 0.25 to 4 times the usual; it is kept with the door. Returns the speed it was set to. */
    @LuaFunction(mainThread = true)
    public final double setSpeed(double speed) {
        SlidingHatches.setSpeed(level, pos, speed);
        return SlidingHatches.speed(level, pos);
    }

    /** {blocks, travel}: how many hatches the door joins, and how many blocks its panels slide to clear it. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getSize() {
        var door = SlidingHatches.door(level, pos);
        Map<String, Object> size = new LinkedHashMap<>();
        size.put("blocks", door.size());
        size.put("travel", level.getBlockEntity(pos) instanceof com.voidreclaimer.hull.SlidingHatchBlockEntity hatch ? hatch.travel() : 0);
        return size;
    }
}
