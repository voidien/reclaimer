package com.voidreclaimer.client.hud;

import com.voidreclaimer.body.Bodies;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.component.DataComponents;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The active tool module, at the top of the stack right of the hotbar ({@link RightOfHotbarLayer}): its icon and name, dimmed while the
 * main hand is busy (the module needs it free). Where the name does not fit beside the icon (the smallest GUI) its short form shows.
 */
public final class ModuleHudLayer {
    /** An item icon and 2 px under it. */
    public static final int HEIGHT = 18;
    private static final int ICON = 16;
    /** Where the name starts, from the piece's left edge: right of the icon and 2 px on. */
    static final int NAME_LEFT = ICON + 2;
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
        Component name = tool.getHoverName();
        Component shortName = shortName(tool);
        out.add(new HudPiece(NAME_LEFT + font.width(name), HEIGHT, (graphics, x, y, room) -> {
            graphics.renderItem(tool, x, y);
            int text = room - NAME_LEFT;
            if (text > 0) {
                Component shown = HudPiece.firstFitting(text, font.width(name), font.width(shortName)) == 0 ? name : shortName;
                graphics.drawString(font, HudPiece.cut(font, shown, text), x + NAME_LEFT, y + 4, ready ? READY : BUSY);
            }
            if (!ready) {
                graphics.fill(x, y, x + ICON, y + ICON, 0x90000000);
            }
        }));
    }

    /**
     * The module's name where its full one does not fit: its item's {@code .short} form ("DRILL"), which an addon's module can have too,
     * or the full name, cut, for one with none. A module the player renamed keeps the name they gave it.
     */
    private static Component shortName(ItemStack tool) {
        String key = tool.getDescriptionId() + ".short";
        return !tool.has(DataComponents.CUSTOM_NAME) && Language.getInstance().has(key) ? Component.translatable(key) : tool.getHoverName();
    }
}
