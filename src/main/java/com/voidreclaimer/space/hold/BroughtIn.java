package com.voidreclaimer.space.hold;

import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * What a body brought into its last hold, kept a little after that hold ends (the owner's answers of 2026-12-01: n1201c-ki-ledge-drive,
 * "Keep the first hold's speed within 2 seconds", and "Keep it as a velocity"; known issue L62). A landing pushes its deck only by the
 * speed the body came into its hold with ({@link Hold#enteredDown}): what the field added after that pulled the deck as hard as it pulled
 * the body, and cancels. But two fields with a gap between them on one ship, or a deck's field beside a wall's, let a body go and take it
 * again a moment later, and the new hold counted the speed the first field gave it as brought in: a ledge drive again. So a hold taken
 * on the same frame within {@link #KEPT_TICKS} of the last one there ending brings in, as a velocity in the frame, what that one brought
 * in and whatever changed since it ended, outside any field (a thrust, a knock); along the new hold's down, that is all it brings in. A
 * hold on another ship, or one taken later than that, brings in its whole speed as before: a real jump between ships is left alone.
 */
public final class BroughtIn {
    /** How long after a hold ends a new one on the same frame keeps that hold's brought-in speed, in ticks: two seconds. */
    public static final long KEPT_TICKS = 40L;

    /**
     * The last hold of each body that ended, on the server only (only its landings push). Keyed by the entity object itself, never by its
     * {@code equals}: an entity's {@code equals} compares its id, and a singleplayer host's own client player has its server player's id,
     * so a map keyed so would let the client's copy write over the server's record. Weak keys, so a body gone is forgotten. Not saved.
     */
    private static final Map<Entity, Ended> ENDED = new com.google.common.collect.MapMaker().weakKeys().makeMap();

    private BroughtIn() {}

    /**
     * A hold that ended: its frame, what it had brought in and how fast the body was going as it ended (both velocities in the frame's
     * coordinates, blocks a tick), and the game tick it ended.
     */
    public record Ended(UUID frame, Vec3 brought, Vec3 left, long tick) {
        /** Whether a hold taken on {@code frame} at {@code now} goes on from this one: the same frame, within {@link #KEPT_TICKS}. */
        public boolean keeps(UUID frame, long now) {
            return this.frame.equals(frame) && now >= tick && now - tick <= KEPT_TICKS;
        }

        /** What a body going at {@code velocity} now brings in: what this hold brought, and what has changed since it ended. */
        public Vec3 brought(Vec3 velocity) {
            return brought.add(velocity.subtract(left));
        }
    }

    /**
     * {@code hold} of {@code entity} has just ended: what it brought in is kept for {@link #KEPT_TICKS}. A player's hold whose first claim
     * never came has told nothing of its own, and passes on the hold it went on from, if any.
     */
    static void ended(Entity entity, Hold hold) {
        if (entity.level().isClientSide()) {
            return;
        }
        Ended record = hold.brought != null ? new Ended(hold.ship, hold.brought, hold.velocity, entity.level().getGameTime()) : hold.earlier;
        if (record == null) {
            ENDED.remove(entity);
        } else {
            ENDED.put(entity, record);
        }
    }

    /** The hold a hold of {@code entity} taken now on {@code frame} goes on from ({@link Ended#keeps}), or null for none. */
    @Nullable
    static Ended earlier(Entity entity, UUID frame) {
        if (entity.level().isClientSide()) {
            return null;
        }
        Ended ended = ENDED.get(entity);
        return ended != null && ended.keeps(frame, entity.level().getGameTime()) ? ended : null;
    }
}
