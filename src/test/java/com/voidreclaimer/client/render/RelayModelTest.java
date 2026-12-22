package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The Relay's mast is two blocks tall in a block one tall: it may stand over its own block, but never into the ones beside or under it, where a
 * cable or a wall belongs. Dark and lit are two files and must be the same shape, or the mast would jump each time its power comes and goes.
 */
class RelayModelTest {
    private static JsonArray cubes(String name) throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        Path file = root.resolve("src/main/resources/assets/void_reclaimer/models/block/" + name + ".json");
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray("elements");
    }

    private static List<String> shape(String name) throws IOException {
        List<String> shape = new ArrayList<>();
        for (JsonElement cube : cubes(name)) {
            JsonObject json = cube.getAsJsonObject();
            shape.add(json.get("name") + " " + json.get("from") + " " + json.get("to") + " " + json.get("rotation"));
        }
        return shape;
    }

    @Test
    void theMastStaysInItsOwnColumn() throws IOException {
        for (JsonElement cube : cubes("relay")) {
            JsonArray from = cube.getAsJsonObject().getAsJsonArray("from");
            JsonArray to = cube.getAsJsonObject().getAsJsonArray("to");
            for (int axis = 0; axis < 3; axis++) {
                double most = axis == 1 ? 32 : 16;
                assertTrue(from.get(axis).getAsDouble() >= 0 && to.get(axis).getAsDouble() <= most, "reaches out of its column: " + cube);
            }
        }
    }

    @Test
    void darkAndLitAreTheSameShape() throws IOException {
        assertEquals(shape("relay"), shape("relay_lit"));
    }
}
