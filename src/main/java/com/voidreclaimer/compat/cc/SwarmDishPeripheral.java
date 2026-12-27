package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.SwarmDishFunctions;
import com.voidreclaimer.dyson.Dyson;
import com.voidreclaimer.dyson.SwarmDishBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Swarm Dish on a CC: Tweaked computer: {@link SwarmDishFunctions}, and the functions that need CC itself. */
public final class SwarmDishPeripheral extends SwarmDishFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("swarm_dish").toString();
    }

    /** Sets the swarm's mapping share, 0 to 1, for every dish; returns the share set. Anything outside 0 to 1 is an error. */
    @LuaFunction(mainThread = true)
    public final double setMappingShare(SwarmDishBlockEntity dish, double share) throws LuaException {
        if (!(share >= 0.0 && share <= 1.0)) {
            throw new LuaException("the mapping share is 0 to 1, not " + share);
        }
        if (!(dish.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) {
            throw new LuaException("the dish is not in a world");
        }
        return Dyson.setMappingShare(level.getServer(), share).mappingShare();
    }
}
