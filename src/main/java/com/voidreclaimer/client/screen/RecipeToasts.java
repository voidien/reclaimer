package com.voidreclaimer.client.screen;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ToastAddEvent;

/**
 * Drops vanilla's "New Recipes Unlocked!" toast as it is added (idea n1121h-recipe-toast): the AI builds through the Replicator and the
 * Fabricator and has no recipe book, so the toast, which a part picked up on a frame swap sets off, points at nothing. The recipes are
 * unlocked all the same; the client config's {@code hud.recipeToasts} shows the toast again. No other toast is touched.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class RecipeToasts {
    private RecipeToasts() {}

    @SubscribeEvent
    static void onToast(ToastAddEvent event) {
        if (hides(event.getToast() instanceof RecipeToast, ClientConfig.RECIPE_TOASTS.get())) {
            event.setCanceled(true);
        }
    }

    /** Whether a toast is dropped: only the recipe toast, and only while the option to show it is off. Pure, for the unit test. */
    static boolean hides(boolean recipeToast, boolean shown) {
        return recipeToast && !shown;
    }
}
