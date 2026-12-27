package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.IntakeFunctions;
import com.voidreclaimer.hull.IntakeBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Intake on a CC: Tweaked computer: {@link IntakeFunctions}, and the functions that need CC itself. */
public final class IntakePeripheral extends IntakeFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("intake").toString();
    }

    /** The dust kind it scoops now, as an id; nil when it scoops none. */
    @LuaFunction(mainThread = true)
    public final MethodResult getKind(IntakeBlockEntity intake) {
        return MethodResult.of(intake.kind() == null ? null : intake.kind().toString());
    }
}
