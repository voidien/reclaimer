package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.AirlockPanelFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Airlock Panel on a CC: Tweaked computer: {@link AirlockPanelFunctions} as a generic peripheral. */
public final class AirlockPanelPeripheral extends AirlockPanelFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("airlock_panel").toString();
    }
}
