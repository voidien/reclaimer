package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.client.hud.HudShortFormsTest;
import com.voidreclaimer.fabricator.StorageRefusal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The words for what a Fabricator's storage would not take, and which of two the screen's strip says. Item stacks need the game, so this is off the {@code fastTest} list. */
class StorageRefusalWordsTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static JsonObject lang() throws Exception {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        return JsonParser.parseString(Files.readString(root.resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
    }

    /** Each reason has its own line, which names the item, and a tip that takes no argument; a common name fits the strip whole, beside its bar. */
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
            String said = line.replace("%s", "Polished Deepslate");
            int wordX = 6 + 10 + 4;
            assertTrue(HudShortFormsTest.width(said) <= StatusStrip.wordRoom(wordX, 248 - 6 - StatusStrip.BAR), "cut in the strip: " + said);
        }
        for (String part : new String[] {"on", "no_storage", "for", "blank", "unread", "overflow", "overflow_all", "overflow_for"}) {
            assertTrue(lang.has("goggles.void_reclaimer.storage_label." + part), "no goggles line " + part);
        }
    }

    /** The player's own put is what the strip says while it is fresh; then what waits in the output; and neither when there is nothing to say. */
    @Test
    void theStripSaysThePlayersPutBeforeTheOutput() {
        StorageRefusal.Left put = new StorageRefusal.Left(StorageRefusal.FULL, new ItemStack(Items.DIRT, 12));
        StorageRefusal.Left output = new StorageRefusal.Left(StorageRefusal.NO_PLACE, new ItemStack(Items.STICK));
        assertSame(put, FabricatorScreen.leftOver(put, output));
        assertSame(output, FabricatorScreen.leftOver(StorageRefusal.Left.NOTHING, output));
        assertFalse(FabricatorScreen.leftOver(StorageRefusal.Left.NOTHING, StorageRefusal.Left.NOTHING).says());
        assertEquals(1, put.stack().getCount(), "one of the item is kept, not the stack");
        assertFalse(new StorageRefusal.Left(StorageRefusal.FULL, ItemStack.EMPTY).says(), "no item, nothing to say");
        assertNotEquals(put.line().getString(), output.line().getString());
    }
}
