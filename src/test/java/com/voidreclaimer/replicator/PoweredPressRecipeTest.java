package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** The owner's price for the Powered Press (row n1225w-press-price): a Mechanical Press, 2 Power Cells, 2 circuits, 4 plates and 60 dust, at Expansion. */
class PoweredPressRecipeTest {
    private static JsonObject recipe() throws Exception {
        try (Reader in = new InputStreamReader(PoweredPressRecipeTest.class.getResourceAsStream("/data/void_reclaimer/recipe/replicator/powered_press.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    @Test
    void itTakesAMechanicalPressAndItsComponents() throws Exception {
        Map<String, Integer> taken = new TreeMap<>();
        for (JsonElement element : recipe().getAsJsonArray("inputs")) {
            JsonObject ingredient = element.getAsJsonObject().getAsJsonObject("ingredient");
            taken.put((ingredient.has("tag") ? "#" + ingredient.get("tag").getAsString() : ingredient.get("item").getAsString()), element.getAsJsonObject().get("count").getAsInt());
        }
        assertEquals(new TreeMap<>(Map.of("create:mechanical_press", 1, "#void_reclaimer:components/power_cell", 2, "#void_reclaimer:components/circuit", 2,
                "#void_reclaimer:components/plate", 4)), taken, "what the Powered Press takes");
    }

    @Test
    void itCostsSixtyDustInAll() throws Exception {
        double dust = recipe().getAsJsonObject("cost").entrySet().stream().mapToDouble(kind -> kind.getValue().getAsDouble()).sum();
        assertEquals(60.0, dust, "the dust it costs beside its components");
        assertEquals(false, recipe().has("dust_only"), "it has no second price in dust alone: it is built round a Mechanical Press");
    }

    @Test
    void itOpensWithThePowerCell() throws Exception {
        assertEquals("void_reclaimer:expansion", recipe().get("milestone").getAsString(), "when the Powered Press opens");
    }
}
