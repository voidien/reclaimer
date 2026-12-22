package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A player climbs out of their main body into another of their own that stands parked, which becomes the main body; the one left stands
 * parked where they were, an ordinary shell. Not a link ({@link ShellLinkEvent}): nobody waits at home. On the game bus and the server side.
 * {@link Pre} comes before anything changes: cancel it and nothing does. {@link Swapped} comes after, once it is saved.
 */
public abstract class BodySwapEvent extends Event {
    private final ServerPlayer player;
    private final UUID entered;

    private BodySwapEvent(ServerPlayer player, UUID entered) {
        this.player = player;
        this.entered = entered;
    }

    /** Who changes bodies. */
    public ServerPlayer getPlayer() {
        return player;
    }

    /** The entity id of the shell climbed into. After {@link Swapped} no shell has it: the body is the player's. */
    public UUID getEntered() {
        return entered;
    }

    /** {@link #getPlayer} is about to climb into {@link #getEntered}, still in the main body. Cancel it and nothing changes. */
    public static final class Pre extends BodySwapEvent implements ICancellableEvent {
        public Pre(ServerPlayer player, UUID entered) {
            super(player, entered);
        }
    }

    /** {@link #getPlayer} is in the body that was {@link #getEntered}, and the one they left is the shell {@link #getLeft}. */
    public static final class Swapped extends BodySwapEvent {
        private final UUID left;

        public Swapped(ServerPlayer player, UUID entered, UUID left) {
            super(player, entered);
            this.left = left;
        }

        /** The entity id of the shell the old body is now, a new one. */
        public UUID getLeft() {
            return left;
        }
    }
}
