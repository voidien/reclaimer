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
    /**
     * A locked slot that still holds items (a give-only slot): its well, a light veil so the stack reads, and a dim frame round the well.
     * An empty locked slot has no well at all ({@link #wellShown}): kit 3's dark well would look the same under a dark veil.
     */
    public static final int GIVE_ONLY = 0x6605070A;
    public static final int GIVE_ONLY_FRAME = 0xFF6F8A99;
    private static final int ARMED_TICKS = 60;

    private Button breakDown;
    private int armedFor;
    /** How far the kit's frame reaches out round the panel on this screen ({@link Kit#margin}). */
    private int margin;
    /** Where the one tab bar's tabs sit (AiTabs), set in init: the Replicator tab's dot goes on its corner. */
    private AiTabs.Bar tabBar;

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
        tabBar = AiTabs.add(this::addRenderableWidget, font::width, leftPos, topPos, WIDTH, () -> AiTabs.INVENTORY, index -> minecraft.setScreen(AiTabs.screen(AiTabs.route(index))));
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
        // Kit 3's thin panel, as the Replicator's tabs beside it; the slots in the PACK pane.
        Kit.panel(graphics, leftPos, topPos, WIDTH, HEIGHT, margin);
        Kit.pane(graphics, leftPos + PACK_LEFT, topPos + CONTENT_TOP, leftPos + PACK_RIGHT, topPos + HEIGHT - 6);
        for (Slot slot : menu.slots) {
            if (wellShown(menu.isLocked(slot), slot.hasItem())) {
                Kit.slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, false);
            }
        }
        renderSide(graphics, mouseX, mouseY);
    }

    /** Where the panels start, 4 px under the tab bar. */
    static final int CONTENT_TOP = AiTabs.TOP + AiTabs.HEIGHT + 4;
    /** The PACK pane round the slots, the hotbar and Break down, and its header 3 px inside it, counting the open slots that hold something. */
    static final int PACK_LEFT = 6;
    static final int PACK_RIGHT = PACK_LEFT + 9 * 18 + 4;
    static final int PACK_HEADER_Y = CONTENT_TOP + 3;
    /** Right of the slots: the body on top, the dust reserves under it (the owner's answer of 2026-11-07: the reserves stay beside the body). */
    private static final int SIDE_X = 6 + 9 * 18 + 4 + 8;
    /** Where the body's box ends and the reserves' starts, as before the band closed, so the reserves keep their place. */
    static final int PREVIEW_BOTTOM = 152;
    private static final int PREVIEW_HEIGHT = PREVIEW_BOTTOM - CONTENT_TOP;
    /** The reserves' pane under the body's, its "DUST RESERVES" header 3 px inside it and the rows under that, as a machine's panes. */
    static final int RESERVES_TOP = PREVIEW_BOTTOM + 2;
    static final int RESERVES_HEADER_Y = RESERVES_TOP + 3;
    static final int RESERVES_ROWS_Y = RESERVES_HEADER_Y + PaneHeader.HEIGHT + 2;
    /** The right column's panes run from here to 6 px inside the panel's right edge. */
    static final int SIDE_LEFT = SIDE_X;
    static final int SIDE_RIGHT = WIDTH - 6;

    /**
     * The PACK header's count: of the menu's {@code slots}, how many are open (not {@code locked}) and how many of those hold something,
     * as {used, open}. A locked slot that still holds items (give-only) is no room to put anything, so it counts in neither.
     */
    /**
     * Whether a slot gets kit 3's well: every open slot, and a locked one only while it still holds something to take out (give-only).
     * An empty locked slot is bare panel, so it does not read as room (the owner's pick of the rimless well, 2026-12-03).
     */
    static boolean wellShown(boolean locked, boolean hasItem) {
        return !locked || hasItem;
    }

    static int[] pack(int slots, java.util.function.IntPredicate locked, java.util.function.IntPredicate filled) {
        int open = 0;
        int used = 0;
        for (int slot = 0; slot < slots; slot++) {
            if (!locked.test(slot)) {
                open++;
                if (filled.test(slot)) {
                    used++;
                }
            }
        }
        return new int[] {used, open};
    }

    private void renderSide(GuiGraphics graphics, int mouseX, int mouseY) {
        int x1 = leftPos + SIDE_LEFT;
        int x2 = leftPos + SIDE_RIGHT;
        int y1 = topPos + CONTENT_TOP;
        int y2 = topPos + PREVIEW_BOTTOM;
        Kit.pane(graphics, x1, y1, x2, y2);
        // The reserves' pane, down to the panel's foot (the thick frame's circuit band, which it once reached round, is gone).
        Kit.pane(graphics, x1, topPos + RESERVES_TOP, x2, topPos + HEIGHT - 6);
        LocalPlayer player = minecraft.player;
        if (player != null) {
            // Pixels per block of the model at scale 1: the preview divides by the body's scale, which the renderer multiplies back.
            float radius = com.voidreclaimer.client.render.body.BodyBounds.radius(com.voidreclaimer.body.Bodies.view(player));
            int scale = (int) Mth.clamp(PREVIEW_HEIGHT * 0.42 / Math.max(0.2, radius), 2, 140);
            com.voidreclaimer.client.render.body.BodyRenderer.setPosed(true);
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, x1, y1, x2, y2, scale, 0.0625f, mouseX, mouseY, player);
            com.voidreclaimer.client.render.body.BodyRenderer.setPosed(false);
            PaneHeader.title(graphics, font, x1 + 3, topPos + RESERVES_HEADER_Y, x2 - 3, Component.translatable("menu.void_reclaimer.inventory.dust"));
            // The bars narrow so the longest name still ends inside the pane (Comet Dust's).
            DustMeterLayer.drawRows(graphics, minecraft, player, x1 + 3, topPos + RESERVES_ROWS_Y, 1f, true, DustMeterLayer.TRACK,
                    DustMeterLayer.namedBarWidth(font, player, x2 - x1 - 6));
        }
    }

    @Override
    public net.minecraft.client.renderer.Rect2i frameArea() {
        return Kit.area(leftPos, topPos, WIDTH, HEIGHT, margin);
    }

    /** No title: the tab strip already says where you are. The PACK header counts the open slots that hold something, with its bar. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        int[] pack = pack(menu.slots.size(), slot -> menu.isLocked(menu.slots.get(slot)), slot -> menu.slots.get(slot).hasItem());
        PaneHeader.draw(graphics, font, PACK_LEFT + 3, PACK_HEADER_Y, PACK_RIGHT - 3, Component.translatable("screen.void_reclaimer.pane.pack"),
                pack[0], pack[1]);
    }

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
            Kit.newDot(graphics, AiTabs.dotX(leftPos + tabBar.x(AiTabs.REPLICATOR), tabBar.width(AiTabs.REPLICATOR)), AiTabs.dotY(topPos + AiTabs.TOP));
        }
        for (Slot slot : menu.slots) {
            if (menu.isLocked(slot) && InventoryLock.giveOnly(true, slot.hasItem())) {
                giveOnlyVeil(graphics, leftPos + slot.x, topPos + slot.y);
            }
        }
        Slot hovered = hoveredSlot;
        if (hovered != null && !hovered.hasItem() && menu.isLocked(hovered)) {
            graphics.renderTooltip(font, Component.translatable("menu.void_reclaimer.inventory.locked"), mouseX, mouseY);
        } else {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    /**
     * A give-only slot's veil and frame over its item at x, y ({@link #GIVE_ONLY}, {@link #GIVE_ONLY_FRAME}): drawn here and, on a vanilla
     * screen in kit 3, by {@code ClientBodyController}, so a locked slot that still holds items reads the same on both. Kit 3's well is the
     * slot's middle 16 px (a 1 px clear margin all round), so the veil and frame keep to it.
     */
    public static void giveOnlyVeil(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + 16, y + 16, GIVE_ONLY);
        graphics.renderOutline(x, y, 16, 16, GIVE_ONLY_FRAME);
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
        // I and K close it; the Body, Codex and Control tabs' keys open their tabs.
        if (ModKeyMappings.INVENTORY.matches(keyCode, scanCode) || ModKeyMappings.TERMINAL.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        int tab = ModKeyMappings.BODY_TAB.matches(keyCode, scanCode) ? AiTabs.BODY
                : ModKeyMappings.CODEX_TAB.matches(keyCode, scanCode) ? AiTabs.CODEX
                : ModKeyMappings.CONTROL_TAB.matches(keyCode, scanCode) ? AiTabs.CONTROL : -1;
        if (tab >= 0 && !overItem) {
            minecraft.setScreen(AiTabs.screen(AiTabs.route(tab)));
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
