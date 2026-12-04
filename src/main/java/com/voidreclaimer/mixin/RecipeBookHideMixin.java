package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.voidreclaimer.client.screen.VanillaRecipeBook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's recipe book reads as closed while {@link VanillaRecipeBook#hides} says its screen hides it (JEI loaded, on vanilla's inventory,
 * crafting table or furnace screen). {@code init} sets the book's visibility from the private {@code isVisibleAccordingToBookData}, and
 * {@code tick} compares the two each tick and calls {@code setVisible} only on a difference; with false here the book starts closed and
 * tick sees no difference, so {@code setVisible}, which writes the player's book setting and sends it to the server, never runs. The screen
 * then takes its centred place from {@code updateScreenPosition}, and the book's keys and clicks pass through as they do for a closed book.
 * Minecraft's screen is the book's own here: {@code setScreen} sets it before {@code init}, and the screen's tick is the book's caller.
 */
@Mixin(RecipeBookComponent.class)
abstract class RecipeBookHideMixin {
    @ModifyReturnValue(method = "isVisibleAccordingToBookData", at = @At("RETURN"))
    private boolean void_reclaimer$closedWhileHidden(boolean open) {
        return open && !VanillaRecipeBook.hides(Minecraft.getInstance().screen);
    }
}
