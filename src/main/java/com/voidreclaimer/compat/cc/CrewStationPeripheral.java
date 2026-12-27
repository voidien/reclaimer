package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.CrewStationFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Crew Station on a CC: Tweaked computer: {@link CrewStationFunctions} as a generic peripheral. */
public final class CrewStationPeripheral extends CrewStationFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("crew_station").toString();
    }
}
