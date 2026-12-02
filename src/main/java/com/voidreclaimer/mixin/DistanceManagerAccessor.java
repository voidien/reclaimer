package com.voidreclaimer.mixin;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TickingTracker;
import net.minecraft.util.SortedArraySet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Test and debug tools only: every chunk ticket a level holds, by chunk, for {@code gametest.LeftBehind}'s line after each GameTest batch,
 * and the tracker of the tickets that make chunks tick, for {@code debug.RandomTickReadout}.
 */
@Mixin(DistanceManager.class)
public interface DistanceManagerAccessor {
    @Accessor("tickets")
    Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> void_reclaimer$tickets();

    @Accessor("tickingTicketsTracker")
    TickingTracker void_reclaimer$tickingTicketsTracker();
}
