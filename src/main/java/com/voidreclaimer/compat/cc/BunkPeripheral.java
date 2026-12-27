package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.BunkFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Bunk on a CC: Tweaked computer: {@link BunkFunctions} as a generic peripheral. */
public final class BunkPeripheral extends BunkFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("bunk").toString();
    }
}
