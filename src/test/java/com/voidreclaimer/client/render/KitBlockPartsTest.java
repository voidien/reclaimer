package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * A block of the model kit may come as several files, its body and the parts a renderer may turn one day ({@code steam_turbine_fire}). No
 * renderer draws a part, so one that no generated model names would simply not be there in the game: a Docking Clamp with no jaws. A part is
 * told by its texture, which is its body's and not its own.
 */
class KitBlockPartsTest {
    private static final String BLOCK = "void_reclaimer:block/";

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static List<Path> models(String source) throws IOException {
        try (Stream<Path> files = Files.list(root().resolve(source + "/resources/assets/void_reclaimer/models/block"))) {
            return files.filter(file -> file.toString().endsWith(".json")).sorted().toList();
        }
    }

    /** The parts among the models in {@code src/main}, by their file's name. */
    private static Set<String> parts() throws IOException {
        Set<String> parts = new TreeSet<>();
        for (Path file : models("src/main")) {
            String name = file.getFileName().toString().replace(".json", "");
            JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            JsonObject textures = json.has("textures") ? json.getAsJsonObject("textures") : new JsonObject();
            String sheet = textures.has("all") ? textures.get("all").getAsString() : "";
            if (sheet.startsWith(BLOCK) && name.startsWith(sheet.substring(BLOCK.length()) + "_")) {
                parts.add(name);
            }
        }
        return parts;
    }

    @Test
    void everyPartOfAKitBlockIsInAModelTheGameDraws() throws IOException {
        StringBuilder generated = new StringBuilder();
        for (Path file : models("src/generated")) {
            generated.append(Files.readString(file));
        }
        // Or a renderer draws it, as the suit on a Suit Rack.
        StringBuilder drawn = new StringBuilder();
        try (Stream<Path> files = Files.walk(root().resolve("src/main/java/com/voidreclaimer/client/render"))) {
            for (Path file : files.filter(file -> file.toString().endsWith(".java")).toList()) {
                drawn.append(Files.readString(file));
            }
        }
        Set<String> missing = parts();
        missing.removeIf(part -> generated.indexOf("\"" + BLOCK + part + "\"") >= 0 || drawn.indexOf("PartialModel.of(VoidReclaimer.id(\"block/" + part + "\"))") >= 0);
        assertEquals(Set.of(), missing, "parts no generated model names, so nothing draws them: name each in ModBlockStateProvider's kitWhole, then runData; or draw it in a renderer");
    }
}
