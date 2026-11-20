package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.jump.JumpDriveBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/**
 * Lua functions of the Jump Drive (CC: Tweaked generic peripheral; jump drive PR 3): its own charge, and what the drives aboard its vessel
 * hold together for a jump, to watch a long charge fill. Jumping, cancelling and the places come with the jump itself (PR 4).
 */
public final class JumpDrivePeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("jump_drive").toString();
    }

    /** Forge Energy this drive holds. */
    @LuaFunction(mainThread = true)
    public final long getEnergy(JumpDriveBlockEntity drive) {
        return drive.stored();
    }

    /** The most this drive holds. */
    @LuaFunction(mainThread = true)
    public final long getEnergyCapacity(JumpDriveBlockEntity drive) {
        return drive.capacity();
    }

    /** The most Forge Energy this drive takes in a tick. */
    @LuaFunction(mainThread = true)
    public final long getChargeRate(JumpDriveBlockEntity drive) {
        return drive.chargeRate();
    }

    /** Forge Energy the drives aboard this vessel hold together: what a jump can spend. Off a vessel, this drive's own. */
    @LuaFunction(mainThread = true)
    public final long getVesselEnergy(JumpDriveBlockEntity drive) {
        return drive.pool().stored();
    }

    /** The most the drives aboard this vessel hold together. */
    @LuaFunction(mainThread = true)
    public final long getVesselCapacity(JumpDriveBlockEntity drive) {
        return drive.pool().capacity();
    }

    /** How many drives are aboard this vessel and pool their charge, this one included. */
    @LuaFunction(mainThread = true)
    public final int getDrives(JumpDriveBlockEntity drive) {
        return drive.pool().drives();
    }
}
