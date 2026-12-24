package com.voidreclaimer.client.screen;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.client.hud.HudGate;
import com.voidreclaimer.client.hud.HudMode;
import com.voidreclaimer.client.hud.HudModes;
import com.voidreclaimer.client.hud.HudScale;
import com.voidreclaimer.client.hud.HudPieces;
import com.voidreclaimer.client.hud.WorldMarks;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
 * the right; the list scrolls with the wheel when the window is short. Above the list, the HUD mode's row steps the mode as F6 does; a
 * piece the mode hides says "Mode hides" rather than "Shown"; the world marks' row steps names, pins and off as Alt+F6 does, and a marker
 * layer it hides says "Mode hides" too; a piece that waits for the HUD Link ({@link HudGate}) says "Locked", with "Needs a HUD Link"
 * as its tip, and can't be pressed, and a cluster some of whose lines wait says so in its tip; the corners' size row steps {@code hud.hudScale}, and the body's and the vessel's cluster rows step their own sizes in
 * {@code hud.clusterScales} (the top corners' own sizes are set in the config alone). Opened with Shift+F6.
 */
public final class HudSettingsScreen extends Screen {
    static final String KEY = "screen.void_reclaimer.hud_settings.";
    private static final int WIDTH = 200;
    static final int LINE = 13;
    private static final int BUTTON_HEIGHT = LINE - 1;
    private static final int BUTTON_WIDTH = 52;
    /** The title's room at the top. */
    private static final int TITLE = 14;
    /** The mode's row, under the title, above the list. */
    private static final int MODE_Y = TITLE;
    /** The world marks' row, under the mode's. */
    private static final int MARKS_Y = MODE_Y + LINE;
    /** The corners' size row ({@code hud.hudScale}), under the world marks'. */
    private static final int SIZE_Y = MARKS_Y + LINE;
    /** The body's cluster's size row ({@code bottom_left} in {@code hud.clusterScales}), under the corners'. */
    private static final int BODY_Y = SIZE_Y + LINE;
    /** The vessel's cluster's size row ({@code bottom_right}), under the body's. */
    private static final int VESSEL_Y = BODY_Y + LINE;
    /** The title, the mode's, the marks' and the sizes' rows and a gap above the list's rows. */
    private static final int HEAD = VESSEL_Y + LINE + 5;
    /** The gap and Done below the rows. */
    private static final int FOOT = 22;
    private static final int MARGIN = 8;
    /** Fewer than this many rows and the list stops shrinking with the window. */
    static final int FEWEST_LINES = 3;

    private final List<Line> lines = new ArrayList<>();
    private KitButton modeButton;
    private KitButton marksButton;
    private KitButton sizeButton;
    private KitButton bodyButton;
    private KitButton vesselButton;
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
                    Component.empty(), button -> press(line), () -> line.piece != null && !hidden(line.piece) && !HudGate.waits(line.piece)
                    && !HudModes.current().hides(line.piece) && !HudModes.worldMarks().hides(line.piece)));
            lines.add(line);
        }
        modeButton = addRenderableWidget(new KitButton(left + WIDTH - BUTTON_WIDTH - 6, top + MODE_Y, BUTTON_WIDTH, BUTTON_HEIGHT,
                Component.empty(), button -> stepMode(), () -> false));
        marksButton = addRenderableWidget(new KitButton(left + WIDTH - BUTTON_WIDTH - 6, top + MARKS_Y, BUTTON_WIDTH, BUTTON_HEIGHT,
                Component.empty(), button -> stepMarks(), () -> false));
        sizeButton = addRenderableWidget(new KitButton(left + WIDTH - BUTTON_WIDTH - 6, top + SIZE_Y, BUTTON_WIDTH, BUTTON_HEIGHT,
                Component.empty(), button -> stepSize(), () -> false));
        bodyButton = addRenderableWidget(new KitButton(left + WIDTH - BUTTON_WIDTH - 6, top + BODY_Y, BUTTON_WIDTH, BUTTON_HEIGHT,
                Component.empty(), button -> stepCluster(HudScale.BOTTOM_LEFT), () -> false));
        vesselButton = addRenderableWidget(new KitButton(left + WIDTH - BUTTON_WIDTH - 6, top + VESSEL_Y, BUTTON_WIDTH, BUTTON_HEIGHT,
                Component.empty(), button -> stepCluster(HudScale.BOTTOM_RIGHT), () -> false));
        addRenderableWidget(KitButton.of(CommonComponents.GUI_DONE, button -> onClose(), left + (WIDTH - 60) / 2,
                top + panelHeight - FOOT + 6, 60, 14));
        scroll = Mth.clamp(scroll, 0, HudPieces.ALL.size() - shown);
        fill();
    }

    private static boolean hidden(ResourceLocation piece) {
        return HudPieces.listed(ClientConfig.HIDDEN_LAYERS.get(), piece);
    }

    /**
     * Puts the rows' buttons on the pieces in view, and the mode's and the world marks' on theirs: a piece the mode or the marks' step hides
     * says so rather than "Shown".
     */
    private void fill() {
        HudMode mode = HudModes.current();
        modeButton.setMessage(Component.translatable(KEY + "mode." + mode.name().toLowerCase(Locale.ROOT)));
        modeButton.setTooltip(Tooltip.create(Component.translatable(KEY + "mode.tip", ModKeyMappings.HUD_MODE.getTranslatedKeyMessage())));
        WorldMarks marks = HudModes.worldMarks();
        marksButton.setMessage(Component.translatable(KEY + "marks." + marks.name().toLowerCase(Locale.ROOT)));
        marksButton.setTooltip(Tooltip.create(Component.translatable(KEY + "marks.tip", ModKeyMappings.WORLD_MARKS.getTranslatedKeyMessage())));
        sizeButton.setMessage(sizeName(ClientConfig.HUD_SCALE.get()));
        sizeButton.setTooltip(Tooltip.create(Component.translatable(KEY + "size.tip")));
        bodyButton.setMessage(sizeName(HudScale.clusterSetting(ClientConfig.HUD_CLUSTER_SCALES.get(), HudScale.BOTTOM_LEFT, 0)));
        bodyButton.setTooltip(Tooltip.create(Component.translatable(KEY + "body_size.tip")));
        vesselButton.setMessage(sizeName(HudScale.clusterSetting(ClientConfig.HUD_CLUSTER_SCALES.get(), HudScale.BOTTOM_RIGHT, 0)));
        vesselButton.setTooltip(Tooltip.create(Component.translatable(KEY + "vessel_size.tip")));
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            line.piece = HudPieces.ALL.get(scroll + i);
            Component name = Component.translatable(HudPieces.nameKey(line.piece));
            boolean locked = HudGate.waits(line.piece);
            line.button.active = !locked;
            if (locked) {
                line.button.setMessage(Component.translatable(KEY + "locked"));
                line.button.setTooltip(Tooltip.create(Component.translatable(KEY + "locked.tip")));
                continue;
            }
            boolean byMode = !hidden(line.piece) && mode.hides(line.piece);
            boolean byMarks = !hidden(line.piece) && !byMode && marks.hides(line.piece);
            line.button.setMessage(Component.translatable(KEY + (hidden(line.piece) ? "hidden" : byMode || byMarks ? "by_mode" : "shown")));
            line.button.setTooltip(Tooltip.create(byMode ? Component.translatable(KEY + "by_mode.tip", ModKeyMappings.HUD_MODE.getTranslatedKeyMessage())
                    : byMarks ? Component.translatable(KEY + "marks.tip", ModKeyMappings.WORLD_MARKS.getTranslatedKeyMessage())
                    : Component.translatable(KEY + (HudGate.partWaits(line.piece) ? "part.tip" : "toggle"), name)));
        }
    }

    /** The world marks' button: the next step, saved, as Alt and the mode key do. */
    private void stepMarks() {
        ClientConfig.WORLD_MARKS.set(HudModes.worldMarks().next());
        ClientConfig.WORLD_MARKS.save();
        fill();
    }

    /** The corners' size button: the next size, saved; the corners draw at it from the next frame. */
    private void stepSize() {
        ClientConfig.HUD_SCALE.set(HudScale.next(ClientConfig.HUD_SCALE.get()));
        ClientConfig.HUD_SCALE.save();
        fill();
    }

    /** A size row's button: Auto, or the GUI scale it draws at. */
    private static Component sizeName(int size) {
        return size <= 0 ? Component.translatable(KEY + "size.auto") : Component.translatable(KEY + "size.step", size);
    }

    /** A cluster's size button: its next size in {@code hud.clusterScales}, saved; it draws at it from the next frame. */
    private void stepCluster(String cluster) {
        int now = HudScale.clusterSetting(ClientConfig.HUD_CLUSTER_SCALES.get(), cluster, 0);
        ClientConfig.HUD_CLUSTER_SCALES.set(HudScale.withCluster(ClientConfig.HUD_CLUSTER_SCALES.get(), cluster, HudScale.next(now)));
        ClientConfig.HUD_CLUSTER_SCALES.save();
        fill();
    }

    /** The mode's button: the next mode, saved, as the mode key does. */
    private void stepMode() {
        ClientConfig.HUD_MODE.set(HudModes.current().next());
        ClientConfig.HUD_MODE.save();
        fill();
    }

    private void press(Line line) {
        if (line.piece == null || HudGate.waits(line.piece)) {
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
        Kit.panel(graphics, left, top, WIDTH, panelHeight, Kit.thinMargin(WIDTH, panelHeight, width, height));
        Kit.pane(graphics, left + 2, top + HEAD - 2, left + WIDTH - 2, top + HEAD + shown * LINE + 1);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.HUD_SETTINGS_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        PaneHeader.title(graphics, font, left + 4, top + 2, left + WIDTH - 4, title);
        graphics.drawString(font, Component.translatable(KEY + "mode"), left + 8, top + MODE_Y + 2, Kit.TEXT, false);
        graphics.drawString(font, Component.translatable(KEY + "marks"), left + 8, top + MARKS_Y + 2, Kit.TEXT, false);
        graphics.drawString(font, Component.translatable(KEY + "size"), left + 8, top + SIZE_Y + 2, Kit.TEXT, false);
        graphics.drawString(font, Component.translatable(KEY + "body_size"), left + 8, top + BODY_Y + 2, Kit.TEXT, false);
        graphics.drawString(font, Component.translatable(KEY + "vessel_size"), left + 8, top + VESSEL_Y + 2, Kit.TEXT, false);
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
