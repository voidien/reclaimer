package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A thing we register that no recipe, chest or tribute gives is one a player cannot get (the owner's idea of 2026-11-16, {@code b1116-tools}): the
 * Mag Clamp reached {@code main} with no recipe and nothing flagged it. This lists every item of ours (a block's item included) that no recipe
 * makes and no loot table outside a block's own drop gives, and fails unless each is on {@link #NO_RECIPE} with the reason it needs none. The list
 * is read both ways: an id that has since gained a recipe, or is no longer registered, must come off it, so a reason never goes stale.
 *
 * <p>Reads the generated and hand-written data on the classpath and the registries' names. Our item classes need the game's registries to load, so
 * this bootstraps them and is off the {@code fastTest} list (the {@code test} task and {@code tools/verify.sh} run it).
 */
class EveryItemHasARecipeOrAReasonTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** Item ids (our namespace, no prefix) that nothing in our data gives, each with why that is right. */
    private static final Map<String, String> NO_RECIPE = noRecipe();

    private static Map<String, String> noRecipe() {
        Map<String, String> all = new TreeMap<>();
        String rock = "asteroid rock or ore: generated with the asteroids and mined out of them, never crafted";
        for (String id : new String[] {"asteroid_andesite", "asteroid_asurine", "asteroid_bauxite", "asteroid_calcite", "asteroid_carbon",
                "asteroid_clear_ice", "asteroid_coal_ore", "asteroid_copper_ore", "asteroid_crimsite", "asteroid_deepslate", "asteroid_diorite",
                "asteroid_galena", "asteroid_gold_ore", "asteroid_granite", "asteroid_ice", "asteroid_iron_ore", "asteroid_lead_ore",
                "asteroid_lignite", "asteroid_limestone", "asteroid_lithium_ore", "asteroid_metallic", "asteroid_nickel_ore", "asteroid_ochrum",
                "asteroid_packed_ice", "asteroid_platinum_ore", "asteroid_powder_snow", "asteroid_quartz_ore", "asteroid_redstone_ore",
                "asteroid_scorchia", "asteroid_scoria", "asteroid_silicate", "asteroid_snow", "asteroid_sulfur", "asteroid_tuff",
                "asteroid_veridium", "asteroid_void_alloy_ore", "asteroid_zinc_ore", "rich_asteroid_carbon", "rich_asteroid_ice",
                "rich_asteroid_metallic", "rich_asteroid_silicate", "crystal_carbon", "crystal_ice", "crystal_metallic", "crystal_silicate"}) {
            all.put(id, rock);
        }
        String bucket = "a fluid's bucket: filled from the tank or Spout that holds the fluid its Create chain makes, never crafted";
        for (String id : new String[] {"bio_nutrient_slurry_bucket", "coolant_fluid_bucket", "hydrogen_gas_bucket", "liquid_silicon_bucket",
                "nebulite_propellant_bucket", "oxygen_gas_bucket", "purified_water_bucket"}) {
            all.put(id, bucket);
        }
        all.put("dust_bucket", "a bucket of dust: filled from a pool of dust, a Dust Tank or a Spout, never crafted");
        String wreck = "a wreck's structure block: found in the relic wrecks (data/void_reclaimer/structure/relic) and salvaged there, never crafted";
        for (String id : new String[] {"relic_array", "relic_cargo_rack", "relic_casing", "relic_crossed_chart", "relic_hull", "relic_locker", "relic_pod_cradle", "relic_seat", "relic_smashed_instruments", "wreck_emergency_light", "wreck_nav_light", "wreck_sparks"}) {
            all.put(id, wreck);
        }
        all.put("carved_block", "what is left of a block the Plate Carver cut: made in place, never crafted (plate-carver)");
        all.put("wreck_door", "the door of a wreck's locked room: it stays in the wreck and drops nothing, never crafted (wreck-locked-room)");
        String heavy = "a wreck's heavy part: found in ship wrecks and cut free with the Heavy Salvage Tool, never crafted (heavy-part-blocks)";
        for (String id : new String[] {"engine_assembly", "reactor_housing", "cargo_crane"}) {
            all.put(id, heavy);
        }
        String oldMassDriver = "one of the old three Mass Driver blocks, which have no recipe since the Launch Complex replaced them (ModRecipeProvider, "
                + "the launch_controller note); kept so a saved world still loads";
        for (String id : new String[] {"kinetic_drive_base", "magnetic_barrel_nozzle", "payload_chamber"}) {
            all.put(id, oldMassDriver);
        }
        all.put("ashen_slag", "the ground of Ruined Earth (RuinedEarthChunkGenerator): mined there, and an input of the Bio-Nutrient Slurry chain");
        all.put("data_core", "found in a wreck's locker and cut out whole with the Salvage Tool (docs/design/relics.md), never crafted");
        all.put("dense_core", "the heart of some asteroids, generated with them (asteroid/DenseCoreBlock) and mined with a drill, never crafted");
        all.put("carbon_thread", "the Spinner's output (SpinnerBlockEntity): a machine makes it from graphite, with no recipe file");
        all.put("powered_press", "creative only until its recipe's own PR (powered-press): it works, but the Replicator does not make it yet");
        all.put("quartz_wafer", "cast by a Spout over a Depot holding a Wafer Mould (machine/SpoutCasting) from Liquid Silicon: a machine makes it, with no recipe file");
        return all;
    }

    @Test
    void everyItemHasARecipeALootTableOrAReason() throws Exception {
        Set<String> given = givenByData();
        Set<String> missing = new TreeSet<>();
        for (String item : registeredItems()) {
            if (!given.contains(item) && !NO_RECIPE.containsKey(item)) {
                missing.add(item);
            }
        }
        assertTrue(missing.isEmpty(), "no recipe, loot table or reason for " + missing.size() + " items: " + missing
                + ". Give each a recipe, or add it to NO_RECIPE with why a player does not craft it.");
    }

    @Test
    void theListHoldsNothingThatHasARecipeNow() throws Exception {
        Set<String> given = givenByData();
        Set<String> stale = new TreeSet<>();
        for (String item : NO_RECIPE.keySet()) {
            if (given.contains(item)) {
                stale.add(item);
            }
        }
        assertTrue(stale.isEmpty(), "these have a recipe or loot now, so they come off NO_RECIPE: " + stale);
    }

    @Test
    void theListHoldsNothingThatIsNotRegistered() {
        Set<String> items = registeredItems();
        Set<String> gone = new TreeSet<>();
        for (String item : NO_RECIPE.keySet()) {
            if (!items.contains(item)) {
                gone.add(item);
            }
        }
        assertTrue(gone.isEmpty(), "these are not registered items, so they come off NO_RECIPE: " + gone);
    }

    @Test
    void everyReasonSaysSomething() {
        for (var entry : NO_RECIPE.entrySet()) {
            assertTrue(entry.getValue().strip().length() >= 12, entry.getKey() + " needs a reason a reader can use");
        }
    }

    /** Every item registered under our namespace: the items, which include each block's own item. */
    private static Set<String> registeredItems() {
        Set<String> all = new TreeSet<>();
        ModItems.ITEMS.getEntries().forEach(entry -> all.add(entry.getId().getPath()));
        return all;
    }

    /**
     * Item ids our namespace's data gives: a recipe's result (any kind: the Replicator's, the Fabricator's, a machine's, a kit's), and a chest, tribute
     * or other loot table's item. A block's own loot table counts only for an item other than that block, so a block that drops itself, as every
     * placed block does, is not "given".
     */
    private static Set<String> givenByData() throws Exception {
        Set<String> given = new TreeSet<>();
        for (Path dir : dataDirs("recipe")) {
            for (Path file : jsonFiles(dir)) {
                collectResults(read(file), false, given);
            }
        }
        for (Path dir : dataDirs("loot_table")) {
            for (Path file : jsonFiles(dir)) {
                Set<String> items = new TreeSet<>();
                collectLoot(read(file), items);
                String relative = dir.relativize(file).toString().replace('\\', '/');
                if (relative.startsWith("blocks/")) {
                    String block = relative.substring("blocks/".length(), relative.length() - ".json".length());
                    items.remove(block);
                }
                given.addAll(items);
            }
        }
        return given;
    }

    /**
     * The {@code data/void_reclaimer/<kind>} folders of the source tree: the generated ones and the hand-written ones. The {@code test} task's
     * classpath holds these as jars, which the folder walk below cannot enter, and it does not run from the project folder, so the project is
     * found by walking up from the working folder and from where this test's classes were built.
     */
    private static Set<Path> dataDirs(String kind) throws Exception {
        Path project = projectFolder();
        Set<Path> dirs = new TreeSet<>();
        for (String root : new String[] {"src/generated/resources", "src/main/resources"}) {
            Path dir = project.resolve(root).resolve("data").resolve("void_reclaimer").resolve(kind);
            if (Files.isDirectory(dir)) {
                dirs.add(dir);
            }
        }
        assertTrue(!dirs.isEmpty(), "no data/void_reclaimer/" + kind + " under " + project + "/src");
        return dirs;
    }

    /** The folder holding {@code src/generated}, found going up from the working folder, then from this class's build output. */
    private static Path projectFolder() throws Exception {
        Path[] starts = {Path.of("").toAbsolutePath(),
                Path.of(EveryItemHasARecipeOrAReasonTest.class.getProtectionDomain().getCodeSource().getLocation().toURI())};
        for (Path start : starts) {
            for (Path dir = start; dir != null; dir = dir.getParent()) {
                if (Files.isDirectory(dir.resolve("src/generated/resources/data/void_reclaimer"))) {
                    return dir;
                }
            }
        }
        throw new AssertionError("no folder above " + starts[0] + " or " + starts[1] + " holds src/generated/resources");
    }

    private static java.util.List<Path> jsonFiles(Path dir) throws IOException {
        try (Stream<Path> files = Files.walk(dir)) {
            return files.filter(path -> path.toString().endsWith(".json")).sorted().toList();
        }
    }

    private static JsonElement read(Path file) throws IOException {
        try (Reader in = Files.newBufferedReader(file)) {
            return JsonParser.parseReader(in);
        }
    }

    /** The ids of our namespace under any {@code result} or {@code results} of a recipe, whatever its shape. */
    private static void collectResults(JsonElement element, boolean inResult, Set<String> into) {
        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            for (var member : object.entrySet()) {
                boolean results = inResult || member.getKey().equals("result") || member.getKey().equals("results")
                        || member.getKey().equals("output") || member.getKey().equals("outputs");
                collectResults(member.getValue(), results, into);
            }
            if (inResult) {
                for (String key : new String[] {"id", "item"}) {
                    if (object.has(key) && object.get(key).isJsonPrimitive()) {
                        addOurs(object.get(key).getAsString(), into);
                    }
                }
            }
        } else if (element.isJsonArray()) {
            element.getAsJsonArray().forEach(child -> collectResults(child, inResult, into));
        } else if (inResult && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            addOurs(element.getAsString(), into);
        }
    }

    /** The item entries of a loot table, wherever they sit in its pools. */
    private static void collectLoot(JsonElement element, Set<String> into) {
        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            if (object.has("type") && object.get("type").getAsString().equals("minecraft:item") && object.has("name")) {
                addOurs(object.get("name").getAsString(), into);
            }
            object.entrySet().forEach(member -> collectLoot(member.getValue(), into));
        } else if (element.isJsonArray()) {
            element.getAsJsonArray().forEach(child -> collectLoot(child, into));
        }
    }

    private static void addOurs(String id, Set<String> into) {
        if (id.startsWith("void_reclaimer:")) {
            into.add(id.substring("void_reclaimer:".length()));
        }
    }
}
