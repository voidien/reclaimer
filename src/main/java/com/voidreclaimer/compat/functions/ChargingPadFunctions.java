package com.voidreclaimer.compat.functions;

import com.voidreclaimer.helper.ChargingPadBlockEntity;
import com.voidreclaimer.helper.DroneJobs;
import dan200.computercraft.api.lua.LuaFunction;

/**
 * Lua functions of the Charging Pad: what the pad holds, and the drones in its reach: a list of them, a job for each
 * (a ferry, a miner, a collector, a repairer round this pad, or a watch from this pad, as a player sets it with sneak-use on the drone's item)
 * and a way to take the job away ({@link DroneJobs}).
 */
public class ChargingPadFunctions {
    /** How many drones it charged at its last look, about a second ago. */
    @LuaFunction(mainThread = true)
    public final int getDronesCharging(ChargingPadBlockEntity pad) {
        return pad.dronesCharging();
    }

    /** How many bodies standing on it it charged at its last look, about a second ago: players' and parked ones. */
    @LuaFunction(mainThread = true)
    public final int getBodiesCharging(ChargingPadBlockEntity pad) {
        return pad.bodiesCharging();
    }

    /** How far it reaches, in blocks. */
    @LuaFunction(mainThread = true)
    public final double getRange(ChargingPadBlockEntity pad) {
        return pad.range();
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(ChargingPadBlockEntity pad) {
        return pad.storedEnergy();
    }

    /** The size of the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(ChargingPadBlockEntity pad) {
        return pad.energyCapacity();
    }

    /** Forge Energy it uses each tick for each drone it charges. */
    @LuaFunction(mainThread = true)
    public final int getEnergyUse(ChargingPadBlockEntity pad) {
        return pad.energyPerTick();
    }

    /**
     * The redstone strength the pad gives now, 0 to 15: what a watch drone at it sees (5 forming, 10 warning, 15 here or rocks on course;
     * the watch drone, PR 3, 2026-11-19), 0 without one.
     */
    @LuaFunction(mainThread = true)
    public final int getWatchSignal(ChargingPadBlockEntity pad) {
        return pad.watchSignal();
    }
}
