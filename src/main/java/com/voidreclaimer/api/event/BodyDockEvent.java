package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A body docks into a bigger frame of its own as its core, or leaves it (the modular body; the Modular Body page, rows
 * {@code n1119k-body-*}), on the game bus and the server side. {@link Dock} and {@link Undock} come before anything changes: cancel one and
 * nothing does. {@link Docked} and {@link Undocked} come after, once it is saved. {@link #getFrame} is the frame's entity id, which it keeps
 * through a dock and an undock: its shell's id, list row and picker number.
 */
public abstract class BodyDockEvent extends Event {
    private final ServerPlayer player;
    private final UUID frame;

    private BodyDockEvent(ServerPlayer player, UUID frame) {
        this.player = player;
        this.frame = frame;
    }

    /** Whose main body docks or undocks. */
    public ServerPlayer getPlayer() {
        return player;
    }

    /** The frame's entity id. */
    public UUID getFrame() {
        return frame;
    }

    /** {@link #getPlayer}'s body is about to dock into its parked frame {@link #getFrame}. Cancel it and nothing changes. */
    public static final class Dock extends BodyDockEvent implements ICancellableEvent {
        public Dock(ServerPlayer player, UUID frame) {
            super(player, frame);
        }
    }

    /** {@link #getPlayer}'s body has docked into the frame {@link #getFrame}, which has left the world: the player flies the two as one. */
    public static final class Docked extends BodyDockEvent {
        public Docked(ServerPlayer player, UUID frame) {
            super(player, frame);
        }
    }

    /** {@link #getPlayer}'s docked body is about to leave its frame {@link #getFrame}. Cancel it and nothing changes. */
    public static final class Undock extends BodyDockEvent implements ICancellableEvent {
        public Undock(ServerPlayer player, UUID frame) {
            super(player, frame);
        }
    }

    /** {@link #getPlayer}'s body has left its frame {@link #getFrame}, which is a parked shell again. */
    public static final class Undocked extends BodyDockEvent {
        public Undocked(ServerPlayer player, UUID frame) {
            super(player, frame);
        }
    }
}
