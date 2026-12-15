package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * The Body tab's HUD Link socket says every refusal in the player's words (docs/design/ui.md, "HUD Link"): each reason {@link HudLinks#fit}
 * gives, a spectator, and a full inventory on a removal, and its empty socket says what a Link does.
 */
class HudLinkSocketWordsTest {
    private static final Path LANG = root().resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void everyRefusalHasItsOwnLine() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        assertNull(HudLinks.messageKey(HudLinks.Fit.OK), "a fit that went in is not a refusal");
        java.util.Set<String> lines = new java.util.HashSet<>();
        for (HudLinks.Fit fit : HudLinks.Fit.values()) {
            if (fit == HudLinks.Fit.OK) {
                continue;
            }
            String key = HudLinks.messageKey(fit);
            assertNotNull(lang.get(key), fit + " has no line: " + key);
            assertTrue(lines.add(lang.get(key).getAsString()), fit + " says what another reason says");
        }
        for (String key : new String[] {HudLinks.SPECTATOR, HudLinks.NO_ROOM}) {
            assertNotNull(lang.get(key), "no line for " + key);
            assertTrue(lang.get(key).getAsString().contains("HUD Link"), key + " does not name the HUD Link");
        }
        assertTrue(lang.get("message.void_reclaimer.hud_link.no_room").getAsString().contains("inventory slot"), "the full inventory is not named");
    }

    @Test
    void theMk2SaysItDrawsArAndGivesTheLinkBack() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        String tooltip = lang.get("item.void_reclaimer.hud_link_mk2.tooltip").getAsString();
        assertTrue(tooltip.contains("(AR)") && tooltip.contains("gives that one back"), "the Mk II's tooltip reads " + tooltip);
        assertTrue(lang.get("body.void_reclaimer.hud_link.click_swap").getAsString().contains("comes back"),
                "the socket's swap line reads " + lang.get("body.void_reclaimer.hud_link.click_swap"));
    }

    @Test
    void theEmptySocketSaysWhatALinkDoes() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        assertTrue(lang.get("body.void_reclaimer.hud_link.hint").getAsString().equals("Fit a HUD Link here: it completes your HUD."),
                "the hint reads " + lang.get("body.void_reclaimer.hud_link.hint"));
    }
}
