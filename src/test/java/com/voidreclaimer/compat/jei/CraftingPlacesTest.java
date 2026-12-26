package com.voidreclaimer.compat.jei;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** What JEI shows beside the crafting table as a place to craft. Reads the plugin's source: JEI is not there in a unit test. */
class CraftingPlacesTest {
    private static final Pattern PLACE = Pattern.compile("(?m)^\\s*registration\\.addRecipeCatalyst\\(new ItemStack\\([\\w.]*ModItems\\.(\\w+)\\.get\\(\\)\\), [\\w.]*RecipeTypes\\.CRAFTING\\);");

    @Test
    void theGalleyCounterAndTheFabricatorArePlacesToCraft() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        Matcher places = PLACE.matcher(Files.readString(root.resolve("src/main/java/com/voidreclaimer/compat/jei/VoidReclaimerJeiPlugin.java")));
        TreeSet<String> found = new TreeSet<>();
        while (places.find()) {
            found.add(places.group(1));
        }
        assertEquals("[FABRICATOR, GALLEY_COUNTER]", found.toString(), "the places JEI shows for a crafting recipe");
    }
}
