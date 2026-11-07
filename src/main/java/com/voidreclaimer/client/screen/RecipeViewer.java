package com.voidreclaimer.client.screen;

import java.util.function.Consumer;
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

    private RecipeViewer() {}

    /** The viewer that shows how {@code stack} is made, or none. */
    public static void set(@Nullable Consumer<ItemStack> showRecipes) {
        viewer = showRecipes;
    }

    /** Whether there is a viewer to open. */
    public static boolean present() {
        return viewer != null;
    }

    /** Opens the recipes that make {@code stack}; nothing without a viewer. */
    public static void showRecipes(ItemStack stack) {
        Consumer<ItemStack> show = viewer;
        if (show != null && !stack.isEmpty()) {
            show.accept(stack);
        }
    }
}
