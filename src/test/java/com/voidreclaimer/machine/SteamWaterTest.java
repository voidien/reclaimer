package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The Steam Turbine's water ({@code void_reclaimer:steam_water}, docs/design/machines-and-materials.md "The Steam Turbine") is never made
 * from nothing: no recipe of ours that takes water in, as an item the turbine melts, a water bucket or water itself, gives more out as items
 * it melts. Packed Ice was 9,000 mB, and the Basin packed it from four shards of 250 (the balance pass of 2026-11-21, Running page row
 * {@code n1121b-packed-ice-water}). Reads the generated data, so it needs no game; run runData after changing the provider.
 */
class SteamWaterTest {
    private static final Path ROOT = root();
    private static final Path MAP = ROOT.resolve("src/generated/resources/data/void_reclaimer/data_maps/item/steam_water.json");
    private static final List<Path> RECIPES = List.of(ROOT.resolve("src/generated/resources/data"), ROOT.resolve("src/main/resources/data"));
    private static final int BUCKET = 1000;

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static JsonObject read(Path file) {
        try {
            return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** mB each item melts to, by item id. */
    private static Map<String, Integer> water() {
        Map<String, Integer> water = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : read(MAP).getAsJsonObject("values").entrySet()) {
            JsonElement value = entry.getValue();
            water.put(entry.getKey(), value.isJsonObject() ? value.getAsJsonObject().get("value").getAsInt() : value.getAsInt());
        }
        return water;
    }

    /** Every recipe file of ours, generated or by hand. */
    private static List<Path> recipes() {
        List<Path> out = new ArrayList<>();
        for (Path data : RECIPES) {
            if (!Files.isDirectory(data)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(data)) {
                files.filter(f -> f.toString().endsWith(".json") && f.toString().contains("/recipe/")).forEach(out::add);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return out;
    }

    /** mB of water one ingredient or result carries: an item the turbine melts, a water bucket, or water as a fluid. */
    private static int waterOf(JsonObject stack, Map<String, Integer> water) {
        String item = stack.has("item") ? stack.get("item").getAsString() : stack.has("id") ? stack.get("id").getAsString() : null;
        int count = stack.has("count") ? stack.get("count").getAsInt() : 1;
        if (item != null) {
            if (item.equals("minecraft:water_bucket")) {
                return BUCKET * count;
            }
            return water.getOrDefault(item, 0) * count;
        }
        if (stack.has("fluid") && stack.get("fluid").getAsString().equals("minecraft:water")) {
            return stack.has("amount") ? stack.get("amount").getAsInt() : 0;
        }
        return 0;
    }

    /** Each ingredient or result in {@code element}: one stack, a list of them, or a shaped recipe's key by its pattern. */
    private static List<JsonObject> stacks(JsonElement element) {
        List<JsonObject> out = new ArrayList<>();
        if (element == null) {
            return out;
        }
        if (element.isJsonArray()) {
            for (JsonElement each : element.getAsJsonArray()) {
                if (each.isJsonObject()) {
                    out.add(each.getAsJsonObject());
                }
            }
        } else if (element.isJsonObject()) {
            out.add(element.getAsJsonObject());
        }
        return out;
    }

    private static int waterIn(JsonObject recipe, Map<String, Integer> water) {
        int in = 0;
        for (String field : List.of("ingredients", "ingredient")) {
            for (JsonObject stack : stacks(recipe.get(field))) {
                in += waterOf(stack, water);
            }
        }
        if (recipe.has("key") && recipe.has("pattern")) {
            JsonObject key = recipe.getAsJsonObject("key");
            for (JsonElement row : recipe.getAsJsonArray("pattern")) {
                for (char c : row.getAsString().toCharArray()) {
                    JsonElement slot = key.get(String.valueOf(c));
                    for (JsonObject stack : stacks(slot)) {
                        in += waterOf(stack, water);
                    }
                }
            }
        }
        return in;
    }

    private static int waterOut(JsonObject recipe, Map<String, Integer> water) {
        int out = 0;
        for (String field : List.of("results", "result")) {
            for (JsonObject stack : stacks(recipe.get(field))) {
                out += waterOf(stack, water);
            }
        }
        return out;
    }

    @Test
    void noRecipeThatTakesWaterGivesMoreWaterOut() {
        Map<String, Integer> water = water();
        List<String> gains = new ArrayList<>();
        int checked = 0;
        for (Path file : recipes()) {
            JsonObject recipe = read(file);
            int in = waterIn(recipe, water);
            if (in == 0) {
                continue;
            }
            checked++;
            int out = waterOut(recipe, water);
            if (out > in) {
                gains.add(ROOT.relativize(file) + ": " + in + " mB in, " + out + " mB out");
            }
        }
        assertTrue(checked >= 2, "the Basin's Packed Ice and the fan's frozen bucket are both read: " + checked);
        assertTrue(gains.isEmpty(), "recipes make turbine water from nothing: " + gains);
    }

    /** The Basin's four shards and the Packed Ice they make hold the same water. */
    @Test
    void packedIceHoldsTheWaterOfItsFourShards() {
        Map<String, Integer> water = water();
        assertEquals(4 * water.get("void_reclaimer:raw_ice_shards"), water.get("minecraft:packed_ice"));
    }
}
