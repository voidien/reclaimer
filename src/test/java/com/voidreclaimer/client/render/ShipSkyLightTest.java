package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/** The sky light of what our renderers draw with the blocks' own shaders, before any ship was drawn. */
class ShipSkyLightTest {
    @Test
    void everyLoadedShaderThatHasTheNumberGetsAllOfTheSkyLight() {
        Map<String, Float> scales = new HashMap<>(Map.of("solid", 0f, "cutout", 0f, "translucent", 0.4f));
        List<Supplier<String>> shaders = List.of(() -> "solid", () -> null, () -> "without", () -> "cutout", () -> "translucent");
        ShipSkyLight.whole(shaders, shader -> scales.containsKey(shader.toLowerCase(Locale.ROOT)) ? to -> scales.put(shader, to) : null);
        assertEquals(Map.of("solid", 1f, "cutout", 1f, "translucent", 1f), scales, "a shader not loaded yet, or without the number, is passed over");
    }
}
