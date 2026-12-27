package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.AlarmPanelFunctions;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Alarm Panel on a CC: Tweaked computer: {@link AlarmPanelFunctions} as a generic peripheral. */
public final class AlarmPanelPeripheral extends AlarmPanelFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("alarm_panel").toString();
    }
}
