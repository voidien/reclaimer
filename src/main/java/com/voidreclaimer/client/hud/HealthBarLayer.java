package com.voidreclaimer.client.hud;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;

/**
 * Replaces the vanilla hearts: one bar left of the hotbar, longer and taller for bigger bodies ({@link HealthBarMath}),
 * with notches every 100 health and the numbers above it. A bar that reaches the energy cells puts them over it
 * (docs/design/ui.md, "HUD slots"). Drawn with {@link GuiGraphics#fill} only, so HUD batching mods keep working.
 */
public final class HealthBarLayer {
    private static final int OUTLINE = 0xFF101418;
    private static final int BACK = 0xFF2A1A1C;
    private static final int FILL = 0xFFD64545;
    private static final int FILL_LOW = 0xFFFF8A8A;
    private static final int NOTCH = 0x66000000;
    private static final int TEXT = 0xFFFFFFFF;

    private HealthBarLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        // The replaced vanilla layer was wrapped in these conditions; replacing it drops them, so check here.
        if (mc.options.hideGui || mc.gameMode == null || !mc.gameMode.canHurtPlayer()) {
            return;
        }
        if (!(mc.getCameraEntity() instanceof Player player)) {
            return;
        }

        Gui gui = mc.gui;
        float max = Math.max(1f, player.getMaxHealth());
        float health = Math.min(player.getHealth(), max);
        int width = HealthBarMath.width(max);
        int height = HealthBarMath.height(max);
        int x = graphics.guiWidth() / 2 - HudSlots.HOTBAR_HALF;
        // Bottom edge where the hearts' bottom was (they were 9 tall), the numbers above the bar.
        int y = HealthBarMath.top(graphics.guiHeight(), gui.leftHeight, height);
        boolean low = health <= max * 0.25f && Flashing.shown(Flashing.reduced(), gui.getGuiTicks(), 5);

        graphics.drawString(mc.font, Math.round(health) + " / " + Math.round(max), x, y - HealthBarMath.NUMBERS_ABOVE, TEXT, true);
        // A frame, not a fill under the track, so a see-through track (the background opacity) shows the world behind it.
        graphics.renderOutline(x - 1, y - 1, width + 2, height + 2, OUTLINE);
        graphics.fill(x, y, x + width, y + height, HudBackground.of(BACK));
        int filled = HealthBarMath.fill(health, max, width);
        if (filled > 0) {
            graphics.fill(x, y, x + filled, y + height, low ? FILL_LOW : FILL);
        }
        for (int notch : HealthBarMath.notches(max, width)) {
            graphics.fill(x + notch, y, x + notch + 1, y + height, NOTCH);
        }
        // A bar too long to end beside the energy cells puts them over it (this layer draws before theirs); the next row on the left,
        // vanilla's armour, goes over the numbers.
        gui.rightHeight = HudSlots.rightHeightOverHealth(gui.rightHeight, gui.leftHeight, width, height);
        gui.leftHeight += HealthBarMath.taken(height);
    }
}
