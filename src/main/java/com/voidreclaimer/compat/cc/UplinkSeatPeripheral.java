package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.UplinkSeatFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Uplink Seat on a CC: Tweaked computer: {@link UplinkSeatFunctions} as a generic peripheral. */
public final class UplinkSeatPeripheral extends UplinkSeatFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("uplink_seat").toString();
    }
}
