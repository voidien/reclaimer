package com.voidreclaimer.codex;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The discovery log (discovery-log): a Codex category "Discoveries" after Restoration, and one page per kind of discovery, each opening
 * at its own milestone, which holds once the player has found that kind; as the generated files the game loads say. BuiltinCodex
 * itself isn't loaded here, as its milestone keys would load every built-in milestone's items.
 */
class DiscoveryLogTest {
    private static final List<String> KINDS = List.of("comet", "rogue_wreck", "rock_shower", "cloud_bloom", "wreck_surfacing");

    @Test
    void eachPageOpensAtItsKindsMilestone() throws Exception {
        for (int i = 0; i < KINDS.size(); i++) {
            String kind = KINDS.get(i);
            JsonObject page = json("/data/void_reclaimer/void_reclaimer/codex/" + kind + ".json");
            assertEquals("void_reclaimer:found_" + kind, page.get("after").getAsString(), "the " + kind + " page's milestone");
            assertEquals("void_reclaimer:discoveries", page.get("category").getAsString(), "the " + kind + " page's category");
            assertEquals(130 + 10 * i, page.get("order").getAsInt(), "the " + kind + " page's order");
        }
    }

    @Test
    void eachMilestoneAsksForItsKind() throws Exception {
        for (int i = 0; i < KINDS.size(); i++) {
            String kind = KINDS.get(i);
            JsonObject milestone = json("/data/void_reclaimer/void_reclaimer/milestone/found_" + kind + ".json");
            assertEquals(400 + i, milestone.get("order").getAsInt(), "the order of found_" + kind);
            assertEquals("{\"type\":\"void_reclaimer:discovered\",\"discovery_type\":\"void_reclaimer:" + kind + "\"}",
                    milestone.get("criterion").toString(), "found_" + kind + "'s criterion");
        }
    }

    @Test
    void discoveriesComeAfterRestoration() throws Exception {
        int restoration = json("/data/void_reclaimer/void_reclaimer/codex_category/restoration.json").get("order").getAsInt();
        int discoveries = json("/data/void_reclaimer/void_reclaimer/codex_category/discoveries.json").get("order").getAsInt();
        assertEquals(50, discoveries);
        assertTrue(discoveries > restoration, "Discoveries after Restoration: " + discoveries + " vs " + restoration);
    }

    /** The pages' text is the drafts in docs/design/lore-drafts.md, word for word, until the owner rewrites both. */
    @Test
    void thePagesSayTheDrafts() throws Exception {
        JsonObject lang = json("/assets/void_reclaimer/lang/en_us.json");
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        String drafts = Files.readString(root.resolve("docs/design/lore-drafts.md"));
        for (String kind : KINDS) {
            String text = lang.get("codex.void_reclaimer." + kind + ".text").getAsString();
            String title = lang.get("codex.void_reclaimer." + kind + ".title").getAsString();
            assertTrue(drafts.contains("**" + title + ".** " + text), "the " + kind + " page's text is its draft: " + text);
        }
    }

    private static JsonObject json(String path) throws Exception {
        try (Reader in = new InputStreamReader(DiscoveryLogTest.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}
