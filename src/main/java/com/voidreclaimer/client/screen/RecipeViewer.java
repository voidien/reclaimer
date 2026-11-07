package com.voidreclaimer.client.screen;

import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;

/**
 * Where our screens open an item's recipes: JEI's recipe screen while JEI is installed and running ({@code compat.jei} sets it when
 * JEI's runtime starts and clears it when it stops), else nowhere, and the buttons that would open it stay hidden. Screens reach JEI
 * only through this, so they load without it.
 */
public final class RecipeViewer {
    @Nullable
    private static Consumer<ItemStack> viewer;
    @Nullable
    private static Predicate<ItemStack> makes;

    private RecipeViewer() {}

    /**
     * The viewer that shows how a stack is made, and whether it shows any recipe for it now (it hides the Replicator's locked ones,
     * UI 4.6b); both null for none.
     */
    public static void set(@Nullable Consumer<ItemStack> showRecipes, @Nullable Predicate<ItemStack> hasRecipes) {
        viewer = showRecipes;
        makes = hasRecipes;
    }

    /** Whether there is a viewer to open. */
    public static boolean present() {
        return viewer != null;
    }

    /** Whether the viewer would show a recipe that makes {@code stack}: false without one, or when every such recipe is hidden. */
    public static boolean hasRecipes(ItemStack stack) {
        Predicate<ItemStack> test = makes;
        return test != null && !stack.isEmpty() && test.test(stack);
    }

    /** Opens the recipes that make {@code stack}; nothing without a viewer. */
    public static void showRecipes(ItemStack stack) {
        Consumer<ItemStack> show = viewer;
        if (show != null && !stack.isEmpty()) {
            show.accept(stack);
        }
    }
}
