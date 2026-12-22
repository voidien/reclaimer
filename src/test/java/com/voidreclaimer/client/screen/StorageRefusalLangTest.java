package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.client.hud.HudShortFormsTest;
import com.voidreclaimer.fabricator.StorageRefusal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The words for what a Fabricator's storage would not take, and a Storage Label's goggles lines. */
class StorageRefusalLangTest {
    private static JsonObject lang() throws Exception {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        return JsonParser.parseString(Files.readString(root.resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
    }

    /** Each reason has its own line, which names the item, and a tip that takes no argument; a name as long as "Copper Ingot" fits the strip whole, beside its bar (a longer one is cut there, and whole in the tooltip). */
    @Test
    void everyReasonHasALineThatNamesTheItemAndATip() throws Exception {
        JsonObject lang = lang();
        Set<String> lines = new HashSet<>();
        for (StorageRefusal why : StorageRefusal.values()) {
            if (why == StorageRefusal.NONE) {
                assertFalse(lang.has(why.key()), "nothing left over needs no line");
                continue;
            }
            assertTrue(lang.has(why.key()) && lang.has(why.tipKey()), "no words for " + why);
            String line = lang.get(why.key()).getAsString();
            assertTrue(line.contains("%s"), why + " does not name the item: " + line);
            assertFalse(lang.get(why.tipKey()).getAsString().contains("%"), why + "'s tip takes no argument");
            assertTrue(lines.add(line), "two reasons say " + line);
            String said = line.replace("%s", "Copper Ingot");
            int wordX = 6 + 10 + 4;
            assertTrue(HudShortFormsTest.width(said) <= StatusStrip.wordRoom(wordX, 248 - 6 - StatusStrip.BAR), "cut in the strip: " + said);
        }
        for (String part : new String[] {"on", "no_storage", "for", "blank", "unread", "overflow", "overflow_all", "overflow_for"}) {
            assertTrue(lang.has("goggles.void_reclaimer.storage_label." + part), "no goggles line " + part);
        }
    }
}
