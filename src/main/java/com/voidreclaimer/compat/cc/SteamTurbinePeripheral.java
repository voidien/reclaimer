package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.SteamTurbineFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Steam Turbine on a CC: Tweaked computer: {@link SteamTurbineFunctions} as a generic peripheral. */
public final class SteamTurbinePeripheral extends SteamTurbineFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("steam_turbine").toString();
    }
}
