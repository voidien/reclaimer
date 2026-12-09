package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.Event;

/**
 * A Cargo Relay in orbit will fail soon: its life left has just fallen to {@code railgun.relayWarnTicks} or below (once a relay, as it
 * wears). Fired on the server, after every player has been told; computers listening at either end hear {@code vr_relay_failing}.
 */
public class CargoRelayFailingEvent extends Event {
    private final MinecraftServer server;
    private final UUID relay;
    private final GlobalPos railgun;
    private final GlobalPos catcher;
    private final long ticksLeft;

    public CargoRelayFailingEvent(MinecraftServer server, UUID relay, GlobalPos railgun, GlobalPos catcher, long ticksLeft) {
        this.server = server;
        this.relay = relay;
        this.railgun = railgun;
        this.catcher = catcher;
        this.ticksLeft = ticksLeft;
    }

    public MinecraftServer server() {
        return server;
    }

    /** The relay's id, as a computer lists it. */
    public UUID relay() {
        return relay;
    }

    /** The Cargo Railgun that fires through it (a block aboard a vessel in the vessel's own coordinates). */
    public GlobalPos railgun() {
        return railgun;
    }

    /** The Railgun Catcher, in the other world, it passes the crate down to. */
    public GlobalPos catcher() {
        return catcher;
    }

    /** Game ticks it has left before it fails. */
    public long ticksLeft() {
        return ticksLeft;
    }
}
