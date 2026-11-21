package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.client.hud.HudShortFormsTest;
import com.voidreclaimer.monolith.MonolithMenu;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The Data Monolith's archive line sits beside the shard slot, and no line may run to the slot: "Archive: no power to decode" ended at its
 * outline (the first look at that state, {@code /vrphoto screen monolith dark}, 2026-11-20), which only a look at the screen showed.
 */
class MonolithArchiveLineTest {
    /** The archive's five lines ({@code MonolithScreen.archive}), the ones with a number taking a worst case of three digits. */
    private static final List<String> LINES = List.of("decoding", "decode_dark", "needs_shards", "nothing_new", "archive");

    @Test
    void everyArchiveLineFitsTheRoomBesideTheShardSlot() throws Exception {
        JsonObject lang;
        try (Reader in = new InputStreamReader(MonolithArchiveLineTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        List<String> tooWide = new ArrayList<>();
        for (String line : LINES) {
            String key = "screen.void_reclaimer.monolith." + line;
            String text = lang.get(key).getAsString().replace("%%", "%").replace("%s", "100");
            int width = HudShortFormsTest.width(text);
            if (width > MonolithScreen.ARCHIVE_ROOM) {
                tooWide.add(key + " (\"" + text + "\", " + width + " of " + MonolithScreen.ARCHIVE_ROOM + " px)");
            }
        }
        assertTrue(tooWide.isEmpty(), "archive lines wider than the room left of the shard slot: " + tooWide);
    }

    @Test
    void theRoomStopsAtLeastAPixelShortOfTheShardSlotsOutline() {
        int slotOutline = MonolithMenu.ARCHIVE_X - 1;
        int lineEnd = MonolithScreen.TEXT_X + MonolithScreen.ARCHIVE_ROOM;
        assertTrue(lineEnd < slotOutline, "the line may end at " + lineEnd + ", the slot's outline is at " + slotOutline);
    }
}
