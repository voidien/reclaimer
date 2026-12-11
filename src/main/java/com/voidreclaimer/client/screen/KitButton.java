package com.voidreclaimer.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.ClientConfig;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.Mth;

/**
 * A button drawn with the kit's button bar ({@link Kit#BUTTON}). The kit has one button picture, so hover and disabled are
 * shades of it: full, with white text, when hovered, focused or chosen (a tab that is open); darker, with grey text, at rest;
 * darkest when it can't be pressed. Not colour: the bar's own studs and traces are cyan, and cyan text on them was lost.
 */
public class KitButton extends Button {
    private static final float REST = 0.68f;
    private static final float INACTIVE = 0.45f;
    /** The label's margin inside each edge, as vanilla's {@code renderString} keeps. */
    static final int EDGE = 2;
    private final BooleanSupplier chosen;
    /** Drawn in kit 3's thin look ({@link #thin()}) rather than the kit 2 bar. */
    private boolean thin;
    /** Asked every frame: no draws vanilla's own button in its place ({@link #kitWhen}); always yes unless set. */
    private BooleanSupplier kitWhen = () -> true;
    private Tooltip wholeLabel;
    private Component wholeText;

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

    /**
     * Draws this button in kit 3's thin look (the UI redo, step 4): a face and an edge by {@link ThinLook}, its face as solid as the
     * screen opacity says, no picture and no shader colour. A screen moved to kit 3 calls it on each of its buttons.
     */
    public KitButton thin() {
        thin = true;
        return this;
    }

    public boolean isThin() {
        return thin;
    }

    /**
     * Draws this button in the kit's look only while {@code kit} says yes, asked every frame, and as vanilla's own button otherwise: for a
     * button built once in vanilla's place on a screen the kit may stop drawing while it is open (the lectern's, as
     * {@code hud.kitVanillaScreens} turns off or on).
     */
    public KitButton kitWhen(BooleanSupplier kit) {
        this.kitWhen = kit;
        return this;
    }

    /** Whether this frame draws the kit's look rather than vanilla's ({@link #kitWhen}). */
    public boolean drawsKit() {
        return kitWhen.getAsBoolean();
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!drawsKit()) {
            wholeLabelWhenCut(false);
            super.renderWidget(graphics, mouseX, mouseY, partialTick);
            return;
        }
        if (thin) {
            ThinLook look = ThinLook.of(active, chosen.getAsBoolean(), isHoveredOrFocused());
            Kit.thin(graphics, getX(), getY(), getX() + getWidth(), getY() + getHeight(), look,
                    (int) Math.round(ClientConfig.SCREEN_OPACITY.get() * Math.max(0f, Math.min(1f, alpha))));
            renderLabel(graphics, Minecraft.getInstance().font, look.text() & 0xFFFFFF | Mth.ceil(alpha * 255f) << 24);
            return;
        }
        boolean open = chosen.getAsBoolean();
        float shade = !active ? INACTIVE : open || isHoveredOrFocused() ? 1f : REST;
        graphics.setColor(shade, shade, shade, alpha);
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        graphics.blitSprite(Kit.BUTTON, getX(), getY(), getWidth(), getHeight());
        RenderSystem.disableBlend();
        graphics.setColor(1f, 1f, 1f, 1f);
        int rgb = !active ? 0x8A8F99 : open || isHoveredOrFocused() ? 0xFFFFFF : 0xB8C4CE;
        renderLabel(graphics, Minecraft.getInstance().font, rgb | Mth.ceil(alpha * 255f) << 24);
    }

    /**
     * The label by {@link LabelFit}, where vanilla scrolls one too long for the button: as vanilla draws it when it fits, else
     * smaller and centred, else at the smallest size cut with "...", the whole label then in a tooltip unless the button has one.
     */
    private void renderLabel(GuiGraphics graphics, Font font, int color) {
        Component label = getMessage();
        LabelFit fit = LabelFit.of(font.width(label), getWidth() - 2 * EDGE);
        wholeLabelWhenCut(fit.cut());
        if (fit.scale() >= 1f) {
            renderString(graphics, font, color);
            return;
        }
        FormattedText shown = fit.cut() ? cut(font, label, fit.textRoom()) : label;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        // Vanilla's text top is (y + h / 2 - 3.5), so the glyphs' middle, 4 px down, sits at y + h / 2 + 0.5; this keeps it there.
        pose.translate(getX() + getWidth() / 2f, getY() + getHeight() / 2f + 0.5f, 0f);
        pose.scale(fit.scale(), fit.scale(), 1f);
        graphics.drawString(font, Language.getInstance().getVisualOrder(shown), -font.width(shown) / 2, -4, color);
        pose.popPose();
    }

    private static FormattedText cut(Font font, Component label, int room) {
        FormattedText head = font.substrByWidth(label, Math.max(0, room - font.width(CommonComponents.ELLIPSIS)));
        return FormattedText.composite(head, CommonComponents.ELLIPSIS);
    }

    /** A cut label is read whole in a tooltip this button gives itself, never over a tooltip it was built with. */
    private void wholeLabelWhenCut(boolean cut) {
        boolean mine = wholeLabel != null && getTooltip() == wholeLabel;
        if (!cut || (getTooltip() != null && !mine)) {
            if (mine) {
                setTooltip(null);
            }
            wholeLabel = null;
            wholeText = null;
            return;
        }
        if (!getMessage().equals(wholeText)) {
            wholeText = getMessage();
            wholeLabel = Tooltip.create(wholeText);
            setTooltip(wholeLabel);
        }
    }
}
