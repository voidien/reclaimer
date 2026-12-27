package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.StrappedTankFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Strapped Fuel Tank on a CC: Tweaked computer: {@link StrappedTankFunctions} as a generic peripheral. */
public final class StrappedTankPeripheral extends StrappedTankFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("strapped_fuel_tank").toString();
    }
}
