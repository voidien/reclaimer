package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Replaces the vanilla food bar: ten energy cells in the same slot, right of the hotbar. Empty cells flash red while
 * in low power mode, or stay red with less flashing ({@link Flashing}). Drawn only through {@link GuiGraphics} so HUD batching mods keep working.
 *
 * <p>Each sprite file is a strip of ten identical battery cells (90x9, as the art was delivered), so one cell is the
 * strip's leftmost 9x9: drawing the whole sprite into a 9x9 box squeezed all ten cells into one (a comb).
 *
 * <p>While a block charges the body (a Helm with power, {@link com.voidreclaimer.energy.BodyCharge}) a small "+" stands on the cell that
 * fills next, still and in no new room, so a pilot sees it where they read their energy.
 */
public final class EnergyBarLayer {
    private static final ResourceLocation EMPTY = VoidReclaimer.id("hud/energy_empty");
    private static final ResourceLocation EMPTY_WARNING = VoidReclaimer.id("hud/energy_empty_warning");
    private static final ResourceLocation HALF = VoidReclaimer.id("hud/energy_half");
    private static final ResourceLocation FULL = VoidReclaimer.id("hud/energy_full");
    private static final int CELLS = 10;
    private static final int SIZE = 9;
    /** Size of each sprite file: {@link #CELLS} cells side by side. */
    private static final int STRIP_WIDTH = 90;
    /** The "+" on a cell, as {x0, y0, x1, y1} boxes, x1 and y1 not included: its dark edge first, then the sign. */
    static final int[][] PLUS_EDGE = {{1, 3, 8, 6}, {3, 1, 6, 8}};
    static final int[][] PLUS = {{2, 4, 7, 5}, {4, 2, 5, 7}};

    private EnergyBarLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        // The replaced vanilla layer was wrapped in these conditions; replacing it drops them, so check here.
        if (mc.options.hideGui || mc.gameMode == null || !mc.gameMode.canHurtPlayer()) {
            return;
        }
        if (!(mc.getCameraEntity() instanceof Player player)) {
            return;
        }
        // Like vanilla food, yield the slot to a ridden mob's health bar.
        if (player.getVehicle() instanceof LivingEntity vehicle && vehicle.showVehicleHealth()) {
            return;
        }

        Gui gui = mc.gui;
        EnergyData data = player.getData(ModAttachments.ENERGY);
        int halves = data.halfIcons();
        boolean flash = data.lowPower() && Flashing.shown(Flashing.reduced(), gui.getGuiTicks(), 10);
        int right = graphics.guiWidth() / 2 + 91;
        int top = graphics.guiHeight() - gui.rightHeight;

        for (int i = 0; i < CELLS; i++) {
            int x = right - i * 8 - SIZE;
            cell(graphics, flash ? EMPTY_WARNING : EMPTY, x, top);
            int filled = halves - i * 2;
            if (filled >= 2) {
                cell(graphics, FULL, x, top);
            } else if (filled == 1) {
                cell(graphics, HALF, x, top);
            }
        }
        int next = player.getData(ModAttachments.BODY_CHARGE).charging() ? nextCell(halves) : -1;
        if (next >= 0) {
            boxes(graphics, PLUS_EDGE, right - next * 8 - SIZE, top, Kit.OUTLINE);
            boxes(graphics, PLUS, right - next * 8 - SIZE, top, Kit.TEXT);
        }
        gui.rightHeight += 10;
    }

    /** The cell a charge fills next, counted from the right, with {@code halves} half cells lit; -1 when all are. */
    static int nextCell(int halves) {
        return halves >= CELLS * 2 ? -1 : Math.max(0, halves) / 2;
    }

    private static void boxes(GuiGraphics graphics, int[][] boxes, int x, int y, int argb) {
        for (int[] box : boxes) {
            graphics.fill(x + box[0], y + box[1], x + box[2], y + box[3], argb);
        }
    }

    /** One cell: the leftmost 9x9 of the 90x9 strip. */
    private static void cell(GuiGraphics graphics, ResourceLocation sprite, int x, int y) {
        graphics.blitSprite(sprite, STRIP_WIDTH, SIZE, 0, 0, x, y, SIZE, SIZE);
    }
}
