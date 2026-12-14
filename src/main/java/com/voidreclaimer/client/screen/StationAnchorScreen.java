package com.voidreclaimer.client.screen;

import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.station.AnchorRules;
import com.voidreclaimer.station.StationAnchorBlock;
import com.voidreclaimer.station.StationAnchorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * A Station Anchor's screen (A2, the owner's answers of 2026-11-05 and 11-06), on the machine standard (the UI redo, plan step 4,
 * {@code ui-station-anchor}): the station's name and the hold switch in the title row; the status strip, what the Anchor is doing with
 * its reserve as the bar, amber under the share the server warns at and red when empty (hover it for how to assemble or set down); a
 * pane with the reserve in numbers and the upkeep, with how long the reserve lasts while it holds; then its chest a page at a time
 * ({@link ChestPane}), the page buttons beside its header only when there is more than one page.
 */
public class StationAnchorScreen extends AbstractContainerScreen<StationAnchorMenu> implements Kit.Framed {
    static final int WIDTH = 176;
    /** At GUI scale 3 a 720p window is 240 tall: the panel keeps under it. */
    static final int HEIGHT = StationAnchorMenu.HOTBAR_Y + 22;
    static final int TITLE_Y = 5;
    static final int STRIP_Y = 16;
    static final int PANES_TOP = 30;
    static final int PANE_LEFT = 4;
    static final int PANE_RIGHT = WIDTH - 4;
    /** Where every text line starts and ends, in the panel. */
    static final int TEXT_X = 8;
    static final int TEXT_RIGHT = WIDTH - TEXT_X;
    private static final int LINE = 11;
    /** The reserve's line, then the upkeep's, in the first pane. */
    static final int RESERVE_Y = PANES_TOP + 4;
    static final int UPKEEP_Y = RESERVE_Y + LINE;
    static final int INFO_BOTTOM = UPKEEP_Y + 9 + 2;
    /** The chest's pane, its header and its page's rows ({@link ChestPane}). */
    static final int CHEST_TOP = INFO_BOTTOM + 3;
    static final int CHEST_BOTTOM = CHEST_TOP + ChestPane.HEIGHT;
    /** The hold switch, at the title row's right, as the Probe's Blind is. */
    static final int SWITCH_WIDTH = 54;
    static final int SWITCH_X = WIDTH - 6 - SWITCH_WIDTH;
    private static final int BUTTON = 12;
    /** The least space between the reserve's label and its amount. */
    private static final int LABEL_GAP = 4;
    static final String KEY = "screen.void_reclaimer.station_anchor.";

    private Button previous;
    private Button next;
    private Button hold;
    /** Whether the strip's word was cut, as last drawn: the whole of it shows under the mouse. */
    private boolean stripCut;
    private final SharePanel share;

    public StationAnchorScreen(StationAnchorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
        share = new SharePanel(menu);
    }

    @Override
    protected void init() {
        super.init();
        int buttonY = topPos + ChestPane.buttonY(CHEST_TOP);
        previous = addRenderableWidget(KitButton.of(Component.literal("<"), button -> press(StationAnchorMenu.PREVIOUS), leftPos + ChestPane.previousX(TEXT_RIGHT), buttonY,
                ChestPane.BUTTON, ChestPane.BUTTON));
        next = addRenderableWidget(KitButton.of(Component.literal(">"), button -> press(StationAnchorMenu.NEXT), leftPos + ChestPane.nextX(TEXT_RIGHT), buttonY,
                ChestPane.BUTTON, ChestPane.BUTTON));
        hold = addRenderableWidget(KitButton.of(holdText(), button -> press(StationAnchorMenu.HOLD), leftPos + SWITCH_X, topPos + 2, SWITCH_WIDTH, BUTTON));
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.STATION_ANCHOR_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean paged = menu.pages() > 1;
        previous.visible = paged;
        next.visible = paged;
        // A spectator can look into the chest but the server drops its button presses: the buttons draw as off, as the Core's do.
        boolean spectator = minecraft.player != null && minecraft.player.isSpectator();
        previous.active = StationCoreScreen.canTurn(spectator, menu.page(), menu.pages(), false);
        next.active = StationCoreScreen.canTurn(spectator, menu.page(), menu.pages(), true);
        hold.setMessage(holdText());
        super.render(graphics, mouseX, mouseY, partialTick);
        if (share.shown()) {
            share.render(graphics, font, leftPos, topPos, imageHeight, margin(), mouseX, mouseY);
        }
        renderTooltip(graphics, mouseX, mouseY);
        int x = mouseX - leftPos;
        int y = mouseY - topPos;
        if (x >= 6 && x < WIDTH - 6 && y >= STRIP_Y && y < STRIP_Y + StatusStrip.HEIGHT) {
            // The strip's word, whole when it was cut, over what the Anchor's state means and how to assemble or set down.
            java.util.List<net.minecraft.util.FormattedCharSequence> lines = new java.util.ArrayList<>();
            if (stripCut) {
                lines.addAll(font.split(stateWord(menu.state()), 190));
            }
            lines.addAll(font.split(StationAnchorBlock.status(menu.state(), title, menu.maxBlocks()), 190));
            graphics.renderTooltip(font, lines, mouseX, mouseY);
        } else if (ChestPane.overHeader(x, y, TEXT_X, CHEST_TOP + ChestPane.HEADER_Y, TEXT_RIGHT, menu.pages() > 1)) {
            graphics.renderTooltip(font, ChestPane.slotsLine(KEY, menu), mouseX, mouseY);
        }
        nameTooltip(graphics, font, title, nameRoom(), x, y, mouseX, mouseY);
    }

    /** The room the station's name has, left of the hold switch. */
    static int nameRoom() {
        return SWITCH_X - 4 - TEXT_X;
    }

    /** What the strip says the Anchor is doing: "Holding", "No charge: drifting". */
    static Component stateWord(int state) {
        return Component.translatable(KEY + "state." + state);
    }

    /**
     * Whether the mouse, at {@code x}, {@code y} inside the screen, is over a name drawn at {@code left}, {@code top} and cut to
     * {@code shown} pixels of its whole {@code whole}: only a cut name has more to show.
     */
    static boolean overCutName(int x, int y, int left, int top, int shown, int whole) {
        return whole > shown && x >= left && x < left + shown && y >= top - 1 && y < top + 9;
    }

    /** The whole name of a station, as a tooltip, while the mouse is over its name cut to {@code room} at the top left. */
    static void nameTooltip(GuiGraphics graphics, net.minecraft.client.gui.Font font, Component title, int room,
            int x, int y, int mouseX, int mouseY) {
        String name = title.getString();
        if (overCutName(x, y, StationAnchorMenu.SLOT_X, 6, font.width(fit(font, name, room)), font.width(name))) {
            graphics.renderTooltip(font, font.split(title, 190), mouseX, mouseY);
        }
    }

    private Component holdText() {
        return Component.translatable(KEY + (menu.holdSwitch() ? "hold_on" : "hold_off"));
    }

    /**
     * The strip's mark and colour: ✓ while it holds with plenty, ▲ amber while it holds under {@code lowShare} of its capacity (the share
     * the server warns at) or when it can't hold the vessel it is built into, ■ red on an empty reserve, and a dim ■ when it is switched
     * off or not a station yet: the player's choice, or a step not taken, where nothing is wrong.
     */
    static StatusStrip.State stripState(int state, int reserve, int capacity, double lowShare) {
        if (state == AnchorRules.EMPTY) {
            return StatusStrip.STOPPED;
        }
        if (state == AnchorRules.NOT_ITS_STATION) {
            return StatusStrip.WARNING;
        }
        if (state != AnchorRules.HOLDING) {
            return StatusStrip.OFF;
        }
        return AnchorRules.low(reserve, capacity, lowShare) ? StatusStrip.WARNING : StatusStrip.RUNNING;
    }

    /** The reserve bar's colour: red when empty, amber under {@code lowShare} of its capacity, the share the server warns at, else cyan. */
    static int barColour(int reserve, int capacity, double lowShare) {
        if (reserve <= 0) {
            return Kit.CRITICAL;
        }
        return AnchorRules.low(reserve, capacity, lowShare) ? Kit.CAUTION : Kit.CYAN;
    }

    /**
     * The upkeep line's right side while it does not hold: what holding would cost it, "10 FE/t when holding" (its share counts it as
     * if it joined the station's other holding Anchors).
     */
    static Component idleUpkeep(int upkeep) {
        return Component.translatable(KEY + "upkeep_off", upkeep);
    }

    /**
     * The use line right of the state while it holds: its share of the upkeep and how long the reserve lasts, "10 FE/t, 2 min". Near a
     * black hole, or under a steady push, holding also pays for stops ({@code holdCost}, FE a tick of late), and the line then says both
     * and the time left with both, "10+13 FE/t, 52 s" (black holes Phase 5: the upkeep alone promised 2 minutes); "Free" when nothing
     * drains it, and none when it does not hold.
     */
    @javax.annotation.Nullable
    static Component use(int state, int reserve, int upkeep, int holdCost) {
        if (state != AnchorRules.HOLDING) {
            return null;
        }
        int seconds = AnchorRules.secondsLeft(reserve, upkeep, holdCost);
        if (seconds < 0) {
            return Component.translatable(KEY + "free");
        }
        return holdCost > 0 ? Component.translatable(KEY + "use_pulled", upkeep, holdCost, lasts(seconds))
                : Component.translatable(KEY + "use", upkeep, lasts(seconds));
    }

    static Component lasts(int seconds) {
        return Component.translatable(KEY + AnchorRules.timeUnit(seconds), AnchorRules.inUnit(seconds));
    }

    private int margin() {
        return Kit.thinMargin(imageWidth, imageHeight, width, height);
    }

    @Override
    public net.minecraft.client.renderer.Rect2i frameArea() {
        return Kit.area(leftPos, topPos, imageWidth, imageHeight, margin());
    }

    @Override
    public java.util.List<net.minecraft.client.renderer.Rect2i> frameAreas() {
        return share.shown() ? java.util.List.of(frameArea(), share.area(leftPos, topPos, imageHeight, margin())) : java.util.List.of(frameArea());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && share.shown() && share.click(mouseX, mouseY, leftPos, topPos, imageHeight, margin())) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (share.shown() && share.scroll(mouseX, mouseY, scrollY, leftPos, topPos, imageHeight, margin())) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** A click on the share panel is not a click outside the screen, which would drop the carried stack. */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        return super.hasClickedOutside(mouseX, mouseY, left, top, button)
                && !(share.shown() && share.area(leftPos, topPos, imageHeight, margin()).contains((int) mouseX, (int) mouseY));
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        Kit.panel(graphics, leftPos, topPos, imageWidth, imageHeight, margin());
        Kit.pane(graphics, leftPos + PANE_LEFT, topPos + PANES_TOP, leftPos + PANE_RIGHT, topPos + INFO_BOTTOM);
        Kit.pane(graphics, leftPos + PANE_LEFT, topPos + CHEST_TOP, leftPos + PANE_RIGHT, topPos + CHEST_BOTTOM);
        for (Slot slot : menu.slots) {
            if (slot.isActive()) {
                Kit.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, false);
            }
        }
    }

    /**
     * "98,765 / 100,000 FE", or "98.8M / 100M FE" when that would run over the label: the config lets a reserve hold nine digits, and the
     * line then needs 139 of the 118 pixels the label leaves.
     */
    static Component reserveAmount(net.minecraft.client.gui.Font font, int reserve, int capacity, int room) {
        return EnergyText.fitted(font::width, KEY + "reserve_amount", reserve, capacity, room);
    }

    /** The station's name, cut with an ellipsis to the room left of the hold switch: a player's own name can be any length. */
    static String fit(net.minecraft.client.gui.Font font, String name, int room) {
        return font.width(name) <= room ? name : font.plainSubstrByWidth(name, room - font.width("...")) + "...";
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, fit(font, title.getString(), nameRoom()), TEXT_X, TITLE_Y, Kit.ACCENT, false);
        int state = menu.state();
        stripCut = StatusStrip.draw(graphics, font, 6, STRIP_Y, WIDTH - 6, stripState(state, menu.reserve(), menu.capacity(), menu.lowShare()), stateWord(state),
                Math.max(0, menu.reserve()), menu.capacity(), barColour(menu.reserve(), menu.capacity(), menu.lowShare()));
        Component label = Component.translatable(KEY + "reserve");
        graphics.drawString(font, label, TEXT_X, RESERVE_Y, Kit.DIM, false);
        Component amount = reserveAmount(font, menu.reserve(), menu.capacity(), TEXT_RIGHT - (TEXT_X + font.width(label) + LABEL_GAP));
        graphics.drawString(font, amount, TEXT_RIGHT - font.width(amount), RESERVE_Y, Kit.TEXT, false);
        Component use = use(state, menu.reserve(), menu.upkeep(), menu.holdCost());
        Component upkeep = use != null ? use : idleUpkeep(menu.upkeep());
        Component upkeepLabel = Component.translatable(KEY + "upkeep");
        // The label gives way to a use line too long to share the row with it, as a pane header's count does to its name.
        if (PaneHeader.showsCount(font.width(upkeepLabel), font.width(upkeep), TEXT_RIGHT - TEXT_X)) {
            graphics.drawString(font, upkeepLabel, TEXT_X, UPKEEP_Y, Kit.DIM, false);
        }
        graphics.drawString(font, upkeep, TEXT_RIGHT - font.width(upkeep), UPKEEP_Y, use != null ? Kit.TEXT : Kit.DIM, false);
        ChestPane.draw(graphics, font, TEXT_X, CHEST_TOP + ChestPane.HEADER_Y, TEXT_RIGHT, menu);
    }
}
