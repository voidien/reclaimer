package com.voidreclaimer.hull;

import net.minecraft.core.BlockPos;

/**
 * How a wired hull plate passes Forge Energy on (i007, the owner's answer of 2026-11-13): to a touching plate by evening out, to anything
 * else that takes power by handing it over. Plates work in steps of a few ticks, so a hull of hundreds costs little. Pure, so it can be unit
 * tested.
 */
public final class WirePower {
    /** Ticks between a plate's steps. */
    public static final int STEP = 4;

    private WirePower() {}

    /**
     * What a plate holding {@code mine} hands a touching plate holding {@code theirs} with room for {@code room} more: half the difference
     * (as lights do, {@link LightPower#share}, so a run of plates evens out and power only runs downhill), and at most {@code rate} a step.
     */
    public static int share(int mine, int theirs, int room, int rate) {
        return Math.max(0, Math.min(rate, LightPower.share(mine, theirs, room)));
    }

    /**
     * What a block holding {@code mine} of {@code myCapacity} hands a touching block holding {@code theirs} of {@code theirCapacity} when the
     * two even out by how full each is ({@link SharedCharge}: a wired plate and a Hull Battery, or two batteries): enough that both end as
     * full, rounded down, so the giver stays at least as full and the other never hands any of it back; at most {@code rate}, all it has and
     * the other's room. Nothing when the other is as full or fuller. Between two blocks of one size it is half the difference.
     */
    public static int byFill(int mine, int myCapacity, int theirs, int theirCapacity, int rate) {
        if (mine <= 0 || myCapacity <= 0 || theirCapacity <= 0) {
            return 0;
        }
        long even = ((long) mine * theirCapacity - (long) theirs * myCapacity) / ((long) myCapacity + theirCapacity);
        long most = Math.min(Math.min(rate, mine), (long) theirCapacity - theirs);
        return (int) Math.max(0, Math.min(even, most));
    }

    /**
     * Whether a plate at {@code pos} steps on game tick {@code gameTime}: each once every {@link #STEP} ticks, and touching plates on
     * different ticks, so a hull's worth never works on the same tick. By {@code x + y + z}, not {@link BlockPos#asLong()}: its x and z
     * bits sit at multiples of 4, so by it every plate of one height stepped together.
     */
    public static boolean stepsNow(long gameTime, BlockPos pos) {
        return Math.floorMod(gameTime + pos.getX() + pos.getY() + pos.getZ(), STEP) == 0;
    }

    /** What a plate holding {@code stored} offers a neighbour that takes power: all it has, at most {@code rate} a step. */
    public static int offer(int stored, int rate) {
        return Math.max(0, Math.min(stored, rate));
    }

    /**
     * What a plate holding {@code stored} hands each of several neighbours at once, the {@code i}th of which would take {@code wants[i]} now: the
     * same to each, and what one has no room for goes to the others in equal parts (the owner's Build it on n1222z-idea-wired-plate-shares:
     * one light filled up before the next got any). At most {@code rate} to each. The last few units, too few to go round, go one each from
     * the {@code turn}th on, so that a trickle reaches every one in time.
     */
    public static int[] shares(int stored, int rate, int[] wants, int turn) {
        int[] given = new int[wants.length];
        int left = Math.max(0, stored);
        while (left > 0) {
            int open = 0;
            for (int i = 0; i < wants.length; i++) {
                open += given[i] < Math.min(rate, wants[i]) ? 1 : 0;
            }
            if (open == 0) {
                break;
            }
            int each = left / open;
            for (int n = 0; n < wants.length && left > 0; n++) {
                int i = Math.floorMod(turn + n, wants.length);
                int more = Math.min(Math.min(rate, wants[i]) - given[i], Math.max(1, each));
                if (more > 0) {
                    given[i] += more;
                    left -= more;
                }
            }
        }
        return given;
    }

    /**
     * What a plate with room for {@code room} more asks of a neighbour that offers power (the owner's answer of 2026-11-16, "a run also pulls
     * from a neighbour that offers energy, at the rate it passes it on"): all its room, at most {@code rate} a step, the rate it hands on at.
     */
    public static int pull(int room, int rate) {
        return Math.max(0, Math.min(room, rate));
    }
}
