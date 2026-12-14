package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationCoreBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.LinkedHashMap;
import java.util.Map;

/** Lua functions of the Station Core (CC: Tweaked generic peripheral): what a player can do at the core by hand. */
public final class StationPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("station_core").toString();
    }

    /** The station's name. */
    @LuaFunction(mainThread = true)
    public final String getName(StationCoreBlockEntity core) {
        return core.stationName();
    }

    /** Renames the station (an empty name restores the default), cut at 32 characters; an addon may refuse it ({@code BlockRenameEvent}). */
    @LuaFunction(mainThread = true)
    public final void setName(StationCoreBlockEntity core, String name) {
        com.voidreclaimer.control.BlockNames.rename(core, name.length() > 32 ? name.substring(0, 32) : name, null);
    }

    /** Whether the core is built into an assembled station (a Sable ship) rather than sitting in the world. */
    @LuaFunction(mainThread = true)
    public final boolean isAssembled(StationCoreBlockEntity core) {
        return core.ship() != null;
    }

    /** Assembles the blocks connected to the core into a station, as sneak-use does. Returns what happened. */
    @LuaFunction(mainThread = true)
    public final String assemble(StationCoreBlockEntity core) {
        return StationAssembly.assemble(core).name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Disassembles the station back into the world, as sneak-use does. Returns what happened. */
    @LuaFunction(mainThread = true)
    public final String disassemble(StationCoreBlockEntity core) {
        return StationAssembly.disassemble(core).name().toLowerCase(java.util.Locale.ROOT);
    }

    /** How many Helper Drones are close enough to charge from this core. */
    @LuaFunction(mainThread = true)
    public final int getDronesCharging(StationCoreBlockEntity core) {
        if (core.getLevel() == null) {
            return 0;
        }
        double range = com.voidreclaimer.Config.HELPER_CORE_RANGE.get();
        net.minecraft.world.phys.Vec3 spot = core.worldSpot();
        return core.getLevel().getEntitiesOfClass(com.voidreclaimer.helper.HelperDrone.class, new net.minecraft.world.phys.AABB(spot, spot).inflate(range),
                drone -> drone.position().distanceToSqr(spot) <= range * range).size();
    }

    /** Where the core is in the world right now (a station moves). */
    @LuaFunction(mainThread = true)
    public final Map<String, Double> getPosition(StationCoreBlockEntity core) {
        Map<String, Double> out = new LinkedHashMap<>();
        var at = core.worldSpot();
        out.put("x", at.x);
        out.put("y", at.y);
        out.put("z", at.z);
        return out;
    }

    /**
     * What sneak-use would do now, without doing it: the numbers the action bar shows, since a computer sees no outline (UI 6.1).
     * {@code action} is {@code assemble} or {@code set_down}; {@code blocks} what it would gather (or the station's blocks);
     * {@code limit} the most the core assembles; {@code problem} {@code none} or what {@link #assemble}/{@link #disassemble} would
     * return instead; {@code count} the blocks that are the problem, or for {@code not_level} the degrees off level.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> preview(StationCoreBlockEntity core) {
        return preview(StationAssembly.check(core));
    }

    /** {@link #preview} of {@code check}, for any station heart. */
    static Map<String, Object> preview(StationAssembly.Check check) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("action", check.setDown() ? "set_down" : "assemble");
        out.put("blocks", check.blocks());
        out.put("limit", check.limit());
        out.put("problem", check.ok() ? "none" : check.outcome().name().toLowerCase(java.util.Locale.ROOT));
        out.put("count", check.outcome() == StationAssembly.Result.NOT_LEVEL ? (int) Math.round(check.tilt()) : check.problems().size());
        return out;
    }

    /** How many of the station chest's slots hold something. */
    @LuaFunction(mainThread = true)
    public final int getFilledSlots(StationCoreBlockEntity core) {
        return core.filledSlots();
    }

    /** How many slots of the station's chest are open now: it grows with the station. */
    @LuaFunction(mainThread = true)
    public final int getChestSize(StationCoreBlockEntity core) {
        return core.chestSlots();
    }

    /** The name of the player who built the station (placed its heart), or nil when it has no builder (a machine placed it). */
    @LuaFunction(mainThread = true)
    public final String getBuilder(StationCoreBlockEntity core) {
        return StationSharing.builder(core);
    }

    /** The names of the players the station's builder shared its HUD marker with, in the order they were added. */
    @LuaFunction(mainThread = true)
    public final java.util.List<String> sharedWith(StationCoreBlockEntity core) {
        return StationSharing.names(core);
    }

    /**
     * Shows the station's HUD marker to the player called {@code name} too, as its builder can at its screen. Returns false when they
     * already see it (on the list, or its builder). Errors for a station with no builder (every player sees it), a player not online,
     * or a computer its builder or an operator did not place.
     */
    @LuaFunction(mainThread = true)
    public final boolean share(StationCoreBlockEntity core, dan200.computercraft.api.peripheral.IComputerAccess computer, String name)
            throws dan200.computercraft.api.lua.LuaException {
        return StationSharing.set(core, computer, name, true);
    }

    /**
     * Takes the player called {@code name} off the station's list (online or not). Errors when no one of that name is online or on it,
     * or for a computer its builder or an operator did not place.
     */
    @LuaFunction(mainThread = true)
    public final boolean unshare(StationCoreBlockEntity core, dan200.computercraft.api.peripheral.IComputerAccess computer, String name)
            throws dan200.computercraft.api.lua.LuaException {
        return StationSharing.set(core, computer, name, false);
    }
}
