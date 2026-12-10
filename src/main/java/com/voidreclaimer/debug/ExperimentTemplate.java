package com.voidreclaimer.debug;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code debug experiment new NAME SNAPSHOT} (n1209m-idea-experiment-template): writes a starter {@link Experiment} file for the snapshot,
 * naming each of its vessels with a zero push and each vessel and player with an open expectation, so a hypothesis is one edit and one run
 * away. It writes only a new file in {@code void_reclaimer/experiments}, never over one.
 */
public final class ExperimentTemplate {
    /** The open expectation's range of {@code moved}, in blocks: anything a watch could see holds until it is edited. */
    public static final double OPEN_MOST = 1_000_000;

    private ExperimentTemplate() {}

    /** What a call did: why nothing was written ({@code refused}, else null), or the file and the vessels and players it names, and how many saved ones it could not name. */
    public record Written(@Nullable String refused, @Nullable Path path, List<String> vessels, List<String> players, int unnamed) {
        static Written refused(String why) {
            return new Written(why, null, List.of(), List.of(), 0);
        }
    }

    /** The starter file's object: {@code snapshot}, the default watch, a zero push for each vessel, an open expectation for each subject. */
    public static JsonObject json(String snapshot, List<String> vessels, List<String> players) {
        JsonObject json = new JsonObject();
        json.addProperty("snapshot", snapshot);
        json.addProperty("ticks", Experiment.DEFAULT_TICKS);
        json.addProperty("every", Experiment.DEFAULT_EVERY);
        JsonArray push = new JsonArray();
        for (String vessel : vessels) {
            JsonObject one = new JsonObject();
            one.addProperty("vessel", vessel);
            one.add("speed", zero());
            push.add(one);
        }
        json.add("push", push);
        JsonArray expect = new JsonArray();
        for (String vessel : vessels) {
            expect.add(open("vessel", vessel));
        }
        for (String player : players) {
            expect.add(open("player", player));
        }
        json.add("expect", expect);
        return json;
    }

    private static JsonArray zero() {
        JsonArray xyz = new JsonArray();
        xyz.add(0);
        xyz.add(0);
        xyz.add(0);
        return xyz;
    }

    private static JsonObject open(String kind, String name) {
        JsonObject one = new JsonObject();
        one.addProperty(kind, name);
        JsonArray range = new JsonArray();
        range.add(0);
        range.add(OPEN_MOST);
        one.add("moved", range);
        return one;
    }

    /** A saved vessel's name as the experiment runner calls it: its name, else its id's first 8 characters, else null (it cannot be named). */
    @Nullable
    static String vesselName(WorldSnapshot.Vessel vessel) {
        if (vessel.name() != null && !vessel.name().isBlank()) {
            return vessel.name();
        }
        return vessel.id() == null ? null : vessel.id().toString().substring(0, 8);
    }

    /**
     * Writes experiment {@code name} from snapshot {@code snapshotName}, or refuses with nothing written when the experiment exists already
     * or the snapshot does not.
     */
    public static Written write(MinecraftServer server, String name, String snapshotName) throws IOException {
        Path path = ExperimentRun.file(server, name, ".json");
        if (Files.exists(path)) {
            return Written.refused("Experiment " + name + " exists already in void_reclaimer/experiments; nothing was written. Pick a new name");
        }
        WorldSnapshot.Snapshot snapshot = WorldSnapshot.read(server, snapshotName);
        if (snapshot == null) {
            return Written.refused("No snapshot named " + snapshotName + "; nothing was written. Snapshots: " + WorldSnapshot.names(server));
        }
        Set<String> vessels = new LinkedHashSet<>();
        for (WorldSnapshot.Vessel vessel : snapshot.vessels()) {
            String called = vesselName(vessel);
            if (called != null) {
                vessels.add(called);
            }
        }
        int unnamed = snapshot.vessels().size() - vessels.size();
        Set<String> players = new LinkedHashSet<>();
        for (WorldSnapshot.Body body : snapshot.bodies()) {
            String called = playerName(server, body.player());
            if (called == null) {
                unnamed++;
            } else {
                players.add(called);
            }
        }
        String text = new GsonBuilder().setPrettyPrinting().create().toJson(json(snapshotName, List.copyOf(vessels), List.copyOf(players)));
        Files.createDirectories(path.getParent());
        try {
            Files.writeString(path, text + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (FileAlreadyExistsException e) {
            return Written.refused("Experiment " + name + " exists already in void_reclaimer/experiments; nothing was written. Pick a new name");
        }
        return new Written(null, path, new ArrayList<>(vessels), new ArrayList<>(players), unnamed);
    }

    @Nullable
    private static String playerName(MinecraftServer server, UUID id) {
        if (server.getPlayerList().getPlayer(id) instanceof ServerPlayer player) {
            return player.getGameProfile().getName();
        }
        var cache = server.getProfileCache();
        return cache == null ? null : cache.get(id).map(profile -> profile.getName()).orElse(null);
    }
}
