package com.voidreclaimer;

import com.voidreclaimer.network.ServerConfigPayload;
import com.electronwill.nightconfig.toml.TomlFormat;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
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
 * {@code BodyTurning}), so a server whose numbers differ would pull its players back. The values the server runs on are sent (not its file,
 * which a value set in memory, or a watcher turned off, leaves behind), on login and again whenever the server's file is reloaded. {@code ClientConfigSync} takes it into memory on the player's side and puts the player's own file back on leaving.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ConfigSync {
    private ConfigSync() {}

    /** Our COMMON config as FML loaded it: there is no other way to reach it, so the first Loading event keeps it. */
    @Nullable
    private static volatile ModConfig common;

    /** The config's own file, known from its first load: FML forgets it once a server's copy in memory replaces the file. */
    @Nullable
    private static volatile Path ownFile;

    /** True on a client while it flies on a server's numbers: {@code ConfigStale} then leaves the values alone, as they are not its file's. */
    private static volatile boolean fromServer;

    @Nullable
    public static ModConfig common() {
        return common;
    }

    @Nullable
    public static Path ownFile() {
        return ownFile;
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
            try {
                ownFile = event.getConfig().getFullPath();
            } catch (IllegalStateException e) {
                // a config with no file (none has one at its first load): nothing to go back to
            }
        }
    }

    @SubscribeEvent
    static void onReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() != Config.SPEC) {
            return;
        }
        common = event.getConfig();
        reloaded();
    }

    /**
     * Sends the reloaded values to every player who takes them, on the server's thread (the file watcher reloads on its own). A client taking a
     * server's config reloads too, with no server of its own running, and sends nothing. Public for the GameTests.
     */
    public static void reloaded() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || fromServer) {
            return;
        }
        server.execute(() -> {
            List<ServerPlayer> players = server.getPlayerList().getPlayers().stream().filter(ConfigSync::takes).toList();
            byte[] toml = players.isEmpty() ? null : serverBytes();
            if (toml != null) {
                players.forEach(player -> PacketDistributor.sendToPlayer(player, new ServerConfigPayload(toml)));
            }
        });
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            send(player);
        }
    }

    private static boolean takes(ServerPlayer player) {
        return sendsTo(player.server.isSingleplayerOwner(player.getGameProfile()));
    }

    private static void send(ServerPlayer player) {
        if (!takes(player)) {
            return;
        }
        byte[] toml = serverBytes();
        if (toml != null) {
            PacketDistributor.sendToPlayer(player, new ServerConfigPayload(toml));
        }
    }

    /** The values the server runs on, written as TOML, or null (logged) if there are none yet or they are too big to send. Public for the GameTests. */
    @Nullable
    public static byte[] serverBytes() {
        ModConfig config = common;
        if (config == null || config.getLoadedConfig() == null) {
            return null;
        }
        byte[] toml = TomlFormat.instance().createWriter().writeToString(config.getLoadedConfig().config()).getBytes(StandardCharsets.UTF_8);
        if (toml.length > ServerConfigPayload.MOST_BYTES) {
            VoidReclaimer.LOGGER.warn("[config] the main config is {} bytes, over the {} a payload carries: players fly on their own numbers",
                    toml.length, ServerConfigPayload.MOST_BYTES);
            return null;
        }
        return toml;
    }
}
