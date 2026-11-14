package com.voidreclaimer.asteroid;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.Config;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/** The Asteroid Tug's Replicator description states how big a rock it takes: that number is the config's default. */
class TugDescriptionTest {
    @Test
    void theDescriptionNamesTheDefaultLimit() throws Exception {
        JsonObject lang;
        try (Reader in = new InputStreamReader(TugDescriptionTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        String line = lang.get("replicator.void_reclaimer.description.asteroid_tug").getAsString();
        String most = String.format(Locale.ROOT, "%,d", Config.TUG_MOST_BLOCKS.getDefault());
        assertTrue(line.contains("about " + most + " blocks"), "the tug's description doesn't say about " + most + " blocks: " + line);
    }
}
