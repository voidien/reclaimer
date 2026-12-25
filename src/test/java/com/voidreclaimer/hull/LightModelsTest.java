package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * What the dye colours depend on, read from the generated files, since nothing else reaches them: a ship light's lit and dark models carry
 * tint index 0 on the face a dye colours (every face of the Hull Lamp, the top of the Light Strip and not its hull-plate edges), and the
 * block states do not name the colour, so one model serves every dye. {@code VoidReclaimerClient} gives that tint index its colour.
 */
class LightModelsTest {
    private static Path assets() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path.resolve("src/generated/resources/assets/void_reclaimer");
    }

    private static JsonObject read(String file) throws IOException {
        return JsonParser.parseString(Files.readString(assets().resolve(file))).getAsJsonObject();
    }

    private static JsonObject faces(String model) throws IOException {
        return read("models/block/" + model + ".json").getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("faces");
    }

    @Test
    void everyFaceOfTheHullLampCarriesTheTintIndexInBothModels() throws IOException {
        for (String model : List.of("hull_lamp", "hull_lamp_on")) {
            JsonObject faces = faces(model);
            assertEquals(6, faces.size(), model + " is a cube");
            for (String face : faces.keySet()) {
                JsonElement tint = faces.getAsJsonObject(face).get("tintindex");
                assertTrue(tint != null && tint.getAsInt() == 0, model + "'s " + face + " face should carry tint index 0, for a dye to colour it");
            }
        }
    }

    @Test
    void onlyTheTopOfTheLightStripCarriesTheTintIndexAndNotItsHullPlateEdges() throws IOException {
        for (String model : List.of("light_strip", "light_strip_on")) {
            JsonObject faces = faces(model);
            for (String face : faces.keySet()) {
                boolean tinted = faces.getAsJsonObject(face).has("tintindex");
                assertEquals(face.equals("up"), tinted, model + "'s " + face + " face: only the top, which shows the light, takes a dye");
            }
            assertEquals(0, faces.getAsJsonObject("up").get("tintindex").getAsInt());
        }
    }

    /** Only the glass of a Nav Light takes a dye; lit it shines by itself, whatever light falls on it. */
    @Test
    void aNavLightsGlassAloneIsTintedAndALitOneShinesByItself() throws IOException {
        for (String model : List.of("nav_light", "nav_light_on", "nav_light_flash")) {
            for (JsonElement element : read("models/block/" + model + ".json").getAsJsonArray("elements")) {
                JsonObject faces = element.getAsJsonObject().getAsJsonObject("faces");
                for (String side : faces.keySet()) {
                    JsonObject face = faces.getAsJsonObject(side);
                    boolean glass = face.get("texture").getAsString().equals("#lens");
                    assertEquals(glass, face.has("tintindex"), model + "'s " + side + " face");
                    assertEquals(glass && !model.equals("nav_light"), face.has("neoforge_data"), model + "'s " + side + " face shines by itself");
                }
            }
        }
    }

    @Test
    void theBlockStatesLeaveTheColourOutSoOneModelServesEveryDye() throws IOException {
        for (String block : List.of("hull_lamp", "light_strip", "nav_light")) {
            String text = Files.readString(assets().resolve("blockstates/" + block + ".json"));
            assertFalse(text.contains("color"), block + "'s block state names the colour: sixteen times the variants for one model");
            assertTrue(text.contains("lit=true") && text.contains("lit=false"), block + "'s block state should still tell lit from dark");
        }
        assertEquals(24, read("blockstates/light_strip.json").getAsJsonObject("variants").size(), "the strip: six facings, lit or not, powered or not");
        assertEquals(4, read("blockstates/hull_lamp.json").getAsJsonObject("variants").size(), "the lamp: lit or not, powered or not");
        assertEquals(24, read("blockstates/nav_light.json").getAsJsonObject("variants").size(), "the nav light: six facings, lit or not, flashing or not");
    }
}
