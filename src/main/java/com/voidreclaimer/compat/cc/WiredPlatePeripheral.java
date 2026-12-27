package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.WiredPlateFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Wired Hull Plate on a CC: Tweaked computer: {@link WiredPlateFunctions} as a generic peripheral. */
public final class WiredPlatePeripheral extends WiredPlateFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("wired_plate").toString();
    }
}
