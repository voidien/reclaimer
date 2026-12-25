package com.voidreclaimer.blockwear;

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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * What a block that wears drops (block wear PR 5a, the owner's answers of 2026-11-18): itself whole or worn, and damaged or failing one
 * plate by the chance of its own share of a plate, worked out here again from the generated recipes, its cheapest route. A recipe change
 * that makes a block cheaper in plates fails this, so a worn block never drops more plate than it held: no plate farm.
 */
class WornDropsTest {
    private static final Path GENERATED = root().resolve("src/generated/resources");

    private static Path root() {
        Path here = Path.of("").toAbsolutePath();
        while (here != null && !Files.exists(here.resolve("settings.gradle"))) {
            here = here.getParent();
        }
        return here;
    }

    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    /** Every block whose state has the property {@code wear}, by its generated block state, but the painted plates: they are {@link #aShapedPlateDropsWhatItsPlateDoes}'s. */
    private static List<String> wearing() throws IOException {
        List<String> names = new ArrayList<>();
        try (Stream<Path> files = Files.list(GENERATED.resolve("assets/void_reclaimer/blockstates"))) {
            for (Path file : files.filter(path -> !path.toString().endsWith("_stenciled.json")).sorted().toList()) {
                String text = Files.readString(file);
                if (text.contains("wear=") || text.contains("\"wear\"")) {
                    names.add(file.getFileName().toString().replace(".json", ""));
                }
            }
        }
        return names;
    }

    /** One way to make an item: what it takes, by item or tag, and how many it makes. */
    private record Recipe(Map<String, Integer> takes, int makes) {}

    private static Map<String, List<Recipe>> recipes() throws IOException {
        Map<String, List<Recipe>> byItem = new HashMap<>();
        List<Path> files;
        try (Stream<Path> walk = Files.walk(GENERATED.resolve("data/void_reclaimer/recipe"))) {
            files = walk.filter(path -> path.toString().endsWith(".json")).toList();
        }
        for (Path file : files) {
            JsonObject recipe = read(file);
            Map<String, Integer> takes = new HashMap<>();
            String made = null;
            int makes = 1;
            if (recipe.has("result") && recipe.get("result").isJsonObject()) {
                JsonObject result = recipe.getAsJsonObject("result");
                made = result.has("id") ? result.get("id").getAsString() : null;
                makes = result.has("count") ? result.get("count").getAsInt() : 1;
            } else if (recipe.has("results")) {
                JsonObject result = recipe.getAsJsonArray("results").get(0).getAsJsonObject();
                made = result.has("id") ? result.get("id").getAsString() : null;
                makes = result.has("count") ? result.get("count").getAsInt() : 1;
            }
            if (made == null) {
                continue;
            }
            if (recipe.has("inputs")) {
                for (JsonElement input : recipe.getAsJsonArray("inputs")) {
                    JsonObject each = input.getAsJsonObject();
                    takes.merge(name(each.get("ingredient")), each.has("count") ? each.get("count").getAsInt() : 1, Integer::sum);
                }
            } else if (recipe.has("key") && recipe.has("pattern")) {
                JsonObject key = recipe.getAsJsonObject("key");
                for (JsonElement row : recipe.getAsJsonArray("pattern")) {
                    for (char symbol : row.getAsString().toCharArray()) {
                        if (symbol != ' ') {
                            takes.merge(name(key.get(String.valueOf(symbol))), 1, Integer::sum);
                        }
                    }
                }
            } else if (recipe.has("ingredients")) {
                for (JsonElement input : recipe.getAsJsonArray("ingredients")) {
                    takes.merge(name(input), 1, Integer::sum);
                }
            } else if (recipe.has("ingredient")) {
                takes.merge(name(recipe.get("ingredient")), 1, Integer::sum);
            }
            byItem.computeIfAbsent(made, item -> new ArrayList<>()).add(new Recipe(takes, makes));
        }
        return byItem;
    }

    /** An ingredient's item id, or "#" and its tag, or "~" and a fluid (a Create recipe's, no plate); the first of a list. */
    private static String name(JsonElement ingredient) {
        JsonObject one = ingredient.isJsonArray() ? ingredient.getAsJsonArray().get(0).getAsJsonObject() : ingredient.getAsJsonObject();
        if (one.has("tag")) {
            return "#" + one.get("tag").getAsString();
        }
        return one.has("item") ? one.get("item").getAsString() : "~" + (one.has("fluid") ? one.get("fluid").getAsString() : one.toString());
    }

    /** Whether an ingredient is a plate: our plate, a tag of plates, or Create's iron sheet. */
    private static boolean plate(String ingredient) {
        return ingredient.equals("void_reclaimer:plate") || ingredient.equals("#void_reclaimer:components/plate") || ingredient.startsWith("#c:plates/")
                || ingredient.equals("create:iron_sheet");
    }

    /** The fewest plates one {@code item} takes, by any of its recipes; 0 for what no recipe here makes from plates. */
    private static double share(String item, Map<String, List<Recipe>> recipes, Set<String> looking) {
        if (plate(item)) {
            return 1.0;
        }
        List<Recipe> ways = recipes.get(item);
        if (ways == null || !looking.add(item)) {
            return 0.0;
        }
        double fewest = Double.MAX_VALUE;
        for (Recipe way : ways) {
            double plates = 0.0;
            for (Map.Entry<String, Integer> take : way.takes().entrySet()) {
                plates += take.getValue() * share(take.getKey(), recipes, looking);
            }
            fewest = Math.min(fewest, plates / way.makes());
        }
        looking.remove(item);
        return fewest;
    }

    /** A pool's random chance, or 1 with none. */
    private static double chance(JsonObject pool) {
        if (pool.has("conditions")) {
            for (JsonElement condition : pool.getAsJsonArray("conditions")) {
                JsonObject one = condition.getAsJsonObject();
                if ("minecraft:random_chance".equals(one.get("condition").getAsString())) {
                    return one.get("chance").getAsDouble();
                }
            }
        }
        return 1.0;
    }

    /**
     * The stages a pool's condition lets through: every {@code wear} its conditions ask for, an any_of or all_of looked into. What a block
     * keeps of a gone mod's lets any stage through beside them (a Cover Frame's), and asks for none.
     */
    private static Set<String> stages(JsonObject pool) {
        Set<String> stages = new HashSet<>();
        addStages(pool.getAsJsonArray("conditions"), stages);
        return stages;
    }

    private static void addStages(JsonArray conditions, Set<String> stages) {
        for (JsonElement condition : conditions) {
            JsonObject one = condition.getAsJsonObject();
            if (one.has("terms")) {
                addStages(one.getAsJsonArray("terms"), stages);
            } else if (one.has("properties") && one.getAsJsonObject("properties").has("wear")) {
                stages.add(one.getAsJsonObject("properties").get("wear").getAsString());
            }
        }
    }

    /** Whether a pool asks for a double slab ("double"), anything but one ("not double"), or neither (""). */
    private static String doubles(JsonObject pool) {
        for (JsonElement condition : pool.getAsJsonArray("conditions")) {
            String text = condition.toString();
            if (text.contains("\"type\":\"double\"")) {
                return condition.getAsJsonObject().get("condition").getAsString().equals("minecraft:inverted") ? "not double" : "double";
            }
        }
        return "";
    }

    @Test
    void aWornBlockDropsItselfAndADamagedOneAPlateByItsShareOfOne() throws IOException {
        Map<String, List<Recipe>> recipes = recipes();
        List<String> blocks = wearing();
        assertTrue(blocks.size() >= 31, "the blocks that wear: " + blocks);
        for (String block : blocks) {
            String id = "void_reclaimer:" + block;
            double share = share(id, recipes, new HashSet<>());
            JsonArray pools = read(GENERATED.resolve("data/void_reclaimer/loot_table/blocks/" + block + ".json")).getAsJsonArray("pools");
            JsonObject itself = null;
            Map<String, Double> plates = new HashMap<>();
            for (JsonElement element : pools) {
                JsonObject pool = element.getAsJsonObject();
                String drops = pool.getAsJsonArray("entries").get(0).getAsJsonObject().get("name").getAsString();
                if (drops.equals(id)) {
                    itself = pool;
                } else {
                    assertEquals("void_reclaimer:plate", drops, block + " drops something else");
                    assertEquals(Set.of("2", "3"), stages(pool), block + "'s plate is for damaged and failing alone");
                    plates.put(doubles(pool), chance(pool));
                }
            }
            assertTrue(itself != null && stages(itself).equals(Set.of("0", "1")) && chance(itself) == 1.0, block + " drops itself whole or worn, always");
            if (share == 0.0) {
                assertTrue(plates.isEmpty(), block + " is made with no plate, and drops one: " + plates);
            } else if (block.endsWith("_slab")) {
                assertEquals(share, plates.get("not double"), 1e-6, block + "'s half: its share of a plate");
                assertEquals(Math.min(1.0, 2 * share), plates.get("double"), 1e-6, block + " double: two halves' share");
            } else {
                assertEquals(share, plates.get(""), 1e-6, block + ": its share of a plate");
            }
        }
    }

    /** A plate in another shape is its plate: it drops the plate's item, and worn through what the plate would, for it cost one. */
    @Test
    void aShapedPlateDropsWhatItsPlateDoes() throws IOException {
        Path tables = GENERATED.resolve("data/void_reclaimer/loot_table/blocks");
        int seen = 0;
        try (Stream<Path> files = Files.list(tables)) {
            for (Path file : files.filter(path -> path.toString().endsWith("_shaped.json") || path.toString().endsWith("_stenciled.json")).toList()) {
                String shaped = file.getFileName().toString().replace(".json", "");
                String plate = shaped.replace("_shaped", "").replace("_stenciled", "");
                String whole = Files.readString(tables.resolve(plate + ".json"));
                // The same tables but for the block whose state they read and the table's own name.
                assertEquals(whole, Files.readString(file).replace("\"block\": \"void_reclaimer:" + shaped + "\"", "\"block\": \"void_reclaimer:" + plate + "\"")
                        .replace("void_reclaimer:blocks/" + shaped, "void_reclaimer:blocks/" + plate), shaped + " drops something else than " + plate);
                seen++;
            }
        }
        assertEquals(36, seen, "two a grade and paint, shaped and stenciled, the wired plate, the lamp, the window and the three cover frames");
    }

    @Test
    void theSharesAreThoseOfTheCheapestRecipes() throws IOException {
        Map<String, List<Recipe>> recipes = recipes();
        assertEquals(0.25, share("void_reclaimer:hull_plating", recipes, new HashSet<>()), 1e-9, "eight from two plates");
        assertEquals(0.0625, share("void_reclaimer:hull_truss", recipes, new HashSet<>()), 1e-9, "two cut from a frame, six of which take three hull plating");
        assertEquals(0.0, share("void_reclaimer:gondola_hull", recipes, new HashSet<>()), 1e-9, "dust alone");
    }
}
