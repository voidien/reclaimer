package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** A wreck's wall is hundreds of Old Hull Plates: the game picks one of several faces for each, and the rusty one is few. */
class WreckPlateFacesTest {
    private static JsonObject read(String file) throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        return JsonParser.parseString(Files.readString(root.resolve("src/generated/resources/assets/void_reclaimer/" + file))).getAsJsonObject();
    }

    @Test
    void aWallOfThemDoesNotRepeatOneFace() throws IOException {
        Set<String> pictures = new TreeSet<>();
        int all = 0;
        int rusty = 0;
        for (JsonElement face : read("blockstates/relic_hull.json").getAsJsonObject("variants").getAsJsonArray("")) {
            String model = face.getAsJsonObject().get("model").getAsString();
            int weight = face.getAsJsonObject().has("weight") ? face.getAsJsonObject().get("weight").getAsInt() : 1;
            all += weight;
            rusty += model.equals("void_reclaimer:block/relic_hull") ? weight : 0;
            pictures.add(read("models/block/" + model.substring(model.indexOf('/') + 1) + ".json").getAsJsonObject("textures").get("all").getAsString());
        }
        assertEquals(4, pictures.size(), "each face has a picture of its own: " + pictures);
        assertTrue(rusty * 4 <= all, "the rusty face is one in four at most: " + rusty + " of " + all);
        assertEquals("void_reclaimer:block/relic_hull", read("models/item/relic_hull.json").get("parent").getAsString(), "the item keeps its picture");
    }
}
