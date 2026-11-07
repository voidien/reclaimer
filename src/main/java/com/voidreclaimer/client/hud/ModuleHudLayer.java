package com.voidreclaimer.client.hud;

import com.voidreclaimer.body.Bodies;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The active tool module, at the top of the stack right of the hotbar ({@link RightOfHotbarLayer}): its icon and name, dimmed while the
 * main hand is busy (the module needs it free).
 */
public final class ModuleHudLayer {
    /** An item icon and 2 px under it. */
    public static final int HEIGHT = 18;
    private static final int ICON = 16;
    private static final int READY = 0x9FE8FF;
    private static final int BUSY = 0x6F8A99;

    private ModuleHudLayer() {}

    static void piece(Player player, List<HudPiece> out) {
        ItemStack tool = Bodies.activeTool(player);
        if (tool.isEmpty()) {
            return;
        }
        boolean ready = player.getMainHandItem().isEmpty();
        Font font = Minecraft.getInstance().font;
        out.add(new HudPiece(ICON + 2 + font.width(tool.getHoverName()), HEIGHT, (graphics, x, y, room) -> {
            graphics.renderItem(tool, x, y);
            if (room > ICON + 2) {
                graphics.drawString(font, HudPiece.cut(font, tool.getHoverName(), room - ICON - 2), x + ICON + 2, y + 4, ready ? READY : BUSY);
            }
            if (!ready) {
                graphics.fill(x, y, x + ICON, y + ICON, 0x90000000);
            }
        }));
    }
}
