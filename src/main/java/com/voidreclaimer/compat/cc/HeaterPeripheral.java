package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.HeaterFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Heater on a CC: Tweaked computer: {@link HeaterFunctions} as a generic peripheral. */
public final class HeaterPeripheral extends HeaterFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("heater").toString();
    }
}
