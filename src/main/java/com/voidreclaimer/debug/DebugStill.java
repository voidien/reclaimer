package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.DebugStillPayload;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * {@code debug still}: holds a player where it is, for screenshots and HUD sheets (the owner's yes of 2026-11-11). A player's movement runs
 * on its client, so the server only keeps who is held and tells the client, and the client skips the player's travel while held
 * ({@code mixin/LivingEntityTravelMixin}): no thrust, no drift, no fall, no walking. Teleports still move a held player. It lasts until
 * switched off or the player leaves the world.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DebugStill {
    private DebugStill() {}

    /** Server side: the players held still. */
    private static final Set<UUID> STILL = ConcurrentHashMap.newKeySet();
    /** Client side: the local player the server said to hold, or none. */
    @Nullable
    private static volatile UUID local;

    /** Server side: is this player held still? */
    public static boolean isStill(Player player) {
        return STILL.contains(player.getUUID());
    }

    /** Client side: should this player's travel be skipped? True only for the local player while the server holds it. */
    public static boolean holds(Player player) {
        UUID held = local;
        return held != null && player.isLocalPlayer() && held.equals(player.getUUID());
    }

    /** Server side: holds the player or lets it go, stops it, and tells its client. */
    public static void set(ServerPlayer player, boolean on) {
        if (on) {
            STILL.add(player.getUUID());
        } else {
            STILL.remove(player.getUUID());
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
        if (player.connection != null) {
            PacketDistributor.sendToPlayer(player, new DebugStillPayload(on));
        }
    }

    /** Client side: the server's word. Stops the player as the hold starts. */
    public static void heard(Player player, boolean on) {
        local = on ? player.getUUID() : null;
        if (on) {
            player.setDeltaMovement(Vec3.ZERO);
        }
    }

    /** The command: {@code on} null flips it. */
    public static int command(CommandSourceStack source, ServerPlayer player, @Nullable Boolean on) {
        boolean now = on != null ? on : !isStill(player);
        set(player, now);
        Vec3 at = player.position();
        source.sendSuccess(() -> Component.literal(now
                ? String.format(java.util.Locale.ROOT, "Held still at %.2f %.2f %.2f: no thrust, drift or fall until `debug still off`", at.x, at.y, at.z)
                : "Let go: it moves again"), false);
        return now ? 1 : 0;
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        // A client that left a world while held may still think so: say how it is.
        if (event.getEntity() instanceof ServerPlayer player && player.connection != null) {
            PacketDistributor.sendToPlayer(player, new DebugStillPayload(isStill(player)));
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        STILL.remove(event.getEntity().getUUID());
    }
}
