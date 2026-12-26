package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.recycler.RecyclerBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The Recycler: what it does or why it waits, the dust it holds, and a switch. Its item is read and moved by CC's own inventory methods, and
 * its dust sent to another tank by CC's own {@code pushFluid}, on the same peripheral.
 */
public final class RecyclerPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("recycler").toString();
    }

    /**
     * What it does: {@code "recycling"}, {@code "taking_issued"} (an issued part, for no dust) or {@code "empty"}. Why it waits: {@code "full"} (no
     * room for all of the item's dust), {@code "no_power"}, {@code "redstone"}, {@code "switched_off"} (by {@link #setEnabled}) or
     * {@code "disabled"} (in the settings). Why it leaves the item: {@code "holds_something"}, {@code "no_worth"}, {@code "kept_out"} (by a
     * datapack's tag), {@code "refused"} (by an addon) or {@code "too_much"} (more dust than its tank holds).
     */
    @LuaFunction(mainThread = true)
    public final String getStatus(RecyclerBlockEntity recycler) {
        return recycler.status();
    }

    /** How far it is with the item it works on, 0 to 1. */
    @LuaFunction(mainThread = true)
    public final double getProgress(RecyclerBlockEntity recycler) {
        return recycler.progress();
    }

    /** Forge Energy it holds. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(RecyclerBlockEntity recycler) {
        return recycler.storedEnergy();
    }

    /** The most it holds. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(RecyclerBlockEntity recycler) {
        return RecyclerBlockEntity.energyCapacity();
    }

    /** The dust in its tank: dust kind id to amount, kinds it holds none of left out. */
    @LuaFunction(mainThread = true)
    public final Map<String, Double> getDust(RecyclerBlockEntity recycler) {
        Map<String, Double> out = new LinkedHashMap<>();
        recycler.dust().amounts().forEach((kind, amount) -> out.put(kind.toString(), (double) amount));
        return out;
    }

    /** The most of each kind its tank holds. */
    @LuaFunction(mainThread = true)
    public final double getDustCapacity(RecyclerBlockEntity recycler) {
        return RecyclerBlockEntity.capacity();
    }

    /** Whether it may work. */
    @LuaFunction(mainThread = true)
    public final boolean isEnabled(RecyclerBlockEntity recycler) {
        return recycler.enabled();
    }

    /** Switches it on or off. It stays so until switched again, and the item it works on waits. */
    @LuaFunction(mainThread = true)
    public final void setEnabled(RecyclerBlockEntity recycler, boolean enabled) {
        recycler.setEnabled(enabled);
    }
}
