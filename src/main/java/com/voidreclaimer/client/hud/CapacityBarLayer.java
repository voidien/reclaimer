package com.voidreclaimer.client.hud;

import com.voidreclaimer.body.InventoryLock;
import com.voidreclaimer.client.screen.Kit;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;

/**
 * Draws the body's capacity bar ({@link CapacityBar}) in vanilla's experience bar slot, which it replaces ({@code minecraft:experience_bar},
 * hidden by that id): the share of the body's open main-inventory slots (the hotbar and the rows its parts open, as {@link InventoryLock}
 * has them) that hold something, cyan, red near full. Shown where vanilla shows the experience bar: a game mode with experience, not riding
 * something that jumps. Vanilla's level number, when there is one, still draws over it.
 */
public final class CapacityBarLayer {
    /** The unlit part of the bar. */
    private static final int BACK = 0xC0101418;

    private CapacityBarLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        // The replaced vanilla layer checked these; replacing it drops them, so check here.
        if (mc.options.hideGui || mc.gameMode == null || !mc.gameMode.hasExperience() || !(mc.getCameraEntity() instanceof Player player)
                || mc.player == null || mc.player.jumpableVehicle() != null) {
            return;
        }
        Inventory inventory = player.getInventory();
        int open = 0;
        int used = 0;
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            if (InventoryLock.isLocked(player, i)) {
                continue;
            }
            open++;
            if (!inventory.getItem(i).isEmpty()) {
                used++;
            }
        }
        int x = graphics.guiWidth() / 2 - CapacityBar.WIDTH / 2;
        int y = graphics.guiHeight() - CapacityBar.ABOVE_BOTTOM;
        graphics.fill(x, y, x + CapacityBar.WIDTH, y + CapacityBar.HEIGHT, BACK);
        int lit = CapacityBar.filled(used, open);
        if (lit > 0) {
            graphics.fill(x, y + 1, x + lit, y + CapacityBar.HEIGHT - 1, CapacityBar.red(used, open) ? Kit.CRITICAL : Kit.CYAN);
        }
    }
}
