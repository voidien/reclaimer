package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/** A body is about to come apart or go back together, on the game bus and the server side. Cancel it and nothing changes. */
public abstract class BodySeparationEvent extends Event implements ICancellableEvent {
    private final ServerPlayer player;

    private BodySeparationEvent(ServerPlayer player) {
        this.player = player;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    /** {@link #getPlayer}'s body is coming apart. */
    public static final class Apart extends BodySeparationEvent {
        public Apart(ServerPlayer player) {
            super(player);
        }
    }

    /** {@link #getPlayer}'s body is taking back the half with the entity id {@link #getHalf}. */
    public static final class Together extends BodySeparationEvent {
        private final UUID half;

        public Together(ServerPlayer player, UUID half) {
            super(player);
            this.half = half;
        }

        public UUID getHalf() {
            return half;
        }
    }
}
