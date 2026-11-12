package com.voidreclaimer.client.screen;

import com.voidreclaimer.station.StationAnchorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * A Station Anchor's screen: the station's name, its chest a page at a time, and how many slots the chest has now. The page buttons
 * show only when there is more than one page.
 */
public class StationAnchorScreen extends AbstractContainerScreen<StationAnchorMenu> implements Kit.Framed {
    static final int WIDTH = 176;
    private static final int HEIGHT = 180;
    private static final int PAGE_Y = 17;
    private static final int BUTTON = 12;
    private static final int LABEL_Y = StationAnchorMenu.INVENTORY_Y - 11;
    static final String KEY = "screen.void_reclaimer.station_anchor.";

    private Button previous;
    private Button next;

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
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean paged = menu.pages() > 1;
        previous.visible = paged;
        next.visible = paged;
        previous.active = menu.page() > 0;
        next.active = menu.page() < menu.pages() - 1;
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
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
        graphics.drawString(font, title, StationAnchorMenu.SLOT_X, 6, Kit.ACCENT, false);
        Component slots = menu.pages() > 1 ? Component.translatable(KEY + "slots_paged", menu.openSlots(), menu.page() + 1, menu.pages())
                : Component.translatable(KEY + "slots", menu.openSlots());
        graphics.drawString(font, slots, StationAnchorMenu.SLOT_X, PAGE_Y + 2, Kit.TEXT, false);
        graphics.drawString(font, playerInventoryTitle, StationAnchorMenu.SLOT_X, LABEL_Y, Kit.DIM, false);
    }
}
