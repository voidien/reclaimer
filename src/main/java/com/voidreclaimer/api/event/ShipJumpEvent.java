package com.voidreclaimer.api.event;

import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A vessel's jump (the jump drive, {@code ship/jump}): about to start spooling for one ({@link Pre}), or just jumped ({@link Post}), on the
 * game bus and the server side. A vessel jumps with its Jump Drives' pooled charge to a place its pilot knows, turned and moving as it
 * was, and everything aboard and floating loose inside its hull's box goes with it.
 */
public abstract class ShipJumpEvent extends Event {
    private final ServerLevel level;
    private final UUID ship;
    @Nullable
    private final ServerPlayer pilot;
    private final Vec3 from;

    protected ShipJumpEvent(ServerLevel level, UUID ship, @Nullable ServerPlayer pilot, Vec3 from) {
        this.level = level;
        this.ship = ship;
        this.pilot = pilot;
        this.from = from;
    }

    /** The level the vessel jumps in: deep space. */
    public ServerLevel getLevel() {
        return level;
    }

    /** The vessel, by Sable's id for it. */
    public UUID getShip() {
        return ship;
    }

    /** The player who started the jump, or null for a computer or the server. */
    @Nullable
    public ServerPlayer getPilot() {
        return pilot;
    }

    /** Where the vessel's middle was as the jump was asked for. */
    public Vec3 getFrom() {
        return from;
    }

    /**
     * About to start spooling for a jump to {@link #getTarget()}, before the jump's own checks. Cancel and nothing spools: the jump is
     * refused as {@code cancelled}. Change the target and the checks (range, the pulls, the charge for the new distance) are made for the
     * new one; the place's name stays as it was.
     */
    public static final class Pre extends ShipJumpEvent implements ICancellableEvent {
        private Vec3 target;
        private final String place;

        public Pre(ServerLevel level, UUID ship, @Nullable ServerPlayer pilot, Vec3 from, Vec3 target, String place) {
            super(level, ship, pilot, from);
            this.target = target;
            this.place = place;
        }

        /** Where the vessel's middle is to arrive, before a clear spot is looked for round it. */
        public Vec3 getTarget() {
            return target;
        }

        public void setTarget(Vec3 target) {
            this.target = Objects.requireNonNull(target, "target");
        }

        /** The name of the place jumped to, as the pilot or computer chose it. */
        public String getPlace() {
            return place;
        }
    }

    /** The vessel has just jumped: it is at {@link #getTo()}, the drives have paid {@link #getCost()}, its riders have come along. */
    public static final class Post extends ShipJumpEvent {
        private final Vec3 to;
        private final long cost;
        private final int riders;

        public Post(ServerLevel level, UUID ship, @Nullable ServerPlayer pilot, Vec3 from, Vec3 to, long cost, int riders) {
            super(level, ship, pilot, from);
            this.to = to;
            this.cost = cost;
            this.riders = riders;
        }

        /** Where the vessel's middle arrived: the clear spot found at or near the target. */
        public Vec3 getTo() {
            return to;
        }

        /** FE the drives aboard paid. */
        public long getCost() {
            return cost;
        }

        /** How many loose things inside the hull's box were moved with the vessel (what Sable carries itself is not counted). */
        public int getRiders() {
            return riders;
        }
    }
}
