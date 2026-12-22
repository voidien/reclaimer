package com.voidreclaimer.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * The owner's names (docs/design/ui.md, "Names"): the Ship size class shows as Frigate and ships built from blocks are vessels, so no
 * text the player reads says "ship" but the story's own ships, in the relic and schematic logs (and the Rogue Wreck's Codex page, a story ship), and the portal's line to a body too big for it. Ids keep "ship".
 */
class ShipWordsTest {
    private static final Pattern SHIP = Pattern.compile("(?i)\\bships?\\b(?!/)");
    /** Story text outside the logs: the Rogue Wreck's Codex page is a story ship's (discovery-log, a draft the owner rewrites). */
    private static final java.util.Set<String> STORY = java.util.Set.of("codex.void_reclaimer.rogue_wreck.text");
    /** The one line outside the story worded with "ship", for a body too big for the portal (portal-words, row n1222y-q-portal-ship-word). */
    private static final java.util.Set<String> AS_ASKED = java.util.Set.of("message.void_reclaimer.portal.stays_in_orbit");

    @Test
    void onlyTheStoryAndThePortalSayShip() throws Exception {
        List<String> found = new ArrayList<>();
        for (Map.Entry<String, JsonElement> line : lang().entrySet()) {
            if (says(line.getKey(), line.getValue().getAsString())) {
                found.add(line.getKey() + " (\"" + line.getValue().getAsString() + "\")");
            }
        }
        assertEquals(List.of(), found, "texts saying ship: the size class is a Frigate and a block ship a vessel");
    }

    @Test
    void theCheckCatchesWhatItShould() {
        assertTrue(says("message.void_reclaimer.x", "The ship came through"));
        assertTrue(says("key.void_reclaimer.x", "Ship: Roll Left"));
        assertTrue(says("hud.void_reclaimer.x", "NO SHIP"));
        assertTrue(!says("log.void_reclaimer.relic_log_x.text", "the ships used to call home"), "the story keeps its ships");
        assertTrue(!says("item.void_reclaimer.x", "Test Starship"), "a longer word");
        assertTrue(says("void_reclaimer.configuration.x.tooltip", "The fastest any ship goes"), "the config screen too");
        assertTrue(!says("void_reclaimer.configuration.x.tooltip", "The layer (ship/motion)"), "a package path");
    }

    @Test
    void theSizeClassReadsFrigate() throws Exception {
        JsonObject lang = lang();
        assertEquals("Frigate", lang.get("body.void_reclaimer.size.ship").getAsString());
        assertEquals("Frigate", lang.get("body.void_reclaimer.chassis.ship").getAsString());
    }

    /** Whether the text under {@code key} says ship where the player reads it. A package path such as ship/motion is code, not a word. */
    static boolean says(String key, String text) {
        return !key.startsWith("log.") && !STORY.contains(key) && !AS_ASKED.contains(key) && SHIP.matcher(text).find();
    }

    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(ShipWordsTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}
