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

/**
 * What a Data Monolith shows: its power, how far the villagers trust you, how the village stands, and what they have left for you. On the
 * UI redo's machine standard (plan step 4, row n1202k-ui-machine-standard): a status strip on top (✓ online or ■ dark, and its power), the
 * village's lines and the archive with its shard slot (a ghost of what it takes when empty) in the middle pane, the Raise the Shield row
 * under them, the tributes as OUTPUT under a header that counts them, the inventory below.
 */
public class MonolithScreen extends AbstractContainerScreen<MonolithMenu> implements Kit.Framed {
    static final int WIDTH = 176;
    /** At GUI scale 3 a 720p window is 240 tall: the panel keeps under it. */
    static final int HEIGHT = MonolithMenu.HOTBAR_Y + 22;
    static final int TITLE_Y = 5;
    static final int STRIP_Y = 16;
    static final int PANES_TOP = 30;
    /** The middle pane: trust, houses and the archive with its shard slot, then the Shield's row. */
    static final int PANE_LEFT = 4;
    static final int PANE_RIGHT = WIDTH - 4;
    static final int PROCESS_BOTTOM = MonolithMenu.SHIELD_ROW_Y + 16 + 3;
    /** OUTPUT round the tributes, its header over them. */
    static final int OUTPUT_TOP = PROCESS_BOTTOM + 3;
    static final int OUTPUT_HEADER_Y = OUTPUT_TOP + 3;
    static final int OUTPUT_BOTTOM = MonolithMenu.TRIBUTES_Y + 17 + 2;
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
    /** The first line's row, from the panel's top: trust, then houses, then the archive. */
    static final int FIRST_LINE_Y = PANES_TOP + 4;
    /** The archive line's row, from the panel's top: the third line, level with the shard slot's middle. */
    static final int ARCHIVE_Y = FIRST_LINE_Y + 2 * LINE;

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
        return Kit.thinMargin(imageWidth, imageHeight, width, height);
    }

    @Override
    public net.minecraft.client.renderer.Rect2i frameArea() {
        return Kit.area(leftPos, topPos, imageWidth, imageHeight, margin());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        Kit.panel(graphics, leftPos, topPos, imageWidth, imageHeight, margin());
        Kit.pane(graphics, leftPos + PANE_LEFT, topPos + PANES_TOP, leftPos + PANE_RIGHT, topPos + PROCESS_BOTTOM);
        Kit.pane(graphics, leftPos + PANE_LEFT, topPos + OUTPUT_TOP, leftPos + PANE_RIGHT, topPos + OUTPUT_BOTTOM);
        for (Slot slot : menu.slots) {
            boolean open = slot.index < MonolithBlockEntity.SLOTS || !minecraft.player.getInventory().equals(slot.container) || !com.voidreclaimer.body.InventoryLock.isLocked(minecraft.player, slot.getContainerSlot());
            Kit.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, false);
            if (!open) {
                graphics.fill(leftPos + slot.x, topPos + slot.y, leftPos + slot.x + 16, topPos + slot.y + 16, LOCKED);
            }
            if (slot.index == menu.slots.size() - 1 && !slot.hasItem()) {
                // The shard slot, added last (from afar there is no inventory before it), says what it takes, as the standard's empty slots do.
                SlotGhost.draw(graphics, leftPos + slot.x, topPos + slot.y, SlotGhost.now(com.voidreclaimer.registry.ModTags.ARCHIVE_ITEMS));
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
        graphics.drawString(font, title, 8, TITLE_Y, Kit.ACCENT, false);
        boolean lit = menu.value(MonolithMenu.LIT) != 0;
        StatusStrip.draw(graphics, font, 6, STRIP_Y, WIDTH - 6, lit ? StatusStrip.RUNNING : StatusStrip.STOPPED,
                Component.translatable(lit ? "screen.void_reclaimer.monolith.lit" : "screen.void_reclaimer.monolith.dark"), menu.value(MonolithMenu.POWER), 100);
        int trust = menu.value(MonolithMenu.TRUST);
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.monolith.trust", trust, Trust.MOST,
                Component.translatable("screen.void_reclaimer.monolith.trust." + Trust.word(trust))), TEXT_X, FIRST_LINE_Y, Kit.TEXT, false);
        graphics.drawString(font, Component.translatable(menu.value(MonolithMenu.VILLAGERS) == 1 ? "screen.void_reclaimer.monolith.houses_one"
                : "screen.void_reclaimer.monolith.houses", menu.value(MonolithMenu.HOUSES), menu.value(MonolithMenu.HOUSES_ALLOWED),
                menu.value(MonolithMenu.VILLAGERS)), TEXT_X, FIRST_LINE_Y + LINE, Kit.TEXT, false);
        graphics.drawString(font, StationAnchorScreen.fit(font, archive().getString(), ARCHIVE_ROOM), TEXT_X, ARCHIVE_Y, Kit.TEXT, false);
        if (!raise.visible) {
            graphics.drawString(font, Component.translatable("screen.void_reclaimer.monolith.shield_up"), 8, MonolithMenu.SHIELD_ROW_Y + 4, Kit.DIM, false);
        }
        int tributes = 0;
        for (int slot = 0; slot < MonolithBlockEntity.SLOTS; slot++) {
            tributes += menu.getSlot(slot).hasItem() ? 1 : 0;
        }
        PaneHeader.draw(graphics, font, PANE_LEFT + 4, OUTPUT_HEADER_Y, PANE_RIGHT - 4, Component.translatable("screen.void_reclaimer.monolith.tributes"),
                tributes, MonolithBlockEntity.SLOTS);
    }
}
