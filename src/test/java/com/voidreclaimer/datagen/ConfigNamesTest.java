package com.voidreclaimer.datagen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.Config;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Every config option and section has a name in the lang file, so NeoForge's config screen never shows a raw key, and each tooltip is
 * still its option's comment (docs/design/ui.md, "Config").
 */
class ConfigNamesTest {
    @Test
    void everyOptionAndSectionHasANameAndItsCommentAsTooltip() throws Exception {
        JsonObject lang;
        try (Reader in = new InputStreamReader(ConfigNamesTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        List<String> stale = ConfigNames.entries(List.of(ClientConfig.SPEC, Config.SPEC)).entrySet().stream()
                .filter(entry -> {
                    JsonElement there = lang.get(entry.getKey());
                    return there == null || !there.getAsString().equals(entry.getValue());
                })
                .map(Map.Entry::getKey)
                .toList();
        assertEquals(List.of(), stale, "config names or tooltips missing or out of date in en_us.json: run runData");
    }

    /** The most a tooltip's own text (its comment, the default line aside) may hold, so it fits the config screen at 720p (row n1130q-config-tooltip-length). */
    static final int MOST_TOOLTIP = 400;

    /** Options whose comment is a list of ids, one word each, and may run longer: the cap they keep instead. */
    static final Map<String, Integer> LISTS = Map.of(ConfigNames.PREFIX + "hiddenLayers.tooltip", 560);

    @Test
    void everyTooltipFitsTheConfigScreen() {
        List<String> long_ = ConfigNames.entries(List.of(ClientConfig.SPEC, Config.SPEC)).entrySet().stream()
                .filter(entry -> entry.getKey().endsWith(".tooltip"))
                .filter(entry -> entry.getValue().split("\n")[0].length() > LISTS.getOrDefault(entry.getKey(), MOST_TOOLTIP))
                .map(entry -> entry.getKey() + " (" + entry.getValue().split("\n")[0].length() + ")")
                .toList();
        assertEquals(List.of(), long_, "config comments over " + MOST_TOOLTIP + " characters: shorten them, then run runData");
        LISTS.keySet().forEach(key -> assertTrue(ConfigNames.entries(List.of(ClientConfig.SPEC, Config.SPEC)).containsKey(key), key + " is gone: take it off LISTS"));
    }

    @Test
    void aNameIsMadeFromTheOptions() {
        assertEquals("Pad FE per tick", ConfigNames.name("padFePerTick"));
        assertEquals("Dyson tier 1 range", ConfigNames.name("dysonTier1Range"));
        assertEquals("Shards a log", ConfigNames.name("shardsALog"));
        assertEquals("Min RPM", ConfigNames.name("minRpm"));
        assertEquals("X", ConfigNames.name("x"));
    }

    @Test
    void aTooltipIsTheCommentWithoutTheRangeTheScreenDraws() {
        assertEquals("Speck density multiplier.\nDefault: 1.0", ConfigNames.tooltip("Speck density multiplier.\n Default: 1.0\n Range: 0.1 ~ 3.0"));
        assertEquals("Up to 50%% faster.", ConfigNames.tooltip("Up to 50% faster."));
    }
}
