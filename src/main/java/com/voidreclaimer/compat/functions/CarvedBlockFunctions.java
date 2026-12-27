package com.voidreclaimer.compat.functions;

import com.voidreclaimer.hull.CarvedBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.LinkedHashMap;
import java.util.Map;

/** Lua function of a Carved Block: what it is made of. */
public class CarvedBlockFunctions {
    /** How many pieces it has of each block, by the block's id; 128 make a whole block. One of a mod that is gone is there by its old id. */
    @LuaFunction(mainThread = true)
    public final Map<String, Integer> getPieces(CarvedBlockEntity carved) {
        Map<String, Integer> pieces = new LinkedHashMap<>();
        if (carved.carving() != null) {
            carved.carving().counts().forEach((material, count) -> pieces.merge(material.id().toString(), count, Integer::sum));
        }
        return pieces;
    }
}
