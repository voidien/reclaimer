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
 * A Station Anchor's screen (A2, the owner's answers of 2026-11-05 and 11-06): the station's name and the hold switch; the reserve
 * as numbers and a bar, amber when low and red when empty; what the Anchor is doing, with its upkeep and how long the reserve lasts
 * while it holds (hover the line for how to assemble or set down); then its chest a page at a time. The page buttons show only when
 * there is more than one page.
 */
public class StationAnchorScreen extends AbstractContainerScreen<StationAnchorMenu> implements Kit.Framed {
    static final int WIDTH = 176;
    private static final int HEIGHT = 207;
    private static final int RESERVE_Y = 18;
    private static final int BAR_Y = 28;
    private static final int BAR_HEIGHT = 4;
    private static final int STATE_Y = 34;
    private static final int PAGE_Y = 44;
    private static final int SWITCH_WIDTH = 54;
    private static final int BUTTON = 12;
    /** The least space between the reserve's label and its amount. */
    private static final int LABEL_GAP = 4;
    private static final int LABEL_Y = StationAnchorMenu.INVENTORY_Y - 11;
    static final String KEY = "screen.void_reclaimer.station_anchor.";

    private Button previous;
    private Button next;
    private Button hold;

    public StationAnchorScreen(StationAnchorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        int right = leftPos + WIDTH - StationAnchorMenu.SLOT_X;
        previous = addRenderableWidget(KitButton.of(Component.literal("<"), button -> press(StationAnchorMenu.PREVIOUS), right - 2 * BUTTON - 2, topPos + PAGE_Y, BUTTON, BUTTON));
        next = addRenderableWidget(KitButton.of(Component.literal(">"), button -> press(StationAnchorMenu.NEXT), right - BUTTON, topPos + PAGE_Y, BUTTON, BUTTON));
        hold = addRenderableWidget(KitButton.of(holdText(), button -> press(StationAnchorMenu.HOLD), right - SWITCH_WIDTH, topPos + 3, SWITCH_WIDTH, BUTTON));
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
        renderTooltip(graphics, mouseX, mouseY);
        int x = mouseX - leftPos;
        int y = mouseY - topPos;
        if (x >= StationAnchorMenu.SLOT_X && x < WIDTH - StationAnchorMenu.SLOT_X && y >= STATE_Y - 1 && y < STATE_Y + 9) {
            graphics.renderTooltip(font, font.split(StationAnchorBlock.status(menu.state(), title, menu.maxBlocks()), 190), mouseX, mouseY);
        }
        nameTooltip(graphics, font, title, nameRoom(), x, y, mouseX, mouseY);
    }

    /** The room the station's name has, left of the hold switch. */
    private static int nameRoom() {
        return WIDTH - StationAnchorMenu.SLOT_X - SWITCH_WIDTH - 4 - StationAnchorMenu.SLOT_X;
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
     * The bar's and the state line's colour: green while it holds with plenty, amber under {@code lowShare} of its capacity (the share
     * the server warns at), red on an empty reserve, dim when off.
     */
    static int colour(int state, int reserve, int capacity, double lowShare) {
        if (state == AnchorRules.EMPTY) {
            return Kit.CRITICAL;
        }
        if (state == AnchorRules.NOT_ITS_STATION) {
            return Kit.CAUTION;
        }
        if (state != AnchorRules.HOLDING) {
            return Kit.DIM;
        }
        return AnchorRules.low(reserve, capacity, lowShare) ? Kit.CAUTION : Kit.OK;
    }

    /** A whole number of seconds as the screen says it: seconds under two minutes, then minutes, then hours. */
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
        return Kit.margin(imageWidth, imageHeight, width, height);
    }

    @Override
    public net.minecraft.client.renderer.Rect2i frameArea() {
        return Kit.area(leftPos, topPos, imageWidth, imageHeight, margin());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        Kit.frame(graphics, leftPos, topPos, imageWidth, imageHeight, margin());
        int x0 = leftPos + StationAnchorMenu.SLOT_X;
        int x1 = leftPos + WIDTH - StationAnchorMenu.SLOT_X;
        Kit.inset(graphics, x0, topPos + BAR_Y, x1, topPos + BAR_Y + BAR_HEIGHT);
        int capacity = menu.capacity();
        int inner = x1 - x0 - 2;
        int filled = capacity <= 0 ? 0 : (int) Math.min(inner, Math.ceil((double) inner * menu.reserve() / capacity));
        int colour = menu.reserve() <= 0 ? Kit.CRITICAL : AnchorRules.low(menu.reserve(), capacity, menu.lowShare()) ? Kit.CAUTION : Kit.OK;
        graphics.fill(x0 + 1, topPos + BAR_Y + 1, x0 + 1 + filled, topPos + BAR_Y + BAR_HEIGHT - 1, colour);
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
        int right = WIDTH - StationAnchorMenu.SLOT_X;
        graphics.drawString(font, fit(font, title.getString(), nameRoom()), StationAnchorMenu.SLOT_X, 6, Kit.ACCENT, false);
        graphics.drawString(font, Component.translatable(KEY + "reserve"), StationAnchorMenu.SLOT_X, RESERVE_Y, Kit.DIM, false);
        Component label = Component.translatable(KEY + "reserve");
        Component amount = reserveAmount(font, menu.reserve(), menu.capacity(), right - (StationAnchorMenu.SLOT_X + font.width(label) + LABEL_GAP));
        graphics.drawString(font, amount, right - font.width(amount), RESERVE_Y, Kit.TEXT, false);
        int state = menu.state();
        Component use = use(state, menu.reserve(), menu.upkeep(), menu.holdCost());
        // The state line is cut with an ellipsis to the room the use line leaves, as the name is: a long text must not run past the frame.
        int stateRoom = right - StationAnchorMenu.SLOT_X - (use == null ? 0 : font.width(use) + LABEL_GAP);
        graphics.drawString(font, fit(font, Component.translatable(KEY + "state." + state).getString(), stateRoom), StationAnchorMenu.SLOT_X, STATE_Y,
                colour(state, menu.reserve(), menu.capacity(), menu.lowShare()), false);
        if (use != null) {
            graphics.drawString(font, use, right - font.width(use), STATE_Y, Kit.DIM, false);
        }
        Component slots = menu.pages() > 1 ? Component.translatable(KEY + "slots_paged", menu.openSlots(), menu.page() + 1, menu.pages())
                : Component.translatable(KEY + "slots", menu.openSlots());
        graphics.drawString(font, slots, StationAnchorMenu.SLOT_X, PAGE_Y + 2, Kit.TEXT, false);
        // Opened from afar the body's slots are not there, so neither is their label.
        if (menu.far() == null) {
            graphics.drawString(font, playerInventoryTitle, StationAnchorMenu.SLOT_X, LABEL_Y, Kit.DIM, false);
        }
    }
}
