package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * A Docking Clamp set to keep rocks has taken one as it lies ({@link Kept}), or let one go ({@link LetGo}), on the game bus and the server
 * side. A kept rock stays a ship of its own, joined fast to the clamp's station, so {@link ShipDockedEvent}, whose blocks are in the
 * station, is never told for it. Told only, nothing to change (the owner's answer of 2026-11-13, Running page row
 * {@code n1113z-clamp-keep-event}).
 */
public abstract class RockKeptEvent extends Event {
    private final ServerLevel level;
    private final BlockPos clamp;
    @Nullable
    private final UUID station;
    private final UUID rock;

    protected RockKeptEvent(ServerLevel level, BlockPos clamp, @Nullable UUID station, UUID rock) {
        this.level = level;
        this.clamp = clamp.immutable();
        this.station = station;
        this.rock = rock;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** Where the clamp is, or was if it has just been broken, in the station's plot. */
    public BlockPos getClamp() {
        return clamp;
    }

    /** The station the clamp is built into, by Sable's id for it; null when there is no ship at the clamp's place any more. */
    @Nullable
    public UUID getStation() {
        return station;
    }

    /** The rock's ship, by Sable's id for it. */
    public UUID getRock() {
        return rock;
    }

    /** The clamp has just taken the rock at its face and holds it as a ship; any tug that held it has let go ("anchored"). */
    public static final class Kept extends RockKeptEvent {
        private final int blocks;

        public Kept(ServerLevel level, BlockPos clamp, @Nullable UUID station, UUID rock, int blocks) {
            super(level, clamp, station, rock);
            this.blocks = blocks;
        }

        /** How many blocks the rock had when it was kept. */
        public int getBlocks() {
            return blocks;
        }
    }

    /** The clamp no longer keeps the rock, which stays a ship, moving as it was. Once for each rock let go. */
    public static final class LetGo extends RockKeptEvent {
        /** Why the clamp let go: a fixed set ({@code docs/design/extension-points.md}, "Fixed sets"). */
        public enum Reason {
            /** By hand, redstone or a computer. */
            RELEASED,
            /** The rock's ship was removed for good, went to another level, or drifted off while one of the two was not loaded. */
            LOST,
            /** The clamp was broken or blown off; it has no computer left to tell. */
            BROKEN
        }

        private final Reason reason;

        public LetGo(ServerLevel level, BlockPos clamp, @Nullable UUID station, UUID rock, Reason reason) {
            super(level, clamp, station, rock);
            this.reason = reason;
        }

        public Reason getReason() {
            return reason;
        }
    }
}
