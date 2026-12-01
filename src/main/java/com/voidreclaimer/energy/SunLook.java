package com.voidreclaimer.energy;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import javax.annotation.Nullable;

/**
 * The body's last look at the sun: what {@link EnergyTicker#sunExposure} gave, at which game time and in which level. The body charges
 * on this answer and looks again once a second, as a Helper Drone and a Solar Panel do, so a hull that comes over shades it within a
 * second. The look casts a ray up to the top of the world, which is thousands of blocks in deep space, so once a tick was a waste.
 * Transient: neither saved nor synced ({@code ModAttachments.SUN_LOOK}).
 */
public record SunLook(float exposure, long lookedAt, @Nullable ResourceKey<Level> where) {
    /** How long one look holds, in game ticks: a second. */
    public static final int LOOK_TICKS = 20;
    /** No look yet: the first tick looks. */
    public static final SunLook NONE = new SunLook(0f, 0L, null);

    /** Whether the body looks again at game time {@code now} in level {@code here}: a new level, or a second gone by. */
    public boolean due(long now, ResourceKey<Level> here) {
        return where == null || !where.equals(here) || due(lookedAt, now);
    }

    /** Whether a look made at game time {@code lookedAt} has gone stale by {@code now}: a second later, or a clock that went back. */
    public static boolean due(long lookedAt, long now) {
        return now < lookedAt || now - lookedAt >= LOOK_TICKS;
    }
}
