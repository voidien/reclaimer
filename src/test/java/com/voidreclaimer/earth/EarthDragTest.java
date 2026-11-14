package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class EarthDragTest {
    private static final ResourceLocation EARTH = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ruined_earth");

    private static JsonElement json(String text) {
        return JsonParser.parseString(text);
    }

    @Test
    void earthsOwnFileGivesItsDrag() {
        assertEquals(0.09, EarthDrag.pick(List.of(json("{\"dimension\":\"void_reclaimer:ruined_earth\",\"priority\":1000,\"universal_drag\":0.09}")), EARTH), 1e-12);
    }

    @Test
    void anotherDimensionsFileIsNotRead() {
        assertEquals(0.0, EarthDrag.pick(List.of(json("{\"dimension\":\"void_reclaimer:deep_space\",\"priority\":1000,\"universal_drag\":0.5}")), EARTH), 1e-12);
        assertEquals(0.0, EarthDrag.pick(List.of(), EARTH), 1e-12, "with no file, nothing is given back");
    }

    @Test
    void theHighestPriorityDecidesInAnyOrder() {
        JsonElement low = json("{\"dimension\":\"void_reclaimer:ruined_earth\",\"priority\":10,\"universal_drag\":0.5}");
        JsonElement high = json("{\"dimension\":\"void_reclaimer:ruined_earth\",\"priority\":2000,\"universal_drag\":0.2}");
        assertEquals(0.2, EarthDrag.pick(List.of(low, high), EARTH), 1e-12);
        assertEquals(0.2, EarthDrag.pick(List.of(high, low), EARTH), 1e-12);
    }

    @Test
    void aTieTakesTheLowerDrag() {
        JsonElement one = json("{\"dimension\":\"void_reclaimer:ruined_earth\",\"priority\":5,\"universal_drag\":0.3}");
        JsonElement two = json("{\"dimension\":\"void_reclaimer:ruined_earth\",\"priority\":5,\"universal_drag\":0.1}");
        assertEquals(0.1, EarthDrag.pick(List.of(one, two), EARTH), 1e-12);
        assertEquals(0.1, EarthDrag.pick(List.of(two, one), EARTH), 1e-12);
    }

    @Test
    void aWinnerWithNoGoodDragGivesNothingBack() {
        JsonElement lower = json("{\"dimension\":\"void_reclaimer:ruined_earth\",\"priority\":1,\"universal_drag\":0.09}");
        assertEquals(0.0, EarthDrag.pick(List.of(lower, json("{\"dimension\":\"void_reclaimer:ruined_earth\",\"priority\":9}")), EARTH), 1e-12, "no drag in it");
        assertEquals(0.0, EarthDrag.pick(List.of(lower, json("{\"dimension\":\"void_reclaimer:ruined_earth\",\"priority\":9,\"universal_drag\":-1}")), EARTH), 1e-12, "a negative drag");
        assertEquals(0.0, EarthDrag.pick(List.of(lower, json("{\"dimension\":\"void_reclaimer:ruined_earth\",\"priority\":9,\"universal_drag\":\"fast\"}")), EARTH), 1e-12, "not a number");
    }

    @Test
    void aFileThatIsNotADimensionsIsLeftOut() {
        JsonElement good = json("{\"dimension\":\"void_reclaimer:ruined_earth\",\"universal_drag\":0.09}");
        assertEquals(0.09, EarthDrag.pick(List.of(json("[1, 2]"), json("{\"dimension\":7,\"priority\":99,\"universal_drag\":1}"),
                json("{\"dimension\":\"Not An Id!\",\"priority\":99,\"universal_drag\":1}"), good), EARTH), 1e-12, "a missing priority counts as 0");
    }
}
