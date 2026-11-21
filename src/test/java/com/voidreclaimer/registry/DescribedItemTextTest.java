package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/**
 * The line a plain item shows under its name ({@link DescribedItem}): its key, its style, and that the items a player holds in the
 * first hour (the wreck loot, the components, the raw items of the Replicator) each have one in the English lang file, read from the
 * generated file so this needs no game. What the stack really shows is {@code ItemTooltipGameTests}.
 */
class DescribedItemTextTest {
    /** The items whose line this keeps: what a player holds in the first hour, with no part or module tooltip of its own. */
    private static final List<String> DESCRIBED = List.of("relic_scrap", "plate", "motor", "circuit", "power_cell", "superconductor", "void_alloy",
            "carbon_flakes", "metallic_grains", "raw_ice_shards", "silicon_grit");
    /** NeoForge wraps a long tooltip line, and more than this runs to four lines on a small window. */
    private static final int MOST = 170;

    private static JsonObject lang() throws IOException {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return JsonParser.parseString(Files.readString(path.resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
    }

    @Test
    void theKeyIsTheItemsNameAndTooltip() {
        assertEquals("item.void_reclaimer.plate.tooltip", DescribedItem.key("item.void_reclaimer.plate"));
    }

    @Test
    void anItemWithALineShowsItGrayUnderThatKey() {
        List<String> asked = new ArrayList<>();
        Optional<Component> line = DescribedItem.line("item.void_reclaimer.plate", key -> {
            asked.add(key);
            return true;
        });
        assertEquals(List.of("item.void_reclaimer.plate.tooltip"), asked, "it asked the language for another key");
        assertTrue(line.isPresent(), "a line the language has was not shown");
        assertEquals("item.void_reclaimer.plate.tooltip", ((TranslatableContents) line.get().getContents()).getKey());
        assertEquals(ChatFormatting.GRAY.getColor(), line.get().getStyle().getColor().getValue(), "the line is not gray");
    }

    @Test
    void anItemWithNoLineShowsNothing() {
        assertFalse(DescribedItem.line("item.void_reclaimer.plate", key -> false).isPresent(), "a line the language lacks was shown");
    }

    @Test
    void everyFirstHourItemHasANameAndALineThatFits() throws IOException {
        JsonObject lang = lang();
        List<String> wrong = new ArrayList<>();
        for (String id : DESCRIBED) {
            String name = "item.void_reclaimer." + id;
            if (!lang.has(name)) {
                wrong.add(id + " is not an item of ours: no " + name);
                continue;
            }
            String key = DescribedItem.key(name);
            if (!lang.has(key) || lang.get(key).getAsString().isBlank()) {
                wrong.add(id + " has no line " + key);
            } else if (lang.get(key).getAsString().length() > MOST) {
                wrong.add(id + " has a line of " + lang.get(key).getAsString().length() + " characters, over " + MOST);
            }
        }
        assertTrue(wrong.isEmpty(), "the first-hour items' lines: " + wrong);
    }
}
