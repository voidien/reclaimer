package com.voidreclaimer.ship;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Takes a player who goes to another level off the lists of those shown the vessels of the ones they left (late-ship-stops).
 *
 * <p>Sable tells a client to forget a vessel by its plot's number alone, and tells one who changed level only on its next tick, or as the
 * vessel itself goes. By then the client is in the new level, where the same number may be another vessel's: the ship they had just come
 * through the portal on, or one that lies beside it. The client dropped that one, so it could be neither seen nor stood on until they left
 * and came back. A client that changes level forgets every vessel of the old one by itself, so it needs no telling.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipsLeftBehind {
    private ShipsLeftBehind() {}

    /** Before our other listeners, which may take a vessel away. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        forget(event.getEntity());
    }

    /** A respawn may be in another level, and fires no change of dimension. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        forget(event.getEntity());
    }

    private static void forget(net.minecraft.world.entity.player.Player gone) {
        if (!(gone instanceof ServerPlayer player)) {
            return;
        }
        for (ServerLevel level : player.server.getAllLevels()) {
            SubLevelContainer container = level == player.level() ? null : SubLevelContainer.getContainer(level);
            if (container == null) {
                continue;
            }
            for (var vessel : container.getAllSubLevels()) {
                if (vessel instanceof ServerSubLevel ship) {
                    ship.getTrackingPlayers().remove(player.getUUID());
                }
            }
        }
    }
}
