package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.ModuleSet;
import com.voidreclaimer.hull.SuitRackBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;

/** The Suit Rack's lower half: the set of modules on it. Read-only: a hand changes the set, or a turtle for one who stands there ({@link SuitApi}). */
public final class SuitRackPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("suit_rack").toString();
    }

    /** The modules on the rack, in order: {@code name}, {@code displayName} and the {@code socket} each was worn on; an empty table for none. */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getSet(SuitRackBlockEntity rack) {
        List<Map<String, Object>> set = new ArrayList<>();
        for (ModuleSet.Piece piece : rack.set()) {
            set.add(Map.of("name", BuiltInRegistries.ITEM.getKey(piece.item().getItem()).toString(), "displayName", piece.item().getHoverName().getString(),
                    "socket", piece.mount().socket()));
        }
        return set;
    }
}
