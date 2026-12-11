package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitButton;
import com.voidreclaimer.client.screen.VanillaKit;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.LecternScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The lectern's Done and Take Book buttons in kit 3 (row n1203i-da-vkit-lectern): {@code createMenuControls} builds them (ordinals 0 and 1,
 * only for a player who may build; in adventure it calls {@code BookViewScreen}'s, whose one Done button {@code BookViewScreenKitMixin} kits): each is
 * a {@link KitButton} built from vanilla's own builder, its place, size, label and press kept, drawn in kit 3's thin look while the kit may
 * draw the screen ({@link VanillaKit#claim}, asked every frame, so turning {@code hud.kitVanillaScreens} off or on while a lectern is
 * open changes the buttons with the page) and as vanilla's button otherwise. The book's panel is {@code BookViewScreenKitMixin}'s.
 * One mixin class, one target; it never extends a Screen class.
 */
@Mixin(LecternScreen.class)
abstract class LecternScreenKitMixin {
    @WrapOperation(method = "createMenuControls", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/Button$Builder;build()Lnet/minecraft/client/gui/components/Button;",
                    ordinal = 0),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/Button$Builder;build()Lnet/minecraft/client/gui/components/Button;",
                    ordinal = 1)}, require = 2)
    private Button void_reclaimer$kitButton(Button.Builder builder, Operation<Button> original) {
        Screen screen = (Screen) (Object) this;
        return new KitButton(builder).thin().kitWhen(() -> VanillaKit.claim(screen));
    }
}
