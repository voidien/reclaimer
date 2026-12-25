package com.voidreclaimer.hull;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.lang.ref.WeakReference;
import net.minecraft.core.BlockPos;

/** Blocks something was done for in this tick, in the one level that is ticking; forgotten with the next tick or level. Server thread only. */
final class TickMarks {
    private WeakReference<Object> level = new WeakReference<>(null);
    private long tick;
    private final LongSet marked = new LongOpenHashSet();

    boolean has(Object in, long now, BlockPos pos) {
        return level.get() == in && tick == now && marked.contains(pos.asLong());
    }

    void add(Object in, long now, BlockPos pos) {
        if (level.get() != in || tick != now) {
            level = new WeakReference<>(in);
            tick = now;
            marked.clear();
        }
        marked.add(pos.asLong());
    }
}
