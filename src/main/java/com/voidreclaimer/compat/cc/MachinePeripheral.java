package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.MachineFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The factory machines on a CC: Tweaked computer: {@link MachineFunctions} as a generic peripheral. */
public final class MachinePeripheral extends MachineFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("machines").toString();
    }
}
