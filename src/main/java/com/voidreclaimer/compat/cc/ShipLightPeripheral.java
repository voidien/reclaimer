package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.ShipLightFunctions;
import com.voidreclaimer.hull.ShipLightBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.Arrays;
import java.util.stream.Collectors;
import net.minecraft.world.item.DyeColor;

/** The Hull Lamp on a CC: Tweaked computer: {@link ShipLightFunctions}, and the functions that need CC itself. */
public final class ShipLightPeripheral extends ShipLightFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("ship_light").toString();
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

    /** Makes a Nav Light flash or shine steadily; an error on a light that can't flash. */
    @LuaFunction(mainThread = true)
    public final void setFlashing(ShipLightBlockEntity light, boolean flashing) throws LuaException {
        if (!light.canFlash()) {
            throw new LuaException("only a Nav Light flashes");
        }
        light.setFlashing(flashing);
    }
}
