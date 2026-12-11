package com.voidreclaimer;

import com.voidreclaimer.network.ServerConfigPayload;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The server's main config, sent to every player who is not on their own world (the owner's idea n1211w-idea-config-sync): the main
 * config is COMMON, which NeoForge never sends, yet flight runs on each player's machine from it ({@code ThrusterFlight},
 * {@code BodyTurning}), so a server whose numbers differ would pull its players back. Sent on login and again whenever the server's file is
 * reloaded. {@code ClientConfigSync} takes it into memory on the player's side and puts the player's own file back on leaving.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ConfigSync {
    private ConfigSync() {}

    /** Our COMMON config as FML loaded it: there is no other way to reach it, so the first Loading event keeps it. */
    @Nullable
    private static volatile ModConfig common;

    /** True on a client while it flies on a server's numbers: {@code ConfigStale} then leaves the values alone, as they are not its file's. */
    private static volatile boolean fromServer;

    @Nullable
    public static ModConfig common() {
        return common;
    }

    public static boolean fromServer() {
        return fromServer;
    }

    public static void fromServer(boolean value) {
        fromServer = value;
    }

    /** Whether a player is sent the server's config: everyone but the owner of a singleplayer or LAN world, whose file it already is. */
    static boolean sendsTo(boolean ownsTheWorld) {
        return !ownsTheWorld;
    }

    @SubscribeEvent
    static void onLoad(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == Config.SPEC) {
            common = event.getConfig();
        }
    }

    @SubscribeEvent
    static void onReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() != Config.SPEC) {
            return;
        }
        common = event.getConfig();
        // The file watcher reloads on its own thread; a client taking a server's config reloads too, with no server of its own running.
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && !fromServer) {
            server.execute(() -> server.getPlayerList().getPlayers().forEach(ConfigSync::send));
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            send(player);
        }
    }

    private static void send(ServerPlayer player) {
        if (!sendsTo(player.server.isSingleplayerOwner(player.getGameProfile()))) {
            return;
        }
        byte[] toml = serverBytes();
        if (toml != null) {
            PacketDistributor.sendToPlayer(player, new ServerConfigPayload(toml));
        }
    }

    /** The server's file as it is on disk, or null (logged) if it cannot be read or is too big to send. */
    @Nullable
    private static byte[] serverBytes() {
        ModConfig config = common;
        if (config == null) {
            return null;
        }
        try {
            Path path = config.getFullPath();
            byte[] toml = Files.readAllBytes(path);
            if (toml.length > ServerConfigPayload.MOST_BYTES) {
                VoidReclaimer.LOGGER.warn("[config] {} is {} bytes, over the {} a payload carries: players fly on their own numbers", path,
                        toml.length, ServerConfigPayload.MOST_BYTES);
                return null;
            }
            return toml;
        } catch (IOException | IllegalStateException e) {
            VoidReclaimer.LOGGER.warn("[config] could not read the main config to send to players: {}", e.toString());
            return null;
        }
    }
}
