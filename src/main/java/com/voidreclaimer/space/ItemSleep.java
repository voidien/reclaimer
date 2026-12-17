package com.voidreclaimer.space;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModTags;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Quaterniondc;
import org.joml.Vector3dc;

/**
 * Loose items that sit still in zero-G sleep (the owner's decision of 2026-12-16): a profile showed hundreds of still items each paying a
 * full tick. An item still ({@link ItemRest#still}) for {@code itemSleepAfterTicks} ticks in a row (40, two seconds) sleeps, and a sleeping
 * item takes a full tick only once every {@code itemSleepWakeEvery} ticks (20, one second), on the tick {@link #fullTick} picks. Its other
 * ticks are light ({@code ItemSleepMixin}): its age keeps counting, so it despawns on time and a client's spin keeps turning, its pickup
 * delay counts down, and its despawn check runs; its move, drag, merge and base tick wait for the full tick. Both sides, as vanilla's tick.
 *
 * <p>Before sleeping, the first {@code itemSleepAfterTicks} still ticks, it rests ({@link ItemRest}: one move in four). Both rules cover
 * the same places: wherever {@link ZeroGravity#isZeroG(net.minecraft.world.entity.Entity)} holds, never where a field lets things stand,
 * nor outside deep space.
 *
 * <p>An item sleeps only while all of these hold, read at the head of each tick ({@link #dozes}): it is still; it was still for the
 * whole wait; nothing holds it in a frame ({@code space.hold}); and, read again once after each full tick, it is in zero-G, its stack is
 * not in {@code #void_reclaimer:stays_awake}, and no ship's box comes within {@link ItemRest#SHIP_MARGIN} of it. Any speed over the floor
 * wakes it at the next tick's head (a push, an explosion, a Tractor Beam, a black hole, a field's pull: each sets its speed), and so does
 * a ship coming at it ({@link #wakeNearMovingShips}). The count is not saved: after a reload an item takes the wait again to sleep.
 *
 * <p>Picking an item up never needs its tick: a player touches it in the player's own tick and a hopper looks it up in its own. A Create
 * funnel or belt, a pressure plate or a portal takes an item through the blocks the item is in ({@code entityInside}), which vanilla
 * checks after a move: a sleeping item runs that check on its light ticks too ({@code ItemSleepMixin}), so each takes it at once
 * ({@code ItemSleepGameTests}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ItemSleep {
    /**
     * The furthest a ship's move in one tick is taken as, in blocks, for the boxes in which it wakes items: a jump moves a ship thousands of
     * blocks in a tick, and no deck sweeps the line between. 20 blocks a tick is twice the sweep's 200 blocks a second.
     */
    static final double MOST_STEP = 20.0;

    /** Each ship's place and turn at the last pass, one map a side (a client and its own server tick on two threads). */
    private static final Map<SubLevel, double[]> SERVER_POSES = new WeakHashMap<>();
    private static final Map<SubLevel, double[]> CLIENT_POSES = new WeakHashMap<>();

    private ItemSleep() {}

    /** What an item keeps of its sleep, in a field the mixin adds to every {@link ItemEntity}. Never saved. */
    public interface Sleeper {
        Clock void_reclaimer$sleepClock();
    }

    /** One item's sleep: how long it has been still, and whether it sleeps. Pure, so it is unit-tested ({@code ItemSleepTest}). */
    public static final class Clock {
        /** Ticks the item has been still in a row, this one counted; it stops counting once past every wait. */
        private int still;
        /** Whether the item sleeps: it takes light ticks but on its full ticks. Kept through a full tick, which moves it ({@link ItemRest}). */
        private boolean asleep;
        /** Whether the slower facts ({@code canSleep}) must be read again before the next light tick: after waking and after a full tick. */
        private boolean recheck = true;

        /**
         * One tick's head: whether this tick is a light one. {@code isStill} is the item's speed under the floor; {@code isHeld} whether a
         * frame holds it; {@code canSleep} the slower facts, asked at most once between two full ticks.
         */
        public boolean tick(boolean isStill, boolean isHeld, int tickCount, int id, int sleepAfter, int wakeEvery,
                java.util.function.BooleanSupplier canSleep) {
            if (!isStill || isHeld) {
                wake();
                return false;
            }
            if (still <= sleepAfter) {
                still++;
            }
            if (still <= sleepAfter) {
                return false;
            }
            if (fullTick(tickCount, id, wakeEvery)) {
                recheck = true;
                return false;
            }
            if (recheck) {
                asleep = canSleep.getAsBoolean();
                recheck = false;
            }
            return asleep;
        }

        /** Wakes it: it must be still for the whole wait again before it sleeps. */
        public void wake() {
            still = 0;
            asleep = false;
            recheck = true;
        }

        /** Whether it sleeps now. */
        public boolean asleep() {
            return asleep;
        }

        /** Ticks it has been still in a row, up to one past the wait. */
        public int still() {
            return still;
        }
    }

    /** Whether a sleeping item with this {@code tickCount} and entity {@code id} takes a full tick: one tick in {@code wakeEvery}. */
    public static boolean fullTick(int tickCount, int id, int wakeEvery) {
        return Math.floorMod(tickCount + id, Math.max(1, wakeEvery)) == 0;
    }

    /** {@code item}'s sleep. */
    public static Clock clock(ItemEntity item) {
        return ((Sleeper) item).void_reclaimer$sleepClock();
    }

    /** Whether {@code item} sleeps now. */
    public static boolean asleep(ItemEntity item) {
        return clock(item).asleep();
    }

    /** Wakes {@code item}: it must be still for the whole wait again before it sleeps. */
    public static void wake(ItemEntity item) {
        clock(item).wake();
    }

    /** At the head of {@code item}'s tick: whether this tick is a light one ({@code ItemSleepMixin}). */
    public static boolean dozes(ItemEntity item) {
        return clock(item).tick(ItemRest.still(item.getDeltaMovement()), com.voidreclaimer.space.hold.Holds.isHeld(item), item.tickCount,
                item.getId(), Config.ITEM_SLEEP_AFTER_TICKS.get(), Config.ITEM_SLEEP_WAKE_EVERY.get(), () -> canSleep(item));
    }

    /** What keeps a still item awake: its stack is in {@code #void_reclaimer:stays_awake}. */
    public static final String KEPT_BY_TAG = "the stays_awake tag";
    /** What keeps a still item awake: it is not in zero-G. */
    public static final String KEPT_NOT_ZERO_G = "not zero-G";
    /** What keeps a still item awake: a ship's box is within {@link ItemRest#SHIP_MARGIN} of it. */
    public static final String KEPT_NEAR_SHIP = "near a ship";

    /** The slower facts: not kept awake by its tag, in zero-G, no ship near. The cheap ones first. */
    private static boolean canSleep(ItemEntity item) {
        return keptAwakeBy(item) == null;
    }

    /**
     * Which of the slower facts keeps {@code item} awake ({@link #KEPT_BY_TAG}, {@link #KEPT_NOT_ZERO_G}, {@link #KEPT_NEAR_SHIP}), the
     * first in the order they are read, or null when none does. The sleep reads it, and so does {@code debug itemsleep}.
     */
    public static String keptAwakeBy(ItemEntity item) {
        if (item.getItem().is(ModTags.STAYS_AWAKE)) {
            return KEPT_BY_TAG;
        }
        if (!ModDimensions.isDeepSpace(item.level())) {
            return KEPT_NOT_ZERO_G;
        }
        if (ItemRest.nearShip(item)) {
            return KEPT_NEAR_SHIP;
        }
        return ZeroGravity.isZeroG(item) ? null : KEPT_NOT_ZERO_G;
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Pre event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        long framed = com.voidreclaimer.debug.FrameCost.start();
        wakeNearMovingShips(event.getLevel());
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.ITEM_SLEEP_SHIPS, framed);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.ITEM_SLEEP_SHIPS, started);
    }

    /**
     * Wakes every item a moving ship may reach by the next tick. A sleeping item's speed doesn't change as a deck comes at it, and it moves
     * only on its full tick, so without this a deck could pass into it. Once a tick, before the level's entities tick, each ship whose
     * place or turn changed since the last pass wakes the items in its box grown by {@link ItemRest#SHIP_MARGIN} and twice its last tick's
     * step (its move, plus its turn times the box's half diagonal): where it can be by the end of the next tick at the speed it has. An item
     * woken moves every tick under {@link ItemRest}'s own ship check, as before sleep came.
     *
     * <p>Chosen over a larger ship margin in each item's own check: a ship's speed has no bound to grow a margin by, and a margin covering
     * a fast ship's second would keep every item near a still station awake. This asks one box a moving ship, still ones cost a compare,
     * and it reads only what we already read of Sable (the ships of a level, their poses and boxes). Only zero-G places sleep, so other
     * levels are passed over.
     */
    public static void wakeNearMovingShips(Level level) {
        if (!ModDimensions.isDeepSpace(level)) {
            return;
        }
        SubLevelContainer ships = SubLevelContainer.getContainer(level);
        if (ships == null) {
            return;
        }
        Map<SubLevel, double[]> poses = level.isClientSide() ? CLIENT_POSES : SERVER_POSES;
        for (SubLevel ship : ships.getAllSubLevels()) {
            if (ship.isRemoved()) {
                continue;
            }
            Pose3dc pose = ship.logicalPose();
            Vector3dc at = pose.position();
            Quaterniondc turn = pose.orientation();
            double[] last = poses.get(ship);
            if (last == null) {
                poses.put(ship, new double[] {at.x(), at.y(), at.z(), turn.x(), turn.y(), turn.z(), turn.w()});
                continue;
            }
            BoundingBox3dc box = ship.boundingBox();
            double step = step(last, at, turn, 0.5 * Math.sqrt(sq(box.maxX() - box.minX()) + sq(box.maxY() - box.minY())
                    + sq(box.maxZ() - box.minZ())));
            last[0] = at.x();
            last[1] = at.y();
            last[2] = at.z();
            last[3] = turn.x();
            last[4] = turn.y();
            last[5] = turn.z();
            last[6] = turn.w();
            if (step <= 0.0) {
                continue;
            }
            double grow = ItemRest.SHIP_MARGIN + 2.0 * Math.min(step, MOST_STEP);
            AABB reach = new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).inflate(grow);
            level.getEntities(EntityTypeTest.forClass(ItemEntity.class), reach, item -> {
                wake(item);
                return false;
            });
        }
    }

    /**
     * How far a ship's furthest block went since {@code last} (x, y, z, then its turn's x, y, z, w): its move, plus its turn in radians times
     * {@code radius}, the box's half diagonal.
     */
    static double step(double[] last, Vector3dc at, Quaterniondc turn, double radius) {
        double moved = Math.sqrt(sq(at.x() - last[0]) + sq(at.y() - last[1]) + sq(at.z() - last[2]));
        double dot = Math.abs(last[3] * turn.x() + last[4] * turn.y() + last[5] * turn.z() + last[6] * turn.w());
        double angle = dot >= 1.0 ? 0.0 : 2.0 * Math.acos(dot);
        return moved + angle * radius;
    }

    private static double sq(double value) {
        return value * value;
    }
}
