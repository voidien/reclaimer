package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dyson.SwarmDishBlockEntity;
import com.voidreclaimer.dyson.SwarmDishes;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Swarm Dish (CC: Tweaked generic peripheral). Read-only: the swarm and the sky set what it takes. */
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

    /** The swarm's whole power now, in Forge Energy a tick, before it is shared. */
    @LuaFunction(mainThread = true)
    public final double getSwarmPower(SwarmDishBlockEntity dish) {
        return SwarmDishes.power();
    }
}
