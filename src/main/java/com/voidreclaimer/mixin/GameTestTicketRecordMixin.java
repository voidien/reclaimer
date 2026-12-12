package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.gametest.TestTickets;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TickingTracker;
import net.minecraft.util.SortedArraySet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Test infrastructure only: tells {@code gametest.TestTickets} of every ticket a level gains, loses or lets time out, while a test records
 * them. Only watches; with no recording open each hook reads one empty list and returns.
 */
@Mixin(DistanceManager.class)
abstract class GameTestTicketRecordMixin {
    @Shadow
    @Final
    Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> tickets;

    /** Told only when the ticket is new on the chunk: an add of one already there only renews it. */
    @Inject(method = "addTicket(JLnet/minecraft/server/level/Ticket;)V", at = @At("HEAD"))
    private void void_reclaimer$recordAnAdd(long chunk, Ticket<?> ticket, CallbackInfo ci) {
        if (TestTickets.watching() && !holds(chunk, ticket)) {
            TestTickets.seen((DistanceManager) (Object) this, chunk, ticket, TestTickets.Change.ADDED);
        }
    }

    /** Told only when the chunk held the ticket: a remove of one not there changes nothing. */
    @Inject(method = "removeTicket(JLnet/minecraft/server/level/Ticket;)V", at = @At("HEAD"))
    private void void_reclaimer$recordARemoval(long chunk, Ticket<?> ticket, CallbackInfo ci) {
        if (TestTickets.watching() && holds(chunk, ticket)) {
            TestTickets.seen((DistanceManager) (Object) this, chunk, ticket, TestTickets.Change.REMOVED);
        }
    }

    /** A ticket that timed out leaves without {@code removeTicket}: {@code purgeStaleTickets} tells the ticking tracker of each one. */
    @WrapOperation(method = "purgeStaleTickets", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/TickingTracker;removeTicket(JLnet/minecraft/server/level/Ticket;)V"))
    private void void_reclaimer$recordATimeOut(TickingTracker tracker, long chunk, Ticket<?> ticket, Operation<Void> original) {
        original.call(tracker, chunk, ticket);
        if (TestTickets.watching()) {
            TestTickets.seen((DistanceManager) (Object) this, chunk, ticket, TestTickets.Change.TIMED_OUT);
        }
    }

    private boolean holds(long chunk, Ticket<?> ticket) {
        SortedArraySet<Ticket<?>> held = tickets.get(chunk);
        return held != null && held.contains(ticket);
    }
}
