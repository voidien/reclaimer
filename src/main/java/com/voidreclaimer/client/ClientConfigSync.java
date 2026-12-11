package com.voidreclaimer.client;

import com.voidreclaimer.ConfigSync;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.ServerConfigPayload;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.config.ConfigTracker;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/**
 * Takes a server's main config into memory, so this player flies on the server's numbers ({@link ConfigSync}), and puts the player's own
 * file back on leaving. Uses FML's {@link ConfigTracker#acceptSyncedConfig}, the way NeoForge takes a server's SERVER configs: the values
 * live in memory only and are never written, so the player's file is untouched. On a world of the player's own (singleplayer, or hosting
 * on LAN) the file already is the server's, and nothing is taken.
 *
 * <p>Known limit: once a server's config has been taken, the player's own config stays a copy in memory until the game restarts, read back
 * from the file on leaving: an edit to the file in that time is not watched.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientConfigSync {
    private ClientConfigSync() {}

    /** The player's own file, known from the first server config taken (FML forgets the path once a copy in memory replaces the file). */
    @Nullable
    private static Path ownFile;

    /** Installed as {@link ServerConfigPayload#clientHandler}; runs on the main thread. */
    public static void onServerConfig(ServerConfigPayload payload) {
        if (Minecraft.getInstance().isLocalServer()) {
            return;
        }
        ModConfig config = ConfigSync.common();
        if (config == null) {
            return;
        }
        if (ownFile == null) {
            try {
                ownFile = config.getFullPath();
            } catch (IllegalStateException e) {
                VoidReclaimer.LOGGER.warn("[config] the server's main config was not taken: this game's own file is not known ({})", e.toString());
                return;
            }
        }
        ConfigSync.fromServer(true);
        ConfigTracker.acceptSyncedConfig(config, payload.toml());
        VoidReclaimer.LOGGER.info("[config] flying on the server's {} ({} bytes); {} is untouched", config.getFileName(), payload.toml().length,
                ownFile);
    }

    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        if (!ConfigSync.fromServer()) {
            return;
        }
        ModConfig config = ConfigSync.common();
        ConfigSync.fromServer(false);
        if (config == null || ownFile == null) {
            return;
        }
        try {
            ConfigTracker.acceptSyncedConfig(config, Files.readAllBytes(ownFile));
            VoidReclaimer.LOGGER.info("[config] back on this game's own {}", ownFile);
        } catch (IOException e) {
            VoidReclaimer.LOGGER.warn("[config] could not read {} back after leaving a server; the server's numbers stay until a restart: {}",
                    ownFile, e.toString());
        }
    }
}
