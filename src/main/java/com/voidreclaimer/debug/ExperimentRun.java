package com.voidreclaimer.debug;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * Runs an {@link Experiment} ({@code debug experiment NAME}, plan n1207a-physics-tools): puts its snapshot back
 * ({@link WorldSnapshot#restore}), gives its pushes once the vessels can take a speed, watches every vessel in the snapshot's cube and
 * every player it saved for the experiment's ticks, then reports the numbers and each expectation's verdict ({@link ExperimentRecord}),
 * also to {@code NAME.result.txt} beside the file, so two runs can be compared. Debug only: dev runs, like the snapshot it starts from.
 */
public final class ExperimentRun {
    /** Ticks after the restore before the pushes: a speed given in the tick a vessel is teleported or assembled is lost. */
    static final int PUSH_TICKS = 3;

    private ExperimentRun() {}

    /** The folder experiments are kept in: {@code void_reclaimer/experiments} in the world's own folder. */
    public static Path folder(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve(VoidReclaimer.MOD_ID).resolve("experiments").normalize();
    }

    /** The file of experiment {@code name} with {@code ending} ({@code .json}, {@code .result.txt}); the name is checked first. */
    public static Path file(MinecraftServer server, String name, String ending) throws IOException {
        Path folder = folder(server);
        Path path = folder.resolve(name + ending).normalize();
        if (!path.startsWith(folder)) {
            throw new IOException("an experiment's name left its folder: " + name);
        }
        return path;
    }

    /** The names of the experiments kept for this world, sorted. */
    public static List<String> names(MinecraftServer server) {
        Path folder = folder(server);
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(path -> path.getFileName().toString()).filter(file -> file.endsWith(".json"))
                    .map(file -> file.substring(0, file.length() - 5)).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** Reads experiment {@code name}, or null when there is no such file; a file that is wrong throws, saying what is wrong. */
    @Nullable
    public static Experiment read(MinecraftServer server, String name) throws IOException {
        Path path = file(server, name, ".json");
        if (!Files.isRegularFile(path)) {
            return null;
        }
        try (Reader in = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            var json = JsonParser.parseReader(in);
            if (!json.isJsonObject()) {
                throw new IllegalArgumentException("the file holds no object");
            }
            return Experiment.parse(json.getAsJsonObject());
        } catch (JsonParseException e) {
            throw new IllegalArgumentException("it is not JSON: " + e.getMessage());
        }
    }

    /** Writes {@code json} as experiment {@code name}, over one of that name (for a test, or a tool that writes them). */
    public static void write(MinecraftServer server, String name, JsonObject json) throws IOException {
        Path path = file(server, name, ".json");
        Files.createDirectories(path.getParent());
        Files.writeString(path, json.toString(), StandardCharsets.UTF_8);
    }

    /**
     * Runs {@code experiment} as {@code name}; {@code done} gets the report's lines once the watch ends. Returns why it cannot start (no such
     * snapshot, or one of a dimension this world has not), or null when it has.
     */
    @Nullable
    public static String run(MinecraftServer server, String name, Experiment experiment, Consumer<List<String>> done) throws IOException {
        WorldSnapshot.Snapshot snapshot = WorldSnapshot.read(server, experiment.snapshot());
        if (snapshot == null) {
            return "Experiment " + name + " starts from snapshot " + experiment.snapshot() + ", which there is not: " + WorldSnapshot.names(server);
        }
        ServerLevel level = server.getLevel(snapshot.dimension());
        if (level == null) {
            return "Snapshot " + experiment.snapshot() + " is of " + snapshot.dimension().location() + ", which this world has not";
        }
        WorldSnapshot.restore(level, snapshot, restored -> {
            long at = level.getGameTime();
            SceneArrival.whenLoaded(key(name), () -> level.getGameTime() - at >= PUSH_TICKS, () -> start(server, level, name, experiment, snapshot, restored, done), () -> {});
        });
        return null;
    }

    private static String key(String name) {
        return "experiment " + name;
    }

    private static void start(MinecraftServer server, ServerLevel level, String name, Experiment experiment, WorldSnapshot.Snapshot snapshot,
            WorldSnapshot.Restored restored, Consumer<List<String>> done) {
        ExperimentRecord record = new ExperimentRecord(name, experiment);
        for (String skipped : restored.skipped()) {
            record.note("Not put back: " + skipped);
        }
        Map<String, ServerSubLevel> vessels = new LinkedHashMap<>();
        for (ServerSubLevel ship : WorldSnapshot.shipsIn(level, snapshot.box())) {
            String called = ship.getName() == null || ship.getName().isBlank() ? ship.getUniqueId().toString().substring(0, 8) : ship.getName();
            vessels.putIfAbsent("vessel " + called, ship);
        }
        for (Experiment.Push push : experiment.pushes()) {
            ServerSubLevel ship = vessels.get("vessel " + push.vessel());
            if (ship == null) {
                record.note("No vessel named " + push.vessel() + " came back, so it was not pushed");
                continue;
            }
            ShipSpeed.set(ship, push.speed());
            if (push.spin() != null) {
                ShipSpeed.spin(ship, push.spin());
            }
        }
        List<ServerPlayer> players = new ArrayList<>();
        for (WorldSnapshot.Body body : snapshot.bodies()) {
            if (server.getPlayerList().getPlayer(body.player()) instanceof ServerPlayer player) {
                players.add(player);
            }
        }
        watch(server, level, name, experiment, record, vessels, players, 0, done);
    }

    /** One tick of the watch: everything seen, then the next tick asked for, or the report once the last is seen. */
    private static void watch(MinecraftServer server, ServerLevel level, String name, Experiment experiment, ExperimentRecord record,
            Map<String, ServerSubLevel> vessels, List<ServerPlayer> players, int tick, Consumer<List<String>> done) {
        for (Map.Entry<String, ServerSubLevel> entry : vessels.entrySet()) {
            ServerSubLevel ship = entry.getValue();
            if (!ship.isRemoved()) {
                var position = ship.logicalPose().position();
                double speed = RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d()).length();
                record.see(entry.getKey(), tick, new Vec3(position.x(), position.y(), position.z()), speed);
            }
        }
        for (ServerPlayer player : players) {
            if (!player.isRemoved()) {
                // A player's own speed is the client's; the server's last two places give it in blocks a second.
                Vec3 moved = player.position().subtract(player.xo, player.yo, player.zo);
                record.see("player " + player.getGameProfile().getName(), tick, player.position(), moved.length() * 20);
            }
        }
        if (tick >= experiment.ticks()) {
            List<String> lines = record.lines();
            try {
                Files.write(file(server, name, ".result.txt"), lines, StandardCharsets.UTF_8);
            } catch (IOException e) {
                VoidReclaimer.LOGGER.warn("Couldn't write experiment {}'s result", name, e);
            }
            done.accept(lines);
            return;
        }
        long now = level.getGameTime();
        SceneArrival.whenLoaded(key(name), () -> level.getGameTime() > now,
                () -> watch(server, level, name, experiment, record, vessels, players, tick + 1, done), () -> {});
    }
}
