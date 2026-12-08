package com.voidreclaimer.datagen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The shared {@code c:} tags, the owner's standing rule of 2026-12-07 (docs/design/extension-points.md, "Shared c: tags"): every
 * ingot, dust, plate, string and fluid of ours, and every bucket, is in its shared tag in the generated data, under the name the
 * owner chose. A new material shaped like one (an id ending in _ingot, _dust, _plate, _sheet, _thread or _powder in
 * {@code ModMaterials}) fails here until it has a tag or a reason in {@link #NOT_SHARED}.
 */
class MaterialsTaggedTest {
    private static final String TAGS = "src/generated/resources/data/c/tags/";

    /** The names of 2026-12-07 (rows n1207b-*), item id to tag path. */
    private static final Map<String, String> ITEMS = new LinkedHashMap<>();
    static {
        ITEMS.put("doped_silicon_ingot", "ingots/doped_silicon");
        ITEMS.put("pure_silicon_dust", "dusts/silicon");
        ITEMS.put("fine_carbon_powder", "dusts/carbon");
        ITEMS.put("micro_alloy_sheet", "plates/micro_alloy");
        ITEMS.put("carbon_composite_plate", "plates/carbon_composite");
        ITEMS.put("void_alloy", "ingots/void_alloy");
        ITEMS.put("high_purity_graphite", "gems/graphite");
        ITEMS.put("carbon_thread", "strings/carbon");
    }

    /** Fluid id to its shared name: each under its own, the gases and coolant without their suffix. */
    private static final Map<String, String> FLUIDS = new LinkedHashMap<>();
    static {
        FLUIDS.put("purified_water", "purified_water");
        FLUIDS.put("oxygen_gas", "oxygen");
        FLUIDS.put("hydrogen_gas", "hydrogen");
        FLUIDS.put("nebulite_propellant", "nebulite_propellant");
        FLUIDS.put("coolant_fluid", "coolant");
        FLUIDS.put("liquid_silicon", "liquid_silicon");
        FLUIDS.put("bio_nutrient_slurry", "bio_nutrient_slurry");
    }

    /** Material-shaped ids kept out on purpose. */
    private static final Map<String, String> NOT_SHARED = Map.of(
            "plate", "a generic component made from Metallic dust: c:plates/iron would make it an iron plate (the owner, 2026-12-07)",
            "coolant_frame_plate", "a machine part, not a material plate");

    private static final Pattern MATERIAL = Pattern.compile("add\\(\"([a-z0-9_]+(?:_ingot|_dust|_plate|_sheet|_thread|_powder)|plate)\"");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static Set<String> values(String kind, String path) throws IOException {
        Path file = root().resolve(TAGS + kind + "/" + path + ".json");
        Set<String> out = new TreeSet<>();
        if (!Files.exists(file)) {
            return out;
        }
        for (JsonElement value : JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray("values")) {
            out.add(value.isJsonObject() ? value.getAsJsonObject().get("id").getAsString() : value.getAsString());
        }
        return out;
    }

    @Test
    void everyMaterialIsInItsSharedItemTag() throws IOException {
        List<String> missing = new ArrayList<>();
        for (var entry : ITEMS.entrySet()) {
            if (!values("item", entry.getValue()).contains("void_reclaimer:" + entry.getKey())) {
                missing.add(entry.getKey() + " not in c:" + entry.getValue());
            }
        }
        assertEquals(List.of(), missing, "run ./gradlew runData after changing ModItemTagsProvider.SHARED");
    }

    @Test
    void everyFluidAndItsBucketAreInTheirSharedTags() throws IOException {
        List<String> missing = new ArrayList<>();
        for (var entry : FLUIDS.entrySet()) {
            if (!values("fluid", entry.getValue()).contains("void_reclaimer:" + entry.getKey())) {
                missing.add(entry.getKey() + " not in fluid tag c:" + entry.getValue());
            }
            if (!values("item", "buckets/" + entry.getValue()).contains("void_reclaimer:" + entry.getKey() + "_bucket")) {
                missing.add(entry.getKey() + "_bucket not in c:buckets/" + entry.getValue());
            }
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void ourLiquidSiliconSharesItsTagWithTfmgs() throws IOException {
        assertTrue(values("fluid", "liquid_silicon").contains("tfmg:liquid_silicon"), "c:liquid_silicon lacks TFMG's (optional) entry");
        assertTrue(values("item", "ingots/silicon").isEmpty(), "c:ingots/silicon is TFMG's: our doped ingot stays out of it");
        assertTrue(values("item", "plates/iron").isEmpty(), "our Plate stays out of c:plates/iron");
    }

    @Test
    void everyMaterialShapedItemHasATagOrAReason() throws IOException {
        String source = Files.readString(root().resolve("src/main/java/com/voidreclaimer/registry/ModMaterials.java"));
        Matcher matcher = MATERIAL.matcher(source);
        List<String> untagged = new ArrayList<>();
        int seen = 0;
        while (matcher.find()) {
            seen++;
            String id = matcher.group(1);
            if (!ITEMS.containsKey(id) && !NOT_SHARED.containsKey(id)) {
                untagged.add(id);
            }
        }
        assertTrue(seen >= 7, "read only " + seen + " material ids from ModMaterials: has its add(\"id\" form changed?");
        assertEquals(List.of(), untagged, "a new material takes its shared c: tag in the same change (docs/design/extension-points.md, \"Shared c: tags\")");
    }

    @Test
    void theListedFluidsAreEveryFluid() throws IOException {
        String source = Files.readString(root().resolve("src/main/java/com/voidreclaimer/registry/ModFluids.java"));
        Matcher matcher = Pattern.compile("= fluid\\(\"([a-z0-9_]+)\"").matcher(source);
        Set<String> ids = new TreeSet<>();
        while (matcher.find()) {
            ids.add(matcher.group(1));
        }
        assertEquals(new TreeSet<>(FLUIDS.keySet()), ids);
        try (Stream<Path> files = Files.list(root().resolve(TAGS + "fluid"))) {
            assertTrue(files.count() >= FLUIDS.size());
        }
    }
}
