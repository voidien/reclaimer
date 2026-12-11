package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.voidreclaimer.client.screen.KitButton;
import com.voidreclaimer.client.screen.KitMarks;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.LecternScreen;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The lectern's book in kit 3 ({@link VanillaKit}; row n1203i-da-vkit-lectern). {@code LecternScreen} draws through
 * {@code BookViewScreen}'s own {@code renderBackground} and {@code render}, so the hooks sit here, each only for a lectern: a written book
 * read from the hand ({@code BookViewScreen} itself) stays vanilla. {@code renderBackground}'s one blit (the 192 x 192 book, vanilla's
 * line 203) gives way, at its own place, to the kit's panel over the page ({@link KitMarks#lecternBook}), which marks the screen as drawn
 * this frame; with the switch off it runs as vanilla's and nothing is marked. Then {@code render} draws the page indicator (line 186) and
 * the page's lines (line 191) in vanilla's black, which becomes {@link VanillaKitLayout#bookText} on a kitted lectern. The page arrows are
 * {@code PageButtonKitMixin}'s, the Done and Take Book buttons {@code LecternScreenKitMixin}'s, but for the one Done button of a lectern opened by a player who may
 * not build (adventure), which {@code LecternScreen.createMenuControls} leaves to this class's {@code createMenuControls}: wrapped here,
 * for a lectern only (known issue vkit-lectern-adventure-done). Its verdict is noted for
 * {@code /vrclient vanillakit} as a container screen's is. One mixin class, one target; it never extends a Screen class.
 */
@Mixin(BookViewScreen.class)
abstract class BookViewScreenKitMixin {
    @WrapOperation(method = "renderBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void void_reclaimer$kitBook(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height,
            Operation<Void> original) {
        Screen screen = (Screen) (Object) this;
        if (!(screen instanceof LecternScreen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
            return;
        }
        // A book screen is not a container screen, so no render head clears last frame's mark: this frame decides afresh here.
        VanillaKit.clear();
        if (!VanillaKit.claim(screen)) {
            original.call(graphics, texture, x, y, u, v, width, height);
        } else {
            KitMarks.lecternBook(graphics, screen, x, y);
        }
        VanillaKit.noteVerdict(screen);
    }

    /**
     * The Done button vanilla's {@code createMenuControls} builds (line 102), which a lectern reaches only for a player who may not build:
     * a {@link KitButton} drawn in kit 3's thin look while the kit may draw that lectern (asked every frame), as {@code LecternScreenKitMixin}
     * makes its two; a book read from the hand keeps vanilla's.
     */
    @WrapOperation(method = "createMenuControls", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/Button$Builder;build()Lnet/minecraft/client/gui/components/Button;", ordinal = 0),
            require = 1)
    private Button void_reclaimer$kitDone(Button.Builder builder, Operation<Button> original) {
        Screen screen = (Screen) (Object) this;
        if (!(screen instanceof LecternScreen)) {
            return original.call(builder);
        }
        return new KitButton(builder).thin().kitWhen(() -> VanillaKit.claim(screen));
    }

    /** The page indicator ("Page 1 of 3", vanilla's line 186). */
    @ModifyArg(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I",
            ordinal = 0), index = 4)
    private int void_reclaimer$kitIndicator(int colour) {
        return kitted() ? VanillaKitLayout.bookText(colour) : colour;
    }

    /** Each of the page's lines (vanilla's line 191). */
    @ModifyArg(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I",
            ordinal = 0), index = 4)
    private int void_reclaimer$kitLine(int colour) {
        return kitted() ? VanillaKitLayout.bookText(colour) : colour;
    }

    /**
     * The same lines' own coloured words (a style colour in the book's text, which never passes through the colour argument): each one
     * dark on the kit's panel is lifted until it reads ({@link VanillaKitLayout#bookWord}); words with no colour of their own take the
     * line's, above.
     */
    @ModifyArg(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I",
            ordinal = 0), index = 1)
    private FormattedCharSequence void_reclaimer$kitWords(FormattedCharSequence line) {
        if (!kitted()) {
            return line;
        }
        return sink -> line.accept((index, style, codePoint) -> sink.accept(index, liftedWord(style), codePoint));
    }

    private static Style liftedWord(Style style) {
        TextColor colour = style.getColor();
        if (colour == null) {
            return style;
        }
        int lifted = VanillaKitLayout.bookWord(colour.getValue());
        return lifted == colour.getValue() ? style : style.withColor(TextColor.fromRgb(lifted));
    }

    /** Whether the kit drew this lectern's book this frame (never true for a book read from the hand). */
    private boolean kitted() {
        return VanillaKit.drawnBy((Screen) (Object) this);
    }
}
