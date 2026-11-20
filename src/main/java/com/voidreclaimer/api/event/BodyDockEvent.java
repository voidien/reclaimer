package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A body docks into a bigger frame of its own as its core, or leaves it (the modular body; the Modular Body page, rows
 * {@code n1119k-body-*}), on the game bus and the server side. {@link Dock} and {@link Undock} come before anything changes: cancel one and
 * nothing does. {@link Docked} and {@link Undocked} come after, once it is saved; a death with a body docked is an
 * {@link Undocked} alone, its frame left a wreck. {@link #getFrame} is the frame's entity id, which it keeps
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

    /**
     * {@link #getPlayer}'s body has left its frame {@link #getFrame}, which is a parked shell again, or a wreck when the two died and the docked
     * body got out (the escape pod, {@link #isWrecked}). An escape comes with no {@link Undock} before it: a death is not called off there.
     */
    public static final class Undocked extends BodyDockEvent {
        private final boolean wrecked;

        public Undocked(ServerPlayer player, UUID frame, boolean wrecked) {
            super(player, frame);
            this.wrecked = wrecked;
        }

        /** Whether the frame was left a wreck by a death the docked body lived through, rather than parked by an undock. */
        public boolean isWrecked() {
            return wrecked;
        }
    }
}
