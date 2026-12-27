package com.voidreclaimer.compat.functions;

import com.voidreclaimer.hull.Marking;
import com.voidreclaimer.hull.MarkingBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.List;

/**
 * Lua functions of the Marking: what it shows and its colour. It only reads: a turtle puts one
 * on or changes one, and pays for it ({@code MarkingApi}; the owner's answer n1225h-marks-script, 2026-12-25).
 */
public class MarkingFunctions {
    /** The name of what it shows: {@code "line"}, {@code "arrow"}, {@code "7"}, {@code "a"} and so on; one a datapack added by its whole id. */
    @LuaFunction(mainThread = true)
    public final String getMarking(MarkingBlockEntity marking) {
        return marking.savedName();
    }

    /** Every name there is: what a turtle's {@code marking.place} takes ({@code MarkingApi}). */
    @LuaFunction(mainThread = true)
    public final List<String> getMarkings(MarkingBlockEntity marking) {
        return marking.getLevel() == null ? List.of() : Marking.names(marking.getLevel().registryAccess());
    }

    /** Its dye, by name; a warning sign shows none and stays yellow and black. */
    @LuaFunction(mainThread = true)
    public final String getColor(MarkingBlockEntity marking) {
        return marking.color().getName();
    }
}
