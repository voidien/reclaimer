package com.voidreclaimer.space;

import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

/**
 * A still loose item in deep space rests as one lying still on the ground does on a planet: it moves one tick in four
 * ({@code ItemRestMixin}; row n1201d-perf-items-rest, 2026-12-01). Vanilla skips an item's collision move, and its drag, on three ticks of
 * four only while it is on the ground and slow, and in zero-G nothing is ever on the ground, so every floating item paid a full move each
 * tick, a move that changes nothing for an item this slow ({@code Entity.move} sets no position for a step under about 0.0003 blocks).
 *
 * <p>An item rests only when all of these hold: it is in zero-G ({@link ZeroGravity#isZeroG(net.minecraft.world.entity.Entity)}, the places {@link ItemSleep} covers too), slower than {@link #STILL_SPEED} in total, in any direction, nothing holds it in a frame
 * ({@code space.hold}: its frame moves it), and no ship's box comes within {@link #SHIP_MARGIN} of it. The last keeps everything aboard
 * or beside a vessel moving every tick, as before: a deck moving into a still item pushes it, and then Sable carries it on its own moves
 * ({@code ItemRestGameTests}). An item a field, a black hole, a spinning ship or a Tractor Beam pulls is faster than the floor by the next
 * check, so it moves every tick too; so does one under a pull it can stand under once it lies on a floor (vanilla's own rule, since it is
 * on the ground there). An item still for longer goes on to sleep ({@link ItemSleep}).
 */
public final class ItemRest {
    /**
     * Below this speed, in blocks a tick, an item counts as still: 0.0002 blocks a second. It is the length of the whole speed, in any
     * direction, never a test per axis ({@link #still}). Sable already moves an item every tick whose speed across the world is above this
     * ({@code ItemEntityMixin}, which reads vanilla's on-ground test), so this floor agrees with it across and covers going up or down too.
     * A thrown item slows to it in about 25 seconds.
     */
    public static final double STILL_SPEED = 1.0E-5;
    private static final double STILL_SPEED_SQR = STILL_SPEED * STILL_SPEED;
    /**
     * How near, in blocks, a ship's box keeps an item moving every tick. It is exactly Sable's own reach: before an entity's move, Sable
     * 2.0.6's {@code SubLevelEntityCollision.collide} grows the entity's box (joined with where it moves to) by 1.0 and asks
     * {@code getAllIntersecting}, doing nothing more when no ship is found. So a resting tick skips only moves in which Sable would have
     * found no ship; under 1.0 an item could skip one in which Sable would have checked a ship coming at it. A Sable update that changes
     * that reach means checking this again ({@code ItemRestGameTests.aRestingItemADeckReachesRidesIt}).
     */
    public static final double SHIP_MARGIN = 1.0;
    /** A resting item moves one tick in this many, at the tick vanilla's own rule picks. */
    public static final int EVERY = 4;

    private ItemRest() {}

    /** Whether {@code velocity}, in blocks a tick, is slow enough for an item to rest. */
    public static boolean still(Vec3 velocity) {
        return velocity.lengthSqr() <= STILL_SPEED_SQR;
    }

    /** Whether a resting item with this {@code tickCount} and entity {@code id} moves anyway this tick: vanilla's own pick of one in four. */
    public static boolean movesAnyway(int tickCount, int id) {
        return (tickCount + id) % EVERY == 0;
    }

    /**
     * Whether {@code item} counts as lying still this tick, for vanilla's test of whether it moves. False on the tick of four it moves
     * anyway, so the ships near it are asked only on the ticks it may skip, and false for a sleeping item ({@link ItemSleep}), which
     * reaches vanilla's tick only on its full tick and moves on it.
     */
    public static boolean rests(ItemEntity item) {
        if (!still(item.getDeltaMovement()) || !ModDimensions.isDeepSpace(item.level()) || com.voidreclaimer.space.hold.Holds.isHeld(item)
                || movesAnyway(item.tickCount, item.getId()) || ItemSleep.asleep(item)) {
            return false;
        }
        return !nearShip(item) && ZeroGravity.isZeroG(item);
    }

    /** Whether a ship Sable has not removed has its box within {@link #SHIP_MARGIN} of {@code item}'s, on either side. */
    static boolean nearShip(ItemEntity item) {
        for (SubLevelAccess ship : SableCompanion.INSTANCE.getAllIntersecting(item.level(),
                new BoundingBox3d(item.getBoundingBox().inflate(SHIP_MARGIN)))) {
            if (!(ship instanceof SubLevel subLevel) || !subLevel.isRemoved()) {
                return true;
            }
        }
        return false;
    }
}
