package com.voidreclaimer.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforgespi.language.IModInfo;

/**
 * {@code /void_reclaimer debug record bundle}: the server operator's side of {@code /vrclient record bundle} (the owner's multiplayer play
 * test, 2026-12-12/13). One zip, {@code <server dir>/void_reclaimer/playtest-bundles/<YYYYMMDD-HHMMSS>-server.zip}, holding a
 * {@code system.txt} read on the server thread and the files {@link PlaytestBundle#pick(Path, long, Path)} takes (the {@code debug record}
 * folders, {@code logs/latest.log}, recent crash reports, our config and the world's {@code serverconfig/void_reclaimer*}), written on
 * its own thread. Read only: no save, no packet, no rule.
 */
public final class PlaytestServerBundle {
    /** A bundle being written; a second {@code record bundle} is refused until it ends. */
    private static final AtomicBoolean BUNDLING = new AtomicBoolean();

    private PlaytestServerBundle() {}

    /** The {@code bundle} node under {@code debug record}. */
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("bundle").executes(ctx -> bundle(ctx.getSource()));
    }

    private static int bundle(CommandSourceStack source) {
        if (!BUNDLING.compareAndSet(false, true)) {
            source.sendFailure(Component.literal("Already making a bundle."));
            return 0;
        }
        MinecraftServer server = source.getServer();
        Path dir = server.getServerDirectory();
        Path world = server.getWorldPath(LevelResource.ROOT);
        Path zip = dir.resolve(PlaytestBundle.OUT).resolve(PlaytestBundle.zipName(PlaytestFormat.folder(LocalDateTime.now()), "server"));
        String system = systemText(server);
        source.sendSuccess(() -> Component.literal(startLine(PlaytestRecorder.recording(), server.isDedicatedServer())), false);
        Thread thread = new Thread(() -> {
            Component line;
            try {
                PlaytestBundle.Result made = PlaytestBundle.write(dir, zip, PlaytestBundle.pick(dir, System.currentTimeMillis(), world), system);
                line = Component.literal(doneLine(made));
                VoidReclaimer.LOGGER.info("[playtest] server bundle: {} files, {} bytes, in {}", made.files(), made.bytes(), zip);
            } catch (IOException | RuntimeException e) {
                line = Component.literal("Could not make the bundle: " + e).withStyle(ChatFormatting.RED);
                VoidReclaimer.LOGGER.warn("[playtest] server bundle failed", e);
            } finally {
                BUNDLING.set(false);
            }
            Component said = line;
            server.execute(() -> source.sendSuccess(() -> said, false));
        }, "void_reclaimer-server-bundle");
        thread.setDaemon(true);
        thread.start();
        return 1;
    }

    /** The reply as the bundle starts: a warning while {@code debug record} still runs, and on a LAN host that its own client bundle has it all. */
    static String startLine(boolean recording, boolean dedicated) {
        return "Making a server bundle"
                + (recording ? " (still recording: the last few seconds may not be in it; stop with /void_reclaimer debug record stop first)" : "")
                + "..."
                + (dedicated ? "" : " On a LAN host, /vrclient record bundle already holds this server's recordings.");
    }

    /** The reply when the zip is written: files, size, unreadable files and its full path. */
    static String doneLine(PlaytestBundle.Result made) {
        return String.format(Locale.ROOT, "Server bundle: %d files, %.1f MB%s, in %s. Send that file.", made.files(), made.bytes() / 1_048_576.0,
                made.skipped().isEmpty() ? "" : ", " + made.skipped().size() + " could not be read", made.zip().toAbsolutePath());
    }

    /** The bundle's system.txt, read on the server thread: versions, OS, CPU, memory, the server kind, its tick rate now, players, mods. */
    private static String systemText(MinecraftServer server) {
        StringBuilder out = new StringBuilder();
        out.append("made: ").append(LocalDateTime.now()).append('\n');
        out.append("minecraft: ").append(SharedConstants.getCurrentVersion().getName()).append('\n');
        out.append("neoforge: ").append(FMLLoader.versionInfo().neoForgeVersion()).append('\n');
        out.append("server: ").append(server.isDedicatedServer() ? "dedicated" : "integrated").append('\n');
        out.append("java: ").append(System.getProperty("java.version")).append(' ').append(System.getProperty("java.vendor")).append('\n');
        out.append("os: ").append(System.getProperty("os.name")).append(' ').append(System.getProperty("os.version")).append(' ')
                .append(System.getProperty("os.arch")).append('\n');
        Runtime runtime = Runtime.getRuntime();
        out.append("cpus: ").append(runtime.availableProcessors()).append('\n');
        out.append(String.format(Locale.ROOT, "memory: %d MB max, %d MB in use%n", runtime.maxMemory() >> 20, (runtime.totalMemory() - runtime.freeMemory()) >> 20));
        double mspt = server.getAverageTickTimeNanos() / 1.0e6;
        double rate = server.tickRateManager().tickrate();
        out.append(String.format(Locale.ROOT, "tps: %.2f%nmspt: %.2f%n", mspt <= 0.0 ? rate : Math.min(rate, 1000.0 / mspt), mspt));
        out.append("players: ").append(server.getPlayerCount()).append(" of ").append(server.getMaxPlayers()).append('\n');
        out.append("recording: ").append(PlaytestRecorder.recording() ? PlaytestRecorder.folder() : "no").append('\n');
        out.append("mods:\n");
        ModList.get().getMods().stream()
                .sorted(Comparator.comparing(IModInfo::getModId))
                .forEach(mod -> out.append("  ").append(mod.getModId()).append(' ').append(mod.getVersion()).append('\n'));
        return out.toString();
    }
}
