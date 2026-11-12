package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * A Relay has just come online or gone dark, on the game bus and the server side. A Relay runs while it has Forge Energy and passes
 * nothing on while it is dark; this comes each time that changes, after the block and the dimension's list of relays say so.
 *
 * <p>Told only, nothing to change. A Relay that is placed dark, broken, or unloaded with its chunk or its ship fires nothing: only a
 * loaded Relay whose power came or went. A storm does not darken a Relay (it thins the links that pass through), so it fires nothing here:
 * see {@link SpaceWeatherEvent}.
 */
public final class RelayPowerEvent extends Event {
    private final ServerLevel level;
    private final BlockPos pos;
    private final UUID relay;
    private final boolean online;

    public RelayPowerEvent(ServerLevel level, BlockPos pos, UUID relay, boolean online) {
        this.level = level;
        this.pos = pos.immutable();
        this.relay = relay;
        this.online = online;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The Relay's block; in its ship's plot for a Relay aboard a ship. */
    public BlockPos getPos() {
        return pos;
    }

    /** The Relay's own id, which it keeps for good wherever a ship takes it. */
    public UUID getRelay() {
        return relay;
    }

    /** True if it has just come online, false if it has just gone dark. */
    public boolean isOnline() {
        return online;
    }
}
