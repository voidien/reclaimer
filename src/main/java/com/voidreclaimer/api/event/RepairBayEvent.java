package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * A formed Repair Bay took hold of a vessel ({@link Taken}), went short in its work on it ({@link WentShort}), finished repairing it
 * ({@link Done}), or let it go ({@link LetGo}), on the
 * game bus and the server side, told only (crash plan PR 10, bay-cc). A held vessel is kept still and repaired until its flyer thrusts, a
 * computer stops the bay, or its work is done. Never fired for a bay broken or unloaded with a vessel in it: its hold just ends, so a hold
 * made again after the bay's chunk loads tells {@link Taken} again with no {@link LetGo} before it. Each is told once the bay's own state
 * has changed: a listener reads its new status, and a {@code stop()} called from a {@link LetGo} finds nothing held.
 */
public abstract class RepairBayEvent extends Event {
    private final ServerLevel level;
    private final BlockPos bay;
    private final UUID vessel;
    private final String name;

    protected RepairBayEvent(ServerLevel level, BlockPos bay, UUID vessel, String name) {
        this.level = level;
        this.bay = bay.immutable();
        this.vessel = vessel;
        this.name = name;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The Repair Bay block. */
    public BlockPos getBay() {
        return bay;
    }

    /** The vessel, by Sable's id for it. */
    public UUID getVessel() {
        return vessel;
    }

    /** The vessel's name, or "" for one never named. */
    public String getName() {
        return name;
    }

    /**
     * The bay took hold of the one vessel wholly inside its box: it is held still from the next physics step. Its copy has been taken, or
     * what broke off it marked from the copy as ghosts, before this is told.
     */
    public static final class Taken extends RepairBayEvent {
        public Taken(ServerLevel level, BlockPos bay, UUID vessel, String name) {
            super(level, bay, vessel, name);
        }
    }

    /**
     * The bay finished repairing the vessel it holds: nothing is left to put back or mend, every place of it was looked at, and the bay
     * did some work on it. A {@link LetGo} with {@link LetGo.Reason#DONE} follows at once.
     */
    public static final class Done extends RepairBayEvent {
        private final int putBack;
        private final int mended;

        public Done(ServerLevel level, BlockPos bay, UUID vessel, String name, int putBack, int mended) {
            super(level, bay, vessel, name);
            this.putBack = putBack;
            this.mended = mended;
        }

        /** Ghosts the bay put back while it held the vessel this time. */
        public int getPutBack() {
            return putBack;
        }

        /** Stages the bay mended while it held the vessel this time (a failing block is three). */
        public int getMended() {
            return mended;
        }
    }

    /**
     * The bay's work on the vessel it holds went short: work is left it can't pay for, for want of one dust kind, one item or energy. Told
     * as it goes short, again when what it lacks changes, and for the same want again only after it has worked for a second without going
     * short, so a bay on a trickle of power that goes short after every block tells it once.
     */
    public static final class WentShort extends RepairBayEvent {
        @Nullable
        private final ResourceLocation dust;
        @Nullable
        private final ResourceLocation item;
        private final int energy;

        public WentShort(ServerLevel level, BlockPos bay, UUID vessel, String name, @Nullable ResourceLocation dust, @Nullable ResourceLocation item, int energy) {
            super(level, bay, vessel, name);
            this.dust = dust;
            this.item = item;
            this.energy = energy;
        }

        /** The dust kind it lacks, or null when it lacks an item or energy. */
        @Nullable
        public ResourceLocation getDust() {
            return dust;
        }

        /** The item it lacks, or null when it lacks dust or energy. */
        @Nullable
        public ResourceLocation getItem() {
            return item;
        }

        /** The Forge Energy one block's work costs, when energy is what it lacks; 0 otherwise. */
        public int getEnergy() {
            return energy;
        }
    }

    /** The bay let its vessel go. One let go on purpose is not held again until it has left the box. */
    public static final class LetGo extends RepairBayEvent {
        /** Why a Repair Bay let its vessel go: the ways a bay's hold can end, a fixed set (docs/design/extension-points.md, "Fixed sets"). */
        public enum Reason {
            /** Its pilot, or with nobody seated a Helm script, thrust for {@code repairBay.letGoTicks} ticks. */
            THRUST,
            /** Told to: a computer called the bay's {@code stop()}, or a player pressed Let go on its screen. */
            COMPUTER,
            /** Its repairs are done ({@link Done}). */
            DONE,
            /** It left the box or is gone, another vessel came inside too, or the bay's frame opened (part of it not loaded is not open: the hold waits). */
            LOST
        }

        private final Reason reason;

        public LetGo(ServerLevel level, BlockPos bay, UUID vessel, String name, Reason reason) {
            super(level, bay, vessel, name);
            this.reason = reason;
        }

        /** Why the bay let it go. */
        public Reason getReason() {
            return reason;
        }
    }
}
