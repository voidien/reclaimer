package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dyson.Dyson;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.dyson.SwarmDishBlockEntity;
import com.voidreclaimer.dyson.SwarmDishes;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Swarm Dish (CC: Tweaked generic peripheral): what it takes, and the swarm's mapping split, set at any dish. */
public final class SwarmDishPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("swarm_dish").toString();
    }

    /** Forge Energy it took in its last tick: its share of the swarm's power while it sees the sun. */
    @LuaFunction(mainThread = true)
    public final int getGeneration(SwarmDishBlockEntity dish) {
        return dish.generation();
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(SwarmDishBlockEntity dish) {
        return dish.storedEnergy();
    }

    /** The size of the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(SwarmDishBlockEntity dish) {
        return dish.energyCapacity();
    }

    /** Whether it sees the sun, as it last looked (once a second). */
    @LuaFunction(mainThread = true)
    public final boolean seesSun(SwarmDishBlockEntity dish) {
        return dish.seesSun();
    }

    /** How many loaded dishes that see the sun share the swarm's power now. */
    @LuaFunction(mainThread = true)
    public final int getDishesSharing(SwarmDishBlockEntity dish) {
        return SwarmDishes.sharing();
    }

    /** The share of the live satellites that map signals instead of beaming light, 0 to 1: one split for the whole swarm. */
    @LuaFunction(mainThread = true)
    public final double getMappingShare(SwarmDishBlockEntity dish) {
        return DysonSphereData.of(dish.getLevel()).mappingShare();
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

    /** The live satellites that beam light and those that map, as {@code { light = n, mapping = n }}. */
    @LuaFunction(mainThread = true)
    public final java.util.Map<String, Object> getSatellites(SwarmDishBlockEntity dish) {
        DysonSphereData sphere = DysonSphereData.of(dish.getLevel());
        return java.util.Map.of("light", sphere.lightSatellites(), "mapping", sphere.mappingSatellites());
    }

    /** The swarm's whole power now, in Forge Energy a tick, before it is shared. */
    @LuaFunction(mainThread = true)
    public final double getSwarmPower(SwarmDishBlockEntity dish) {
        return SwarmDishes.power();
    }
}
