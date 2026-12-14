package com.voidreclaimer.client.screen;

import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.station.StationCoreMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * A Station Core's screen (the owner's answer of 2026-11-12), on the machine standard (the UI redo, plan step 4,
 * {@code ui-station-core}): the station's name in the title row, then the chest a page at a time in its own pane ({@link ChestPane}, as
 * the Station Anchor's): its header counts the page's filled and open slots, the page buttons beside it only when there is more than
 * one page, and the whole slots line shows under the mouse on it. No status strip: the Core has no power and no process to tell of.
 */
public class StationCoreScreen extends AbstractContainerScreen<StationCoreMenu> implements Kit.Framed {
    static final int WIDTH = 176;
    /** At GUI scale 3 a 720p window is 240 tall: the panel keeps under it. */
    static final int HEIGHT = StationCoreMenu.HOTBAR_Y + 22;
    static final int TITLE_Y = 5;
    static final int PANE_LEFT = 4;
    static final int PANE_RIGHT = WIDTH - 4;
    /** Where every text line starts and ends, in the panel. */
    static final int TEXT_X = 8;
    static final int TEXT_RIGHT = WIDTH - TEXT_X;
    /** The chest's pane, under the title row: its header and its page's rows. */
    static final int CHEST_TOP = 17;
    static final int CHEST_BOTTOM = CHEST_TOP + ChestPane.HEIGHT;
    static final String KEY = "screen.void_reclaimer.station_core.";

    private Button previous;
    private Button next;
    private final SharePanel share;

    public StationCoreScreen(StationCoreMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
        share = new SharePanel(menu);
    }

    @Override
    protected void init() {
        super.init();
        int buttonY = topPos + ChestPane.buttonY(CHEST_TOP);
        previous = addRenderableWidget(KitButton.of(Component.literal("<"), button -> press(StationCoreMenu.PREVIOUS), leftPos + ChestPane.previousX(TEXT_RIGHT), buttonY,
                ChestPane.BUTTON, ChestPane.BUTTON));
        next = addRenderableWidget(KitButton.of(Component.literal(">"), button -> press(StationCoreMenu.NEXT), leftPos + ChestPane.nextX(TEXT_RIGHT), buttonY,
                ChestPane.BUTTON, ChestPane.BUTTON));
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.STATION_CORE_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean paged = menu.pages() > 1;
        previous.visible = paged;
        next.visible = paged;
        boolean spectator = minecraft.player != null && minecraft.player.isSpectator();
        previous.active = canTurn(spectator, menu.page(), menu.pages(), false);
        next.active = canTurn(spectator, menu.page(), menu.pages(), true);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (share.shown()) {
            share.render(graphics, font, leftPos, topPos, imageHeight, margin(), mouseX, mouseY);
        }
        renderTooltip(graphics, mouseX, mouseY);
        int x = mouseX - leftPos;
        int y = mouseY - topPos;
        if (ChestPane.overHeader(x, y, TEXT_X, CHEST_TOP + ChestPane.HEADER_Y, TEXT_RIGHT, menu.pages() > 1)) {
            graphics.renderTooltip(font, ChestPane.slotsLine(KEY, menu), mouseX, mouseY);
        }
        StationAnchorScreen.nameTooltip(graphics, font, title, nameRoom(), x, y, mouseX, mouseY);
    }

    /** The room the station's name has: the whole title row, now the page buttons sit by the chest's header. */
    static int nameRoom() {
        return TEXT_RIGHT - TEXT_X;
    }

    /**
     * Whether a page button can be pressed: there is a page that way, and the player is no spectator (a spectator can look into a chest,
     * as vanilla lets one, but the server drops its button presses, so it stays on page 1).
     */
    static boolean canTurn(boolean spectator, int page, int pages, boolean forward) {
        return !spectator && (forward ? page < pages - 1 : page > 0);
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
        Kit.pane(graphics, leftPos + PANE_LEFT, topPos + CHEST_TOP, leftPos + PANE_RIGHT, topPos + CHEST_BOTTOM);
        for (Slot slot : menu.slots) {
            if (slot.isActive()) {
                Kit.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, false);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, StationAnchorScreen.fit(font, title.getString(), nameRoom()), TEXT_X, TITLE_Y, Kit.ACCENT, false);
        ChestPane.draw(graphics, font, TEXT_X, CHEST_TOP + ChestPane.HEADER_Y, TEXT_RIGHT, menu);
    }
}
