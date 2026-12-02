package com.voidreclaimer.mixin;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TickingTracker;
import net.minecraft.util.SortedArraySet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Debug tools only: the tickets of the tracker that decides which chunks tick (a player's simulation distance, region and forced tickets),
 * by chunk, for {@code debug.RandomTickReadout} to name the tickets that keep a chunk ticking. Read only.
 */
@Mixin(TickingTracker.class)
public interface TickingTrackerAccessor {
    @Accessor("tickets")
    Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> void_reclaimer$tickets();
}
