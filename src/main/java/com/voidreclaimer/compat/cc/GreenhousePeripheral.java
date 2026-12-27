package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.GreenhouseFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Greenhouse on a CC: Tweaked computer: {@link GreenhouseFunctions} as a generic peripheral. */
public final class GreenhousePeripheral extends GreenhouseFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("greenhouse").toString();
    }
}
