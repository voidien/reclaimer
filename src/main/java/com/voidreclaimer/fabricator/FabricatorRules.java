package com.voidreclaimer.fabricator;

/**
 * The Fabricator's rules without the game: whether a job can be queued, and how its work moves on. Config-free, so a unit test can hold
 * them (see {@link Fabricator} for the part that touches players and recipes).
 */
public final class FabricatorRules {
    private FabricatorRules() {}

    /** What became of a request to make something, as a player hears it. */
    public enum Result {
        QUEUED,
        /** No crafting recipe the Fabricator runs has that id: special recipes, such as dyeing armour, have no fixed ingredients. */
        NOT_A_RECIPE,
        /** The world limits crafting to known recipes ({@code doLimitedCrafting}) and the player hasn't learned this one. */
        LOCKED,
        QUEUE_FULL,
        LOW_POWER,
        /** One of the Fabricator's own recipes, and the body hasn't the dust it takes. */
        MISSING_DUST,
        MISSING_ITEMS,
        /** An addon stopped it ({@code FabricatorJobQueuedEvent}). */
        REFUSED
    }

    /**
     * Whether a job can be queued, checked in the order a player wants to hear it: a recipe, known, room in the queue, then the energy.
     * The items are checked after these, because finding them is the costly part.
     *
     * @param exempt creative and spectator players need no energy
     */
    public static Result check(boolean runs, boolean known, int queued, int maxQueue, boolean exempt, boolean lowPower, float energy, float cost) {
        if (!runs) {
            return Result.NOT_A_RECIPE;
        }
        if (!known) {
            return Result.LOCKED;
        }
        if (queued >= maxQueue) {
            return Result.QUEUE_FULL;
        }
        if (!exempt && (lowPower || energy < cost)) {
            return Result.LOW_POWER;
        }
        return Result.QUEUED;
    }

    /**
     * The Forge Energy a job queued with no body costs (a computer's, or a standing order's): {@code fePerEnergy} for each unit of
     * {@code energy} its recipe would cost a body, rounded up, so a job that costs any energy costs at least a point. Nothing when either
     * is nought, negative or not a number; never past what an int holds.
     */
    public static int feCost(float energy, int fePerEnergy) {
        if (!(energy > 0f) || fePerEnergy <= 0) {
            return 0;
        }
        // A double past an int's range casts to the most an int holds, so a huge job stops there.
        return (int) Math.ceil((double) energy * fePerEnergy);
    }

    /**
     * Whether {@code gameTime} is when the Fabricator at {@code pos} checks its standing orders, which it does every {@code every} ticks:
     * each at its own offset (its position), so a base of Fabricators doesn't read all its storage in the same tick.
     */
    public static boolean stockDue(long gameTime, long pos, int every) {
        return Math.floorMod(gameTime + pos, Math.max(1, every)) == 0;
    }

    /** The number of the check that {@code gameTime} is ({@link #stockDue}): one more at each, so each is told apart for the order it starts from. */
    public static long stockRound(long gameTime, long pos, int every) {
        return Math.floorDiv(gameTime + pos, (long) Math.max(1, every));
    }

    /** A job's work after one more tick, never past its total. */
    public static int advance(int progress, int total) {
        return advance(progress, total, 1);
    }

    /** A job's work after one more tick at {@code speed} ticks of work a tick (more on Forge Energy), never past its total. */
    public static int advance(int progress, int total, int speed) {
        return Math.min(Math.max(1, total), Math.max(0, progress) + Math.max(1, speed));
    }

    /** Whether the Fabricator works on power this tick: it has a whole tick's worth stored, and is set to use any. */
    public static boolean powered(int stored, int perTick) {
        return perTick > 0 && stored >= perTick;
    }

    public static boolean done(int progress, int total) {
        return progress >= total;
    }

    /** How far through a job is, from 0 to 1. */
    public static float share(int progress, int total) {
        return total <= 0 ? 1f : Math.min(1f, Math.max(0f, (float) progress / total));
    }
}
