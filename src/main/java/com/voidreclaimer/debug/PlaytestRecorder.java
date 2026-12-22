package com.voidreclaimer.debug;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.BodyCrashEvent;
import com.voidreclaimer.api.event.BodyDockEvent;
import com.voidreclaimer.api.event.BodyHoldEvent;
import com.voidreclaimer.api.event.ShipDockedEvent;
import com.voidreclaimer.api.event.ShipUndockedEvent;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.space.hold.ReleaseGrace;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The play-test recorder, {@code /void_reclaimer debug record start|stop|status|mark <text>} (and {@code bundle}, {@link PlaytestServerBundle}) (the owner's multiplayer play test of
 * 2026-12-12/13): while it runs, the server writes {@code <server dir>/void_reclaimer/playtest/<YYYYMMDD-HHMMSS>/samples.csv}, one row per
 * online player per second ({@link PlaytestFormat#HEADER}), and {@code events.jsonl}, one line per moment worth a look (start, stop, join,
 * leave with why, hold, release, pullback, grace, teleport, death, respawn, dimension, mark, crash, dock, undock, climb, ship_docked,
 * ship_undocked). Both are flushed every second, so a crash keeps all but the last second. {@code tools/playtest_report.py} sums a recording up.
 *
 * <p>No disk on the server thread (the owner, 2026-12-11): a tick only builds the second's rows and any event lines and hands them to
 * {@link PlaytestWriter}, whose own daemon thread opens the folder and does every write and flush; a stop drains it with a bounded wait
 * ({@link #DRAIN_MS}). The per-tick cost with a recording running is two clock reads; the rows are built once a second.
 *
 * <p>Read only: it changes no save, sends no packet and changes no rule; with no recording running every listener returns at once. It
 * starts by command, or at server start when the JVM runs with {@code -Dvoid_reclaimer.record=true}, and stops with the server.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class PlaytestRecorder {
    /** The JVM system property that starts a recording as the server starts. */
    public static final String PROPERTY = "void_reclaimer.record";
    /** The most a stop waits for the writer to drain its queue. */
    public static final long DRAIN_MS = 2000L;
    /** The most stack frames a teleport's cause is read from: a command's own call sits well within it. */
    private static final int MAX_FRAMES = 96;

    /** One running recording. */
    private static final class Recording {
        final MinecraftServer server;
        final Path folder;
        final PlaytestWriter writer;
        final PlaytestSampler sampler;
        final long startMs;
        final Map<UUID, Long> pullbacks = new HashMap<>();
        final Set<String> players = new LinkedHashSet<>();
        final List<ServerPlayer> releases = new ArrayList<>();
        /** The ship Sable tracked each player on at the last tick, empty for none ({@code sable_track} lines). */
        final Map<UUID, String> tracking = new HashMap<>();
        /** Why each closing connection ends, from its {@code onDisconnect} until that player's leave line takes it. */
        final Map<UUID, Component> leaving = new HashMap<>();
        long rows;
        long lines;

        Recording(MinecraftServer server, Path folder) {
            this.server = server;
            this.folder = folder;
            this.writer = new PlaytestWriter(PlaytestWriter.files(folder, PlaytestFormat.HEADER));
            this.sampler = new PlaytestSampler(server.getTickCount(), System.nanoTime());
            this.startMs = System.currentTimeMillis();
        }
    }

    @Nullable
    private static Recording running;
    /** The folders this server has started, so two starts in one second get two folders without asking the disk. */
    private static final Set<String> STARTED = new java.util.HashSet<>();

    private PlaytestRecorder() {}

    /** The {@code record} node under {@code debug}. */
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("record")
                .then(Commands.literal("start").executes(ctx -> reply(ctx.getSource(), start(ctx.getSource().getServer(), ctx.getSource().getTextName()))))
                .then(Commands.literal("stop").executes(ctx -> reply(ctx.getSource(), stopAndBundle(ctx.getSource().getServer(), "command", false,
                        line -> ctx.getSource().getServer().execute(() -> ctx.getSource().sendSuccess(() -> line, false))))))
                .then(Commands.literal("status").executes(ctx -> reply(ctx.getSource(), status())))
                .then(PlaytestServerBundle.node())
                .then(Commands.literal("mark")
                        .then(Commands.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> reply(ctx.getSource(), mark(ctx.getSource().getTextName(), StringArgumentType.getString(ctx, "text"))))));
    }

    private static int reply(CommandSourceStack source, List<String> lines) {
        for (String line : lines) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return 1;
    }

    /** Whether a recording runs. */
    public static boolean recording() {
        return running != null;
    }

    /** The running recording's folder, or null. */
    @Nullable
    public static Path folder() {
        Recording recording = running;
        return recording == null ? null : recording.folder;
    }

    /** Starts a recording in a new folder under the server's own directory; {@code by} is who asked. */
    public static List<String> start(MinecraftServer server, String by) {
        if (running != null) {
            return List.of("Already recording to " + running.folder + ".");
        }
        Path base = server.getServerDirectory().resolve(VoidReclaimer.MOD_ID).resolve("playtest");
        String stamp = PlaytestFormat.folder(LocalDateTime.now());
        String name = stamp;
        for (int n = 2; !STARTED.add(name); n++) {
            name = stamp + "-" + n;
        }
        Path folder = base.resolve(name);
        running = new Recording(server, folder);
        List<String> online = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            online.add(player.getGameProfile().getName());
            running.players.add(player.getGameProfile().getName());
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("by", by);
        data.put("folder", folder.toString());
        data.put("online", String.join(" ", online));
        write("", "start", data);
        flush();
        VoidReclaimer.LOGGER.info("Play-test recorder started: {}", folder);
        return List.of("Recording to " + folder + " (" + online.size() + " online). Stop with /void_reclaimer debug record stop.");
    }

    /** Stops the recording and closes its files; {@code reason} goes in the stop line. */
    public static List<String> stop(String reason) {
        Recording recording = running;
        if (recording == null) {
            return List.of("Not recording.");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("reason", reason);
        data.put("rows", recording.rows);
        data.put("seconds", (System.currentTimeMillis() - recording.startMs) / 1000L);
        write("", "stop", data);
        running = null;
        boolean drained = recording.writer.close(DRAIN_MS);
        if (!drained) {
            VoidReclaimer.LOGGER.warn("Play-test recorder: {} lines still waiting after {} ms", recording.writer.waiting(), DRAIN_MS);
        }
        String error = recording.writer.error();
        if (error != null) {
            return List.of("Stopped, but writing failed: " + error + " (" + recording.folder + ").");
        }
        VoidReclaimer.LOGGER.info("Play-test recorder stopped: {} ({} rows)", recording.folder, recording.rows);
        return List.of("Stopped. " + recording.rows + " rows and " + recording.lines + " events in " + recording.folder + ".");
    }

    /**
     * {@link #stop}, then, when the JVM runs with {@code -D}{@link #PROPERTY} and a recording was running, the operator's server bundle
     * ({@link PlaytestServerBundle#auto}); {@code wait} on the server's stop. With nothing recording no bundle is made, so a stop command
     * followed by the server's stop makes one.
     */
    public static List<String> stopAndBundle(MinecraftServer server, String reason, boolean wait, Consumer<Component> done) {
        boolean was = running != null;
        List<String> lines = new ArrayList<>(stop(reason));
        if (was && Boolean.getBoolean(PROPERTY)) {
            lines.add(PlaytestServerBundle.auto(server, wait, done));
        }
        return lines;
    }

    /** The folder, the rows and events written and the players seen. */
    public static List<String> status() {
        Recording recording = running;
        if (recording == null) {
            return List.of("Not recording. Start with /void_reclaimer debug record start.");
        }
        long seconds = (System.currentTimeMillis() - recording.startMs) / 1000L;
        String error = recording.writer.error();
        return List.of("Recording to " + recording.folder + " for " + seconds + " s: " + recording.rows + " rows, " + recording.lines + " events"
                        + (error == null ? "." : "; WRITING FAILED: " + error),
                "  players seen: " + (recording.players.isEmpty() ? "none" : String.join(", ", recording.players)) + "; online now: "
                        + recording.server.getPlayerList().getPlayerCount());
    }

    /** A mark line with {@code text}, from {@code by}. */
    public static List<String> mark(String by, String text) {
        if (running == null) {
            return List.of("Not recording: start with /void_reclaimer debug record start first.");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("text", text);
        data.put("by", by);
        write(by, "mark", data);
        flush();
        return List.of("Marked: " + text);
    }

    /**
     * One of vanilla's own pull backs of {@code player} ({@code mixin/VanillaPullBackCountMixin}, the same spot {@code debug speedcheck}
     * counts at): counted for the {@code pullbacks} column and written as a line. Returns at once with no recording running.
     */
    public static void pullBack(ServerPlayer player, boolean tooQuick, double gap, boolean held, long sinceLetGo) {
        Recording recording = running;
        if (recording == null) {
            return;
        }
        recording.pullbacks.merge(player.getUUID(), 1L, Long::sum);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("kind", tooQuick ? "moved_too_quickly" : "moved_wrongly");
        data.put("gap", gap);
        data.put("held", held);
        data.put("since_let_go_ticks", sinceLetGo);
        data.put("total", recording.pullbacks.get(player.getUUID()));
        write(name(player), "pullback", data);
    }

    /**
     * The let-go grace was asked about a packet of {@code player} that vanilla would pull back as "moved too quickly" ({@code Holds.inReleaseGrace},
     * only after a let-go since login, or once Sable has carried the player on a ship): a {@code grace} line with the gap, the frame's carry
     * at the let-go in blocks a tick, the slack, the ticks since the let-go, whether it was spared, why ({@code ReleaseGrace.why}) and
     * {@code after}, what opened it: {@code let_go}, or {@code ship_leave} ({@code space.hold.ShipLeave}: the carry and the ticks are then
     * the ship's at Sable's last tick carrying the player). Read only: the decision {@code spared} was taken
     * before and is only written down. Returns at once with no recording running.
     */
    public static void grace(ServerPlayer player, ReleaseGrace.Mark mark, long now, Vec3 gap, double slack, boolean spared, String after) {
        if (running == null) {
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("gap", gap.length());
        data.put("carry_bpt", mark.carry().length());
        data.put("slack", slack);
        data.put("since_let_go_ticks", now - mark.at());
        data.put("spared", spared);
        data.put("why", ReleaseGrace.why(mark, now, gap, slack));
        // What opened the grace: the server's let-go ("let_go", and since_let_go_ticks counts from it) or Sable's last tick carrying the
        // player on a ship ("ship_leave", counted from that tick; space.hold.ShipLeave).
        data.put("after", after);
        write(name(player), "grace", data);
    }

    /**
     * The server is about to move {@code player} to {@code x y z} ({@code mixin/PlaytestTeleportMixin}, at the head of the connection's
     * {@code teleport}, which every server-side move of a player goes through): a {@code teleport} line with where from, where to and the
     * cause read from the call's stack ({@link PlaytestTeleports}), so the report does not count a {@code /tp} as a lag snap. Vanilla's own
     * pull backs and a join are left out, and so is a move that goes nowhere (a wake, a mount). Returns at once with no recording running; the stack is read only then.
     */
    public static void teleport(ServerPlayer player, double x, double y, double z) {
        Recording recording = running;
        if (recording == null) {
            return;
        }
        List<PlaytestTeleports.Frame> frames = StackWalker.getInstance().walk(stream -> stream.limit(MAX_FRAMES)
                .map(frame -> new PlaytestTeleports.Frame(frame.getClassName(), frame.getMethodName())).toList());
        PlaytestTeleports.Cause cause = PlaytestTeleports.of(frames);
        if (cause == null) {
            return;
        }
        String dim = player.level().dimension().location().toString();
        // In a respawn the connection still holds the old body, so its place is where the player died.
        double fromX = player.getX();
        double fromY = player.getY();
        double fromZ = player.getZ();
        double distance = Math.sqrt((x - fromX) * (x - fromX) + (y - fromY) * (y - fromY) + (z - fromZ) * (z - fromZ));
        if (distance < 0.01) {
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("cause", cause.cause());
        data.put("site", cause.site());
        data.put("dim", dim);
        data.put("from", PlaytestFormat.fixed(fromX, 2) + " " + PlaytestFormat.fixed(fromY, 2) + " " + PlaytestFormat.fixed(fromZ, 2));
        data.put("to", PlaytestFormat.fixed(x, 2) + " " + PlaytestFormat.fixed(y, 2) + " " + PlaytestFormat.fixed(z, 2));
        data.put("distance", distance);
        write(name(player), "teleport", data);
    }

    /**
     * {@code player}'s connection is ending for {@code reason}, the text the player reads ({@code mixin/PlaytestDisconnectMixin}, at the head
     * of the connection's {@code onDisconnect}, just before the logout event): kept for that player's {@code leave} line. Returns at once
     * with no recording running.
     */
    public static void disconnect(ServerPlayer player, Component reason) {
        Recording recording = running;
        if (recording != null && reason != null) {
            recording.leaving.put(player.getUUID(), reason);
        }
    }

    /** A leave line's reason fields: the text as the player reads it and, for a translated one, its key; none for no reason known. */
    static void putReason(Map<String, Object> data, @Nullable Component reason) {
        if (reason == null) {
            return;
        }
        data.put("reason", reason.getString());
        data.put("reason_key", reason.getContents() instanceof TranslatableContents translated ? translated.getKey() : "");
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        if (Boolean.getBoolean(PROPERTY)) {
            start(event.getServer(), "-D" + PROPERTY);
        }
    }

    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        try {
            stopAndBundle(event.getServer(), "server stop", true, line -> {});
            PlaytestServerBundle.await(PlaytestServerBundle.STOP_WAIT_MS);
        } catch (RuntimeException e) {
            VoidReclaimer.LOGGER.warn("[playtest] stopping the recording with the server failed", e);
        }
    }

    @SubscribeEvent
    static void onTickStart(ServerTickEvent.Pre event) {
        Recording recording = running;
        if (recording != null) {
            recording.sampler.tickStart(System.nanoTime());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onTickEnd(ServerTickEvent.Post event) {
        Recording recording = running;
        if (recording == null) {
            return;
        }
        long now = System.nanoTime();
        recording.sampler.tickEnd(now);
        if (!recording.releases.isEmpty()) {
            // A let-go sets the body's carried speed after the event: read it once the tick is done.
            for (ServerPlayer player : recording.releases) {
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("speed_bps", player.getDeltaMovement().length() * 20.0);
                data.put("pos", position(player));
                // Its velocity in blocks a second, for the report to set the client's own let-go beside (report-letgo-motion).
                Vec3 v = player.getDeltaMovement().scale(20.0);
                data.put("vel", PlaytestFormat.fixed(v.x, 2) + " " + PlaytestFormat.fixed(v.y, 2) + " " + PlaytestFormat.fixed(v.z, 2));
                write(name(player), "release", data);
            }
            recording.releases.clear();
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            // Sable carries a player it tracks on a ship by the ship's pose and turns vanilla's "moved too quickly" off meanwhile: a line
            // each time that starts, ends or changes ship (record-sable-track), to set beside a pull back.
            var ship = dev.ryanhcode.sable.Sable.HELPER.getTrackingSubLevel(player);
            String track = ship == null ? "" : ship.getUniqueId().toString();
            if (PlaytestFormat.trackChanged(recording.tracking.put(player.getUUID(), track), track)) {
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("ship", track);
                data.put("pos", position(player));
                write(name(player), "sable_track", data);
            }
        }
        long tick = event.getServer().getTickCount();
        if (!recording.sampler.due(tick)) {
            return;
        }
        if (recording.writer.error() != null) {
            VoidReclaimer.LOGGER.error("Play-test recorder stopped: writing {} failed", recording.folder);
            stop("write failed");
            return;
        }
        PlaytestSampler.Second second = recording.sampler.second(now);
        long ms = System.currentTimeMillis();
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            String dim = player.level().dimension().location().toString();
            double speed = recording.sampler.speed(player.getUUID(), dim, player.getX(), player.getY(), player.getZ(), tick);
            recording.players.add(name(player));
            PlaytestFormat.Row row = new PlaytestFormat.Row(ms, tick, name(player), dim, player.getX(), player.getY(), player.getZ(), speed,
                    Handling.of(player).maxSpeed() * 20.0, Holds.isHeld(player), vessel(player),
                    recording.pullbacks.getOrDefault(player.getUUID(), 0L), player.connection.latency(), second.tps(), second.mspt(),
                    riding(player));
            recording.writer.sample(PlaytestFormat.row(row));
            recording.rows++;
        }
        flush();
    }

    @SubscribeEvent
    static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (running != null && event.getEntity() instanceof ServerPlayer player) {
            running.players.add(name(player));
            write(name(player), "join", place(player));
        }
    }

    @SubscribeEvent
    static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (running != null && event.getEntity() instanceof ServerPlayer player) {
            running.sampler.forget(player.getUUID());
            Map<String, Object> data = place(player);
            putReason(data, running.leaving.remove(player.getUUID()));
            write(name(player), "leave", data);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (running != null && event.getEntity() instanceof ServerPlayer player && !event.isCanceled()) {
            Map<String, Object> data = place(player);
            data.put("cause", event.getSource().getMsgId());
            write(name(player), "death", data);
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (running != null && event.getEntity() instanceof ServerPlayer player) {
            Map<String, Object> data = place(player);
            data.put("end_conquered", event.isEndConquered());
            write(name(player), "respawn", data);
        }
    }

    @SubscribeEvent
    static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (running != null && event.getEntity() instanceof ServerPlayer player) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("from", event.getFrom().location().toString());
            data.put("to", event.getTo().location().toString());
            write(name(player), "dimension", data);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onHold(BodyHoldEvent.Enter event) {
        if (running != null && event.getEntity() instanceof ServerPlayer player && !event.isCanceled()) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("frame", frame(event.getShip()));
            data.put("up", event.getUp().getSerializedName());
            data.put("speed_bps", player.getDeltaMovement().length() * 20.0);
            data.put("pos", position(player));
            write(name(player), "hold", data);
        }
    }

    @SubscribeEvent
    static void onRelease(BodyHoldEvent.Leave event) {
        if (running != null && event.getEntity() instanceof ServerPlayer player && !running.releases.contains(player)) {
            running.releases.add(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onCrash(BodyCrashEvent event) {
        if (running != null && !event.isCanceled()) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("speed", event.getSpeed());
            data.put("damage", (double) event.getDamage());
            data.put("breaks_blocks", event.breaksBlocks());
            write(name(event.getPlayer()), "crash", data);
        }
    }

    @SubscribeEvent
    static void onDocked(BodyDockEvent.Docked event) {
        if (running != null) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("frame", frame(event.getFrame()));
            write(name(event.getPlayer()), "dock", data);
        }
    }

    @SubscribeEvent
    static void onSwapped(com.voidreclaimer.api.event.BodySwapEvent.Swapped event) {
        if (running != null) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("entered", frame(event.getEntered()));
            data.put("left", frame(event.getLeft()));
            write(name(event.getPlayer()), "climb", data);
        }
    }

    @SubscribeEvent
    static void onUndocked(BodyDockEvent.Undocked event) {
        if (running != null) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("frame", frame(event.getFrame()));
            data.put("wrecked", event.isWrecked());
            write(name(event.getPlayer()), "undock", data);
        }
    }

    @SubscribeEvent
    static void onShipDocked(ShipDockedEvent event) {
        if (running != null) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("vessel", event.getVessel().toString());
            data.put("name", event.getName());
            data.put("station", event.getStation().toString());
            write("", "ship_docked", data);
        }
    }

    @SubscribeEvent
    static void onShipUndocked(ShipUndockedEvent event) {
        if (running != null) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("vessel", event.getVessel().toString());
            data.put("name", event.getName());
            data.put("station", event.getStation() == null ? null : event.getStation().toString());
            write("", "ship_undocked", data);
        }
    }

    private static void write(String player, String type, Map<String, ?> data) {
        Recording recording = running;
        if (recording == null) {
            return;
        }
        recording.writer.event(PlaytestFormat.event(System.currentTimeMillis(), recording.server.getTickCount(), player, type, data));
        recording.lines++;
    }

    private static void flush() {
        Recording recording = running;
        if (recording != null) {
            recording.writer.flush();
        }
    }

    private static String name(ServerPlayer player) {
        return player.getGameProfile().getName();
    }

    /** The type of the entity {@code player} rides at the root (a Helm's seat, whatever the seat rides), empty for none. */
    static String riding(ServerPlayer player) {
        Entity root = player.getRootVehicle();
        return root == player ? "" : BuiltInRegistries.ENTITY_TYPE.getKey(root.getType()).toString();
    }

    /** How far under a standing player's feet {@link #deckUnder} looks for a ship's block, in blocks. */
    static final double DECK_PROBE = 1.25;

    /**
     * The vessel {@code player} goes with, empty for none: the held body's frame ship or deck; else the ship of the Helm it sits at (our code
     * moves the seat, so Sable tracks neither it nor its pilot); else the ship Sable tracks it on; else the ship whose blocks lie just under
     * its feet ({@link #deckUnder}: a player's moves are made on its client, and the server's Sable tracks a player standing on a deck on no
     * ship). Read only.
     */
    public static String vessel(ServerPlayer player) {
        var held = Holds.vesselOf(player);
        if (held != null) {
            return held.getUniqueId().toString();
        }
        if (player.getRootVehicle() instanceof com.voidreclaimer.ship.HelmSeat seat) {
            UUID helm = seat.vesselId();
            if (helm != null) {
                return helm.toString();
            }
        }
        var tracked = dev.ryanhcode.sable.Sable.HELPER.getTrackingOrVehicleSubLevel(player);
        if (tracked != null) {
            return tracked.getUniqueId().toString();
        }
        UUID deck = deckUnder(player);
        return deck == null ? "" : deck.toString();
    }

    /** The id of the ship {@link #deckProbe} finds under {@code entity}'s feet, null for none. */
    @Nullable
    static UUID deckUnder(Entity entity) {
        DeckHit hit = deckProbe(entity);
        return hit == null ? null : hit.ship().getUniqueId();
    }

    /** What {@link #deckProbe} hit: the ship, the block's position in the ship's own coordinates and its state. */
    public record DeckHit(dev.ryanhcode.sable.sublevel.SubLevel ship, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {}

    /**
     * The first ship with a solid block within {@link #DECK_PROBE} blocks under {@code entity}'s feet (under its box's footprint), looked at
     * in each nearby ship's own coordinates, with the block it hit; null for none. Read only, and cheap: a few block reads for each ship whose
     * box meets the probe. Shared by the recorder's {@code vessel} column and {@code debug vessel} ({@link VesselReadout}).
     */
    @Nullable
    public static DeckHit deckProbe(Entity entity) {
        net.minecraft.world.level.Level level = entity.level();
        net.minecraft.world.phys.AABB box = entity.getBoundingBox();
        net.minecraft.world.phys.AABB probe = new net.minecraft.world.phys.AABB(box.minX, box.minY - DECK_PROBE, box.minZ, box.maxX, box.minY + 0.1, box.maxZ);
        for (dev.ryanhcode.sable.companion.SubLevelAccess access : dev.ryanhcode.sable.companion.SableCompanion.INSTANCE.getAllIntersecting(level,
                new dev.ryanhcode.sable.companion.math.BoundingBox3d(probe))) {
            if (!(access instanceof dev.ryanhcode.sable.sublevel.SubLevel ship) || ship.isRemoved()) {
                continue;
            }
            var pose = ship.logicalPose();
            double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
            double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
            for (int corner = 0; corner < 8; corner++) {
                Vec3 at = pose.transformPositionInverse(new Vec3((corner & 1) == 0 ? probe.minX : probe.maxX, (corner & 2) == 0 ? probe.minY : probe.maxY,
                        (corner & 4) == 0 ? probe.minZ : probe.maxZ));
                minX = Math.min(minX, at.x);
                minY = Math.min(minY, at.y);
                minZ = Math.min(minZ, at.z);
                maxX = Math.max(maxX, at.x);
                maxY = Math.max(maxY, at.y);
                maxZ = Math.max(maxZ, at.z);
            }
            for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(net.minecraft.util.Mth.floor(minX), net.minecraft.util.Mth.floor(minY),
                    net.minecraft.util.Mth.floor(minZ), net.minecraft.util.Mth.floor(maxX), net.minecraft.util.Mth.floor(maxY), net.minecraft.util.Mth.floor(maxZ))) {
                net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
                if (!state.getCollisionShape(level, pos).isEmpty()) {
                    return new DeckHit(ship, pos.immutable(), state);
                }
            }
        }
        return null;
    }

    private static String frame(UUID frame) {
        return Holds.isWorld(frame) ? "world" : frame.toString();
    }

    private static Map<String, Object> place(Entity entity) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("dim", entity.level().dimension().location().toString());
        data.put("pos", position(entity));
        return data;
    }

    private static String position(Entity entity) {
        Vec3 pos = entity.position();
        return PlaytestFormat.fixed(pos.x, 2) + " " + PlaytestFormat.fixed(pos.y, 2) + " " + PlaytestFormat.fixed(pos.z, 2);
    }
}
