package com.voidreclaimer.datagen;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
