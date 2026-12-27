package com.voidreclaimer.compat.functions;

import com.voidreclaimer.ship.identity.RegistryPlateBlockEntity;
import com.voidreclaimer.ship.identity.VesselRegister;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.Map;
import javax.annotation.Nullable;

/** Lua functions of the Registry Plate: its vessel's number, name, log and transponder, as the Helm's. */
public class RegistryPlateFunctions {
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
}
