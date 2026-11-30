package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.RelayBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import net.minecraft.server.level.ServerLevel;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.PeripheralType;

/**
 * Lua functions of the Relay (CC: Tweaked generic peripheral). It is a modem (CC track, item 4; the owner's answer (b) of 2026-11-15):
 * its type is {@code modem}, so {@code rednet} and every script that looks for a modem work over the relay network, and it is still found
 * as {@code void_reclaimer:relay} by {@code peripheral.find} and {@code peripheral.hasType} (an additional type; {@code peripheral.getType}
 * answers {@code modem} first). The rest is read-only, but for asking to be told: a relay does nothing but run.
 */
public final class RelayPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("relay").toString();
    }

    @Override
    public PeripheralType getType() {
        return PeripheralType.ofType("modem", id());
    }

    /**
     * Opens {@code channel} (0 to 65535, 128 at a time) for the calling computer, to hear what other computers on the relay network send
     * on it. As on CC's own modem; the channels are the computer's, not the relay's, and a computer that starts again opens them again.
     */
    @LuaFunction
    public final void open(RelayBlockEntity relay, IComputerAccess computer, int channel) throws LuaException {
        try {
            RelayModems.open(relay.id(), computer, channel);
        } catch (IllegalArgumentException e) {
            throw new LuaException("Expected number in range 0-65535");
        } catch (IllegalStateException e) {
            throw new LuaException(e.getMessage());
        }
    }

    /** Whether the calling computer has {@code channel} open on this relay. */
    @LuaFunction
    public final boolean isOpen(RelayBlockEntity relay, IComputerAccess computer, int channel) throws LuaException {
        checkChannel(channel);
        return RelayModems.isOpen(relay.id(), computer, channel);
    }

    /** Closes {@code channel} for the calling computer. */
    @LuaFunction
    public final void close(RelayBlockEntity relay, IComputerAccess computer, int channel) throws LuaException {
        checkChannel(channel);
        RelayModems.close(relay.id(), computer, channel);
    }

    /** Closes every channel the calling computer has open on this relay. */
    @LuaFunction
    public final void closeAll(RelayBlockEntity relay, IComputerAccess computer) {
        RelayModems.closeAll(relay.id(), computer);
    }

    /**
     * Sends {@code payload} on {@code channel}, to be heard as {@code modem_message} (the name it knows this relay by, the channel,
     * {@code replyChannel}, the payload, and the distance in blocks between the two relays) by every other computer with that channel
     * open on a relay that has power and that a chain of relays with power reaches from this one. A relay without power sends nothing;
     * a storm thins the chain and a weak one is lost unless every relay on it has an Ion Shield Upgrade. Each message costs this relay a
     * few Forge Energy from its own buffer, heard or not ({@code relayModemMessageFe}); a relay that cannot pay and still run its next
     * tick sends nothing. Like CC's own modem, it answers nothing, whether anyone heard or not.
     * <p>
     * It does not wait for the server thread, as CC's own modem does not (cc-rednet-relay-stuck): a main-thread call yields its
     * program with the filter {@code task_complete}, and CC's {@code parallel} (the shell beside {@code rednet.run}) drops every other
     * event for it meanwhile, so a {@code rednet_message} that came in during the send was lost. The channels are checked here, on the
     * computer's thread; the send itself runs on the server thread, at once when called there and before the next tick otherwise.
     */
    @LuaFunction
    public final void transmit(RelayBlockEntity relay, IComputerAccess computer, int channel, int replyChannel, Object payload) throws LuaException {
        checkChannel(channel);
        checkChannel(replyChannel);
        if (relay.getLevel() instanceof ServerLevel level) {
            level.getServer().execute(() -> RelayModems.transmit(relay, computer, channel, replyChannel, payload));
        }
    }

    /** True: a relay's modem is a radio, and reaches as far as the chain of relays does. */
    @LuaFunction
    public final boolean isWireless(RelayBlockEntity relay) {
        return true;
    }

    private static void checkChannel(int channel) throws LuaException {
        if (!ChannelSet.valid(channel)) {
            throw new LuaException("Expected number in range 0-65535");
        }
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
