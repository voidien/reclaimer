package com.voidreclaimer.client.screen;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.client.hud.HudPieces;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The HUD screen (the UI redo, docs/design/ui.md, "HUD screen", row {@code n1202k-ui-hud-editor}): every piece of the HUD by name
 * ({@link HudPieces}), each with a button that shows or hides it, written to {@code hud.hiddenLayers} at once and saved, so the HUD
 * behind the see-through panel changes as it is pressed. Laid out as a block's settings column is: the name dim on the left, its button on
 * the right; the list scrolls with the wheel when the window is short. Each cluster's scale comes in a later PR. Opened with Shift+F6.
 */
public final class HudSettingsScreen extends Screen {
    static final String KEY = "screen.void_reclaimer.hud_settings.";
    private static final int WIDTH = 200;
    static final int LINE = 13;
    private static final int BUTTON_HEIGHT = LINE - 1;
    private static final int BUTTON_WIDTH = 52;
    /** The title and its gap above the rows. */
    private static final int HEAD = 16;
    /** The gap and Done below the rows. */
    private static final int FOOT = 22;
    private static final int MARGIN = 8;
    /** Fewer than this many rows and the list stops shrinking with the window. */
    static final int FEWEST_LINES = 3;

    private final List<Line> lines = new ArrayList<>();
    private int scroll;
    private int shown;
    private int left;
    private int top;
    private int panelHeight;

    /** One row's button and the piece it is on now. */
    private static final class Line {
        KitButton button;
        ResourceLocation piece;
    }

    public HudSettingsScreen() {
        super(Component.translatable(KEY + "title"));
    }

    /** How many rows fit a window {@code screenHeight} tall, at least {@link #FEWEST_LINES}, at most every piece. */
    static int linesThatFit(int screenHeight, int pieces) {
        return Mth.clamp((screenHeight - 2 * MARGIN - HEAD - FOOT - 2 * Kit.THIN_MARGIN) / LINE, Math.min(FEWEST_LINES, pieces), pieces);
    }

    @Override
    protected void init() {
        lines.clear();
        shown = linesThatFit(height, HudPieces.ALL.size());
        panelHeight = HEAD + shown * LINE + FOOT;
        left = (width - WIDTH) / 2;
        top = (height - panelHeight) / 2;
        for (int i = 0; i < shown; i++) {
            Line line = new Line();
            line.button = addRenderableWidget(new KitButton(left + WIDTH - BUTTON_WIDTH - 6, top + HEAD + i * LINE, BUTTON_WIDTH, BUTTON_HEIGHT,
                    Component.empty(), button -> press(line), () -> line.piece != null && !hidden(line.piece)).thin());
            lines.add(line);
        }
        addRenderableWidget(KitButton.of(CommonComponents.GUI_DONE, button -> onClose(), left + (WIDTH - 60) / 2,
                top + panelHeight - FOOT + 6, 60, 14).thin());
        scroll = Mth.clamp(scroll, 0, HudPieces.ALL.size() - shown);
        fill();
    }

    private static boolean hidden(ResourceLocation piece) {
        return HudPieces.listed(ClientConfig.HIDDEN_LAYERS.get(), piece);
    }

    /** Puts the rows' buttons on the pieces in view. */
    private void fill() {
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            line.piece = HudPieces.ALL.get(scroll + i);
            Component name = Component.translatable(HudPieces.nameKey(line.piece));
            line.button.setMessage(Component.translatable(KEY + (hidden(line.piece) ? "hidden" : "shown")));
            line.button.setTooltip(Tooltip.create(Component.translatable(KEY + "toggle", name)));
        }
    }

    private void press(Line line) {
        if (line.piece == null) {
            return;
        }
        ClientConfig.HIDDEN_LAYERS.set(HudPieces.toggled(ClientConfig.HIDDEN_LAYERS.get(), line.piece));
        ClientConfig.HIDDEN_LAYERS.save();
        fill();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, HudPieces.ALL.size() - shown);
            fill();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected void renderMenuBackground(GuiGraphics graphics) {
        Kit.backdrop(graphics, width, height);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Kit.panel(graphics, left, top, WIDTH, panelHeight, Kit.thinMargin(WIDTH, panelHeight, width, height));
        Kit.pane(graphics, left + 2, top + HEAD - 2, left + WIDTH - 2, top + HEAD + shown * LINE + 1);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        PaneHeader.title(graphics, font, left + 4, top + 2, left + WIDTH - 4, title);
        int room = WIDTH - BUTTON_WIDTH - 20;
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            if (line.piece == null) {
                continue;
            }
            String name = CutLines.fit(font::width, Component.translatable(HudPieces.nameKey(line.piece)).getString(), room);
            graphics.drawString(font, name, left + 8, top + HEAD + i * LINE + 2, Kit.DIM, false);
        }
        Kit.scrollBar(graphics, left + WIDTH - Kit.SCROLL_BAR - 1, new ScrollBar(top + HEAD - 1, shown * LINE, shown, HudPieces.ALL.size()), scroll,
                false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
