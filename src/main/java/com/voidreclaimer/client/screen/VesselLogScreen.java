package com.voidreclaimer.client.screen;

import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.EditVesselPayload;
import com.voidreclaimer.network.VesselLogPayload;
import com.voidreclaimer.ship.identity.VesselRegister;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * A vessel's log (docs/design/ships-and-stations.md, "Ship identity"): its registry number, its name in a box to change it, what it has flown,
 * and its transponder's switch. Opened from the server's answer to a sneak-use of its Helm ({@link VesselLogPayload}) and as it was then. The
 * switch acts at once; the name is kept by Enter or Done, and Esc leaves it as it was.
 */
public final class VesselLogScreen extends Screen {
    static final int WIDTH = 200;
    static final int HEIGHT = 136;
    private static final int LINE = 11;
    static final int BOX_Y = 20;
    static final int ROWS_Y = 44;
    static final int BUTTONS_Y = HEIGHT - 28;
    static final String KEY = "screen.void_reclaimer.vessel_log.";

    private final VesselLogPayload log;
    /** The name as typed, kept when the screen is laid out again (a resize). */
    private String typed;
    private boolean transponder;
    private EditBox box;
    private Button beacon;
    private int left;
    private int top;

    public VesselLogScreen(VesselLogPayload log) {
        super(Component.translatable(KEY + "title"));
        this.log = log;
        this.typed = log.name();
        this.transponder = log.transponder();
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        box = addRenderableWidget(new KitTextBox(font, left + 8, top + BOX_Y, WIDTH - 16, 16, Component.translatable(KEY + "name")));
        box.setMaxLength(VesselRegister.NAME_LENGTH);
        box.setHint(Component.translatable(KEY + "name"));
        box.setValue(typed);
        box.setResponder(value -> typed = value);
        beacon = addRenderableWidget(Button.builder(switchText(transponder), button -> flip()).bounds(left + 8, top + BUTTONS_Y, 116, 20)
                .tooltip(Tooltip.create(Component.translatable(KEY + "transponder.tooltip"))).build(KitButton::new));
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> keep()).bounds(left + WIDTH - 68, top + BUTTONS_Y, 60, 20)
                .build(KitButton::new));
    }

    private void flip() {
        transponder = !transponder;
        beacon.setMessage(switchText(transponder));
        PacketDistributor.sendToServer(new EditVesselPayload(log.pos(), Optional.empty(), Optional.of(transponder)));
    }

    private void keep() {
        renamed(log.name(), typed).ifPresent(name -> PacketDistributor.sendToServer(new EditVesselPayload(log.pos(), Optional.of(name), Optional.empty())));
        onClose();
    }

    /** The name to send for what was {@code typed}, or nothing when that is the name it {@code had}. */
    static Optional<String> renamed(String had, String typed) {
        String name = VesselRegister.clean(typed);
        return name.equals(had) ? Optional.empty() : Optional.of(name);
    }

    static Component switchText(boolean on) {
        return Component.translatable(KEY + (on ? "transponder_on" : "transponder_off"));
    }

    /** "12,345 b". */
    static Component distance(double blocks) {
        return Component.translatable(KEY + "blocks", NumberFormat.getIntegerInstance(Locale.ROOT).format(Math.round(blocks)));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (box.isFocused() && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            keep();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawString(font, title, left + 8, top + 7, Kit.ACCENT, false);
        Component number = Component.literal(VesselRegister.registry(log.log().number()));
        graphics.drawString(font, number, left + WIDTH - 8 - font.width(number), top + 7, Kit.TEXT, false);
        row(graphics, 0, "built", Component.translatable(KEY + "day", log.log().builtDay()));
        row(graphics, 1, "distance", distance(log.log().distance()));
        row(graphics, 2, "jumps", Component.literal(Integer.toString(log.log().jumps())));
        row(graphics, 3, "crashes", Component.literal(Integer.toString(log.log().crashes())));
        FrameCost.end(FrameCost.VESSEL_LOG_SCREEN, started);
    }

    private void row(GuiGraphics graphics, int index, String label, Component value) {
        int y = top + ROWS_Y + 4 + index * LINE;
        graphics.drawString(font, Component.translatable(KEY + label), left + 12, y, Kit.DIM, false);
        graphics.drawString(font, value, left + WIDTH - 12 - font.width(value), y, Kit.TEXT, false);
    }

    @Override
    protected void renderBlurredBackground(float partialTick) {
        // No blur behind our screens (the UI redo, row n1202k-ui-backdrop): the world shows through Kit's light tint.
    }

    @Override
    protected void renderMenuBackground(GuiGraphics graphics) {
        Kit.backdrop(graphics, width, height);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Kit.panel(graphics, left, top, WIDTH, HEIGHT, Kit.thinMargin(WIDTH, HEIGHT, width, height));
        Kit.pane(graphics, left + 6, top + ROWS_Y, left + WIDTH - 6, top + ROWS_Y + 4 * LINE + 6);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
