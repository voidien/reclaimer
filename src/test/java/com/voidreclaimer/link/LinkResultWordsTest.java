package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** A link that fails says why in words, never the result's code name (UI 6.5a). */
class LinkResultWordsTest {
    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(LinkResultWordsTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    @Test
    void everyResultHasWords() throws Exception {
        JsonObject lang = lang();
        for (Links.Result result : Links.Result.values()) {
            String key = ((TranslatableContents) result.text().getContents()).getKey();
            assertTrue(lang.has(key), "no words for " + result + " (" + key + ")");
            String words = lang.get(key).getAsString();
            assertTrue(!words.contains("_") && !words.equals(words.toUpperCase(java.util.Locale.ROOT)), result + " reads as a code: " + words);
        }
    }

    @Test
    void theKeyIsTheResultsNameInLowerCase() {
        assertEquals("link.void_reclaimer.result.out_of_range", ((TranslatableContents) Links.Result.OUT_OF_RANGE.text().getContents()).getKey());
    }
}
