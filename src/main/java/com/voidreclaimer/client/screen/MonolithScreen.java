package com.voidreclaimer.client.screen;

import com.voidreclaimer.monolith.MonolithBlockEntity;
import com.voidreclaimer.monolith.MonolithMenu;
import com.voidreclaimer.monolith.Trust;
import com.voidreclaimer.relic.Archives;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** What a Data Monolith shows: its power, how far the villagers trust you, how the village stands, and what they have left for you. */
public class MonolithScreen extends AbstractContainerScreen<MonolithMenu> implements Kit.Framed {
    private static final int WIDTH = 176;
    private static final int HEIGHT = 190;
    private static final int LOCKED = 0xB00C1218;
    private static final int TEXT = 0xCFE8FF;
    private static final int DIM = 0x8899AA;
    private static final int ACCENT = 0xB9A2FF;
    private static final int LINE = 11;

    private Button raise;

    public MonolithScreen(MonolithMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        // Beside the panel, past the kit's frame.
        raise = addRenderableWidget(KitButton.of(Component.translatable("screen.void_reclaimer.monolith.raise_shield"),
                button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, MonolithMenu.RAISE_SHIELD), leftPos + WIDTH + margin() + 4, topPos, 96, 20));
        raise.visible = false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        raise.visible = menu.value(MonolithMenu.SHIELD_READY) != 0;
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
            boolean open = slot.index < MonolithBlockEntity.SLOTS || !minecraft.player.getInventory().equals(slot.container) || !com.voidreclaimer.body.InventoryLock.isLocked(minecraft.player, slot.getContainerSlot());
            Kit.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, false);
            if (!open) {
                graphics.fill(leftPos + slot.x, topPos + slot.y, leftPos + slot.x + 16, topPos + slot.y + 16, LOCKED);
            }
        }
    }

    private Component archive() {
        return switch (Archives.State.values()[Math.min(menu.value(MonolithMenu.ARCHIVE_STATE), Archives.State.values().length - 1)]) {
            case DECODING -> Component.translatable("screen.void_reclaimer.monolith.decoding", menu.value(MonolithMenu.ARCHIVE_PERCENT));
            case DARK -> Component.translatable("screen.void_reclaimer.monolith.decode_dark");
            case NEEDS_SHARDS -> Component.translatable("screen.void_reclaimer.monolith.needs_shards", menu.value(MonolithMenu.SHARDS), com.voidreclaimer.Config.RELIC_SHARDS_A_LOG.get());
            case NOTHING_NEW -> Component.translatable("screen.void_reclaimer.monolith.nothing_new");
            case IDLE -> Component.translatable("screen.void_reclaimer.monolith.archive", menu.value(MonolithMenu.LOGS_READ), menu.value(MonolithMenu.LOGS_ALL));
        };
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 6, ACCENT, false);
        int trust = menu.value(MonolithMenu.TRUST);
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.monolith.power", menu.value(MonolithMenu.POWER)), 8, 20, TEXT, false);
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.monolith.trust", trust, Trust.MOST,
                Component.translatable("screen.void_reclaimer.monolith.trust." + Trust.word(trust))), 8, 20 + LINE, TEXT, false);
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.monolith.houses", menu.value(MonolithMenu.HOUSES), menu.value(MonolithMenu.HOUSES_ALLOWED),
                menu.value(MonolithMenu.VILLAGERS)), 8, 20 + 2 * LINE, TEXT, false);
        graphics.drawString(font, archive(), 8, 20 + 3 * LINE, TEXT, false);
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.monolith.tributes"), 8, 68, DIM, false);
    }
}
