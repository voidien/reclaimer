package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.identity.RegistryPlateBlockEntity;
import com.voidreclaimer.ship.identity.ShipRegistry;
import com.voidreclaimer.ship.identity.VesselRegister;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;

/** Lua functions of the Registry Plate (CC: Tweaked generic peripheral): its vessel's number, name, log and transponder, as the Helm's. */
public final class RegistryPlatePeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("registry_plate").toString();
    }

    /** The vessel's registry number, such as "VR-0412", or nil on a station and on no vessel. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getRegistryNumber(RegistryPlateBlockEntity plate) {
        VesselRegister.Entry entry = plate.vesselEntry();
        return entry == null ? null : entry.registry();
    }

    /** The name the plate shows, a vessel's or a station's, or nil for none. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getVesselName(RegistryPlateBlockEntity plate) {
        return plate.shownName().isEmpty() ? null : plate.shownName();
    }

    /** Names the vessel, docked or not; "" takes its name away. An error when it is on no vessel, or the name is too long. */
    @LuaFunction(mainThread = true)
    public final void setVesselName(RegistryPlateBlockEntity plate, String name) throws LuaException {
        if (name.strip().length() > VesselRegister.NAME_LENGTH) {
            throw new LuaException("a name is at most " + VesselRegister.NAME_LENGTH + " characters");
        }
        if (!plate.renameVessel(name)) {
            throw new LuaException("not on a vessel");
        }
    }

    /** The vessel's log, or nil when it has none: how far it has moved in blocks, its jumps and crashes, and the world's day it was built on. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getLogbook(RegistryPlateBlockEntity plate) {
        VesselRegister.Entry entry = plate.vesselEntry();
        return entry == null ? null : Map.of("distance", entry.distance(), "jumps", entry.jumps(), "crashes", entry.crashes(), "builtDay", entry.builtDay());
    }

    /** Whether the vessel's transponder is on, so that others' contacts show its name, or nil when it is on no vessel. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Boolean isTransponderOn(RegistryPlateBlockEntity plate) {
        VesselRegister.Entry entry = plate.vesselEntry();
        return entry == null ? null : !entry.quiet();
    }

    /** Turns the vessel's transponder on or off. An error when it is on no vessel. */
    @LuaFunction(mainThread = true)
    public final void setTransponder(RegistryPlateBlockEntity plate, boolean on) throws LuaException {
        VesselRegister.Entry entry = plate.vesselEntry();
        if (entry == null || !(plate.getLevel() instanceof ServerLevel level)) {
            throw new LuaException("not on a vessel");
        }
        ShipRegistry.of(level.getServer()).setQuiet(entry, !on);
    }
}
