package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.BlueprintPrinterFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Blueprint Printer on a CC: Tweaked computer: {@link BlueprintPrinterFunctions} as a generic peripheral. */
public final class BlueprintPrinterPeripheral extends BlueprintPrinterFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("blueprint_printer").toString();
    }
}
