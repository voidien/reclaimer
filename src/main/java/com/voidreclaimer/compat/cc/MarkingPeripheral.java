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
import net.minecraft.world.item.DyeColor;

/** Lua functions of the Marking (CC: Tweaked generic peripheral): what it shows and its colour, so a script can keep a number on a hangar's door. */
public final class MarkingPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("marking").toString();
    }

    static String plain(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    static Marking marking(String name) throws LuaException {
        Marking marking = Marking.of(plain(name));
        if (marking == null) {
            throw new LuaException("unknown marking '" + name + "': getMarkings() lists them");
        }
        return marking;
    }

    static DyeColor dye(String name) throws LuaException {
        DyeColor color = DyeColor.byName(plain(name), null);
        if (color == null) {
            throw new LuaException("unknown color '" + name + "': one of " + Arrays.stream(DyeColor.values()).map(DyeColor::getName).collect(Collectors.joining(", ")));
        }
        return color;
    }

    /** The name of what it shows: {@code "line"}, {@code "arrow"}, {@code "7"}, {@code "a"} and so on. */
    @LuaFunction(mainThread = true)
    public final String getMarking(MarkingBlockEntity marking) {
        return marking.savedName();
    }

    /** Shows another, by its name in any case; it lies as it did. */
    @LuaFunction(mainThread = true)
    public final void setMarking(MarkingBlockEntity marking, String name) throws LuaException {
        Marking to = marking(name);
        if (to != marking.marking()) {
            marking.show(to);
        }
    }

    /** Every name {@code setMarking} takes. */
    @LuaFunction(mainThread = true)
    public final List<String> getMarkings(MarkingBlockEntity marking) {
        return List.copyOf(Marking.names());
    }

    /** Its dye, by name; a warning sign shows none and stays yellow and black. */
    @LuaFunction(mainThread = true)
    public final String getColor(MarkingBlockEntity marking) {
        return marking.color().getName();
    }

    /** Dyes it, as a dye does but free, and all of the landing circle it is in: one of the sixteen dye names. */
    @LuaFunction(mainThread = true)
    public final void setColor(MarkingBlockEntity marking, String name) throws LuaException {
        marking.dye(dye(name));
    }
}
