package com.voidreclaimer.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.VoidReclaimer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * A Data Shard or a Data Core says whose memory it holds and what it is for (first-hour pass, 2026-11-21: the first wreck's prize said
 * only "Data Shard"): every built-in kind has its words, a shard's line takes how many make a log, and a core's takes nothing.
 */
class ArchiveTooltipsTest {
    private static final Path LANG = root().resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json");

    /** The repository's root, whatever folder the test task runs in. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void aKindsWordsAreKeyedByItsId() {
        assertEquals("tooltip.void_reclaimer.relic_kind.void_reclaimer.ship", ArchiveTooltips.kindKey(VoidReclaimer.id("ship")));
        assertEquals("tooltip.void_reclaimer.relic_kind.a_pack.cargo", ArchiveTooltips.kindKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("a_pack", "cargo")));
    }

    @Test
    void everyBuiltInKindAndBothUsesHaveTheirWords() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (String kind : new String[] {"ship", "mind", "village"}) {
            assertTrue(lang.has(ArchiveTooltips.kindKey(VoidReclaimer.id(kind))), "no words for the " + kind + " kind");
        }
        String shard = lang.get(ArchiveTooltips.useKey(true)).getAsString();
        String core = lang.get(ArchiveTooltips.useKey(false)).getAsString();
        assertEquals(1, shard.split("%s", -1).length - 1, "a shard's line takes how many make a log: " + shard);
        assertTrue(!core.contains("%"), "a core's line takes nothing: " + core);
        assertTrue(shard.contains("Data Monolith") && core.contains("Data Monolith"), "both say where they are decoded");
    }
}
