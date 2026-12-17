package com.voidreclaimer.ship.balance;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.network.ShipBalancePayload;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Iterator;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Mk II's balance view on the server (docs/design/ui.md, "The balance view"): who has it on, and the balance each of them is sent,
 * {@link #PER_SECOND} times a second. A player has it on from their client's word ({@code network/BalanceViewPayload}) until they say off
 * or log out: never saved, so it is off at every login. Each tick of a send, a player with it on and a working core carrying a HUD Link
 * that draws AR ({@link HudLinks#drawsAr}) is sent the balance of the ship {@link ShipBalances#shipFor} picks, or "no ship"; a player
 * without the Mk II is sent nothing, and nobody else is either.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BalanceSync {
    /** How many times a second a player with the view on is sent their balance (the owner, 2026-12-16). */
    public static final int PER_SECOND = 4;
    /** The ticks between two sends. */
    public static final int EVERY_TICKS = 20 / PER_SECOND;

    private static final Set<UUID> VIEWING = ConcurrentHashMap.newKeySet();

    private BalanceSync() {}

    /** Turns {@code player}'s balance view on or off, as their client asked. */
    public static void view(ServerPlayer player, boolean on) {
        if (on) {
            VIEWING.add(player.getUUID());
        } else {
            VIEWING.remove(player.getUUID());
        }
    }

    /** Whether {@code player} has the balance view on. */
    public static boolean viewing(ServerPlayer player) {
        return VIEWING.contains(player.getUUID());
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (VIEWING.isEmpty() || server.getTickCount() % EVERY_TICKS != 0) {
            return;
        }
        for (Iterator<UUID> it = VIEWING.iterator(); it.hasNext(); ) {
            ServerPlayer player = server.getPlayerList().getPlayer(it.next());
            if (player == null) {
                it.remove();
            } else {
                send(player);
            }
        }
    }

    /** Sends {@code player} the balance they see now, if their core carries the Mk II; nothing otherwise. */
    static void send(ServerPlayer player) {
        if (!HudLinks.drawsAr(player)) {
            return;
        }
        ServerSubLevel ship = ShipBalances.shipFor(player);
        ShipBalance balance = ship == null ? null : ShipBalances.read(player.serverLevel(), ship);
        PacketDistributor.sendToPlayer(player, new ShipBalancePayload(Optional.ofNullable(balance)));
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        VIEWING.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        VIEWING.clear();
    }
}
