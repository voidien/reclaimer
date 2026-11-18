package com.voidreclaimer.blockwear;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/**
 * The crack overlays of block wear PR 4a, read from the generated files, since nothing else reaches a block's look: each full block that
 * wears is its whole model at stage 0 and, worn, damaged and failing, the same cube with that stage's crack drawn over it, cut out.
 */
class WearLookModelsTest {
    /** Every full block that wears: the hull plating's eight grades and paints, the gondola hull, the viewport, the deck grating, the truss. */
    private static final List<String> CUBES = List.of("light_alloy_plating", "hull_plating", "armored_plating", "plum_hull_plating",
            "cyan_hull_plating", "pale_hull_plating", "dark_hull_plating", "hazard_plating", "gondola_hull", "viewport", "deck_grating",
            "hull_truss");

    /** Every slab that wears: the hull plating's eight and the deck grating's; each one's double is its full block (block wear PR 4b). */
    private static final List<String> SLABS = List.of("light_alloy_plating_slab", "hull_plating_slab", "armored_plating_slab",
            "plum_hull_plating_slab", "cyan_hull_plating_slab", "pale_hull_plating_slab", "dark_hull_plating_slab", "hazard_plating_slab",
            "deck_grating_slab");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static JsonObject read(String file) throws IOException {
        return JsonParser.parseString(Files.readString(root().resolve("src/generated/resources/assets/void_reclaimer/" + file)))
                .getAsJsonObject();
    }

    private static String model(String block, String stage) throws IOException {
        return read("blockstates/" + block + ".json").getAsJsonObject("variants").getAsJsonObject("wear=" + stage).get("model").getAsString();
    }

    @Test
    void aWholeBlockKeepsItsModelAndEachStageHasItsOwn() throws IOException {
        for (String block : CUBES) {
            JsonObject variants = read("blockstates/" + block + ".json").getAsJsonObject("variants");
            assertEquals(Set.of("wear=0", "wear=1", "wear=2", "wear=3"), variants.keySet(), block + ": one look per stage");
            assertEquals("void_reclaimer:block/" + block, model(block, "0"), block + " whole should look as it always did");
            for (int stage = 1; stage <= 3; stage++) {
                assertEquals("void_reclaimer:block/" + block + "_wear_" + stage, model(block, String.valueOf(stage)),
                        block + " at stage " + stage + " should show its crack");
            }
        }
    }

    @Test
    void eachStageIsTheSameCubeWithThatStagesCrackOverItCutOut() throws IOException {
        for (String block : CUBES) {
            String texture = read("models/block/" + block + ".json").getAsJsonObject("textures").get("all").getAsString();
            for (int stage = 1; stage <= 3; stage++) {
                JsonObject worn = read("models/block/" + block + "_wear_" + stage + ".json");
                String name = block + "_wear_" + stage;
                assertEquals("void_reclaimer:block/wear_cube", worn.get("parent").getAsString(), name);
                assertEquals(texture, worn.getAsJsonObject("textures").get("all").getAsString(), name + " should be drawn with the block's own texture");
                assertEquals("void_reclaimer:block/wear_crack_" + stage, worn.getAsJsonObject("textures").get("crack").getAsString(), name);
                assertEquals("minecraft:cutout", worn.has("render_type") ? worn.get("render_type").getAsString() : "none (solid)",
                        name + " must be cut out, or the crack's clear pixels draw black over the block");
            }
        }
    }

    @Test
    void theParentDrawsTheBlockThenTheCrackOverItOnEveryFace() throws IOException {
        var elements = read("models/block/wear_cube.json").getAsJsonArray("elements");
        assertEquals(2, elements.size(), "the block, then the crack over it");
        String[] textures = {"#all", "#crack"};
        for (int i = 0; i < 2; i++) {
            JsonObject element = elements.get(i).getAsJsonObject();
            assertEquals("[0,0,0]", element.get("from").toString().replace(".0", ""), "a full cube");
            assertEquals("[16,16,16]", element.get("to").toString().replace(".0", ""), "a full cube");
            JsonObject faces = element.getAsJsonObject("faces");
            assertEquals(6, faces.size(), "every face of element " + i);
            for (String face : faces.keySet()) {
                assertEquals(textures[i], faces.getAsJsonObject(face).get("texture").getAsString(), face + " of element " + i);
                assertEquals(face, faces.getAsJsonObject(face).get("cullface").getAsString(), "hidden faces stay culled: " + face);
            }
        }
    }

    @Test
    void aSlabsHalvesAndItsDoubleEachShowTheirStage() throws IOException {
        for (String slab : SLABS) {
            String full = slab.substring(0, slab.length() - "_slab".length());
            JsonObject variants = read("blockstates/" + slab + ".json").getAsJsonObject("variants");
            assertEquals(12, variants.size(), slab + ": bottom, top and double, at four stages each");
            for (int stage = 0; stage <= 3; stage++) {
                String suffix = stage == 0 ? "" : "_wear_" + stage;
                assertEquals("void_reclaimer:block/" + slab + suffix, model(variants, "type=bottom,wear=" + stage), slab + " bottom " + stage);
                assertEquals("void_reclaimer:block/" + slab + "_top" + suffix, model(variants, "type=top,wear=" + stage), slab + " top " + stage);
                assertEquals("void_reclaimer:block/" + full + suffix, model(variants, "type=double,wear=" + stage),
                        slab + " double at " + stage + " should look as its full block does");
            }
            String texture = read("models/block/" + slab + ".json").getAsJsonObject("textures").get("side").getAsString();
            for (int stage = 1; stage <= 3; stage++) {
                for (String half : List.of("", "_top")) {
                    String name = slab + half + "_wear_" + stage;
                    JsonObject worn = read("models/block/" + name + ".json");
                    assertEquals("void_reclaimer:block/wear_slab" + half, worn.get("parent").getAsString(), name);
                    assertEquals(texture, worn.getAsJsonObject("textures").get("all").getAsString(), name + " should be drawn with the slab's own texture");
                    assertEquals("void_reclaimer:block/wear_crack_" + stage, worn.getAsJsonObject("textures").get("crack").getAsString(), name);
                    assertEquals("minecraft:cutout", worn.has("render_type") ? worn.get("render_type").getAsString() : "none (solid)", name);
                }
            }
        }
    }

    @Test
    void theSlabParentsDrawTheHalfThenTheCrackOverItAndKeepTheInnerFaceUnculled() throws IOException {
        for (String half : List.of("", "_top")) {
            var elements = read("models/block/wear_slab" + half + ".json").getAsJsonArray("elements");
            assertEquals(2, elements.size(), "the half, then the crack over it");
            String inner = half.isEmpty() ? "up" : "down";
            String from = half.isEmpty() ? "[0,0,0]" : "[0,8,0]";
            String to = half.isEmpty() ? "[16,8,16]" : "[16,16,16]";
            String[] textures = {"#all", "#crack"};
            for (int i = 0; i < 2; i++) {
                JsonObject element = elements.get(i).getAsJsonObject();
                assertEquals(from, element.get("from").toString().replace(".0", ""), "wear_slab" + half);
                assertEquals(to, element.get("to").toString().replace(".0", ""), "wear_slab" + half);
                JsonObject faces = element.getAsJsonObject("faces");
                assertEquals(6, faces.size());
                for (String face : faces.keySet()) {
                    assertEquals(textures[i], faces.getAsJsonObject(face).get("texture").getAsString(), face);
                    if (face.equals(inner)) {
                        assertTrue(!faces.getAsJsonObject(face).has("cullface"), "the slab's inner face shows whatever is beside it: " + face);
                    } else {
                        assertEquals(face, faces.getAsJsonObject(face).get("cullface").getAsString(), face);
                    }
                }
            }
        }
    }

    private static String model(JsonObject variants, String key) {
        return variants.has(key) ? variants.getAsJsonObject(key).get("model").getAsString() : "no variant " + key;
    }

    @Test
    void eachCrackIsMostlyClearAndGrowsWithItsStage() throws IOException {
        int before = 0;
        for (int stage = 1; stage <= 3; stage++) {
            BufferedImage image = ImageIO.read(root().resolve("src/main/resources/assets/void_reclaimer/textures/block/wear_crack_" + stage + ".png")
                    .toFile());
            assertEquals(16, image.getWidth());
            assertEquals(16, image.getHeight());
            int drawn = 0;
            for (int x = 0; x < 16; x++) {
                for (int y = 0; y < 16; y++) {
                    if ((image.getRGB(x, y) >>> 24) > 25) {
                        drawn++;
                    }
                }
            }
            assertTrue(drawn > before, "stage " + stage + "'s crack should cover more than the stage before's");
            assertTrue(drawn < 128, "stage " + stage + "'s crack should leave most of the block showing");
            before = drawn;
        }
    }
}
