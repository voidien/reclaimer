package com.voidreclaimer.compat.cc;

import com.voidreclaimer.hull.DoorGroups;
import com.voidreclaimer.hull.HullDoors;
import com.voidreclaimer.hull.MovingDoor;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Lua functions of a door of many blocks, the Sliding Hatch and the Iris Hatch (capability peripherals): every call moves the whole
 * door, open, shut, partway or at a speed (the owner's ask of 2026-11-04), never against a redstone signal, which holds it fully open.
 */
public abstract class MovingDoorPeripheral extends SpawnTravelPeripherals.AtBlock {
    private final MovingDoor door;

    MovingDoorPeripheral(Level level, BlockPos pos, String type, MovingDoor door) {
        super(level, pos, type);
        this.door = door;
    }

    /** Whether the door is open at all, partway or more. */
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
        return door.target(level, pos);
    }

    /** Sends the door partway, from 0 shut to 1 open; false if it is there already or redstone holds it. */
    @LuaFunction(mainThread = true)
    public final boolean setOpenness(double openness) {
        return !HullDoors.isPowered(level, pos) && door.setOpenness(level, pos, DoorGroups.openness(openness), null);
    }

    /** Whether it is still on its way. */
    @LuaFunction(mainThread = true)
    public final boolean isMoving() {
        return door.isMoving(level, pos);
    }

    /** The door's speed, as a share of the usual. */
    @LuaFunction(mainThread = true)
    public final double getSpeed() {
        return door.speed(level, pos);
    }

    /** Sets the door's speed, from 0.25 to 4 times the usual; it is kept with the door. Returns the speed it was set to. */
    @LuaFunction(mainThread = true)
    public final double setSpeed(double speed) {
        door.setSpeed(level, pos, speed);
        return door.speed(level, pos);
    }

    /** The door's size: how many blocks, and how far it slides ({@code travel}) or how wide and tall it is. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getSize() {
        return door.size(level, pos);
    }
}
