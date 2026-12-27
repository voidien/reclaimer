package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.AirVentFunctions;
import com.voidreclaimer.hull.air.AirVentBlockEntity;
import com.voidreclaimer.hull.air.AirVentMode;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Air Vent on a CC: Tweaked computer: {@link AirVentFunctions}, and the functions that need CC itself. */
public final class AirVentPeripheral extends AirVentFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("air_vent").toString();
    }

    /** Sets it: fill, drain, drain_oxygen or drain_carbon_dioxide. */
    @LuaFunction(mainThread = true)
    public final void setMode(AirVentBlockEntity vent, String mode) throws LuaException {
        for (AirVentMode each : AirVentMode.values()) {
            if (each.getSerializedName().equals(mode)) {
                vent.setMode(each);
                return;
            }
        }
        throw new LuaException("unknown mode '" + mode + "': fill, drain, drain_oxygen or drain_carbon_dioxide");
    }
}
