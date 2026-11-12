package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.monolith.MonolithBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;

/** Lua functions of the Data Monolith (CC: Tweaked generic peripheral). Read-only: its tributes come out through any inventory peripheral. */
public final class MonolithPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("data_monolith").toString();
    }

    /**
     * Asks for this block's events on the calling computer: {@code vr_monolith_raised}, {@code vr_house_built}, {@code vr_villager_arrived} and {@code vr_tribute} ({@link CCEventBridge}). False if it was
     * listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(MonolithBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(MonolithBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }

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
