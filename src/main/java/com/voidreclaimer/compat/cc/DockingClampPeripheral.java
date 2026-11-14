package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.station.DockingClampBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.Locale;

/** Lua functions of the Docking Clamp (CC: Tweaked generic peripheral): what sneak-use and redstone do. */
public final class DockingClampPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("docking_clamp").toString();
    }

    /**
     * Asks for this clamp's events on the calling computer: {@code vr_docked} and {@code vr_undocked}, each with the ship's name
     * ({@link CCEventBridge}). False if it was listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(DockingClampBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(DockingClampBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }

    /** Whether a ship is docked. */
    @LuaFunction(mainThread = true)
    public final boolean isDocked(DockingClampBlockEntity clamp) {
        return clamp.isDocked();
    }

    /** The docked ship's name, or an empty string. */
    @LuaFunction(mainThread = true)
    public final String getDockedName(DockingClampBlockEntity clamp) {
        return clamp.dockedName();
    }

    /**
     * What the clamp last did or found: idle, not_on_ship, no_visitor, misaligned, blocked, docked, kept (a rock kept a ship), released,
     * empty, lost (a kept rock drifted off while not loaded) or failed.
     */
    @LuaFunction(mainThread = true)
    public final String getStatus(DockingClampBlockEntity clamp) {
        return clamp.status().name().toLowerCase(Locale.ROOT);
    }

    /** Docks the ship touching the clamp's face, or keeps a rock there a ship ({@link #getKeepRocks}); returns the status. */
    @LuaFunction(mainThread = true)
    public final String dock(DockingClampBlockEntity clamp) {
        return clamp.dock().name().toLowerCase(Locale.ROOT);
    }

    /** Whether the clamp keeps a loose rock at its face a ship, held by a joint at any angle, rather than docking it as blocks. */
    @LuaFunction(mainThread = true)
    public final boolean getKeepRocks(DockingClampBlockEntity clamp) {
        return clamp.keepsRocks();
    }

    /** Sets {@link #getKeepRocks}, for the next rock: one kept now stays kept until let go. */
    @LuaFunction(mainThread = true)
    public final void setKeepRocks(DockingClampBlockEntity clamp, boolean keep) {
        clamp.setKeepRocks(keep);
    }

    /** How many blocks the rock the clamp keeps a ship has; 0 when it keeps none. */
    @LuaFunction(mainThread = true)
    public final int getKeptBlocks(DockingClampBlockEntity clamp) {
        return clamp.keptBlocks();
    }

    /** Lets the docked ship, or the kept rock, go; returns the status. */
    @LuaFunction(mainThread = true)
    public final String release(DockingClampBlockEntity clamp) {
        return clamp.release().name().toLowerCase(Locale.ROOT);
    }
}
