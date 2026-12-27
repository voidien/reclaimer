package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.ShelfFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Shelf on a CC: Tweaked computer: {@link ShelfFunctions} as a generic peripheral. */
public final class ShelfPeripheral extends ShelfFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("shelf").toString();
    }
}
