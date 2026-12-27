package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.MarkingFunctions;
import com.voidreclaimer.hull.Marking;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.DyeColor;

/** The Marking on a CC: Tweaked computer: {@link MarkingFunctions} as a generic peripheral. */
public final class MarkingPeripheral extends MarkingFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("marking").toString();
    }

    static String plain(String name) {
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
}
