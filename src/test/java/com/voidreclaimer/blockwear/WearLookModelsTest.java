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
    /** Every full block that wears: the hull plating's fifteen grades and paints, the gondola hull, the viewport, the deck grating, the truss. */
    private static final List<String> CUBES = List.of("light_alloy_plating", "hull_plating", "armored_plating", "plum_hull_plating",
            "cyan_hull_plating", "pale_hull_plating", "dark_hull_plating", "hazard_plating",
            "steel_hull_plating", "freighter_hull_plating", "brass_hull_plating", "tread_plating", "padded_plating", "container_plating", "heat_tile_plating", "gondola_hull", "viewport", "deck_grating",
            "hull_truss");

    /** Every slab that wears: the hull plating's fifteen and the deck grating's; each one's double is its full block (block wear PR 4b). */
    private static final List<String> SLABS = List.of("light_alloy_plating_slab", "hull_plating_slab", "armored_plating_slab",
            "plum_hull_plating_slab", "cyan_hull_plating_slab", "pale_hull_plating_slab", "dark_hull_plating_slab", "hazard_plating_slab",
            "steel_hull_plating_slab", "freighter_hull_plating_slab", "brass_hull_plating_slab", "tread_plating_slab", "padded_plating_slab", "container_plating_slab", "heat_tile_plating_slab",
            "deck_grating_slab");

    /** Every stairs that wears: the hull plating's fifteen (block wear PR 4d). */
    private static final List<String> STAIRS = List.of("light_alloy_plating_stairs", "hull_plating_stairs", "armored_plating_stairs",
            "plum_hull_plating_stairs", "cyan_hull_plating_stairs", "pale_hull_plating_stairs", "dark_hull_plating_stairs", "hazard_plating_stairs",
            "steel_hull_plating_stairs", "freighter_hull_plating_stairs", "brass_hull_plating_stairs", "tread_plating_stairs", "padded_plating_stairs", "container_plating_stairs", "heat_tile_plating_stairs");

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

    @Test
    void theHullFrameKeepsItsAxisPartsAndDrawsACrackCubeOverThemAtEachStage() throws IOException {
        var parts = read("blockstates/hull_frame.json").getAsJsonArray("multipart");
        assertEquals(6, parts.size(), "three axis parts, as the frame had, and a crack part for each stage");
        String[][] axes = {{"axis", "y", "hull_frame", "0", "0"}, {"axis", "z", "hull_frame_horizontal", "90", "0"},
                {"axis", "x", "hull_frame_horizontal", "90", "90"}, {"wear", "1", "wear_crack_cube_1", "0", "0"},
                {"wear", "2", "wear_crack_cube_2", "0", "0"}, {"wear", "3", "wear_crack_cube_3", "0", "0"}};
        for (int i = 0; i < 6; i++) {
            JsonObject part = parts.get(i).getAsJsonObject();
            String[] want = axes[i];
            assertEquals(want[1], part.getAsJsonObject("when").get(want[0]).getAsString(), "part " + i + " is shown for " + want[0] + "=" + want[1]);
            JsonObject apply = part.getAsJsonObject("apply");
            assertEquals("void_reclaimer:block/" + want[2], apply.get("model").getAsString(), "part " + i);
            assertEquals(want[3], apply.has("x") ? apply.get("x").getAsString() : "0", "part " + i + "'s turn about x");
            assertEquals(want[4], apply.has("y") ? apply.get("y").getAsString() : "0", "part " + i + "'s turn about y");
        }
        for (int stage = 1; stage <= 3; stage++) {
            JsonObject crack = read("models/block/wear_crack_cube_" + stage + ".json");
            assertEquals("minecraft:cutout", crack.has("render_type") ? crack.get("render_type").getAsString() : "none (solid)",
                    "the crack cube must be cut out, or it hides the frame under it");
            assertEquals("void_reclaimer:block/wear_crack_" + stage, crack.getAsJsonObject("textures").get("crack").getAsString());
            var elements = crack.getAsJsonArray("elements");
            assertEquals(1, elements.size(), "only the crack: the frame's own parts draw the frame");
            JsonObject faces = elements.get(0).getAsJsonObject().getAsJsonObject("faces");
            assertEquals(6, faces.size());
            for (String face : faces.keySet()) {
                assertEquals("#crack", faces.getAsJsonObject(face).get("texture").getAsString(), face);
                assertEquals(face, faces.getAsJsonObject(face).get("cullface").getAsString(), face);
            }
        }
    }

    @Test
    void theViewportPaneDrawsItsNinePartsAgainInTheCrackAtEachStage() throws IOException {
        var parts = read("blockstates/viewport_pane.json").getAsJsonArray("multipart");
        assertEquals(36, parts.size(), "the pane's own nine parts, then nine crack parts for each stage");
        for (int i = 0; i < 9; i++) {
            JsonObject part = parts.get(i).getAsJsonObject();
            assertTrue(!part.has("when") || !part.getAsJsonObject("when").has("wear"), "the pane's own part " + i + " shows at every stage");
        }
        for (int stage = 1; stage <= 3; stage++) {
            for (int i = 0; i < 9; i++) {
                JsonObject part = parts.get(9 * stage + i).getAsJsonObject();
                JsonObject own = parts.get(i).getAsJsonObject();
                assertEquals(String.valueOf(stage), part.getAsJsonObject("when").get("wear").getAsString(), "crack part " + i + " at " + stage);
                if (own.has("when")) {
                    for (String key : own.getAsJsonObject("when").keySet()) {
                        assertEquals(own.getAsJsonObject("when").get(key), part.getAsJsonObject("when").get(key), "crack part " + i + " shows with its side");
                    }
                }
                String ownModel = own.getAsJsonObject("apply").get("model").getAsString();
                String crackModel = part.getAsJsonObject("apply").get("model").getAsString();
                assertEquals(ownModel.replace("void_reclaimer:block/viewport_pane", "void_reclaimer:block/wear_pane_crack_" + stage), crackModel,
                        "crack part " + i + " is the same shape as the pane's own");
                assertEquals(own.getAsJsonObject("apply").get("y"), part.getAsJsonObject("apply").get("y"), "crack part " + i + "'s turn");
                JsonObject model = read("models/block/" + crackModel.substring("void_reclaimer:block/".length()) + ".json");
                assertEquals("minecraft:cutout", model.has("render_type") ? model.get("render_type").getAsString() : "none (solid)", crackModel);
                assertEquals("void_reclaimer:block/wear_crack_" + stage, model.getAsJsonObject("textures").get("pane").getAsString(), crackModel);
            }
        }
    }

    /**
     * Each stairs' own 40 parts (four facings, two halves, five shapes), turned as before, each followed by the same shape in each stage's
     * crack, cut out, asking for that stage too and turned the same way.
     */
    @Test
    void eachStairsDrawsItsShapeAgainInTheCrackAtEachStage() throws IOException {
        for (String stairs : STAIRS) {
            var parts = read("blockstates/" + stairs + ".json").getAsJsonArray("multipart");
            assertEquals(160, parts.size(), stairs + ": 40 parts of its own, each with a crack part for each stage");
            for (int i = 0; i < parts.size(); i += 4) {
                JsonObject own = parts.get(i).getAsJsonObject();
                JsonObject when = own.getAsJsonObject("when");
                assertTrue(!when.has("wear") && when.has("facing") && when.has("half") && when.has("shape"), stairs + " part " + i + ": " + when);
                String model = own.getAsJsonObject("apply").get("model").getAsString();
                String shape = model.endsWith("_inner") ? "_inner" : model.endsWith("_outer") ? "_outer" : "";
                assertEquals("void_reclaimer:block/" + stairs + shape, model, stairs + " part " + i);
                for (int stage = 1; stage <= 3; stage++) {
                    JsonObject part = parts.get(i + stage).getAsJsonObject();
                    JsonObject asks = part.getAsJsonObject("when");
                    assertEquals(String.valueOf(stage), asks.has("wear") ? asks.get("wear").getAsString() : "every stage", stairs + " crack part " + (i + stage));
                    for (String key : when.keySet()) {
                        assertEquals(when.get(key), part.getAsJsonObject("when").get(key), stairs + " crack part " + (i + stage) + " shows with its stairs");
                    }
                    assertEquals("void_reclaimer:block/wear_stairs_crack_" + stage + shape, part.getAsJsonObject("apply").get("model").getAsString(),
                            stairs + " crack part " + (i + stage) + " is the stairs' own shape");
                    for (String turn : List.of("x", "y", "uvlock")) {
                        assertEquals(own.getAsJsonObject("apply").get(turn), part.getAsJsonObject("apply").get(turn), stairs + " crack part " + (i + stage) + "'s " + turn);
                    }
                }
            }
        }
        for (int stage = 1; stage <= 3; stage++) {
            for (String shape : List.of("", "_inner", "_outer")) {
                String name = "wear_stairs_crack_" + stage + shape;
                JsonObject model = read("models/block/" + name + ".json");
                assertEquals("minecraft:block/" + (shape.isEmpty() ? "stairs" : shape.substring(1) + "_stairs"), model.get("parent").getAsString(), name);
                assertEquals("minecraft:cutout", model.has("render_type") ? model.get("render_type").getAsString() : "none (solid)", name);
                for (String texture : List.of("bottom", "top", "side")) {
                    assertEquals("void_reclaimer:block/wear_crack_" + stage, model.getAsJsonObject("textures").get(texture).getAsString(), name + " " + texture);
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
