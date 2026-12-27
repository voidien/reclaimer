package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.RegistryPlateFunctions;
import com.voidreclaimer.ship.identity.RegistryPlateBlockEntity;
import com.voidreclaimer.ship.identity.ShipRegistry;
import com.voidreclaimer.ship.identity.VesselRegister;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import net.minecraft.server.level.ServerLevel;

/** The Registry Plate on a CC: Tweaked computer: {@link RegistryPlateFunctions}, and the functions that need CC itself. */
public final class RegistryPlatePeripheral extends RegistryPlateFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("registry_plate").toString();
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
