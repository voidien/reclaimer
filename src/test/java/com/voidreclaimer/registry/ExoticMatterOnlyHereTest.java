package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Exotic Matter is found only round a black hole (black holes Phase 6, the owner's idea of 2026-11-08: "a new exotic matter found only
 * here"): no recipe the mod generates makes it, and no loot table gives it but a black hole's own ({@code loot_table/black_hole/}). Reads
 * the generated data, so it needs no game.
 */
class ExoticMatterOnlyHereTest {
    private static final String ID = "void_reclaimer:exotic_matter";
    private static final Path DATA = root().resolve("src/generated/resources/data");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void itHasAnItemModel() {
        assertTrue(Files.exists(DATA.resolveSibling("assets/void_reclaimer/models/item/exotic_matter.json")), "no generated item model for Exotic Matter");
    }

    @Test
    void noRecipeMakesIt() throws IOException {
        List<Path> making = files("recipe").filter(path -> makes(read(path))).toList();
        assertTrue(making.isEmpty(), "recipes that make Exotic Matter: " + making);
    }

    @Test
    void noLootTableButABlackHolesGivesIt() throws IOException {
        List<Path> giving = files("loot_table").filter(path -> !path.toString().replace('\\', '/').contains("/loot_table/black_hole/"))
                .filter(path -> names(read(path))).toList();
        assertTrue(giving.isEmpty(), "loot tables that give Exotic Matter: " + giving);
    }

    /** Every JSON file under {@code data/<any namespace>/<folder>}. */
    private static Stream<Path> files(String folder) throws IOException {
        List<Path> found = new java.util.ArrayList<>();
        try (Stream<Path> namespaces = Files.list(DATA)) {
            for (Path namespace : namespaces.toList()) {
                Path under = namespace.resolve(folder);
                if (Files.isDirectory(under)) {
                    try (Stream<Path> walk = Files.walk(under)) {
                        walk.filter(path -> path.toString().endsWith(".json")).forEach(found::add);
                    }
                }
            }
        }
        return found.stream();
    }

    private static JsonElement read(Path path) {
        try {
            return JsonParser.parseString(Files.readString(path));
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Whether a recipe's result, results or output (at any depth) names the item: an ingredient may, a result may not. */
    private static boolean makes(JsonElement json) {
        if (json.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
                String key = entry.getKey();
                if ((key.equals("result") || key.equals("results") || key.equals("output") || key.equals("outputs")) && names(entry.getValue())) {
                    return true;
                }
                if (makes(entry.getValue())) {
                    return true;
                }
            }
        } else if (json.isJsonArray()) {
            for (JsonElement each : json.getAsJsonArray()) {
                if (makes(each)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean names(JsonElement json) {
        if (json.isJsonPrimitive()) {
            return json.getAsJsonPrimitive().isString() && json.getAsString().equals(ID);
        }
        if (json.isJsonObject()) {
            return json.getAsJsonObject().entrySet().stream().anyMatch(entry -> names(entry.getValue()));
        }
        if (json.isJsonArray()) {
            for (JsonElement each : json.getAsJsonArray()) {
                if (names(each)) {
                    return true;
                }
            }
        }
        return false;
    }
}
