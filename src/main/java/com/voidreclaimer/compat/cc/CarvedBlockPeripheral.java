package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.CarvedBlockEntity;
import com.voidreclaimer.hull.Carving;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;

/** Lua function of a Carved Block (CC: Tweaked generic peripheral): what it is made of. */
public final class CarvedBlockPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("carved_block").toString();
    }

    /** How many pieces it has of each block, by the block's id; 128 make a whole block. One of a mod that is gone is there by its old id. */
    @LuaFunction(mainThread = true)
    public final Map<String, Integer> getPieces(CarvedBlockEntity carved) {
        Map<String, Integer> pieces = new LinkedHashMap<>();
        if (carved.carving() != null) {
            carved.carving().counts().forEach((material, count) -> pieces.merge(name(material), count, Integer::sum));
        }
        return pieces;
    }

    private static String name(Carving.Material material) {
        return material.state() == null ? material.saved().getString("Name") : BuiltInRegistries.BLOCK.getKey(material.state().getBlock()).toString();
    }
}
