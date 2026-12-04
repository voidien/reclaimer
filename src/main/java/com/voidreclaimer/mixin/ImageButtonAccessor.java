package com.voidreclaimer.mixin;

import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.WidgetSprites;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads an {@link ImageButton}'s sprites, so {@code VanillaRecipeBook} can tell vanilla's recipe book button from any other. */
@Mixin(ImageButton.class)
public interface ImageButtonAccessor {
    @Accessor("sprites")
    WidgetSprites void_reclaimer$sprites();
}
