package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The Replicator's recipes for Create Offroad's wheels (bundled with Aeronautics), for a rover on ruined Earth: one each for the wheel mount and
 * the four tires, made of Offroad's own items, gated by setting foot on Earth like the rest of the Aeronautics parts, and priced in dust.
 */
class OffroadRecipesTest {
    private static final List<String> PARTS = List.of("wheel_mount", "small_tire", "tire", "large_tire", "monstrous_tire");

    private static JsonObject recipe(String part) throws Exception {
        try (InputStream in = OffroadRecipesTest.class.getResourceAsStream("/data/void_reclaimer/recipe/replicator/offroad_" + part + ".json")) {
            assertNotNull(in, "no Replicator recipe offroad_" + part);
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        }
    }

    @Test
    void everyOffroadWheelPartHasAReplicatorRecipeMakingOffroadsOwnItemAtEarthfall() throws Exception {
        for (String part : PARTS) {
            JsonObject recipe = recipe(part);
            assertEquals("offroad:" + part, recipe.getAsJsonObject("result").get("id").getAsString(), part + " makes Offroad's own item");
            assertEquals("void_reclaimer:earthfall", recipe.get("milestone").getAsString(), part + " opens with the first step on Earth, as the Aeronautics parts do");
            assertTrue(!recipe.has("inputs"), part + " is paid in dust alone");
        }
    }

    @Test
    void aBiggerTireCostsMoreCarbonThanASmallerOne() throws Exception {
        float last = 0;
        for (String part : List.of("small_tire", "tire", "large_tire", "monstrous_tire")) {
            float carbon = recipe(part).getAsJsonObject("cost").get("void_reclaimer:carbon").getAsFloat();
            assertTrue(carbon > last, part + " costs more carbon than the tire before it: " + carbon + " after " + last);
            last = carbon;
        }
    }
}
