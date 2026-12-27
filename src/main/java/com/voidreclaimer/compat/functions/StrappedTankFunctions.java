package com.voidreclaimer.compat.functions;

import com.voidreclaimer.hull.StrappedTankBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Lua functions of the Strapped Fuel Tank: read-only, and every piece answers for its whole tank. CC's own fluid
 * functions ({@code tanks}, {@code pushFluid}, {@code pullFluid}) reach it too, through its fluid capability.
 */
public class StrappedTankFunctions {
    /** What the tank holds: {name, amount, capacity}, as a machine's tank reads; an empty one's name is "minecraft:empty". */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getTank(StrappedTankBlockEntity tank) {
        StrappedTankBlockEntity.Row row = tank.row();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("name", BuiltInRegistries.FLUID.getKey(row.fluid().getFluid()).toString());
        out.put("amount", row.total());
        out.put("capacity", row.capacity());
        return out;
    }

    /** How full it is, 0 to 1. */
    @LuaFunction(mainThread = true)
    public final double getFilled(StrappedTankBlockEntity tank) {
        StrappedTankBlockEntity.Row row = tank.row();
        return row.capacity() == 0 ? 0 : Math.min(1, row.total() / (double) row.capacity());
    }

    /** How many blocks the tank is made of. */
    @LuaFunction(mainThread = true)
    public final int getPieces(StrappedTankBlockEntity tank) {
        return tank.row().pieces().size();
    }
}
