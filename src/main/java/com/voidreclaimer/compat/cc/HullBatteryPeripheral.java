package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.HullBatteryFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Hull Battery on a CC: Tweaked computer: {@link HullBatteryFunctions} as a generic peripheral. */
public final class HullBatteryPeripheral extends HullBatteryFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("hull_battery").toString();
    }
}
