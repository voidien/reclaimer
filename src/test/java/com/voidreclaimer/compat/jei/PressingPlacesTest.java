package com.voidreclaimer.compat.jei;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** JEI shows the Powered Press beside Create's own as a place to press. Reads the plugin's source: JEI is not there in a unit test. */
class PressingPlacesTest {
    private static final Pattern PLACE = Pattern.compile("(?m)^\\s*registration\\.addRecipeCatalyst\\(new ItemStack\\([\\w.]*ModItems\\.POWERED_PRESS\\.get\\(\\)\\), "
            + "[\\w.]*RecipeType\\.createRecipeHolderType\\([\\w.]*Create\\.asResource\\(\"pressing\"\\)\\)\\);");

    @Test
    void thePoweredPressIsAPlaceToPress() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        assertTrue(PLACE.matcher(Files.readString(root.resolve("src/main/java/com/voidreclaimer/compat/jei/VoidReclaimerJeiPlugin.java"))).find(),
                "JEI does not show the Powered Press for Create's Pressing");
    }
}
