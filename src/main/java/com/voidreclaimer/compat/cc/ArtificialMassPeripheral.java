package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.ArtificialMassFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Artificial Mass block on a CC: Tweaked computer: {@link ArtificialMassFunctions} as a generic peripheral. */
public final class ArtificialMassPeripheral extends ArtificialMassFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("artificial_mass").toString();
    }
}
