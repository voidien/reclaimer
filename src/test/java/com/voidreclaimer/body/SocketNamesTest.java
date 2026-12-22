package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every socket type a built-in chassis takes has a name in the English lang file, read in each section's tooltip ("Colossus torso
 * section · Tier 3"): two bodies' had none once, and their tooltips showed "socket.void_reclaimer." and the id. The key
 * is built from the id, so {@code TranslationKeysTest} can't see it. Reads the generated chassis and lang files; run runData after changing them.
 */
class SocketNamesTest {
    private static final Path ROOT = root();

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void everySocketTypeOfABuiltInChassisHasAName() throws IOException {
        Path generated = ROOT.resolve("src/generated/resources");
        JsonObject lang = JsonParser.parseString(Files.readString(generated.resolve("assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
        TreeSet<String> types = new TreeSet<>();
        try (Stream<Path> files = Files.list(generated.resolve("data/void_reclaimer/void_reclaimer/chassis"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                JsonObject chassis = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                for (JsonElement socket : chassis.getAsJsonArray("sockets")) {
                    for (JsonElement accepts : socket.getAsJsonObject().getAsJsonArray("accepts")) {
                        String id = accepts.getAsString();
                        // A bare id is ours (ModCodecs.ID).
                        types.add(id.contains(":") ? id : "void_reclaimer:" + id);
                    }
                }
            }
        }
        assertTrue(types.size() >= 15, "only " + types.size() + " socket types found, so the scan has stopped working");
        List<String> unnamed = types.stream().filter(type -> type.startsWith("void_reclaimer:"))
                .filter(type -> !lang.has("socket.void_reclaimer." + type.substring("void_reclaimer:".length()))).toList();
        assertEquals(List.of(), unnamed, "socket types with no socket.void_reclaimer.* name, shown raw in their sections' tooltips");
    }

    /** The body, its size and each of its sockets as the Body tab, the readouts and the boot name them: a new body without one shows its key. */
    @Test
    void everyBuiltInBodyItsSizeAndItsSocketsHaveAName() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(ROOT.resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
        TreeSet<String> keys = new TreeSet<>();
        BuiltinBodies.CHASSIS.forEach((key, chassis) -> {
            keys.add("chassis." + key.location().getPath());
            keys.add("size." + chassis.sizeClass().location().getPath());
            chassis.sockets().forEach(socket -> keys.add("socket." + socket.id()));
        });
        assertTrue(keys.size() >= 30, "only " + keys.size() + " names asked for, so the scan has stopped working");
        assertEquals(List.of(), keys.stream().filter(key -> !lang.has("body.void_reclaimer." + key)).toList(), "no body.void_reclaimer.* name");
    }
}
