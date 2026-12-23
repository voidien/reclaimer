package com.voidreclaimer.api.event;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A vessel's jump (the jump drive, {@code ship/jump}): about to start spooling for one ({@link Pre}), spooling ({@link Spooling}), stopped
 * with no jump ({@link Stopped}), or just jumped ({@link Post}), on the
 * game bus and the server side. A vessel jumps with its Jump Drives' pooled charge to a place its pilot knows, turned and moving as it
 * was, and everything aboard and floating loose inside its hull's box goes with it. What a swivel bearing, a rope, a spring or a docking
 * connector joins to it jumps with it, the whole chain; one jump, so one event of each kind, and it names the vessel whose drives pay for them all; {@link Post#getHulls()} lists every hull that went.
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
     *
     * <p>It comes with every choice of a place, so more than once for one jump: a choice that only asks the pilot about a station or a joint,
     * and one the checks refuse, post it too, and nothing says so afterwards. {@link Spooling} marks the start: a toll or a count belongs there.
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

    /**
     * The checks passed and the vessel has started spooling for {@link #getTo()}: it jumps in {@link #getTicks()} ticks if nothing stops
     * it then (a {@link Stopped} says what did). Posted once a jump, unlike {@link Pre}. Not cancellable: cancel {@link Pre}, or call the jump's cancel.
     */
    public static final class Spooling extends ShipJumpEvent {
        private final Vec3 to;
        private final String place;
        private final int ticks;
        private final long cost;

        public Spooling(ServerLevel level, UUID ship, @Nullable ServerPlayer pilot, Vec3 from, Vec3 to, String place, int ticks, long cost) {
            super(level, ship, pilot, from);
            this.to = to;
            this.place = place;
            this.ticks = ticks;
            this.cost = cost;
        }

        /** Where the vessel's middle is to arrive, before a clear spot is looked for round it. */
        public Vec3 getTo() {
            return to;
        }

        /** The name of the place jumped to. */
        public String getPlace() {
            return place;
        }

        /** Ticks it spools for. */
        public int getTicks() {
            return ticks;
        }

        /** FE the jump would cost to the target from where it is now, for the mass of the vessel and every hull joined to it; the spot found pays its own. */
        public long getCost() {
            return cost;
        }
    }

    /**
     * A spool ended with no jump: cancelled, or a rule broken while it spooled (the charge drained, a pull reached, a clamp locked), or the
     * far end not loaded or clear in time. {@link #getReason()} is the reason's name as a computer reads it, such as {@code cancelled},
     * {@code not_charged} or {@code no_clear_spot}. Nothing was paid.
     */
    public static final class Stopped extends ShipJumpEvent {
        private final Vec3 to;
        private final String place;
        private final String reason;

        public Stopped(ServerLevel level, UUID ship, @Nullable ServerPlayer pilot, Vec3 from, Vec3 to, String place, String reason) {
            super(level, ship, pilot, from);
            this.to = to;
            this.place = place;
            this.reason = reason;
        }

        /** Where it was to arrive. */
        public Vec3 getTo() {
            return to;
        }

        /** The name of the place it was to jump to. */
        public String getPlace() {
            return place;
        }

        /** Why it stopped, lower case. */
        public String getReason() {
            return reason;
        }
    }

    /** The vessel has just jumped: it is at {@link #getTo()}, the drives have paid {@link #getCost()}, its riders and the hulls joined to it have come along. */
    public static final class Post extends ShipJumpEvent {
        private final Vec3 to;
        private final String place;
        private final long cost;
        private final int riders;
        private final List<UUID> hulls;

        /** For a vessel that jumped alone. */
        public Post(ServerLevel level, UUID ship, @Nullable ServerPlayer pilot, Vec3 from, Vec3 to, String place, long cost, int riders) {
            this(level, ship, pilot, from, to, place, cost, riders, List.of(ship));
        }

        /** @param hulls every hull that jumped, by Sable's id, the vessel {@code ship} first */
        public Post(ServerLevel level, UUID ship, @Nullable ServerPlayer pilot, Vec3 from, Vec3 to, String place, long cost, int riders, List<UUID> hulls) {
            super(level, ship, pilot, from);
            this.to = to;
            this.place = place;
            this.cost = cost;
            this.riders = riders;
            this.hulls = List.copyOf(hulls);
        }

        /** The name of the place jumped to. */
        public String getPlace() {
            return place;
        }

        /** Where the vessel's middle arrived: the clear spot found at or near the target. */
        public Vec3 getTo() {
            return to;
        }

        /** FE the drives aboard the vessel paid, for its own mass and that of every hull joined to it. */
        public long getCost() {
            return cost;
        }

        /**
         * Every hull that jumped, by Sable's id: the vessel ({@link #getShip()}) first, then each one joined to it, by however many others.
         * All went by the same way, {@link #getTo()} less {@link #getFrom()}. Just the vessel when nothing was joined to it. Unchangeable.
         */
        public List<UUID> getHulls() {
            return hulls;
        }

        /** How many loose things inside the vessel's box, or that of a hull joined to it, were moved with them (what Sable carries itself is not counted). */
        public int getRiders() {
            return riders;
        }
    }
}
