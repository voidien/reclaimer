package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.ShipLightBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.Arrays;
import java.util.stream.Collectors;
import net.minecraft.world.item.DyeColor;

/** Lua functions of the Hull Lamp, Light Strip and Nav Light (CC: Tweaked generic peripheral): read it, switch it on or off, and colour it. */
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

    /** The dye its face is tinted with, by name: {@code "white"} until it is dyed, then {@code "red"}, {@code "light_blue"} and so on. */
    @LuaFunction(mainThread = true)
    public final String getColor(ShipLightBlockEntity light) {
        return light.color().getName();
    }

    /** Dyes it, as a dye does but free: one of the sixteen dye names, in any case and with or without spaces round it. */
    @LuaFunction(mainThread = true)
    public final void setColor(ShipLightBlockEntity light, String name) throws LuaException {
        DyeColor color = DyeColor.byName(name.strip().toLowerCase(java.util.Locale.ROOT), null);
        if (color == null) {
            throw new LuaException("unknown color '" + name + "': one of " + Arrays.stream(DyeColor.values()).map(DyeColor::getName).collect(Collectors.joining(", ")));
        }
        light.setColor(color);
    }

    /** Whether it flashes while it shines; false for a Hull Lamp or a Light Strip, which never do. */
    @LuaFunction(mainThread = true)
    public final boolean isFlashing(ShipLightBlockEntity light) {
        return light.isFlashing();
    }

    /** Makes a Nav Light flash or shine steadily; an error on a light that can't flash. */
    @LuaFunction(mainThread = true)
    public final void setFlashing(ShipLightBlockEntity light, boolean flashing) throws LuaException {
        if (!light.canFlash()) {
            throw new LuaException("only a Nav Light flashes");
        }
        light.setFlashing(flashing);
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
