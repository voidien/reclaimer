package com.voidreclaimer.compat.functions;

import com.voidreclaimer.hull.ShipLightBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;

/** Lua functions of the Hull Lamp, Light Strip and Nav Light: read it, switch it on or off, and colour it. */
public class ShipLightFunctions {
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

    /** The dye its face is tinted with, by name: {@code "white"} until it is dyed, then {@code "red"}, {@code "light_blue"} and so on. */
    @LuaFunction(mainThread = true)
    public final String getColor(ShipLightBlockEntity light) {
        return light.color().getName();
    }

    /** Whether it flashes while it shines; false for a Hull Lamp or a Light Strip, which never do. */
    @LuaFunction(mainThread = true)
    public final boolean isFlashing(ShipLightBlockEntity light) {
        return light.isFlashing();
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
