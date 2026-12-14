package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Lua functions of the Station Anchor (CC: Tweaked generic peripheral): what a player can do at the anchor by hand. */
public final class StationAnchorPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("station_anchor").toString();
    }

    /** The station's name. */
    @LuaFunction(mainThread = true)
    public final String getName(StationAnchorBlockEntity anchor) {
        return anchor.stationName();
    }

    /** Renames the station (an empty name restores the default), cut at 32 characters; an addon may refuse it ({@code BlockRenameEvent}). */
    @LuaFunction(mainThread = true)
    public final void setName(StationAnchorBlockEntity anchor, String name) {
        com.voidreclaimer.control.BlockNames.rename(anchor, name.length() > 32 ? name.substring(0, 32) : name, null);
    }

    /** Whether the anchor is built into an assembled station (a Sable ship) rather than sitting in the world. */
    @LuaFunction(mainThread = true)
    public final boolean isAssembled(StationAnchorBlockEntity anchor) {
        return anchor.ship() != null;
    }

    /** Assembles the blocks connected to the anchor into a station, as sneak-use does. Returns what happened. */
    @LuaFunction(mainThread = true)
    public final String assemble(StationAnchorBlockEntity anchor) {
        return StationAssembly.assemble(anchor).name().toLowerCase(Locale.ROOT);
    }

    /** Sets the station down as blocks, as sneak-use does. Returns what happened. */
    @LuaFunction(mainThread = true)
    public final String disassemble(StationAnchorBlockEntity anchor) {
        return StationAssembly.disassemble(anchor).name().toLowerCase(Locale.ROOT);
    }

    /** What sneak-use would do now, without doing it, as at a Station Core ({@link StationPeripheral#preview}). */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> preview(StationAnchorBlockEntity anchor) {
        return StationPeripheral.preview(StationAssembly.check(anchor));
    }

    /** Forge Energy in the anchor's reserve. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(StationAnchorBlockEntity anchor) {
        return anchor.storedEnergy();
    }

    /** The most Forge Energy the reserve holds. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(StationAnchorBlockEntity anchor) {
        return anchor.energyCapacity();
    }

    /** Forge Energy the anchor uses each tick it holds its station as it is now: its part of one upkeep shared by the Anchors holding the station, rounded up. A stop costs more, by the energy of the motion. */
    @LuaFunction(mainThread = true)
    public final int getEnergyUse(StationAnchorBlockEntity anchor) {
        return anchor.energyPerTick();
    }

    /**
     * Forge Energy holding its station has cost each tick beyond {@link #getEnergyUse} over the last second: the stops its Anchors paid for
     * (a hit, a black hole's pull, a steady push), not rounded; 0 while nothing pushes it or it holds no station (black holes Phase 5).
     */
    @LuaFunction(mainThread = true)
    public final double getHoldCost(StationAnchorBlockEntity anchor) {
        return anchor.holdCostPerTick();
    }

    /**
     * Whole seconds its reserve lasts at its upkeep and what holding has cost of late, as its low-reserve warning counts them; -1 while
     * nothing drains it (black holes Phase 5).
     */
    @LuaFunction(mainThread = true)
    public final int getTimeLeft(StationAnchorBlockEntity anchor) {
        return anchor.secondsLeft();
    }

    /** The switch: true holds the station still while there is charge, false lets it drift. */
    @LuaFunction(mainThread = true)
    public final boolean getHold(StationAnchorBlockEntity anchor) {
        return anchor.holdSwitch();
    }

    /** Sets the switch. */
    @LuaFunction(mainThread = true)
    public final void setHold(StationAnchorBlockEntity anchor, boolean hold) {
        anchor.setHoldSwitch(hold);
    }

    /** Whether the anchor holds its station still right now: assembled, switched to hold and with charge. */
    @LuaFunction(mainThread = true)
    public final boolean isHolding(StationAnchorBlockEntity anchor) {
        return anchor.holds();
    }

    /** The most blocks the anchor assembles into one station. */
    @LuaFunction(mainThread = true)
    public final int getMaxBlocks(StationAnchorBlockEntity anchor) {
        return anchor.maxBlocks();
    }

    /** How many slots of its chest are open now: it grows with the station. */
    @LuaFunction(mainThread = true)
    public final int getChestSize(StationAnchorBlockEntity anchor) {
        return anchor.chestSlots();
    }

    /** Where the anchor is in the world right now (a station moves). */
    @LuaFunction(mainThread = true)
    public final Map<String, Double> getPosition(StationAnchorBlockEntity anchor) {
        Map<String, Double> out = new LinkedHashMap<>();
        var at = anchor.worldSpot();
        out.put("x", at.x);
        out.put("y", at.y);
        out.put("z", at.z);
        return out;
    }

    /** The name of the player who built the station (placed its heart), or nil when it has no builder (a machine placed it). */
    @LuaFunction(mainThread = true)
    public final String getBuilder(StationAnchorBlockEntity anchor) {
        return StationSharing.builder(anchor);
    }

    /** The names of the players the station's builder shared its HUD marker with, in the order they were added. */
    @LuaFunction(mainThread = true)
    public final java.util.List<String> sharedWith(StationAnchorBlockEntity anchor) {
        return StationSharing.names(anchor);
    }

    /**
     * Shows the station's HUD marker to the player called {@code name} too, as its builder can at its screen. Returns false when they
     * already see it (on the list, or its builder). Errors for a station with no builder (every player sees it), a player not online,
     * or a computer its builder or an operator did not place.
     */
    @LuaFunction(mainThread = true)
    public final boolean share(StationAnchorBlockEntity anchor, dan200.computercraft.api.peripheral.IComputerAccess computer, String name)
            throws dan200.computercraft.api.lua.LuaException {
        return StationSharing.set(anchor, computer, name, true);
    }

    /**
     * Takes the player called {@code name} off the station's list (online or not). Errors when no one of that name is online or on it,
     * or for a computer its builder or an operator did not place.
     */
    @LuaFunction(mainThread = true)
    public final boolean unshare(StationAnchorBlockEntity anchor, dan200.computercraft.api.peripheral.IComputerAccess computer, String name)
            throws dan200.computercraft.api.lua.LuaException {
        return StationSharing.set(anchor, computer, name, false);
    }
}
