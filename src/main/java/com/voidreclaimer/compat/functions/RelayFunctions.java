package com.voidreclaimer.compat.functions;

import com.voidreclaimer.link.RelayBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;

/**
 * Lua functions of the Relay. It is a modem (CC track, item 4; the owner's answer (b) of 2026-11-15):
 * its type is {@code modem}, so {@code rednet} and every script that looks for a modem work over the relay network, and it is still found
 * as {@code void_reclaimer:relay} by {@code peripheral.find} and {@code peripheral.hasType} (an additional type; {@code peripheral.getType}
 * answers {@code modem} first). The rest is read-only, but for asking to be told: a relay does nothing but run.
 */
public class RelayFunctions {
    /** True: a relay's modem is a radio, and reaches as far as the chain of relays does. */
    @LuaFunction
    public final boolean isWireless(RelayBlockEntity relay) {
        return true;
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
