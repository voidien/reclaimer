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
 * A Station Core's screen (the owner's answer of 2026-11-12): the station's name, how many slots its chest has now, then the chest
 * a page at a time. The page buttons, beside the name, show only when there is more than one page.
 */
public class StationCoreScreen extends AbstractContainerScreen<StationCoreMenu> implements Kit.Framed {
    private static final int WIDTH = 176;
    private static final int HEIGHT = 182;
    private static final int PAGE_Y = 18;
    private static final int BUTTON = 12;
    private static final int LABEL_Y = StationCoreMenu.INVENTORY_Y - 11;
    static final String KEY = "screen.void_reclaimer.station_core.";

    private Button previous;
    private Button next;

    public StationCoreScreen(StationCoreMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        int right = leftPos + WIDTH - StationCoreMenu.SLOT_X;
        previous = addRenderableWidget(KitButton.of(Component.literal("<"), button -> press(StationCoreMenu.PREVIOUS), right - 2 * BUTTON - 2, topPos + 3, BUTTON, BUTTON));
        next = addRenderableWidget(KitButton.of(Component.literal(">"), button -> press(StationCoreMenu.NEXT), right - BUTTON, topPos + 3, BUTTON, BUTTON));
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
        renderTooltip(graphics, mouseX, mouseY);
        StationAnchorScreen.nameTooltip(graphics, font, title, nameRoom(), mouseX - leftPos, mouseY - topPos, mouseX, mouseY);
    }

    /** The room the station's name has: the page buttons sit right of it when there is more than one page. */
    private int nameRoom() {
        return WIDTH - 2 * StationCoreMenu.SLOT_X - (menu.pages() > 1 ? 2 * BUTTON + 6 : 0);
    }

    /**
     * Whether a page button can be pressed: there is a page that way, and the player is no spectator (a spectator can look into a chest,
     * as vanilla lets one, but the server drops its button presses, so it stays on page 1).
     */
    static boolean canTurn(boolean spectator, int page, int pages, boolean forward) {
        return !spectator && (forward ? page < pages - 1 : page > 0);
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
        for (Slot slot : menu.slots) {
            if (slot.isActive()) {
                Kit.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, false);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // The page buttons sit right of the name, clear of the slots line, which grows to "512 slots, page 19 of 19".
        graphics.drawString(font, StationAnchorScreen.fit(font, title.getString(), nameRoom()), StationCoreMenu.SLOT_X, 6, Kit.ACCENT, false);
        Component slots = menu.pages() > 1 ? Component.translatable(KEY + "slots_paged", menu.openSlots(), menu.page() + 1, menu.pages())
                : Component.translatable(KEY + "slots", menu.openSlots());
        graphics.drawString(font, slots, StationCoreMenu.SLOT_X, PAGE_Y, Kit.TEXT, false);
        // Opened from afar the body's slots are not there, so neither is their label.
        if (menu.far() == null) {
            graphics.drawString(font, playerInventoryTitle, StationCoreMenu.SLOT_X, LABEL_Y, Kit.DIM, false);
        }
    }
}
