package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.IntakeBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Intake: what it scoops and how fast. Read-only: it scoops by flying. */
public final class IntakePeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("intake").toString();
    }

    /** What it does, as of its last look, once a second: {@code "scooping"}, {@code "still"}, {@code "no_cloud"}, {@code "no_tank"}, {@code "full"} or {@code "covered"}. */
    @LuaFunction(mainThread = true)
    public final String getStatus(IntakeBlockEntity intake) {
        return intake.status();
    }

    /** Dust a second it puts into its tank. */
    @LuaFunction(mainThread = true)
    public final double getRate(IntakeBlockEntity intake) {
        return intake.rate();
    }

    /** The dust kind it scoops now, as an id; nil when it scoops none. */
    @LuaFunction(mainThread = true)
    public final MethodResult getKind(IntakeBlockEntity intake) {
        return MethodResult.of(intake.kind() == null ? null : intake.kind().toString());
    }

    /** Whether a tank that takes dust, or any fluid, is beside it. */
    @LuaFunction(mainThread = true)
    public final boolean hasTank(IntakeBlockEntity intake) {
        return intake.hasTank();
    }
}
