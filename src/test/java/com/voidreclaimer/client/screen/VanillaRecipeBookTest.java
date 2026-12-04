package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.screens.inventory.BlastFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.FurnaceScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.SmokerScreen;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import org.junit.jupiter.api.Test;

/** Where vanilla's recipe book is hidden ({@link VanillaRecipeBook}, the owner's q3), and that hiding it never writes the player's setting. */
class VanillaRecipeBookTest {
    /** The screens that have a recipe book: vanilla's inventory, the crafting table and the three furnaces. */
    private static final List<Class<?>> BOOK_SCREENS = List.of(InventoryScreen.class, CraftingScreen.class, FurnaceScreen.class,
            BlastFurnaceScreen.class, SmokerScreen.class);

    /** A mod's screen built on the crafting table's: the owner's subclass rule. */
    private static final class ModCraftingScreen extends CraftingScreen {
        private ModCraftingScreen() {
            super(null, null, null);
        }
    }

    @Test
    void theBookIsHiddenOnEveryBookScreenWhileJeiIsLoaded() {
        for (Class<?> screen : BOOK_SCREENS) {
            assertTrue(VanillaRecipeBook.hides(true, screen), screen.getSimpleName() + " hides its book with JEI");
        }
        assertTrue(VanillaRecipeBook.hides(true, ModCraftingScreen.class), "a mod's screen built on a book screen hides it too");
    }

    @Test
    void withoutJeiEveryScreenKeepsItsBook() {
        for (Class<?> screen : BOOK_SCREENS) {
            assertFalse(VanillaRecipeBook.hides(false, screen), screen.getSimpleName() + " keeps its book without JEI");
        }
        assertFalse(VanillaRecipeBook.hides(false, ModCraftingScreen.class));
    }

    @Test
    void aScreenWithNoBookIsNeverTouched() {
        for (Class<?> screen : List.of(ContainerScreen.class, StonecutterScreen.class, CreativeModeInventoryScreen.class)) {
            assertFalse(VanillaRecipeBook.hides(true, screen), screen.getSimpleName() + " is not a book screen");
        }
    }

    /** The calls that would open, close or send the book's setting: none may appear in the hiding's code. */
    private static final Pattern WRITES = Pattern.compile("\\b(setVisible|toggleVisibility|sendUpdateSettings|setOpen)\\s*\\(");

    private static Set<String> writes(String source) {
        Set<String> found = new TreeSet<>();
        Matcher matcher = WRITES.matcher(source.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", ""));
        while (matcher.find()) {
            found.add(matcher.group(1));
        }
        return found;
    }

    @Test
    void hidingTheBookNeverWritesThePlayersSetting() throws IOException {
        Path main = root().resolve("src/main/java/com/voidreclaimer");
        for (String file : List.of("client/screen/VanillaRecipeBook.java", "mixin/RecipeBookHideMixin.java")) {
            assertEquals(Set.of(), writes(Files.readString(main.resolve(file))), file + " opens, closes or sends the book");
        }
        assertEquals(Set.of("setVisible", "setOpen"), writes("book.setOpen(type, false); component.setVisible (false);"), "the scan has stopped working");
        assertEquals(Set.of(), writes("/** never setVisible(false) */ // nor toggleVisibility()"), "comments are not calls");
    }

    @Test
    void bothHalvesAreInTheClientMixinList() throws IOException {
        String mixins = Files.readString(root().resolve("src/main/resources/void_reclaimer.mixins.json"));
        String client = mixins.substring(mixins.indexOf("\"client\""));
        assertTrue(client.contains("\"RecipeBookHideMixin\""), "the book reads as closed");
        assertTrue(client.contains("\"ImageButtonAccessor\""), "the book's button is known by its sprites");
    }

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }
}
