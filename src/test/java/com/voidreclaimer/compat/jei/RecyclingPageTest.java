package com.voidreclaimer.compat.jei;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** JEI has the Recycler's page, with its items on it and the Recycler beside it. Reads the plugin's source: JEI is not there in a unit test. */
class RecyclingPageTest {
    @Test
    void theRecyclersPageIsMadeFilledAndFoundFromTheRecycler() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        String plugin = Files.readString(root.resolve("src/main/java/com/voidreclaimer/compat/jei/VoidReclaimerJeiPlugin.java"));
        for (String part : List.of("new RecyclingJeiCategory(registration.", "registration.addRecipes(RecyclingJeiCategory.TYPE, recycled(",
                "registration.addRecipeCatalyst(new ItemStack(com.voidreclaimer.registry.ModItems.RECYCLER.get()), RecyclingJeiCategory.TYPE);")) {
            assertTrue(plugin.contains(part), "the plugin has no " + part);
        }
    }
}
