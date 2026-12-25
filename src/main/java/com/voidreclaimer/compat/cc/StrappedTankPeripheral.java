package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.StrappedTankBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Lua functions of the Strapped Fuel Tank (CC: Tweaked generic peripheral): read-only, and every piece answers for its whole tank. CC's own fluid
 * functions ({@code tanks}, {@code pushFluid}, {@code pullFluid}) reach it too, through its fluid capability.
 */
public final class StrappedTankPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("strapped_fuel_tank").toString();
    }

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
