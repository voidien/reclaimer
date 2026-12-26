package com.voidreclaimer.api.event;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * One of our doors or hatches has been opened, shut or sent partway, on the game bus and the server side, told only: a hand, redstone, an
 * Airlock Panel, a script or a wreck's wake did it, in the world or aboard a vessel, moving or not. The doors are the Hull and Pressure
 * Door, the Hull Hatch, the Sliding Hatch, the Blast Door, the Hangar Door, the Iris Hatch and a wreck's Sealed Door.
 *
 * <p>It is told once a move for the whole door, however many blocks it has, after every block of it lets through or stops what it now
 * should; the panels of a door that slides or folds may still be on their way. A door placed or broken is not told, but for two cases: what is
 * left of a door that opens or shuts as a block of it is broken, and a door that slides, folds or is an iris and opens at once as it is placed
 * by a signal. Nor is a block moved away (a vessel taken up or set down, a piston), even if what stays behind of its door shuts by it.
 *
 * <p>A handler that throws is logged once and the door stays as it is. Move a door from a handler on the next tick, not at once: moved at
 * once, its event comes inside this one, so handlers after yours hear that it shut before they hear that it opened.
 */
public final class DoorMovedEvent extends Event {
    private final ServerLevel level;
    private final List<BlockPos> blocks;
    @Nullable
    private final UUID ship;
    private final float from;
    private final float to;

    public DoorMovedEvent(ServerLevel level, List<BlockPos> blocks, @Nullable UUID ship, float from, float to) {
        this.level = level;
        this.blocks = List.copyOf(blocks);
        this.ship = ship;
        this.from = from;
        this.to = to;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** Every block of the door, never none, the one that was worked first (a two-block door's foot); on a vessel, in the vessel's own coordinates. */
    public List<BlockPos> getBlocks() {
        return blocks;
    }

    /** The first of {@link #getBlocks}. */
    public BlockPos getPos() {
        return blocks.get(0);
    }

    /** The vessel the door is on, by Sable's id for it, or null when it is in the normal world. */
    @Nullable
    public UUID getShip() {
        return ship;
    }

    /** How far open it was, or was going: 0 shut to 1 open. */
    public float getFrom() {
        return from;
    }

    /** How far open it goes now, 0 shut to 1 open; never the same as {@link #getFrom}. Only a sliding, folding or iris door stops between. */
    public float getTo() {
        return to;
    }

    /** Whether it now stands open at all, or is going to. */
    public boolean isOpen() {
        return to > 0f;
    }
}
