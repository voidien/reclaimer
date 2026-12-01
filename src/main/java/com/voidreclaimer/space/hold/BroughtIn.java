package com.voidreclaimer.space.hold;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.world.entity.Entity;

/**
 * What a body brought into its last hold, kept a little after that hold ends (the owner's answer of 2026-12-01,
 * {@code n1201c-ki-ledge-drive}, known issue L62). A landing pushes its deck only by the speed the body came into its hold with
 * ({@link Hold#enteredDown}): what the field added after that pulled the deck as hard as it pulled the body, and cancels. But two fields
 * with a gap between them on one ship, or a deck's field beside a wall's, let a body go and take it again a moment later, and the new hold
 * counted the speed the first field gave it as brought in: a ledge drive again. So a hold taken on the same frame within
 * {@link #KEPT_TICKS} of the last one there ending counts as brought in no more than that one did. A hold on another ship, or one taken
 * later than that, counts what it brings as before: a real jump between ships is left alone.
 */
public final class BroughtIn {
    /** How long after a hold ends a new one on the same frame keeps that hold's brought-in speed, in ticks: two seconds. */
    public static final long KEPT_TICKS = 40L;

    /** The last hold of each body that ended, on either side (each side's entities are its own). Not saved. */
    private static final Map<Entity, Ended> ENDED = Collections.synchronizedMap(new WeakHashMap<>());

    private BroughtIn() {}

    /** A hold that ended: its frame, the speed it had brought in (blocks a tick along its down), and the game tick it ended. */
    record Ended(UUID frame, double down, long tick) {
        /** The most a hold taken on {@code frame} at {@code now} counts as brought in: this one's, on the same frame soon enough; else no bound. */
        double most(UUID frame, long now) {
            return this.frame.equals(frame) && now >= tick && now - tick <= KEPT_TICKS ? down : Double.POSITIVE_INFINITY;
        }
    }

    /**
     * {@code hold} of {@code entity} has just ended: what it brought in is kept for {@link #KEPT_TICKS}. A player's hold whose first claim
     * never came has told nothing of its own, and keeps the bound it was taken with.
     */
    static void ended(Entity entity, Hold hold) {
        double down = hold.enteredDown >= 0.0 ? hold.enteredDown : hold.mostBrought;
        if (Double.isFinite(down)) {
            ENDED.put(entity, new Ended(hold.ship, down, entity.level().getGameTime()));
        } else {
            ENDED.remove(entity);
        }
    }

    /** The most a hold of {@code entity} taken now on {@code frame} counts as brought in ({@link Ended#most}). */
    static double most(Entity entity, UUID frame) {
        Ended ended = ENDED.get(entity);
        return ended == null ? Double.POSITIVE_INFINITY : ended.most(frame, entity.level().getGameTime());
    }
}
