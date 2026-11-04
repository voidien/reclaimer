package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.ShipLightBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Hull Lamp and Light Strip (CC: Tweaked generic peripheral): read it, and switch it on or off. */
public final class ShipLightPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("ship_light").toString();
    }

    /** Whether it shines now. */
    @LuaFunction(mainThread = true)
    public final boolean isLit(ShipLightBlockEntity light) {
        return light.isLit();
    }

    /** Whether it is switched on; it still needs power, and no redstone signal, to shine. */
    @LuaFunction(mainThread = true)
    public final boolean isOn(ShipLightBlockEntity light) {
        return light.isOn();
    }

    /** Switches it on or off. Off goes dark at once; on shines within half a second if it has power. */
    @LuaFunction(mainThread = true)
    public final void setOn(ShipLightBlockEntity light, boolean on) {
        light.setOn(on);
    }

    /** Whether a redstone signal holds it off, which a script can't override. */
    @LuaFunction(mainThread = true)
    public final boolean isHeldByRedstone(ShipLightBlockEntity light) {
        return light.heldByRedstone();
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(ShipLightBlockEntity light) {
        return light.storedEnergy();
    }

    /** The size of the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(ShipLightBlockEntity light) {
        return light.energyCapacity();
    }

    /** Forge Energy it uses each tick while it shines. */
    @LuaFunction(mainThread = true)
    public final int getEnergyUse(ShipLightBlockEntity light) {
        return light.energyPerTick();
    }
}
