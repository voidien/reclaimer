package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.SuitRackFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Suit Rack on a CC: Tweaked computer: {@link SuitRackFunctions} as a generic peripheral. */
public final class SuitRackPeripheral extends SuitRackFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("suit_rack").toString();
    }
}
