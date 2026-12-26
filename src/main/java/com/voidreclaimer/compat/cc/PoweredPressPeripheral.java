package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.machine.press.PoweredPressBlockEntity;
import com.voidreclaimer.machine.press.PressRules;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.LinkedHashMap;
import java.util.Map;

/** The Powered Press: what it does and what it has left to work with, and a switch. Its items are read and moved by CC's own inventory methods. */
public final class PoweredPressPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("powered_press").toString();
    }

    /**
     * What it does: {@code "pressing"}, {@code "empty"}, or why it waits, {@code "full"}, {@code "no_power"}, {@code "no_dust"}, {@code "redstone"},
     * {@code "switched_off"} (by {@link #setEnabled}) or {@code "disabled"} (in the settings).
     */
    @LuaFunction(mainThread = true)
    public final String getStatus(PoweredPressBlockEntity press) {
        return press.status();
    }

    /** How far through its stroke it is, 0 to 1. */
    @LuaFunction(mainThread = true)
    public final double getProgress(PoweredPressBlockEntity press) {
        return press.progress();
    }

    /** Forge Energy it holds. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(PoweredPressBlockEntity press) {
        return press.storedEnergy();
    }

    /** The most it holds. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(PoweredPressBlockEntity press) {
        return PoweredPressBlockEntity.energyCapacity();
    }

    /** The dust in its tank: dust kind id to amount, kinds it holds none of left out. */
    @LuaFunction(mainThread = true)
    public final Map<String, Double> getDust(PoweredPressBlockEntity press) {
        Map<String, Double> out = new LinkedHashMap<>();
        press.dust().amounts().forEach((kind, amount) -> out.put(kind.toString(), (double) amount));
        return out;
    }

    /** The most dust its tank holds. */
    @LuaFunction(mainThread = true)
    public final double getDustCapacity(PoweredPressBlockEntity press) {
        return PressRules.DUST_CAPACITY;
    }

    /** Whether it may work. */
    @LuaFunction(mainThread = true)
    public final boolean isEnabled(PoweredPressBlockEntity press) {
        return press.enabled();
    }

    /** Switches it on or off. It stays so until switched again, and a stroke waits where it is. */
    @LuaFunction(mainThread = true)
    public final void setEnabled(PoweredPressBlockEntity press, boolean enabled) {
        press.setEnabled(enabled);
    }
}
