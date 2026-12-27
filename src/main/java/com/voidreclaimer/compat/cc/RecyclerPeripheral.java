package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.RecyclerFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Recycler on a CC: Tweaked computer: {@link RecyclerFunctions} as a generic peripheral. */
public final class RecyclerPeripheral extends RecyclerFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("recycler").toString();
    }
}
