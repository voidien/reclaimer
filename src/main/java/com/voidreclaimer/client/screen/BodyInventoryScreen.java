package com.voidreclaimer.client.screen;

import com.voidreclaimer.body.BodyInventoryMenu;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.client.hud.DustMeterLayer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * The body's inventory (E): the slots the body has, in a panel like the Replicator's with a tab strip that leads to the
 * Replicator, Body and Logs tabs. Rows the body has not unlocked are darkened. R opens the Replicator, or over an item shows its JEI recipes.
 */
public class BodyInventoryScreen extends AbstractContainerScreen<BodyInventoryMenu> {
    static final int WIDTH = 320;
    static final int HEIGHT = 236;
    private static final int LOCKED = 0xCC05070A;
    private static final int ACCENT = 0xFF7FD4FF;
    private static final int DIM = 0xFF7A8794;
    private static final int ARMED_TICKS = 60;

    private Button breakDown;
    private int armedFor;
    /** How far the kit's frame reaches out round the panel on this screen ({@link Kit#margin}). */
    private int margin;

    public BodyInventoryScreen(BodyInventoryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = WIDTH;
        this.imageHeight = HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        margin = Kit.margin(WIDTH, HEIGHT, width, height);
        int x = leftPos + 6;
        // The open tab: lit, and pressing it does nothing.
        addRenderableWidget(new KitButton(x, topPos + 18, 60, 16, Component.translatable("menu.void_reclaimer.inventory"), b -> {}, () -> true));
        x += 62;
        x = tab(x, 66, "replicator.void_reclaimer.tab.replicator", ReplicatorScreen.Start.RECIPES);
        x = tab(x, 44, "replicator.void_reclaimer.tab.body", ReplicatorScreen.Start.BODY);
        x = tab(x, 44, "replicator.void_reclaimer.tab.logs", ReplicatorScreen.Start.LOGS);
        breakDown = addRenderableWidget(KitButton.of(Component.translatable("menu.void_reclaimer.break_down"), b -> pressBreakDown(),
                x, topPos + 18, leftPos + WIDTH - 6 - x, 16));
        breakDown.setTooltip(Tooltip.create(Component.translatable("menu.void_reclaimer.break_down.hint")));
        breakDown.active = false;
    }

    /** The first press asks and the second, soon after, does it: what it breaks is gone for good. */
    private void pressBreakDown() {
        if (armedFor > 0) {
            armedFor = 0;
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, BodyInventoryMenu.BREAK_DOWN);
        } else {
            armedFor = ARMED_TICKS;
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        boolean carrying = com.voidreclaimer.relic.Artifact.of(menu.getCarried()) != null;
        breakDown.active = carrying;
        armedFor = carrying ? Math.max(0, armedFor - 1) : 0;
        breakDown.setMessage(Component.translatable(armedFor > 0 ? "menu.void_reclaimer.break_down.sure" : "menu.void_reclaimer.break_down"));
    }

    private int tab(int x, int width, String key, ReplicatorScreen.Start start) {
        addRenderableWidget(KitButton.of(Component.translatable(key), b -> minecraft.setScreen(new ReplicatorScreen(start)), x, topPos + 18, width, 16));
        return x + width + 2;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        Kit.frame(graphics, leftPos, topPos, WIDTH, HEIGHT, margin);
        Kit.inset(graphics, leftPos + 6, topPos + 38, leftPos + 6 + 9 * 18 + 4, topPos + HEIGHT - 6);
        for (Slot slot : menu.slots) {
            Kit.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, false);
        }
        renderSide(graphics, mouseX, mouseY);
    }

    /** Right of the slots: the body preview on top, the dust reserves under it. */
    private static final int SIDE_X = 6 + 9 * 18 + 4 + 8;
    private static final int PREVIEW_TOP = 40;
    private static final int PREVIEW_HEIGHT = 112;

    private void renderSide(GuiGraphics graphics, int mouseX, int mouseY) {
        int x1 = leftPos + SIDE_X;
        int x2 = leftPos + WIDTH - 6;
        int y1 = topPos + PREVIEW_TOP;
        int y2 = y1 + PREVIEW_HEIGHT;
        Kit.inset(graphics, x1, y1, x2, y2);
        // Under the dust rows too: where the screen is tight, the frame's circuit band reaches in this far.
        Kit.inset(graphics, x1 - 3, y2 + 2, x2, topPos + HEIGHT - 6);
        LocalPlayer player = minecraft.player;
        if (player != null) {
            // Pixels per block of the model at scale 1: the preview divides by the body's scale, which the renderer multiplies back.
            float radius = com.voidreclaimer.client.render.body.BodyBounds.radius(com.voidreclaimer.body.Bodies.view(player));
            int scale = (int) Mth.clamp(PREVIEW_HEIGHT * 0.42 / Math.max(0.2, radius), 2, 140);
            com.voidreclaimer.client.render.body.BodyRenderer.setPosed(true);
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, x1, y1, x2, y2, scale, 0.0625f, mouseX, mouseY, player);
            com.voidreclaimer.client.render.body.BodyRenderer.setPosed(false);
            graphics.drawString(font, Component.translatable("menu.void_reclaimer.inventory.dust"), x1, y2 + 6, ACCENT, false);
            DustMeterLayer.drawRows(graphics, minecraft, player, x1, y2 + 18, 1f, true);
        }
    }

    /** The panel and the frame round it, for a recipe viewer to keep clear of. */
    public net.minecraft.client.renderer.Rect2i frameArea() {
        return new net.minecraft.client.renderer.Rect2i(leftPos - margin, topPos - margin, WIDTH + 2 * margin, HEIGHT + 2 * margin);
    }

    /** No labels: the tab strip already says where you are. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        for (Slot slot : menu.slots) {
            if (menu.isLocked(slot)) {
                graphics.fill(leftPos + slot.x - 1, topPos + slot.y - 1, leftPos + slot.x + 17, topPos + slot.y + 17, LOCKED);
            }
        }
        Slot hovered = hoveredSlot;
        if (hovered != null && !hovered.hasItem() && menu.isLocked(hovered)) {
            graphics.renderTooltip(font, Component.translatable("menu.void_reclaimer.inventory.locked"), mouseX, mouseY);
        } else {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Over an item the key is JEI's, as in any inventory: it shows how that item is made.
        boolean overItem = hoveredSlot != null && hoveredSlot.hasItem() && net.neoforged.fml.ModList.get().isLoaded("jei");
        if (ModKeyMappings.REPLICATOR.matches(keyCode, scanCode) && !overItem) {
            minecraft.setScreen(new ReplicatorScreen(ReplicatorScreen.Start.RECIPES));
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
