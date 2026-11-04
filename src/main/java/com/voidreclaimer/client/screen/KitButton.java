package com.voidreclaimer.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * A button drawn with the kit's button bar ({@link Kit#BUTTON}). The kit has one button picture, so hover and disabled are
 * shades of it: full, with white text, when hovered, focused or chosen (a tab that is open); darker, with grey text, at rest;
 * darkest when it can't be pressed. Not colour: the bar's own studs and traces are cyan, and cyan text on them was lost.
 */
public class KitButton extends Button {
    private static final float REST = 0.68f;
    private static final float INACTIVE = 0.45f;
    private final BooleanSupplier chosen;

    public KitButton(int x, int y, int width, int height, Component message, OnPress onPress, BooleanSupplier chosen) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
        this.chosen = chosen;
    }

    /** From vanilla's builder, tooltip and all: {@code Button.builder(...).bounds(...).build(KitButton::new)}. */
    public KitButton(Builder builder) {
        super(builder);
        this.chosen = () -> false;
    }

    public static KitButton of(Component message, OnPress onPress, int x, int y, int width, int height) {
        return new KitButton(x, y, width, height, message, onPress, () -> false);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean open = chosen.getAsBoolean();
        float shade = !active ? INACTIVE : open || isHoveredOrFocused() ? 1f : REST;
        graphics.setColor(shade, shade, shade, alpha);
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        graphics.blitSprite(Kit.BUTTON, getX(), getY(), getWidth(), getHeight());
        RenderSystem.disableBlend();
        graphics.setColor(1f, 1f, 1f, 1f);
        int rgb = !active ? 0x8A8F99 : open || isHoveredOrFocused() ? 0xFFFFFF : 0xB8C4CE;
        renderString(graphics, Minecraft.getInstance().font, rgb | Mth.ceil(alpha * 255f) << 24);
    }
}
