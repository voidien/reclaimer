package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.station.DockingClampBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;

/** Lua functions of the Docking Clamp (CC: Tweaked generic peripheral): what sneak-use and redstone do. */
public final class DockingClampPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("docking_clamp").toString();
    }

    /**
     * Asks for this clamp's events. The calling computer gets {@code vr_docked} and {@code vr_undocked}, each with the ship's name
     * ({@link CCEventBridge}). False if it was listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(DockingClampBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen}. For the calling computer; false if it was not listening. */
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

    /** Docks the ship or keeps the rock at its face. A rock only with {@link #getKeepRocks}; returns the status. */
    @LuaFunction(mainThread = true)
    public final String dock(DockingClampBlockEntity clamp) {
        return clamp.dock().name().toLowerCase(Locale.ROOT);
    }

    /** Whether it keeps loose rocks. One at its face stays a ship, held by a joint at any angle, rather than docked as blocks. */
    @LuaFunction(mainThread = true)
    public final boolean getKeepRocks(DockingClampBlockEntity clamp) {
        return clamp.keepsRocks();
    }

    /** Sets {@link #getKeepRocks}, for the next rock: one kept now stays kept until let go. */
    @LuaFunction(mainThread = true)
    public final void setKeepRocks(DockingClampBlockEntity clamp, boolean keep) {
        clamp.setKeepRocks(keep);
    }

    /** The kept rock's blocks. How many it has; 0 when the clamp keeps none. */
    @LuaFunction(mainThread = true)
    public final int getKeptBlocks(DockingClampBlockEntity clamp) {
        return clamp.keptBlocks();
    }

    /** What a pipe fills aboard. As {@link DockFillLua#reading}, or nil with no ship docked. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getFilling(DockingClampBlockEntity clamp) {
        return DockFillLua.reading(clamp);
    }

    /** Whether a pipe may fill the ship. The docked ship's tanks, that is, and whether a cable may charge its batteries; on at first. */
    @LuaFunction(mainThread = true)
    public final boolean isFillOn(DockingClampBlockEntity clamp) {
        return clamp.fills();
    }

    /** Sets {@link #isFillOn}. For this ship and the next, until it is set again; saved. */
    @LuaFunction(mainThread = true)
    public final void setFillOn(DockingClampBlockEntity clamp, boolean on) {
        clamp.setFills(on);
    }

    /** Whether it unloads. A pipe then takes out of the ship's tanks and a cable out of its batteries, and neither puts any in; off at first. */
    @LuaFunction(mainThread = true)
    public final boolean isUnloading(DockingClampBlockEntity clamp) {
        return clamp.unloads();
    }

    /** Sets {@link #isUnloading}. For this ship and the next, until it is set again; saved. A wrench does the same. */
    @LuaFunction(mainThread = true)
    public final void setUnloading(DockingClampBlockEntity clamp, boolean on) {
        clamp.setUnloads(on);
    }

    /** Lets the ship or rock go. Returns the status. */
    @LuaFunction(mainThread = true)
    public final String release(DockingClampBlockEntity clamp) {
        return clamp.release().name().toLowerCase(Locale.ROOT);
    }
}
