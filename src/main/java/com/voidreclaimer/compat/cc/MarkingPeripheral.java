package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.Marking;
import com.voidreclaimer.hull.MarkingBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.DyeColor;

/**
 * Lua functions of the Marking (CC: Tweaked generic peripheral): what it shows and its colour. It only reads: a turtle puts one
 * on or changes one, and pays for it ({@link MarkingApi}; the owner's answer n1225h-marks-script, 2026-12-25).
 */
public final class MarkingPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("marking").toString();
    }

    private static String plain(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    /** The marking of that name in any case; one there is none of is an error. */
    static Marking named(HolderLookup.Provider registries, String name) throws LuaException {
        Marking marking = Marking.of(registries, plain(name));
        if (marking == null) {
            throw new LuaException("unknown marking '" + name + "': getMarkings() lists them, and marking.list() on a turtle");
        }
        return marking;
    }

    /** The dye of that name in any case; one there is none of is an error. */
    static DyeColor dye(String name) throws LuaException {
        DyeColor color = DyeColor.byName(plain(name), null);
        if (color == null) {
            throw new LuaException("unknown color '" + name + "': one of " + Arrays.stream(DyeColor.values()).map(DyeColor::getName).collect(Collectors.joining(", ")));
        }
        return color;
    }

    /** The name of what it shows: {@code "line"}, {@code "arrow"}, {@code "7"}, {@code "a"} and so on; one a datapack added by its whole id. */
    @LuaFunction(mainThread = true)
    public final String getMarking(MarkingBlockEntity marking) {
        return marking.savedName();
    }

    /** Every name there is: what a turtle's {@code marking.place} takes ({@link MarkingApi}). */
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
