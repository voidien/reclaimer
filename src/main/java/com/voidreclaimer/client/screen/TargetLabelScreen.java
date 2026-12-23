package com.voidreclaimer.client.screen;

import com.voidreclaimer.debug.FrameCost;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * The box a target contact's label is typed in ({@code client/hud/ContactTarget}; docs/design/ui.md, "HUD Link Mk II: navigation"): a strip
 * under the crosshair, with the flight still in view and running. Enter keeps the label, an empty one gives the contact its own word back,
 * Esc leaves it as it was.
 */
public final class TargetLabelScreen extends Screen {
    static final int WIDTH = 190;
    static final int HEIGHT = 52;
    private static final int BOX_Y = 17;
    private static final int HINT_Y = 38;

    private final int longest;
    private final Consumer<String> keep;
    /** The label as typed, kept when the screen is laid out again (a resize). */
    private String typed;
    private EditBox box;
    private int left;
    private int top;

    /** {@code now} is the label it has ("" for none), {@code longest} the most letters of one, {@code keep} takes the one typed. */
    public TargetLabelScreen(String now, int longest, Consumer<String> keep) {
        super(Component.translatable("screen.void_reclaimer.target_label"));
        this.typed = now;
        this.longest = longest;
        this.keep = keep;
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = top(height);
        box = addRenderableWidget(new KitTextBox(font, left + 8, top + BOX_Y, WIDTH - 16, 16, title));
        box.setMaxLength(longest);
        box.setValue(typed);
        box.setResponder(value -> typed = value);
        setInitialFocus(box);
    }

    /** Where the strip begins in a window {@code height} high: under the crosshair and the target's own words, and always whole. */
    static int top(int height) {
        return Math.min(height / 2 + 36, height - HEIGHT - 4);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            keep.accept(typed);
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawString(font, title, left + 8, top + 6, Kit.ACCENT, false);
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.target_label.keys"), left + 8, top + HINT_Y, Kit.DIM, false);
        FrameCost.end(FrameCost.TARGET_LABEL_SCREEN, started);
    }

    /** Only the strip's own panel: no blur or shade, for the flight goes on behind it. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        Kit.panel(graphics, left, top, WIDTH, HEIGHT, Kit.thinMargin(WIDTH, HEIGHT, width, height));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
