package com.voidreclaimer.client.screen;

import com.voidreclaimer.probe.ProbeMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** A Probe Launcher: its payload, casings and coils, and how far they take it. */
public class ProbeScreen extends AbstractContainerScreen<ProbeMenu> {
    private static final int WIDTH = 176;
    private static final int HEIGHT = 172;
    private static final int PANEL = 0xE0101820;
    private static final int BORDER = 0xFF3A6A80;
    private static final int SLOT = 0xFF1C2A36;
    private static final int TEXT = 0xCFE8FF;
    private static final int ACCENT = 0xB9A2FF;
    private static final int STATS_X = 50;

    public ProbeScreen(ProbeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, PANEL);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, BORDER);
        for (Slot slot : menu.slots) {
            graphics.fill(leftPos + slot.x, topPos + slot.y, leftPos + slot.x + 16, topPos + slot.y + 16, SLOT);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 6, ACCENT, false);
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.probe.stats", menu.value(ProbeMenu.RANGE), menu.value(ProbeMenu.SPEED), menu.value(ProbeMenu.ENERGY_PERCENT)),
                STATS_X, ProbeMenu.PAYLOAD_Y + 4, TEXT, false);
    }
}
