package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.VoidReclaimer;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The Replicator's line saying what one placed block is ({@code replicator.void_reclaimer.what_it_is.<block>}, the owner's answer of 2026-11-23, row
 * {@code t1123a-what-it-is-choices}): where the generated English file has one, it is the block item's own tooltip word for word, it is not the recipe's
 * description over again, and it belongs to a Replicator recipe whose first result is that block. Read from the generated files, so this needs no game.
 */
class WhatItIsLangTest {
    private static final String PREFIX = "replicator.void_reclaimer.what_it_is.";

    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(WhatItIsLangTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    private static List<String> blocks(JsonObject lang) {
        List<String> blocks = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : lang.entrySet()) {
            if (entry.getKey().startsWith(PREFIX)) {
                blocks.add(entry.getKey().substring(PREFIX.length()));
            }
        }
        return blocks;
    }

    @Test
    void theKeyIsDerivedFromTheBlockItemId() {
        assertEquals(PREFIX + "hull_plating", WhatItIs.key(VoidReclaimer.id("hull_plating")));
        assertEquals("replicator.addon.what_it_is.plasma_glass",
                WhatItIs.key(ResourceLocation.fromNamespaceAndPath("addon", "plasma_glass")));
    }

    @Test
    void theBlocksWithALineAreMostOfTheHandWrittenTooltips() throws Exception {
        // A floor, so a datagen that stopped writing the keys fails here and not only in a client: 39 blocks had one when this was written.
        List<String> blocks = blocks(lang());
        assertTrue(blocks.size() >= 35, "only " + blocks.size() + " blocks have a line saying what they are: " + blocks);
    }

    @Test
    void aLineIsTheBlockItemsTooltipWordForWord() throws Exception {
        JsonObject lang = lang();
        List<String> wrong = new ArrayList<>();
        for (String block : blocks(lang)) {
            String tooltip = lang.has("block.void_reclaimer." + block + ".tooltip") ? lang.get("block.void_reclaimer." + block + ".tooltip").getAsString() : null;
            if (!lang.get(PREFIX + block).getAsString().equals(tooltip)) {
                wrong.add(block);
            }
        }
        assertTrue(wrong.isEmpty(), "lines that differ from the block's tooltip, so the two can drift: " + wrong);
    }

    @Test
    void aLineIsNotTheDescriptionAgain() throws Exception {
        JsonObject lang = lang();
        List<String> same = new ArrayList<>();
        for (String block : blocks(lang)) {
            JsonElement description = lang.get("replicator.void_reclaimer.description." + block);
            if (description != null && description.getAsString().equals(lang.get(PREFIX + block).getAsString())) {
                same.add(block);
            }
        }
        assertTrue(same.isEmpty(), "the box would say the same thing twice for: " + same);
        assertNotEquals(0, blocks(lang).size());
    }

    @Test
    void aLineBelongsToARecipeWhoseFirstResultIsThatBlock() throws Exception {
        JsonObject lang = lang();
        List<String> orphans = new ArrayList<>();
        for (String block : blocks(lang)) {
            var url = WhatItIsLangTest.class.getResource("/data/void_reclaimer/recipe/replicator/" + block + ".json");
            if (url == null) {
                orphans.add(block + " (no recipe of that name)");
                continue;
            }
            JsonObject recipe;
            try (Reader in = new InputStreamReader(url.openStream(), StandardCharsets.UTF_8)) {
                recipe = JsonParser.parseReader(in).getAsJsonObject();
            }
            JsonObject first = recipe.has("result") ? recipe.getAsJsonObject("result") : recipe.getAsJsonArray("results").get(0).getAsJsonObject();
            if (!first.get("id").getAsString().equals("void_reclaimer:" + block)) {
                orphans.add(block + " (its recipe makes " + first.get("id").getAsString() + ")");
            }
        }
        assertTrue(orphans.isEmpty(), "lines the Replicator would never show: " + orphans);
    }
}
