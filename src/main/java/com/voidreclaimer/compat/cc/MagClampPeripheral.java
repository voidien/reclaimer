package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.MagClampBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.Locale;

/** Lua functions of the Mag Clamp (CC: Tweaked generic peripheral): what redstone does, and what it holds. */
public final class MagClampPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("mag_clamp").toString();
    }

    /** Whether the clamp is on: turned on by a computer, or by redstone. */
    @LuaFunction(mainThread = true)
    public final boolean isOn(MagClampBlockEntity clamp) {
        return clamp.isOn();
    }

    /** Whether a computer turned the clamp on (redstone may turn it on as well). */
    @LuaFunction(mainThread = true)
    public final boolean getComputerOn(MagClampBlockEntity clamp) {
        return clamp.computerOn();
    }

    /** Turns the clamp on or off from the computer; it locks or lets go at its next look, within a quarter of a second. Saved. */
    @LuaFunction(mainThread = true)
    public final void setOn(MagClampBlockEntity clamp, boolean on) {
        clamp.setComputerOn(on);
    }

    /** Whether the clamp holds a ship (held fast or not: see {@link #isHeldFast}). */
    @LuaFunction(mainThread = true)
    public final boolean isLocked(MagClampBlockEntity clamp) {
        return clamp.isLocked();
    }

    /** Whether the held ship is held fast now: false while it is not loaded. */
    @LuaFunction(mainThread = true)
    public final boolean isHeldFast(MagClampBlockEntity clamp) {
        return clamp.jointHolds();
    }

    /** Whether the clamp is pulling another ship in, from up to four blocks in front of its face. */
    @LuaFunction(mainThread = true)
    public final boolean isPulling(MagClampBlockEntity clamp) {
        return clamp.isPulling();
    }

    /** Forge Energy stored: the pull takes it each tick it pulls; holding takes none. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(MagClampBlockEntity clamp) {
        return clamp.storedEnergy();
    }

    /** Forge Energy it can hold. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(MagClampBlockEntity clamp) {
        return clamp.energyCapacity();
    }

    /** What the clamp last did or found: idle, not_on_ship, nothing_there, pulling, no_energy, stalled, locked, released, lost or failed. */
    @LuaFunction(mainThread = true)
    public final String getStatus(MagClampBlockEntity clamp) {
        return clamp.status().name().toLowerCase(Locale.ROOT);
    }
}
