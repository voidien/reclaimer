package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A body is taken into, or let go from, a ship's frame by a Gravity Generator's field on that ship (on the game bus, server side). A held
 * body is moved by the mod among the ship's blocks, in the ship's own coordinates, and stands on whatever face of the ship the field
 * pulls it to. {@code #void_reclaimer:never_held} keeps a type of entity out for good; {@link Enter} can refuse one body.
 */
public abstract class BodyHoldEvent extends Event {
    /**
     * The id of the world's own frame, in place of a ship's: the body is held among the world's blocks, in the world's coordinates
     * (an asteroid, a station built in place). No ship ever has this id.
     */
    public static final UUID WORLD = new UUID(0L, 0L);

    private final Entity entity;
    private final UUID ship;
    private final Direction up;

    protected BodyHoldEvent(Entity entity, UUID ship, Direction up) {
        this.entity = entity;
        this.ship = ship;
        this.up = up;
    }

    public Entity getEntity() {
        return entity;
    }

    /** The ship whose frame it is, or {@link #WORLD} for the world's own. */
    public UUID getShip() {
        return ship;
    }

    /** Which way is up for the body, in the ship's own coordinates. */
    public Direction getUp() {
        return up;
    }

    /** About to be held. Cancel and it stays as it is, asked again next tick while the field reaches it. */
    public static final class Enter extends BodyHoldEvent implements ICancellableEvent {
        public Enter(Entity entity, UUID ship, Direction up) {
            super(entity, ship, up);
        }
    }

    /** Let go: the field no longer reaches it, its ship went, or it started riding, sleeping or swimming. */
    public static final class Leave extends BodyHoldEvent {
        public Leave(Entity entity, UUID ship, Direction up) {
            super(entity, ship, up);
        }
    }
}
