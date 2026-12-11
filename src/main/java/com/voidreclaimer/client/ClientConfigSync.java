package com.voidreclaimer.client;

import com.voidreclaimer.Config;
import com.voidreclaimer.ConfigSync;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.ServerConfigPayload;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.config.ConfigTracker;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/**
 * Takes a server's main config into memory, so this player flies on the server's numbers ({@link ConfigSync}), and puts the player's own
 * file back on leaving. Uses FML's {@link ConfigTracker#acceptSyncedConfig}, the way NeoForge takes a server's SERVER configs: the values
 * live in memory only and are never written, so the player's file is untouched. On a world of the player's own (singleplayer, or hosting
 * on LAN) the file already is the server's, and nothing is taken.
 *
 * <p>FML still watches the player's file while the server's copy is in: an edit to it reloads the file, and the server's copy is then taken
 * again. On leaving, the file's own values come back at once, and the file's time is touched so the watcher loads it again with its path,
 * which NeoForge's config screen needs to save (with the watcher off, that waits for a restart).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientConfigSync {
    private ClientConfigSync() {}

    /** The last server config taken, while on that server: taken again if the player's file reloads under it. */
    @Nullable
    private static byte[] serverToml;

    /** Installed as {@link ServerConfigPayload#clientHandler}; runs on the main thread. */
    public static void onServerConfig(ServerConfigPayload payload) {
        if (Minecraft.getInstance().isLocalServer()) {
            return;
        }
        if (ConfigSync.common() == null || ConfigSync.ownFile() == null) {
            VoidReclaimer.LOGGER.warn("[config] the server's main config was not taken: this game's own file is not known");
            return;
        }
        if (take(payload.toml())) {
            serverToml = payload.toml();
            VoidReclaimer.LOGGER.info("[config] flying on the server's {} ({} bytes); {} is untouched", ConfigSync.common().getFileName(),
                    payload.toml().length, ConfigSync.ownFile());
        }
    }

    /** Takes a server's TOML into memory; false (logged, the values as they were) if it does not read. */
    private static boolean take(byte[] toml) {
        ModConfig config = ConfigSync.common();
        boolean was = ConfigSync.fromServer();
        ConfigSync.fromServer(true);
        try {
            ConfigTracker.acceptSyncedConfig(config, toml);
            return true;
        } catch (RuntimeException e) {
            ConfigSync.fromServer(was);
            VoidReclaimer.LOGGER.warn("[config] the server's main config does not read; flying on the numbers as they were: {}", e.toString());
            return false;
        }
    }

    /** The player's file reloaded (the watcher, on its own thread) while on a server: the server's numbers go back in. */
    @SubscribeEvent
    static void onReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() != Config.SPEC || !ConfigSync.fromServer() || !hasFile(event.getConfig())) {
            return;
        }
        Minecraft.getInstance().execute(() -> {
            byte[] toml = serverToml;
            if (ConfigSync.fromServer() && toml != null && take(toml)) {
                VoidReclaimer.LOGGER.info("[config] {} changed on disk while on a server: the server's numbers stay", ConfigSync.ownFile());
            }
        });
    }

    /** A copy taken in memory has no file; the file loaded again (the watcher) has. */
    private static boolean hasFile(ModConfig config) {
        try {
            config.getFullPath();
            return true;
        } catch (IllegalStateException e) {
            return false;
        }
    }

    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        if (!ConfigSync.fromServer()) {
            return;
        }
        ConfigSync.fromServer(false);
        serverToml = null;
        ModConfig config = ConfigSync.common();
        Path ownFile = ConfigSync.ownFile();
        if (config == null || ownFile == null) {
            return;
        }
        try {
            ConfigTracker.acceptSyncedConfig(config, Files.readAllBytes(ownFile));
            Files.setLastModifiedTime(ownFile, FileTime.fromMillis(System.currentTimeMillis()));
            VoidReclaimer.LOGGER.info("[config] back on this game's own {}", ownFile);
        } catch (IOException | RuntimeException e) {
            VoidReclaimer.LOGGER.warn("[config] could not read {} back after leaving a server; the server's numbers stay until a restart: {}",
                    ownFile, e.toString());
        }
    }
}
