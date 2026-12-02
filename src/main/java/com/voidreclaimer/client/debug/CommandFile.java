package com.voidreclaimer.client.debug;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

/**
 * Runs what scripts leave in {@code debug/commands.txt} in the game folder, a line at a time: a command with its slash, or anything else as chat.
 * Typing into a headless client loses letters and needs no screen open; this does neither. Dev runs only: a shipped game must not obey a file.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class CommandFile {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int EVERY_TICKS = 2;
    private static int ticks;

    private CommandFile() {}

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.COMMAND_FILE_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft game = Minecraft.getInstance();
        if (FMLEnvironment.production || game.player == null || ++ticks % EVERY_TICKS != 0) {
            return;
        }
        Path file = game.gameDirectory.toPath().resolve("debug").resolve("commands.txt");
        if (Files.exists(file)) {
            take(game, file).forEach(line -> run(game, line));
        }
    }

    /** Moves the file aside first: a script adding a line at that moment makes a new file, for the next look. */
    private static List<String> take(Minecraft game, Path file) {
        Path taken = file.resolveSibling("commands.taken");
        try {
            Files.move(file, taken, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            List<String> lines = Files.readAllLines(taken);
            Files.delete(taken);
            return lines;
        } catch (IOException e) {
            LOGGER.warn("Couldn't read the command file", e);
            return List.of();
        }
    }

    private static void run(Minecraft game, String line) {
        if (line.startsWith("/")) {
            game.player.connection.sendCommand(line.substring(1));
        } else if (!line.isBlank()) {
            game.player.connection.sendChat(line);
        }
    }
}
