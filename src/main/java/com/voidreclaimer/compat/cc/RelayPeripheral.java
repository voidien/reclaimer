package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.RelayBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;

/** Lua functions of the Relay (CC: Tweaked generic peripheral). Read-only, but for asking to be told: a relay does nothing but run. */
public final class RelayPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("relay").toString();
    }

    /**
     * Asks for this relay's events on the calling computer: {@code vr_relay_online}, and {@code vr_relay_offline} with the reason
     * ({@link CCEventBridge}). False if it was listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(RelayBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(RelayBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }

    /** The relay's id, which it keeps for good. */
    @LuaFunction(mainThread = true)
    public final String getRelayId(RelayBlockEntity relay) {
        return relay.id().toString();
    }

    /** Whether it has power; a dark relay passes nothing on. */
    @LuaFunction(mainThread = true)
    public final boolean isOnline(RelayBlockEntity relay) {
        return relay.isLit();
    }

    /** How far it reaches now, in blocks, while it has power. */
    @LuaFunction(mainThread = true)
    public final double getRange(RelayBlockEntity relay) {
        return relay.range();
    }

    /** Whether it has an Ion Shield Upgrade. */
    @LuaFunction(mainThread = true)
    public final boolean isShielded(RelayBlockEntity relay) {
        return relay.shielded();
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(RelayBlockEntity relay) {
        return relay.storedEnergy();
    }

    /** The size of the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(RelayBlockEntity relay) {
        return relay.energyCapacity();
    }

    /** Forge Energy it uses each tick while it runs. */
    @LuaFunction(mainThread = true)
    public final int getEnergyUse(RelayBlockEntity relay) {
        return relay.energyPerTick();
    }

    /** How many relays this dimension knows. */
    @LuaFunction(mainThread = true)
    public final int getRelayCount(RelayBlockEntity relay) {
        return relay.relaysInLevel();
    }
}
