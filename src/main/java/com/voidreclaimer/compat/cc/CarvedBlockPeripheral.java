package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.CarvedBlockFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Carved Block on a CC: Tweaked computer: {@link CarvedBlockFunctions} as a generic peripheral. */
public final class CarvedBlockPeripheral extends CarvedBlockFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("carved_block").toString();
    }
}
