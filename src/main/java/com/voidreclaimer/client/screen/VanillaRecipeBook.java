package com.voidreclaimer.client.screen;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.mixin.ImageButtonAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Vanilla's recipe book is hidden on vanilla's inventory, crafting table and furnace screens (and their subclasses) while JEI is loaded
 * (the owner's q3 of 2026-12-03; {@code docs/design/ui.md}, "Vanilla screens in kit 3"): JEI is the recipe browser, and the book is not
 * restyled in kit 3. Two halves: {@link #onInit} takes the book's button (an {@link ImageButton} with vanilla's book sprites) off such a
 * screen after every init, and {@code RecipeBookHideMixin} makes the book read as closed, so the screen sits centred with no shift and JEI's
 * list beside it. Neither half ever opens, closes or sends the book's setting, so the player's saved open state stays as it was and comes
 * back whole in a game without JEI, where the book keeps vanilla's art. The rule follows JEI alone, not the kit switch
 * (row {@code n1203i-da-vkit-recipe-book-hide}). Client thread only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class VanillaRecipeBook {
    private VanillaRecipeBook() {}

    /** Whether this open screen hides its recipe book now: JEI loaded and a book screen. */
    public static boolean hides(Screen screen) {
        return screen != null && hides(ModList.get().isLoaded("jei"), screen.getClass());
    }

    /**
     * The rule, pure for the unit test: JEI is loaded and the screen is vanilla's inventory, crafting table or furnace screen (the blast
     * furnace and the smoker are furnace screens), or a subclass of one. Every other screen keeps its book, and with no JEI every screen does.
     */
    static boolean hides(boolean jeiLoaded, Class<?> screenClass) {
        return jeiLoaded
                && (InventoryScreen.class.isAssignableFrom(screenClass)
                        || CraftingScreen.class.isAssignableFrom(screenClass)
                        || AbstractFurnaceScreen.class.isAssignableFrom(screenClass));
    }

    /**
     * Takes the book's button off a screen that hides its book, after each init (a resize builds the widgets again). The button is known by
     * its sprites, vanilla's {@link RecipeBookComponent#RECIPE_BUTTON_SPRITES}; a mod's own book button with its own sprites stays.
     */
    @SubscribeEvent
    static void onInit(ScreenEvent.Init.Post event) {
        if (!hides(event.getScreen())) {
            return;
        }
        List<GuiEventListener> buttons = new ArrayList<>();
        for (GuiEventListener listener : event.getListenersList()) {
            if (listener instanceof ImageButton button
                    && RecipeBookComponent.RECIPE_BUTTON_SPRITES.equals(((ImageButtonAccessor) button).void_reclaimer$sprites())) {
                buttons.add(listener);
            }
        }
        buttons.forEach(event::removeListener);
    }
}
