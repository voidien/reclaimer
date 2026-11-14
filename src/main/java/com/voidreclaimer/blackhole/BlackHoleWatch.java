package com.voidreclaimer.blackhole;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.BlackHoleNearPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Tells each player's client of the black hole nearest them once they come within {@link #WARN} times its reach, and that none is near
 * once they leave (black holes Phase 2): once a second, and only when it changes ({@link BlackHoleNearPayload}). The pilot's HUD warns
 * from it; the server keeps the black holes, worked out from the seed.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BlackHoleWatch {
    /** A black hole is told from this many times its reach: the word comes before the pull. */
    public static final double WARN = 1.5;
    private static final int EVERY_TICKS = 20;
    /** What each player was last told. Server thread only. */
    private static final Map<UUID, BlackHoleNearPayload> TOLD = new HashMap<>();

    private BlackHoleWatch() {}

    /** What a player at {@code at} in {@code level} is told: the nearest black hole, once within {@link #WARN} times its reach; else none. */
    public static BlackHoleNearPayload near(ServerLevel level, Vec3 at) {
        BlackHoles.Hole hole = BlackHoles.nearest(level, at, 1);
        if (hole == null || at.distanceTo(hole.centre()) > WARN * hole.reach()) {
            return BlackHoleNearPayload.NONE;
        }
        Vec3 centre = hole.centre();
        return new BlackHoleNearPayload(centre.x, centre.y, centre.z, hole.edge(), hole.strength(), hole.reach());
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY_TICKS != 0) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            BlackHoleNearPayload now = near(player.serverLevel(), player.position());
            if (!now.equals(TOLD.get(player.getUUID()))) {
                TOLD.put(player.getUUID(), now);
                PacketDistributor.sendToPlayer(player, now);
            }
        }
    }

    /** A player who comes back is told again: their client forgot it as they left. */
    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        TOLD.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        TOLD.clear();
    }
}
