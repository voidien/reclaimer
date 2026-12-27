package com.voidreclaimer.compat.functions;

import com.voidreclaimer.hull.IntakeBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;

/** The Intake: what it scoops and how fast. Read-only: it scoops by flying. */
public class IntakeFunctions {
    /** What it does. As of its last look, once a second: {@code "scooping"}, {@code "still"}, {@code "no_cloud"}, {@code "no_tank"}, {@code "full"} or {@code "covered"}. */
    @LuaFunction(mainThread = true)
    public final String getStatus(IntakeBlockEntity intake) {
        return intake.status();
    }

    /** Dust a second it puts into its tank. */
    @LuaFunction(mainThread = true)
    public final double getRate(IntakeBlockEntity intake) {
        return intake.rate();
    }

    /** Whether a tank that takes dust, or any fluid, is beside it. */
    @LuaFunction(mainThread = true)
    public final boolean hasTank(IntakeBlockEntity intake) {
        return intake.hasTank();
    }
}
