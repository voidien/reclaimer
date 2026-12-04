package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's creative inventory in kit 3 ({@link VanillaKit}; and a mod's screen built on {@code CreativeModeInventoryScreen}), on a tab whose
 * background is one of vanilla's three ({@link VanillaKitLayout#CREATIVE_TEXTURES}: the item tabs', the search tab's, the survival inventory
 * tab's). A tab with its own background (Create's) keeps its art, and its tab strip too: the original blits run and {@link VanillaKit#decline}
 * says why. {@code renderBg} draws the open tab's texture in one blit over the 195 x 136 image (vanilla's line 847); that blit is replaced
 * here, at its own place, by {@link KitMarks#creative}: the panel, the wells, the search box's face round the box's own place and width,
 * the scroll strip's track, and on the survival tab the model's pane and the bin's cross. The scroll thumb it draws next (line 854) becomes
 * a kit thumb at the call's own place, only for vanilla's two thumb ids ({@link KitMarks#listThumb}; cyan while vanilla's {@code scrolling}
 * says it is dragged). {@code renderTabButton}'s sprite (line 928) becomes a kit tab that stops at the panel's edge ({@link KitMarks#creativeTab}),
 * only for vanilla's tab ids; it is decided from the open tab's background, as the panel is, since the closed tabs are drawn before the
 * background. The searchBox, the player on the survival tab and the rest of {@code renderBg} still run, as do other mods' injections into
 * it. One target; it never extends a Screen class: it casts to {@code AbstractContainerScreen} and reads vanilla's fields through
 * {@code @Shadow}.
 */
@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeInventoryKitMixin {
    @Shadow
    private static CreativeModeTab selectedTab;
    @Shadow
    private EditBox searchBox;
    @Shadow
    private boolean scrolling;
    @Shadow
    @Nullable
    private Slot destroyItemSlot;

    /** Whether the kit draws this frame's creative screen: the open tab's background is vanilla's and the switch says yes. */
    private boolean void_reclaimer$kitted(AbstractContainerScreen<?> screen) {
        return !VanillaKitLayout.ownTexture(selectedTab.getBackgroundTexture().toString(), VanillaKitLayout.CREATIVE_TEXTURES)
                && VanillaKit.claim(screen);
    }

    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void void_reclaimer$kitPanel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (VanillaKitLayout.ownTexture(texture.toString(), VanillaKitLayout.CREATIVE_TEXTURES)) {
            VanillaKit.decline(screen);
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        VanillaKitLayout.Rect search = null;
        boolean typing = false;
        if (selectedTab.hasSearchBar() && this.searchBox != null && this.searchBox.isVisible()) {
            search = new VanillaKitLayout.Rect(this.searchBox.getX() - x, this.searchBox.getY() - y, this.searchBox.getWidth(),
                    this.searchBox.getHeight());
            typing = this.searchBox.isFocused();
        }
        Slot bin = selectedTab.getType() == CreativeModeTab.Type.INVENTORY ? this.destroyItemSlot : null;
        KitMarks.creative(graphics, screen, x, y, search, typing, selectedTab.canScroll(), bin);
    }

    /** {@code renderBg}'s one sprite (vanilla's line 854): the scroll thumb, live or disabled, by the tab's scroller id. */
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V", ordinal = 0))
    private void void_reclaimer$kitThumb(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
            Operation<Void> original) {
        int live = VanillaKitLayout.thumbLive(sprite.toString());
        if (live < 0 || !VanillaKit.drawnBy((AbstractContainerScreen<?>) (Object) this)) {
            original.call(graphics, sprite, x, y, width, height);
            return;
        }
        KitMarks.listThumb(graphics, x, y, width, height, live == 1, live == 1 && this.scrolling);
    }

    /** {@code renderTabButton}'s one sprite (vanilla's line 928): each tab, open or closed, on the top row or the bottom. */
    @WrapOperation(method = "renderTabButton", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V", ordinal = 0))
    private void void_reclaimer$kitTab(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
            Operation<Void> original) {
        int look = VanillaKitLayout.creativeTabLook(sprite.toString());
        if (look < 0 || !void_reclaimer$kitted((AbstractContainerScreen<?>) (Object) this)) {
            original.call(graphics, sprite, x, y, width, height);
            return;
        }
        KitMarks.creativeTab(graphics, x, y, look);
    }
}
