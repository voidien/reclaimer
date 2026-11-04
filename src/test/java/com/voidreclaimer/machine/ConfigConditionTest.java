package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.Config;
import org.junit.jupiter.api.Test;

class ConfigConditionTest {
    @Test
    void codecRoundTripsTheKey() {
        ConfigCondition condition = new ConfigCondition("iceChain");
        var json = ConfigCondition.CODEC.codec().encodeStart(JsonOps.INSTANCE, condition).getOrThrow();
        assertEquals("iceChain", ((JsonObject) json).get("key").getAsString());
        assertEquals(condition, ConfigCondition.CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow());
    }

    /** Toggles that start off by design: the crafting table's recipe is gone unless a player turns it back on (the owner's answers of 2026-11-04). */
    private static final java.util.Set<String> OFF_BY_DESIGN = java.util.Set.of("craftingTableRecipe");

    @Test
    void everyToggleDefaultsOnButThoseOffByDesignAndUnknownOnesCountAsOn() {
        assertTrue(Config.TOGGLES.size() >= 6);
        Config.TOGGLES.keySet().forEach(key -> assertEquals(!OFF_BY_DESIGN.contains(key), Config.isEnabled(key), key));
        assertTrue(Config.TOGGLES.keySet().containsAll(OFF_BY_DESIGN), "an off-by-design toggle is gone: " + OFF_BY_DESIGN);
        assertTrue(Config.isEnabled("no_such_toggle"));
    }
}
