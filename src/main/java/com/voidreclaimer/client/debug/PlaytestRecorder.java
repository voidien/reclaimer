package com.voidreclaimer.client.debug;

import com.mojang.blaze3d.platform.GlUtil;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.hud.GForceHudLine;
import com.voidreclaimer.client.hud.GForceWarning;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.debug.PlaytestBundle;
import com.voidreclaimer.space.hold.Holds;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/**
 * The play-test recorder's client side ({@code /vrclient record start|stop|status}, {@code /vrclient mark [text]}, the "Mark This Moment"
 * key; the owner's yes of 2026-12-11 for the multiplayer play test): while on, a CSV row a second under
 * <game dir>/void_reclaimer/playtest/STAMP-client.csv (frames, the longest frame, place, speed, hold, the server's corrections, ping) and a
 * JSON line a moment in STAMP-client-events.jsonl (start, stop, mark, correction with its gap, gforce crossing the warning, held, dimension,
 * long_frame), which {@code tools/playtest_report.py} reads beside the server's {@code debug record}. Read only: no packet, no save, no
 * gameplay. The game's threads never touch the disk (the owner, 2026-12-11): a frame only adds its time to the second's numbers
 * ({@link PlaytestSecond}, no allocation), once a second the row is built and queued, and one daemon thread ({@link PlaytestWriter},
 * "void_reclaimer-client-record") opens the files, writes, flushes every {@link #FLUSH_MS} and at each mark so a crash keeps nearly all,
 * and is drained for at most {@link #STOP_WAIT_MS} on stop or on leaving the world. {@code -Dvoid_reclaimer.record=true} starts it on
 * joining any world. The lines: {@link PlaytestLines}.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class PlaytestRecorder {
    /** How often the files are flushed to the disk. */
    static final long FLUSH_MS = 5_000L;
    /** How long a stop waits for the writer thread to drain its queue. */
    static final long STOP_WAIT_MS = 2_000L;
    /** A frame at least this long is an event of its own, a hitch to look for a snap beside. */
    static final double LONG_FRAME_MS = 250.0;
    /** The system property that starts recording on joining a world. */
    public static final String AUTO_START = "void_reclaimer.record";

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT);

    private static PlaytestWriter writer;
    /** A bundle being written; a second {@code record bundle} waits for it. */
    private static final AtomicBoolean BUNDLING = new AtomicBoolean();
    private static Path csvFile;
    private static PlaytestSecond second = new PlaytestSecond();
    private static long startedMs;
    private static long lastFrameNanos = -1L;
    private static int rows;
    private static int marks;
    private static int corrections;
    private static Vec3 lastPos;
    private static Vec3 beforeMove;
    private static boolean movedByServer;
    private static Boolean wasHeld;
    /** The ship Sable tracked the player on at the last tick, empty for none, null before the first ({@code sable_track} lines). */
    private static String lastTrack;
    /** Ticks since this client's last let-go, for its letgo_after lines ({@link PlaytestLines#LETGO_AFTER_TICKS}); -1 when none is followed. */
    private static int sinceLetGo = -1;
    private static String lastDimension;
    private static int lastLevel = GForceWarning.NONE;

    private PlaytestRecorder() {}

    public static boolean running() {
        return writer != null;
    }

    public static LiteralArgumentBuilder<CommandSourceStack> recordCommand() {
        return Commands.literal("record")
                .then(Commands.literal("start").executes(c -> {
                    if (running()) {
                        c.getSource().sendFailure(Component.literal("Already recording to " + shown()));
                        return 0;
                    }
                    String failed = start("command");
                    if (failed != null) {
                        c.getSource().sendFailure(Component.literal("Could not start: " + failed));
                        return 0;
                    }
                    c.getSource().sendSuccess(() -> Component.literal("Recording to " + shown() + " (and its -events.jsonl)"), false);
                    return 1;
                }))
                .then(Commands.literal("stop").executes(c -> {
                    if (!running()) {
                        c.getSource().sendFailure(Component.literal("Not recording."));
                        return 0;
                    }
                    String file = shown();
                    int kept = rows;
                    stop("command");
                    c.getSource().sendSuccess(() -> Component.literal("Stopped: " + kept + " rows in " + file), false);
                    return kept;
                }))
                .then(Commands.literal("status").executes(c -> {
                    String line = running()
                            ? String.format(Locale.ROOT, "Recording for %d s: %d rows, %d marks, %d corrections, to %s",
                                    (System.currentTimeMillis() - startedMs) / 1000L, rows, marks, corrections, shown())
                            : "Not recording.";
                    c.getSource().sendSuccess(() -> Component.literal(line), false);
                    return running() ? rows : 0;
                }))
                .then(Commands.literal("bundle").executes(c -> bundle(c.getSource())));
    }

    /**
     * {@code /vrclient record bundle}: one zip of the recordings, the log, recent crash reports, our config and a system line
     * ({@link PlaytestBundle}), written on its own thread so the game never waits on the disk; the chat line after links its folder.
     */
    private static int bundle(CommandSourceStack source) {
        if (!BUNDLING.compareAndSet(false, true)) {
            source.sendFailure(Component.literal("Already making a bundle."));
            return 0;
        }
        Minecraft mc = Minecraft.getInstance();
        Path game = mc.gameDirectory.toPath();
        String player = mc.player == null ? "" : mc.player.getGameProfile().getName();
        Path zip = PlaytestBundle.freeZip(game.resolve(PlaytestBundle.OUT), PlaytestLines.stamp(LocalDateTime.now()), player);
        String system = systemText(mc, player);
        Map<String, String> texts = Map.of(PlaytestBundle.AR_READOUT, ArCheck.bundleText());
        boolean recording = running();
        source.sendSuccess(() -> Component.literal("Making a bundle" + (recording ? " (still recording: the last few seconds may not be in it)" : "") + "..."), false);
        Thread thread = new Thread(() -> {
            Component line;
            try {
                PlaytestBundle.Result made = PlaytestBundle.write(game, zip, PlaytestBundle.pick(game, System.currentTimeMillis()), system, texts);
                String folder = zip.getParent().toString();
                line = Component.literal(String.format(Locale.ROOT, "Bundle: %d files, %.1f MB%s, in ", made.files(), made.bytes() / 1_048_576.0,
                                made.skipped().isEmpty() ? "" : ", " + made.skipped().size() + " could not be read"))
                        .append(Component.literal(game.relativize(zip).toString().replace('\\', '/')).withStyle(style -> style.withUnderlined(true)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_FILE, folder))))
                        .append(Component.literal(". Send that file."));
                VoidReclaimer.LOGGER.info("[playtest] bundle: {} files, {} bytes, in {}", made.files(), made.bytes(), zip);
            } catch (IOException | RuntimeException e) {
                line = Component.literal("Could not make the bundle: " + e).withStyle(ChatFormatting.RED);
                VoidReclaimer.LOGGER.warn("[playtest] bundle failed", e);
            } finally {
                BUNDLING.set(false);
            }
            Component said = line;
            mc.execute(() -> {
                if (mc.player != null) {
                    mc.player.displayClientMessage(said, false);
                }
            });
        }, "void_reclaimer-bundle");
        thread.setDaemon(true);
        thread.start();
        return 1;
    }

    /** The bundle's system.txt, read on the game thread: game, mod and Java versions, OS, CPU, GPU, memory, the server kind, the mods loaded. */
    private static String systemText(Minecraft mc, String player) {
        StringBuilder out = new StringBuilder();
        out.append("player: ").append(player).append('\n');
        out.append("made: ").append(LocalDateTime.now()).append('\n');
        out.append("minecraft: ").append(SharedConstants.getCurrentVersion().getName()).append('\n');
        out.append("server: ").append(mc.isLocalServer() ? "integrated" : mc.getConnection() != null ? "remote" : "none").append('\n');
        out.append("java: ").append(System.getProperty("java.version")).append(' ').append(System.getProperty("java.vendor")).append('\n');
        out.append("os: ").append(System.getProperty("os.name")).append(' ').append(System.getProperty("os.version")).append(' ')
                .append(System.getProperty("os.arch")).append('\n');
        out.append("cpu: ").append(GlUtil.getCpuInfo()).append('\n');
        out.append("gpu: ").append(GlUtil.getRenderer()).append(" (").append(GlUtil.getVendor()).append(", ").append(GlUtil.getOpenGLVersion()).append(")\n");
        Runtime runtime = Runtime.getRuntime();
        out.append(String.format(Locale.ROOT, "memory: %d MB max, %d MB in use%n", runtime.maxMemory() >> 20, (runtime.totalMemory() - runtime.freeMemory()) >> 20));
        out.append("mods:\n");
        ModList.get().getMods().stream()
                .sorted(java.util.Comparator.comparing(IModInfo::getModId))
                .forEach(mod -> out.append("  ").append(mod.getModId()).append(' ').append(mod.getVersion()).append('\n'));
        return out.toString();
    }

    public static LiteralArgumentBuilder<CommandSourceStack> markCommand() {
        return Commands.literal("mark")
                .executes(c -> markFromCommand(c.getSource(), ""))
                .then(Commands.argument("text", StringArgumentType.greedyString())
                        .executes(c -> markFromCommand(c.getSource(), StringArgumentType.getString(c, "text"))));
    }

    private static int markFromCommand(CommandSourceStack source, String text) {
        boolean started = !running();
        if (started && start("mark") != null) {
            source.sendFailure(Component.literal("Could not start recording for the mark."));
            return 0;
        }
        String when = mark(text);
        source.sendSuccess(() -> Component.literal("Marked at " + when + (started ? "; recording started, to " + shown() : "")), false);
        return 1;
    }

    /** Opens both files and writes the header and the start event; null when it worked, else why not. */
    static String start(String how) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return "no player in a world";
        }
        String stamp = PlaytestLines.stamp(LocalDateTime.now());
        Path dir = mc.gameDirectory.toPath().resolve("void_reclaimer").resolve("playtest");
        csvFile = dir.resolve(PlaytestLines.csvName(stamp));
        Path csvPath = csvFile;
        Path eventsPath = dir.resolve(PlaytestLines.eventsName(stamp));
        // Opened on the writer thread, as everything that touches the disk is.
        writer = new PlaytestWriter(() -> open(dir, csvPath), () -> open(dir, eventsPath), FLUSH_MS);
        second = new PlaytestSecond();
        startedMs = System.currentTimeMillis();
        rows = 0;
        marks = 0;
        corrections = 0;
        lastPos = null;
        beforeMove = null;
        movedByServer = false;
        wasHeld = null;
        lastTrack = null;
        sinceLetGo = -1;
        lastDimension = player.level().dimension().location().toString();
        lastLevel = GForceHudLine.level();
        writer.csv(PlaytestLines.HEADER);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("how", how);
        data.put("server", mc.isLocalServer() ? "integrated" : "remote");
        data.put("dimension", lastDimension);
        data.put("x", player.getX());
        data.put("y", player.getY());
        data.put("z", player.getZ());
        event("start", data);
        VoidReclaimer.LOGGER.info("[playtest] recording to {}", csvFile);
        return null;
    }

    /** Writes the stop event and closes both files; nothing when not recording. */
    static void stop(String why) {
        if (!running()) {
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("why", why);
        data.put("rows", rows);
        data.put("marks", marks);
        data.put("corrections", corrections);
        event("stop", data);
        PlaytestWriter ending = writer;
        writer = null;
        boolean drained = ending.finish(STOP_WAIT_MS);
        VoidReclaimer.LOGGER.info("[playtest] stopped ({}): {} rows in {}{}", why, rows, csvFile, drained ? "" : "; the writer had not drained in 2 s");
        if (ending.failure() != null) {
            VoidReclaimer.LOGGER.warn("[playtest] the writer failed: {}", ending.failure());
        }
    }

    /** On the writer thread: the folder made, the file opened. */
    private static Writer open(Path dir, Path file) {
        try {
            Files.createDirectories(dir);
            return Files.newBufferedWriter(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Writes a mark, flushed at once; gives the wall clock it was written at. */
    static String mark(String text) {
        marks++;
        event("mark", Map.of("text", text));
        writer.flushSoon();
        return LocalTime.now().format(CLOCK);
    }

    /** At the head of the client's handling of the server's position packet, on the main thread's pass. */
    public static void beforeServerMove() {
        Minecraft mc = Minecraft.getInstance();
        if (running() && mc.isSameThread() && mc.player != null) {
            beforeMove = mc.player.position();
        }
    }

    /** At its tail: the server put the body somewhere; how far from where it was is the correction's gap. */
    public static void afterServerMove() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (!running() || player == null || beforeMove == null) {
            return;
        }
        Vec3 now = player.position();
        corrections++;
        second.correction();
        movedByServer = true;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("gap", beforeMove.distanceTo(now));
        data.put("from_x", beforeMove.x);
        data.put("from_y", beforeMove.y);
        data.put("from_z", beforeMove.z);
        data.put("x", now.x);
        data.put("y", now.y);
        data.put("z", now.z);
        data.put("held", Holds.isHeld(player));
        event("correction", data);
        beforeMove = null;
    }

    @SubscribeEvent
    static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        if (Boolean.getBoolean(AUTO_START) && !running()) {
            // The player object is set by now; the first tick's position comes after.
            String failed = start("auto");
            if (failed != null) {
                VoidReclaimer.LOGGER.warn("[playtest] could not start on joining: {}", failed);
            }
        }
    }

    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        boolean recorded = running();
        stop("left the world");
        if (PlaytestLines.bundleOnLeave(Boolean.getBoolean(AUTO_START), recorded)) {
            bundleOnLeave();
        }
    }

    /**
     * With {@code -Dvoid_reclaimer.record=true}, leaving a world (quitting, a kick, the server going away) makes the same zip as
     * {@code /vrclient record bundle}, so a tester who forgets the command still has one to send. It is written here, on the game
     * thread, while the game leaves: a thread of its own could be cut off half-written when the game quits. Its path goes to the
     * log ({@code [playtest] bundle on leaving the world:}); there is no chat to say it in.
     */
    private static void bundleOnLeave() {
        if (!BUNDLING.compareAndSet(false, true)) {
            VoidReclaimer.LOGGER.info("[playtest] left the world while a bundle was being made: no second one");
            return;
        }
        try {
            Minecraft mc = Minecraft.getInstance();
            Path game = mc.gameDirectory.toPath();
            String player = mc.getUser().getName();
            Path zip = PlaytestBundle.freeZip(game.resolve(PlaytestBundle.OUT), PlaytestLines.stamp(LocalDateTime.now()), player);
            PlaytestBundle.Result made = PlaytestBundle.write(game, zip, PlaytestBundle.pick(game, System.currentTimeMillis()), systemText(mc, player),
                    Map.of(PlaytestBundle.AR_READOUT, ArCheck.bundleText()));
            VoidReclaimer.LOGGER.info("[playtest] bundle on leaving the world: {} files, {} bytes, in {}", made.files(), made.bytes(), zip);
        } catch (IOException | RuntimeException e) {
            VoidReclaimer.LOGGER.warn("[playtest] bundle on leaving the world failed", e);
        } finally {
            BUNDLING.set(false);
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick();
        FrameCost.end(FrameCost.PLAYTEST_RECORDER_TICK, started);
    }

    private static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        while (ModKeyMappings.MARK_MOMENT.consumeClick()) {
            markFromKey(mc);
        }
        LocalPlayer player = mc.player;
        if (!running() || player == null) {
            return;
        }
        Vec3 pos = player.position();
        if (lastPos != null && !movedByServer && !mc.isPaused()) {
            second.moved(pos.distanceTo(lastPos));
        }
        lastPos = pos;
        movedByServer = false;
        boolean held = Holds.isHeld(player);
        if (wasHeld != null && held != wasHeld) {
            Vec3 v = player.getDeltaMovement();
            event("held", PlaytestLines.heldData(held, pos.x, pos.y, pos.z, v.x, v.y, v.z));
            sinceLetGo = held ? -1 : 0;
        } else if (sinceLetGo >= 0) {
            sinceLetGo++;
            if (PlaytestLines.letGoAfter(sinceLetGo)) {
                Vec3 v = player.getDeltaMovement();
                Map<String, Object> data = PlaytestLines.heldData(false, pos.x, pos.y, pos.z, v.x, v.y, v.z);
                data.remove("held");
                data.put("ticks", sinceLetGo);
                event("letgo_after", data);
            }
            if (sinceLetGo >= PlaytestLines.LETGO_AFTER_TICKS[PlaytestLines.LETGO_AFTER_TICKS.length - 1]) {
                sinceLetGo = -1;
            }
        }
        wasHeld = held;
        // Sable carrying the player on a ship by this client's copy of its pose (record-sable-track): each start, end or change of ship.
        var ship = dev.ryanhcode.sable.Sable.HELPER.getTrackingSubLevel(player);
        String track = ship == null ? "" : ship.getUniqueId().toString();
        if (com.voidreclaimer.debug.PlaytestFormat.trackChanged(lastTrack, track)) {
            Vec3 v = player.getDeltaMovement();
            Map<String, Object> data = PlaytestLines.heldData(held, pos.x, pos.y, pos.z, v.x, v.y, v.z);
            data.put("ship", track);
            event("sable_track", data);
        }
        lastTrack = track;
        String dimension = player.level().dimension().location().toString();
        if (!dimension.equals(lastDimension)) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("from", lastDimension);
            data.put("to", dimension);
            event("dimension", data);
            lastDimension = dimension;
            lastPos = null;
        }
        int level = GForceHudLine.level();
        if (level > lastLevel) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("g", GForceHudLine.reading());
            data.put("level", level == GForceWarning.CRITICAL ? "critical" : "caution");
            event("gforce", data);
        }
        lastLevel = level;
    }

    private static void markFromKey(Minecraft mc) {
        if (mc.player == null) {
            return;
        }
        boolean started = !running();
        if (started && start("mark key") != null) {
            return;
        }
        String when = mark("");
        mc.player.displayClientMessage(Component.translatable(started ? "message.void_reclaimer.playtest_mark_started" : "message.void_reclaimer.playtest_mark",
                when).withStyle(ChatFormatting.AQUA), true);
    }

    @SubscribeEvent
    static void onFrame(RenderFrameEvent.Post event) {
        long started = FrameCost.start();
        frame();
        FrameCost.end(FrameCost.PLAYTEST_RECORDER_FRAME_END, started);
    }

    /** Per frame only the time goes into the second; once a second the row is built and queued for the writer thread. */
    private static void frame() {
        long now = System.nanoTime();
        long gap = lastFrameNanos < 0L ? 0L : now - lastFrameNanos;
        lastFrameNanos = now;
        if (!running()) {
            return;
        }
        second.frame(now);
        if (gap / 1_000_000.0 >= LONG_FRAME_MS) {
            event("long_frame", Map.of("ms", gap / 1_000_000.0));
        }
        if (second.due(now)) {
            PlaytestSecond.Numbers numbers = second.close(now);
            LocalPlayer player = Minecraft.getInstance().player;
            if (writer.failure() != null) {
                VoidReclaimer.LOGGER.warn("[playtest] the writer failed ({}); stopping", writer.failure());
                stop("the writer failed");
                return;
            }
            if (player != null) {
                writer.csv(PlaytestLines.row(System.currentTimeMillis(), player.getGameProfile().getName(), numbers, player.getX(), player.getY(),
                        player.getZ(), Holds.isHeld(player), ping(player)));
                rows++;
            }
        }
    }

    private static int ping(LocalPlayer player) {
        PlayerInfo info = player.connection.getPlayerInfo(player.getUUID());
        return info == null ? -1 : info.getLatency();
    }

    private static void event(String type, Map<String, ?> data) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        String name = player == null ? "" : player.getGameProfile().getName();
        long tick = mc.level == null ? -1L : mc.level.getGameTime();
        if (writer == null) {
            return;
        }
        writer.event(PlaytestLines.event(System.currentTimeMillis(), tick, name, type, data));
    }

    /** The CSV's path under the game folder, as the player is told it. */
    private static String shown() {
        Path game = Minecraft.getInstance().gameDirectory.toPath();
        return csvFile == null ? "?" : game.relativize(csvFile).toString();
    }
}
