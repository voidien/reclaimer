package com.voidreclaimer.client.screen;

import com.voidreclaimer.debug.FrameCost;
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
    private static final int HEIGHT = 210;
    private static final int LOCKED = 0xB00C1218;
    private static final int LINE = 11;
    /** Raise the Shield's button, in its own row: as tall as a line and a half, its label padded each side. */
    private static final int BUTTON_HEIGHT = 16;
    private static final int BUTTON_PAD = 6;
    /** Where every text line starts, in the panel. */
    static final int TEXT_X = 8;
    /**
     * The archive line's room: from where the text starts to the shard slot at its right ({@code MonolithMenu.ARCHIVE_X}, drawn with a 1 px
     * outline), less a 2 px gap. "Archive: no power to decode" ran to the outline (the first look at that state,
     * {@code /vrphoto screen monolith dark}, 2026-11-20); a line that is still too wide is cut with an ellipsis and read whole on hover.
     */
    static final int ARCHIVE_ROOM = MonolithMenu.ARCHIVE_X - 1 - 2 - TEXT_X;
    /** The archive line's row, from the panel's top: the fourth of the four lines. */
    private static final int ARCHIVE_Y = 20 + 3 * LINE;

    private Button raise;
    private net.minecraft.client.gui.components.Tooltip notReady;

    public MonolithScreen(MonolithMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        // In a row of its own inside the panel, so JEI's lists never cover it and a narrow window never cuts it off (UI 4.6d, the owner's answer
        // of 2026-11-07). It shows from the start, greyed until the four pylons are charged, so the goal is in sight.
        Component label = Component.translatable("screen.void_reclaimer.monolith.raise_shield");
        raise = addRenderableWidget(KitButton.of(label, button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, MonolithMenu.RAISE_SHIELD),
                leftPos + MonolithMenu.SLOT_X - 1, topPos + MonolithMenu.SHIELD_ROW_Y, font.width(label) + 2 * BUTTON_PAD, BUTTON_HEIGHT));
        notReady = net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.void_reclaimer.monolith.raise_shield.not_ready"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.MONOLITH_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean ready = menu.value(MonolithMenu.SHIELD_READY) != 0;
        // Once it is up the button goes, and the row says so.
        raise.visible = !com.voidreclaimer.earth.ClimateShield.isUp(minecraft.level);
        raise.active = ready;
        raise.setTooltip(ready ? null : notReady);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        // A cut archive line (a long text in another language, a big number) is read whole under the mouse.
        Component archive = archive();
        if (font.width(archive) > ARCHIVE_ROOM && inside(mouseX, mouseY)) {
            graphics.renderTooltip(font, archive, mouseX, mouseY);
        }
    }

    private boolean inside(int mouseX, int mouseY) {
        return mouseX >= leftPos + TEXT_X && mouseX < leftPos + TEXT_X + ARCHIVE_ROOM && mouseY >= topPos + ARCHIVE_Y && mouseY < topPos + ARCHIVE_Y + font.lineHeight;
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
        graphics.drawString(font, title, 8, 6, Kit.ACCENT, false);
        int trust = menu.value(MonolithMenu.TRUST);
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.monolith.power", menu.value(MonolithMenu.POWER)), 8, 20, Kit.TEXT, false);
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.monolith.trust", trust, Trust.MOST,
                Component.translatable("screen.void_reclaimer.monolith.trust." + Trust.word(trust))), 8, 20 + LINE, Kit.TEXT, false);
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.monolith.houses", menu.value(MonolithMenu.HOUSES), menu.value(MonolithMenu.HOUSES_ALLOWED),
                menu.value(MonolithMenu.VILLAGERS)), 8, 20 + 2 * LINE, Kit.TEXT, false);
        graphics.drawString(font, StationAnchorScreen.fit(font, archive().getString(), ARCHIVE_ROOM), TEXT_X, ARCHIVE_Y, Kit.TEXT, false);
        if (!raise.visible) {
            graphics.drawString(font, Component.translatable("screen.void_reclaimer.monolith.shield_up"), 8, MonolithMenu.SHIELD_ROW_Y + 4, Kit.DIM, false);
        }
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.monolith.tributes"), 8, MonolithMenu.TRIBUTES_Y - 10, Kit.DIM, false);
    }
}
