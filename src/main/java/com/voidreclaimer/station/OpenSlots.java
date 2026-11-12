package com.voidreclaimer.station;

import java.util.function.IntSupplier;
import javax.annotation.Nullable;
import net.minecraft.world.level.Level;

/**
 * How many slots of a growing chest are open, worked out at most once a game tick: a hopper at a chest whose open slots are full
 * asks about every closed slot, every tick (the empty closed slots keep the chest from reading as full).
 */
final class OpenSlots {
    private int open;
    private long at = -1;

    /** The count for this tick of {@code level}: {@code count} is asked only on the first call of a tick, and always without a level. */
    int get(@Nullable Level level, IntSupplier count) {
        long now = level == null ? -1 : level.getGameTime();
        if (now < 0 || now != at) {
            open = count.getAsInt();
            at = now;
        }
        return open;
    }
}
