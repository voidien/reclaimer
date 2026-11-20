package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A Mag Clamp is about to lock to another vessel ({@link Lock}), has locked to it ({@link Locked}), or lets one go ({@link LetGo}), on the
 * game bus and the server side. A held vessel is joined fast to the clamp's own, so the two move as one, until the clamp lets go.
 */
public abstract class MagClampEvent extends Event {
    /** The clamp's ship's id when its ship is already gone. No ship ever has this id. */
    public static final UUID NO_SHIP = new UUID(0L, 0L);

    private final ServerLevel level;
    private final BlockPos clamp;
    private final UUID clampShip;
    private final UUID held;

    protected MagClampEvent(ServerLevel level, BlockPos clamp, UUID clampShip, UUID held) {
        this.level = level;
        this.clamp = clamp.immutable();
        this.clampShip = clampShip;
        this.held = held;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The clamp's block, in its ship's plot. */
    public BlockPos getClamp() {
        return clamp;
    }

    /** The clamp's ship, by Sable's id for it, or {@link #NO_SHIP}. */
    public UUID getClampShip() {
        return clampShip;
    }

    /** The other vessel, by Sable's id for it; after a {@link LetGo.Reason#LOST} it may be gone. */
    public UUID getHeld() {
        return held;
    }

    /**
     * About to lock, after the clamp found another vessel's solid block at its face, before the joint is made. Cancel and nothing is joined,
     * and the clamp reads "refused" (and pulls nothing while that vessel touches it). Fired again on each look while the clamp is on: every
     * few ticks. A hold made again after a load, of a vessel still where it was held, is not a new lock and fires nothing.
     */
    public static final class Lock extends MagClampEvent implements ICancellableEvent {
        public Lock(ServerLevel level, BlockPos clamp, UUID clampShip, UUID held) {
            super(level, clamp, clampShip, held);
        }
    }

    /**
     * Locked: the joint is made and the clamp holds the vessel, told only. Fired once per lock, after {@link Lock} was not cancelled and the
     * joint was made; never when the joint could not be made (the clamp reads "failed" then), and never for a hold made again after a load.
     * Listen to this, not {@link Lock}, to learn that a clamp holds a vessel: {@link Lock} can be cancelled by another listener and is
     * fired again at each look.
     */
    public static final class Locked extends MagClampEvent {
        public Locked(ServerLevel level, BlockPos clamp, UUID clampShip, UUID held) {
            super(level, clamp, clampShip, held);
        }
    }

    /** Let go: turned off, broken, or lost ({@link #isLost}). The other vessel drifts on as it was. */
    public static final class LetGo extends MagClampEvent {
        /** Why a clamp let its vessel go: the ways a clamp's hold can end, a fixed set (docs/design/extension-points.md, "Fixed sets"). */
        public enum Reason {
            /** Turned off: redstone gone and no computer holding it on. */
            RELEASED,
            /** The clamp was broken, or blown off its ship. */
            BROKEN,
            /** Lost: the vessel no longer lay at the face after a load, it was removed for good, or the clamp was carried to another level. */
            LOST
        }

        private final Reason reason;

        public LetGo(ServerLevel level, BlockPos clamp, UUID clampShip, UUID held, Reason reason) {
            super(level, clamp, clampShip, held);
            this.reason = reason;
        }

        /** Why the clamp let it go. */
        public Reason getReason() {
            return reason;
        }

        /** Whether the clamp lost it ({@link Reason#LOST}): false for one let go on purpose or by a broken clamp. */
        public boolean isLost() {
            return reason == Reason.LOST;
        }
    }
}
