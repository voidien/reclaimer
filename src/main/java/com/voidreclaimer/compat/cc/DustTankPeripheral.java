package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.DustTankFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Dust Tank on a CC: Tweaked computer: {@link DustTankFunctions} as a generic peripheral. */
public final class DustTankPeripheral extends DustTankFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("dust_tank").toString();
    }
}
