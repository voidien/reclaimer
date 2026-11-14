package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.Locale;

/** Lua functions of the Asteroid Tug (CC: Tweaked generic peripheral): what sneak-use and redstone do. */
public final class AsteroidTugPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("asteroid_tug").toString();
    }

    /** Whether the tug holds a rock (held fast or not: see {@link #isHeldFast}). */
    @LuaFunction(mainThread = true)
    public final boolean isHolding(AsteroidTugBlockEntity tug) {
        return tug.isHolding();
    }

    /** Whether the held rock is held fast now: false while the rock is not loaded. */
    @LuaFunction(mainThread = true)
    public final boolean isHeldFast(AsteroidTugBlockEntity tug) {
        return tug.jointHolds();
    }

    /** How many blocks the held rock had when grabbed, or 0. */
    @LuaFunction(mainThread = true)
    public final int getHeldBlocks(AsteroidTugBlockEntity tug) {
        return tug.heldBlocks();
    }

    /** What the tug last did or found: idle, not_on_ship, no_rock, too_big, holding, released, empty, lost or failed. */
    @LuaFunction(mainThread = true)
    public final String getStatus(AsteroidTugBlockEntity tug) {
        return tug.status().name().toLowerCase(Locale.ROOT);
    }

    /** Grabs the rock touching the tug's face; returns the status. */
    @LuaFunction(mainThread = true)
    public final String grab(AsteroidTugBlockEntity tug) {
        return tug.grab().name().toLowerCase(Locale.ROOT);
    }

    /** Lets the held rock go; returns the status. */
    @LuaFunction(mainThread = true)
    public final String release(AsteroidTugBlockEntity tug) {
        return tug.release().name().toLowerCase(Locale.ROOT);
    }
}
