package com.voidreclaimer.blackhole;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.MatterExtractedEvent;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * "Drawn from the Dark" ({@link Milestones#FIRST_DRAW}, the owner's answer on row {@code n1130a-bh6-milestone}: built with Phase 6), with
 * its log: a Matter Extractor's pass that draws anything, items or dust, gives it to every player online who has not got it, as the first
 * Monolith to rise gives its own (a world's milestone, not the builder's: an extractor keeps no owner). A player who joins later gets it at
 * the next pass that draws. Its criterion is {@code never}, so only this grants it. Last, and only for a pass no listener cancelled, so it
 * reads what the extractor really earns.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ExtractorMilestone {
    private ExtractorMilestone() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onExtracted(MatterExtractedEvent event) {
        if (!draws(event)) {
            return;
        }
        for (ServerPlayer player : event.getLevel().getServer().getPlayerList().getPlayers()) {
            Replicator.grant(player, Milestones.FIRST_DRAW);
        }
    }

    /** Whether a pass draws anything: an item, or some dust. */
    static boolean draws(MatterExtractedEvent event) {
        return event.getItems().stream().anyMatch(stack -> !stack.isEmpty())
                || event.getDust().values().stream().anyMatch(amount -> amount > 0f);
    }
}
