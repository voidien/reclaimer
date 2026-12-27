package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.AsteroidTugFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Asteroid Tug on a CC: Tweaked computer: {@link AsteroidTugFunctions} as a generic peripheral. */
public final class AsteroidTugPeripheral extends AsteroidTugFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("asteroid_tug").toString();
    }
}
