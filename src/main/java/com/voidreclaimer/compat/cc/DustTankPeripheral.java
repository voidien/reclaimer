package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustTankBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.LinkedHashMap;
import java.util.Map;

/** Lua functions of the Dust Tank (CC: Tweaked generic peripheral): read-only, as dust goes in and out by hand or to a Fabricator. */
public final class DustTankPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("dust_tank").toString();
    }

    /** What it holds: dust kind id to amount, kinds it holds none of left out (a kind no mod knows now is kept, under its saved id). */
    @LuaFunction(mainThread = true)
    public final Map<String, Double> getDust(DustTankBlockEntity tank) {
        Map<String, Double> out = new LinkedHashMap<>();
        tank.held().amounts().forEach((kind, amount) -> out.put(kind.toString(), (double) amount));
        return out;
    }

    /** All it holds, every kind together. */
    @LuaFunction(mainThread = true)
    public final double getTotal(DustTankBlockEntity tank) {
        return tank.held().total();
    }

    /** The most it holds of each kind ({@code dust.tankCapacity}). */
    @LuaFunction(mainThread = true)
    public final double getCapacity(DustTankBlockEntity tank) {
        return DustTankBlockEntity.capacity();
    }
}
