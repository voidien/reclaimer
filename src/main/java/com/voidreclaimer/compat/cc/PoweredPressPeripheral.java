package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.PoweredPressFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Powered Press on a CC: Tweaked computer: {@link PoweredPressFunctions} as a generic peripheral. */
public final class PoweredPressPeripheral extends PoweredPressFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("powered_press").toString();
    }
}
