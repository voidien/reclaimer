package com.voidreclaimer.compat.functions;

import com.voidreclaimer.hull.Marking;
import com.voidreclaimer.hull.StenciledPlateBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.List;

/**
 * Lua functions of a hull plate with markings painted into its sides: the {@code MarkingPeripheral}'s, a side at a time.
 * A side is named by the way it faces, on a ship by the ship's own ways. It only reads: painting is a turtle's work, and it pays ({@code MarkingApi}; the
 * owner's answer n1225m-marks-stencil-turtle, 2026-12-25), and wiping is the Stencil's.
 */
public class StenciledPlateFunctions {
    /** Every name there is: what a turtle's {@code marking.stencil} takes ({@code MarkingApi}). */
    @LuaFunction(mainThread = true)
    public final List<String> getMarkings(StenciledPlateBlockEntity plate) {
        return plate.getLevel() == null ? List.of() : Marking.names(plate.getLevel().registryAccess());
    }
}
