package com.voidreclaimer.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.api.component.ComponentKind;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Components in wrecks (the owner's answers of 2026-11-05): the rule, and the shipped loot tables held to it. */
class ComponentLootTest {
    private static final Map<String, Integer> RANKS = Map.of("small", ComponentLoot.SMALL, "medium", ComponentLoot.MEDIUM,
            "large", ComponentLoot.LARGE, "huge", ComponentLoot.HUGE);

    /** A locker table's entries: item id to the entry. */
    private static Map<String, JsonObject> entries(String size) throws Exception {
        try (Reader in = new InputStreamReader(ComponentLootTest.class.getResourceAsStream("/data/void_reclaimer/loot_table/relic/" + size + ".json"), StandardCharsets.UTF_8)) {
            JsonObject table = JsonParser.parseReader(in).getAsJsonObject();
            Map<String, JsonObject> byItem = new TreeMap<>();
            for (JsonElement element : table.getAsJsonArray("pools").get(0).getAsJsonObject().getAsJsonArray("entries")) {
                JsonObject entry = element.getAsJsonObject();
                byItem.put(entry.get("name").getAsString(), entry);
            }
            return byItem;
        }
    }

    @Test
    void theFirstKindsAreInEveryWreckAndTheLateOnesOnlyInBiggerOnes() {
        for (int rank = ComponentLoot.SMALL; rank <= ComponentLoot.HUGE; rank++) {
            assertTrue(ComponentLoot.appears(1, rank), "a first kind in a wreck of rank " + rank);
        }
        assertFalse(ComponentLoot.appears(2, ComponentLoot.SMALL), "a power cell in a small wreck");
        assertTrue(ComponentLoot.appears(2, ComponentLoot.MEDIUM));
        assertFalse(ComponentLoot.appears(3, ComponentLoot.MEDIUM), "a superconductor in a medium wreck");
        assertTrue(ComponentLoot.appears(3, ComponentLoot.LARGE));
    }

    @Test
    void aKindMakesMoreOfABiggerWrecksLoot() {
        assertEquals(1, ComponentLoot.weight(1, ComponentLoot.SMALL));
        assertEquals(4, ComponentLoot.weight(1, ComponentLoot.HUGE));
        assertEquals(1, ComponentLoot.weight(3, ComponentLoot.LARGE));
        assertEquals(2, ComponentLoot.weight(3, ComponentLoot.HUGE));
        assertEquals(0, ComponentLoot.weight(3, ComponentLoot.SMALL));
    }

    @Test
    void aLaterKindComesInSmallerHeaps() {
        assertEquals(3, ComponentLoot.most(1));
        assertEquals(2, ComponentLoot.most(2));
        assertEquals(1, ComponentLoot.most(3));
        assertEquals(1, ComponentLoot.most(ComponentKind.MAX_TIER));
    }

    @Test
    void everyWrecksLockerHoldsExactlyTheKindsItsRankAllows() throws Exception {
        for (var size : RANKS.entrySet()) {
            Map<String, JsonObject> entries = entries(size.getKey());
            for (var kind : ComponentKinds.BUILTIN.entrySet()) {
                String item = kind.getValue().item().toString();
                int tier = kind.getValue().tier();
                if (!ComponentLoot.appears(tier, size.getValue())) {
                    assertFalse(entries.containsKey(item), size.getKey() + " holds " + item);
                    continue;
                }
                assertTrue(entries.containsKey(item), size.getKey() + " has no " + item);
                JsonObject entry = entries.get(item);
                // A weight of 1 is the default and is not written.
                assertEquals(ComponentLoot.weight(tier, size.getValue()), entry.has("weight") ? entry.get("weight").getAsInt() : 1, size.getKey() + " weight of " + item);
                JsonObject count = entry.getAsJsonArray("functions").get(0).getAsJsonObject().getAsJsonObject("count");
                assertEquals(1f, count.get("min").getAsFloat(), item);
                assertEquals((float) ComponentLoot.most(tier), count.get("max").getAsFloat(), size.getKey() + " most of " + item);
            }
        }
    }

    @Test
    void theOldStoresAreStillThere() throws Exception {
        for (String size : RANKS.keySet()) {
            Map<String, JsonObject> entries = entries(size);
            assertEquals(6, entries.get("void_reclaimer:relic_scrap").get("weight").getAsInt(), size);
            assertEquals(3, entries.get("minecraft:iron_ingot").get("weight").getAsInt(), size);
            assertEquals(3, entries.get("minecraft:copper_ingot").get("weight").getAsInt(), size);
        }
    }

    @Test
    void everyBuiltInKindIsInTheBiggestWreck() throws Exception {
        Map<String, JsonObject> huge = entries("huge");
        for (ResourceLocation id : ComponentKinds.BUILTIN.keySet()) {
            assertTrue(huge.containsKey(ComponentKinds.BUILTIN.get(id).item().toString()), id + " is not in the huge wreck's lockers");
        }
    }
}
