package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.SolarPanelFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Solar Panel on a CC: Tweaked computer: {@link SolarPanelFunctions} as a generic peripheral. */
public final class SolarPanelPeripheral extends SolarPanelFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("solar_panel").toString();
    }
}
