package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * An Asteroid Tug takes hold of a rock ({@link Grab}), or lets one go ({@link LetGo}), on the game bus and the server side. A held rock is a
 * ship of its own, joined fast to the tug's ship, and can't be mined until it is let go.
 */
public abstract class RockTowEvent extends Event {
    /** The tug's ship's id when its ship is already gone (a tug let go as its ship was taken apart). No ship ever has this id. */
    public static final UUID NO_SHIP = new UUID(0L, 0L);

    private final ServerLevel level;
    private final BlockPos tug;
    private final UUID tugShip;

    protected RockTowEvent(ServerLevel level, BlockPos tug, UUID tugShip) {
        this.level = level;
        this.tug = tug.immutable();
        this.tugShip = tugShip;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The tug's block, in its ship's plot. */
    public BlockPos getTug() {
        return tug;
    }

    /** The tug's ship, by Sable's id for it, or {@link #NO_SHIP}. */
    public UUID getTugShip() {
        return tugShip;
    }

    /**
     * About to take hold, after the tug found the rock and counted it, before anything moves. Cancel and the rock stays as it is (blocks of
     * the world stay blocks of the world) and the tug reads "refused". Fired again on each try: by redstone every few ticks while powered.
     */
    public static final class Grab extends RockTowEvent implements ICancellableEvent {
        @Nullable
        private final UUID rock;
        private final BlockPos touched;
        private final int blocks;

        public Grab(ServerLevel level, BlockPos tug, UUID tugShip, @Nullable UUID rock, BlockPos touched, int blocks) {
            super(level, tug, tugShip);
            this.rock = rock;
            this.touched = touched.immutable();
            this.blocks = blocks;
        }

        /** The rock's ship, when it is one already (a piece that broke off, or one a tug let go); null for rock of the world. */
        @Nullable
        public UUID getRock() {
            return rock;
        }

        /** The rock's block the tug's face touches: in the world for rock of the world, else in the rock's plot. */
        public BlockPos getTouched() {
            return touched;
        }

        /** How many blocks the rock has, no more than the tug may take ({@code asteroids.tugMostBlocks}). */
        public int getBlocks() {
            return blocks;
        }
    }

    /** Let go: by hand, redstone or a computer, as the tug was broken, or lost ({@link #isLost}). The rock stays a ship, as it was moving. */
    public static final class LetGo extends RockTowEvent {
        private final UUID rock;
        private final boolean lost;

        public LetGo(ServerLevel level, BlockPos tug, UUID tugShip, UUID rock, boolean lost) {
            super(level, tug, tugShip);
            this.rock = rock;
            this.lost = lost;
        }

        /** The rock's ship; it may be gone, for one that was lost. */
        public UUID getRock() {
            return rock;
        }

        /** Whether the tug lost it: after a load the rock no longer touched its face. False for one let go on purpose or by a broken tug. */
        public boolean isLost() {
            return lost;
        }
    }
}
