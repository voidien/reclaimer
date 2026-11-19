package com.voidreclaimer.monolith;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.MonolithRaisedEvent;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The first Data Monolith to rise gives every player on the server its log, "Standing" (the owner's answer of 2026-11-12, i068): nothing else marked the
 * first thing built on healed ground. The milestone's criterion is {@code never}, so only this grants it: as one rises, to whoever is there, and to a player
 * who joins a world where one has risen (offline when it rose, or the world is older than the log), read from the levels' lists of Monoliths.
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

    @SubscribeEvent
    public static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && anyRaised(player.server)) {
            Replicator.grant(player, Milestones.MONOLITH_RISEN);
        }
    }

    /**
     * Whether a Monolith has risen in any level, by the list each level keeps ({@link Monoliths#of}); a raised Monolith notes itself there
     * as it ticks, so a world from before the list's {@code raised} mark has it once one has ticked. A level with no list is not given one.
     */
    static boolean anyRaised(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            MonolithList list = level.getExistingDataOrNull(ModAttachments.MONOLITHS);
            if (list != null && list.monoliths().stream().anyMatch(MonolithList.Entry::raised)) {
                return true;
            }
        }
        return false;
    }
}
