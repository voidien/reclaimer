package com.voidreclaimer.monolith;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.MonolithRaisedEvent;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * The first Data Monolith to rise gives every player on the server its log, "Standing" (the owner's answer of 2026-11-12, i068): nothing else marked the
 * first thing built on healed ground. The milestone's criterion is {@code never}, so only this grants it; a player who joins later has it when they next look
 * at the log of one already raised, which they do not, so it is a world event for whoever is there.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class MonolithMilestone {
    private MonolithMilestone() {}

    @SubscribeEvent
    public static void onRaised(MonolithRaisedEvent event) {
        for (ServerPlayer player : event.getLevel().getServer().getPlayerList().getPlayers()) {
            Replicator.grant(player, Milestones.MONOLITH_RISEN);
        }
    }
}
