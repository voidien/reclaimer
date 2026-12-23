package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The shape wheel turns placed stairs into a plate and a plate into stairs for nothing ({@link Reshape}), so by our recipes stairs must cost a plate
 * or more, and nothing may take them for more than a plate: else a player could make plates from none.
 */
class PlateStairsWorthTest {
    private static final Path GENERATED = root().resolve("src/generated/resources");

    private static Path root() {
        Path here = Path.of("").toAbsolutePath();
        while (here != null && !Files.exists(here.resolve("settings.gradle"))) {
            here = here.getParent();
        }
        return here;
    }

    private static int count(JsonObject result) {
        return result.has("count") ? result.get("count").getAsInt() : 1;
    }

    @Test
    void stairsCostAPlateOrMoreAndNoRecipeTakesThem() throws IOException {
        // Every grade and paint, by its generated block state (the grades themselves need the game).
        List<String> stairs;
        try (Stream<Path> files = Files.list(GENERATED.resolve("assets/void_reclaimer/blockstates"))) {
            stairs = files.map(file -> file.getFileName().toString()).filter(name -> name.endsWith("plating_stairs.json"))
                    .map(name -> "void_reclaimer:" + name.substring(0, name.length() - ".json".length())).toList();
        }
        assertTrue(stairs.contains("void_reclaimer:hull_plating_stairs"), "the stairs of the grades: " + stairs);
        List<String> made = new ArrayList<>();
        try (Stream<Path> files = Files.walk(GENERATED.resolve("data/void_reclaimer/recipe"))) {
            for (Path file : files.filter(each -> each.toString().endsWith(".json")).sorted().toList()) {
                String text = Files.readString(file);
                String id = stairs.stream().filter(each -> text.contains("\"" + each + "\"")).findFirst().orElse(null);
                if (id == null) {
                    continue;
                }
                JsonObject recipe = JsonParser.parseString(text).getAsJsonObject();
                String type = recipe.get("type").getAsString();
                String plate = id.substring(0, id.length() - "_stairs".length());
                JsonElement result = recipe.remove("result");
                assertTrue(result != null && result.isJsonObject() && result.getAsJsonObject().get("id").getAsString().equals(id) && !recipe.toString().contains("\"" + id + "\""),
                        file.getFileName() + " takes " + id + ": check that no plate comes out for less than one");
                int plates;
                if (type.equals("minecraft:stonecutting")) {
                    assertEquals(plate, recipe.getAsJsonObject("ingredient").get("item").getAsString(), file.toString());
                    plates = 1;
                } else {
                    assertEquals("minecraft:crafting_shaped", type, file + " makes " + id + " another way: count its plates here");
                    JsonObject key = recipe.getAsJsonObject("key");
                    assertEquals(plate, key.getAsJsonObject("#").get("item").getAsString(), file.toString());
                    plates = (int) recipe.getAsJsonArray("pattern").toString().chars().filter(c -> c == '#').count();
                }
                assertTrue(count(result.getAsJsonObject()) <= plates, file.getFileName() + " makes " + count(result.getAsJsonObject()) + " stairs from " + plates + " plates");
                made.add(id);
            }
        }
        assertEquals(2 * stairs.size(), made.size(), "each grade's stairs are crafted and cut: " + made);
    }
}
