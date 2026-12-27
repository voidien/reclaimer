package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.MatterExtractorFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Matter Extractor on a CC: Tweaked computer: {@link MatterExtractorFunctions} as a generic peripheral. */
public final class MatterExtractorPeripheral extends MatterExtractorFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("matter_extractor").toString();
    }
}
