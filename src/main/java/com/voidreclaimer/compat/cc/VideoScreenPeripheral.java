package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.VideoScreenFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Video Screen on a CC: Tweaked computer: {@link VideoScreenFunctions} as a generic peripheral. */
public final class VideoScreenPeripheral extends VideoScreenFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("video_screen").toString();
    }
}
