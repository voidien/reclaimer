package com.voidreclaimer.client.screen;

import com.voidreclaimer.body.BodyInventoryMenu;
import com.voidreclaimer.body.InventoryLock;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.client.hud.DustMeterLayer;
import com.voidreclaimer.debug.FrameCost;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * The body's inventory (E): the slots the body has, in a panel like the Replicator's under the one tab bar of the AI's screens
 * ({@link AiTabs}), with Break Down at the foot of the slots. Rows the body has not unlocked are darkened. R opens the Replicator, or over an
 * item shows its JEI recipes.
 */
public class BodyInventoryScreen extends AbstractContainerScreen<BodyInventoryMenu> implements Kit.Framed {
    static final int WIDTH = 320;
    static final int HEIGHT = 236;
    private static final int LOCKED = 0xCC05070A;
    /** A locked slot that still holds items (a give-only slot): a lighter veil so the stack reads, and a dim frame round it. */
    private static final int GIVE_ONLY = 0x6605070A;
    private static final int GIVE_ONLY_FRAME = 0xFF6F8A99;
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
        // The one tab bar of the AI's screens (AiTabs), the Inventory lit.
        AiTabs.add(this::addRenderableWidget, leftPos, topPos, () -> AiTabs.INVENTORY, index -> minecraft.setScreen(new ReplicatorScreen(AiTabs.start(index))));
        // An action, not a tab: at the foot of the slots' panel.
        breakDown = addRenderableWidget(KitButton.of(Component.translatable("menu.void_reclaimer.break_down"), b -> pressBreakDown(),
                leftPos + 8, topPos + HEIGHT - 8 - 16, 9 * 18, 16));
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
        long started = FrameCost.start();
        containerTickTimed();
        FrameCost.end(FrameCost.BODY_INVENTORY_SCREEN_TICK, started);
    }

    private void containerTickTimed() {
        super.containerTick();
        boolean carrying = com.voidreclaimer.relic.Artifact.of(menu.getCarried()) != null;
        breakDown.active = carrying;
        armedFor = carrying ? Math.max(0, armedFor - 1) : 0;
        breakDown.setMessage(Component.translatable(armedFor > 0 ? "menu.void_reclaimer.break_down.sure" : "menu.void_reclaimer.break_down"));
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        Kit.frame(graphics, leftPos, topPos, WIDTH, HEIGHT, margin);
        Kit.inset(graphics, leftPos + 6, topPos + CONTENT_TOP, leftPos + 6 + 9 * 18 + 4, topPos + HEIGHT - 6);
        for (Slot slot : menu.slots) {
            Kit.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, false);
        }
        renderSide(graphics, mouseX, mouseY);
    }

    /** Where the panels start, 4 px under the tab bar. */
    static final int CONTENT_TOP = AiTabs.TOP + AiTabs.HEIGHT + 4;
    /** Right of the slots: the body on top, the dust reserves under it (the owner's answer of 2026-11-07: the reserves stay beside the body). */
    private static final int SIDE_X = 6 + 9 * 18 + 4 + 8;
    /** Where the body's box ends and the reserves' starts, as before the band closed, so the reserves keep their place. */
    static final int PREVIEW_BOTTOM = 152;
    private static final int PREVIEW_HEIGHT = PREVIEW_BOTTOM - CONTENT_TOP;

    private void renderSide(GuiGraphics graphics, int mouseX, int mouseY) {
        int x1 = leftPos + SIDE_X;
        int x2 = leftPos + WIDTH - 6;
        int y1 = topPos + CONTENT_TOP;
        int y2 = topPos + PREVIEW_BOTTOM;
        Kit.inset(graphics, x1, y1, x2, y2);
        // Under the dust rows down to the panel's foot: where the screen is tight, the frame's circuit band reaches in this far.
        Kit.inset(graphics, x1 - 3, y2 + 2, x2, topPos + HEIGHT - 6);
        LocalPlayer player = minecraft.player;
        if (player != null) {
            // Pixels per block of the model at scale 1: the preview divides by the body's scale, which the renderer multiplies back.
            float radius = com.voidreclaimer.client.render.body.BodyBounds.radius(com.voidreclaimer.body.Bodies.view(player));
            int scale = (int) Mth.clamp(PREVIEW_HEIGHT * 0.42 / Math.max(0.2, radius), 2, 140);
            com.voidreclaimer.client.render.body.BodyRenderer.setPosed(true);
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, x1, y1, x2, y2, scale, 0.0625f, mouseX, mouseY, player);
            com.voidreclaimer.client.render.body.BodyRenderer.setPosed(false);
            graphics.drawString(font, Component.translatable("menu.void_reclaimer.inventory.dust"), x1, y2 + 6, Kit.ACCENT, false);
            DustMeterLayer.drawRows(graphics, minecraft, player, x1, y2 + 18, 1f, true, DustMeterLayer.TRACK);
        }
    }

    @Override
    public net.minecraft.client.renderer.Rect2i frameArea() {
        return Kit.area(leftPos, topPos, WIDTH, HEIGHT, margin);
    }

    /** No labels: the tab strip already says where you are. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.BODY_INVENTORY_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        // A new design waits in the Replicator: its tab carries the dot (docs/design/ui.md, "New designs").
        if (minecraft.player != null && !minecraft.player.getData(com.voidreclaimer.registry.ModAttachments.NEW_DESIGNS).recipes().isEmpty()) {
            Kit.newDot(graphics, AiTabs.dotX(leftPos + AiTabs.x(AiTabs.REPLICATOR), AiTabs.WIDTHS[AiTabs.REPLICATOR]), AiTabs.dotY(topPos + AiTabs.TOP));
        }
        for (Slot slot : menu.slots) {
            if (menu.isLocked(slot)) {
                boolean giveOnly = InventoryLock.giveOnly(true, slot.hasItem());
                graphics.fill(leftPos + slot.x - 1, topPos + slot.y - 1, leftPos + slot.x + 17, topPos + slot.y + 17, giveOnly ? GIVE_ONLY : LOCKED);
                if (giveOnly) {
                    graphics.renderOutline(leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18, GIVE_ONLY_FRAME);
                }
            }
        }
        Slot hovered = hoveredSlot;
        if (hovered != null && !hovered.hasItem() && menu.isLocked(hovered)) {
            graphics.renderTooltip(font, Component.translatable("menu.void_reclaimer.inventory.locked"), mouseX, mouseY);
        } else {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    /** A locked slot's stack says why it can only be taken out ({@link InventoryLock#giveOnly}): the body has fewer slots than it had. */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        if (hoveredSlot != null && hoveredSlot.getItem() == stack && InventoryLock.giveOnly(menu.isLocked(hoveredSlot), !stack.isEmpty())) {
            lines.add(Component.translatable("menu.void_reclaimer.inventory.give_only").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Over an item the key is JEI's, as in any inventory: it shows how that item is made.
        boolean overItem = hoveredSlot != null && hoveredSlot.hasItem() && net.neoforged.fml.ModList.get().isLoaded("jei");
        if (ModKeyMappings.REPLICATOR.matches(keyCode, scanCode) && !overItem) {
            minecraft.setScreen(new ReplicatorScreen(ReplicatorScreen.Start.RECIPES));
            return true;
        }
        // I and K close it; the Body and Codex tabs' keys open their tabs.
        if (ModKeyMappings.INVENTORY.matches(keyCode, scanCode) || ModKeyMappings.TERMINAL.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        int tab = ModKeyMappings.BODY_TAB.matches(keyCode, scanCode) ? AiTabs.BODY : ModKeyMappings.CODEX_TAB.matches(keyCode, scanCode) ? AiTabs.CODEX : -1;
        if (tab >= 0 && !overItem) {
            minecraft.setScreen(new ReplicatorScreen(AiTabs.start(tab)));
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        AiTabs.closedOn(AiTabs.INVENTORY);
        super.removed();
    }
}
