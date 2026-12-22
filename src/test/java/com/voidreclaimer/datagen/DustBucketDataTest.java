package com.voidreclaimer.datagen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The Dust Bucket's generated data: drawn with its dust in it, named with its kind, and poured into a Dust Tank by a click. */
class DustBucketDataTest {
    private static JsonObject generated(String path) throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        return JsonParser.parseString(Files.readString(root.resolve("src/generated/resources").resolve(path))).getAsJsonObject();
    }

    @Test
    void theModelIsABucketWithDustInItTintedByKind() throws IOException {
        JsonObject model = generated("assets/void_reclaimer/models/item/dust_bucket.json");
        assertEquals("neoforge:item/bucket", model.get("parent").getAsString());
        assertEquals("neoforge:fluid_container", model.get("loader").getAsString());
        assertEquals("void_reclaimer:dust", model.get("fluid").getAsString());
    }

    @Test
    void theNameHasRoomForTheKind() throws IOException {
        JsonObject lang = generated("assets/void_reclaimer/lang/en_us.json");
        assertEquals("Dust Bucket", lang.get("item.void_reclaimer.dust_bucket").getAsString());
        assertTrue(lang.get("item.void_reclaimer.dust_bucket.of").getAsString().contains("%s"));
    }

    @Test
    void aClickOnADustTankPoursIntoIt() throws IOException {
        assertTrue(generated("data/void_reclaimer/tags/block/filled_by_click.json").getAsJsonArray("values").toString().contains("\"void_reclaimer:dust_tank\""));
    }
}
