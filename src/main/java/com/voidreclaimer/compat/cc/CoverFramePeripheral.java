package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.CoverFrameFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Cover Frame on a CC: Tweaked computer: {@link CoverFrameFunctions} as a generic peripheral. */
public final class CoverFramePeripheral extends CoverFrameFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("cover_frame").toString();
    }
}
