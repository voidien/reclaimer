package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.SolarTrackerFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Solar Tracker on a CC: Tweaked computer: {@link SolarTrackerFunctions} as a generic peripheral. */
public final class SolarTrackerPeripheral extends SolarTrackerFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("solar_tracker").toString();
    }
}
