package com.voidreclaimer.compat.functions;

import com.voidreclaimer.monolith.MonolithBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;

/** Lua functions of the Data Monolith. Read-only: its tributes come out through any inventory peripheral. */
public class MonolithFunctions {
    /** Whether it has power. */
    @LuaFunction(mainThread = true)
    public final boolean isOnline(MonolithBlockEntity monolith) {
        return monolith.isLit();
    }

    /** The sector it calls villagers to, numbered from 0. */
    @LuaFunction(mainThread = true)
    public final int getSector(MonolithBlockEntity monolith) {
        return monolith.sector();
    }

    /** Whether its whole shape has been filled. */
    @LuaFunction(mainThread = true)
    public final boolean isRaised(MonolithBlockEntity monolith) {
        return monolith.raised();
    }

    /** How far the villagers here trust you, from 0 to 100. */
    @LuaFunction(mainThread = true)
    public final int getTrust(MonolithBlockEntity monolith) {
        return monolith.trust();
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(MonolithBlockEntity monolith) {
        return monolith.storedEnergy();
    }

    /** The size of the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(MonolithBlockEntity monolith) {
        return monolith.energyCapacity();
    }

    /** How many logs have been decoded, for the whole world. */
    @LuaFunction(mainThread = true)
    public final int getLogsDecoded(MonolithBlockEntity monolith) {
        return monolith.getLevel() == null || monolith.getLevel().getServer() == null ? 0 : com.voidreclaimer.relic.Archives.of(monolith.getLevel().getServer()).total();
    }

    /** Whether it is decoding a log now. */
    @LuaFunction(mainThread = true)
    public final boolean isDecoding(MonolithBlockEntity monolith) {
        return monolith.decodedAt() != 0L;
    }

    /** Forge Energy it uses each tick while it runs. */
    @LuaFunction(mainThread = true)
    public final int getEnergyUse(MonolithBlockEntity monolith) {
        return monolith.energyPerTick();
    }
}
