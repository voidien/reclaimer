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
import net.minecraft.world.phys.HitResult;

/**
 * The active tool module, at the top of the stack right of the hotbar ({@link RightOfHotbarLayer}): its icon, its name and its reach
 * in blocks ("Mining Laser 16 b"), dimmed while the main hand is busy (the module needs it free). Where that does not fit beside the
 * icon the name alone shows, and at the smallest GUI its short form. While a trigger is held at a block past the reach the line reads
 * "OUT OF REACH 23 b" in amber instead ({@link ToolReach}).
 */
public final class ModuleHudLayer {
    /** An item icon and 2 px under it. */
    public static final int HEIGHT = 18;
    private static final int ICON = 16;
    /** Where the name starts, from the piece's left edge: right of the icon and 2 px on. */
    static final int NAME_LEFT = ICON + 2;
    private static final int READY = 0x9FE8FF;
    private static final int BUSY = 0x6F8A99;
    /** The caution amber the pilot rows warn in. */
    private static final int OUT_OF_REACH = 0xFFB040;

    private ModuleHudLayer() {}

    static void piece(Player player, List<HudPiece> out) {
        ItemStack tool = Bodies.activeTool(player);
        if (tool.isEmpty()) {
            return;
        }
        boolean ready = player.getMainHandItem().isEmpty();
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        Component name = tool.getHoverName();
        Component shortName = shortName(tool);
        double reach = player.blockInteractionRange();
        // The name with the tool's reach beside it, "Mining Laser 16 b", where there is room for it.
        Component withReach = Component.translatable("hud.void_reclaimer.tool.reach", name, ToolReach.blocks(reach));
        double ahead = ahead(mc, player, ready, reach);
        boolean mining = mc.screen == null && mc.options.keyAttack.isDown();
        Component cue = ToolReach.handFull(mining, ready) ? Component.translatable("hud.void_reclaimer.tool.hand_full")
                : ahead < 0 ? null : Component.translatable("hud.void_reclaimer.tool.out_of_reach", ToolReach.aheadBlocks(ahead, reach));
        out.add(new HudPiece(NAME_LEFT + font.width(cue != null ? cue : withReach), HEIGHT, (graphics, x, y, room) -> {
            graphics.renderItem(tool, x, y);
            int text = room - NAME_LEFT;
            if (text > 0 && cue != null) {
                graphics.drawString(font, HudPiece.cut(font, cue, text), x + NAME_LEFT, y + 4, OUT_OF_REACH);
            } else if (text > 0) {
                int form = HudPiece.firstFitting(text, font.width(withReach), font.width(name), font.width(shortName));
                Component shown = form == 0 ? withReach : form == 1 ? name : shortName;
                graphics.drawString(font, HudPiece.cut(font, shown, text), x + NAME_LEFT, y + 4, ready ? READY : BUSY);
            }
            if (!ready) {
                graphics.fill(x, y, x + ICON, y + ICON, 0x90000000);
            }
        }));
    }

    /**
     * How far the block the player holds the tool's trigger at is, when it is out of reach ({@link ToolReach#outOfReach}); below 0
     * otherwise. The long look along the view runs only while a trigger is held on nothing, once a tick (the stack's pieces are per tick).
     */
    private static double ahead(Minecraft mc, Player player, boolean ready, double reach) {
        boolean trigger = mc.screen == null && (mc.options.keyAttack.isDown() || mc.options.keyUse.isDown());
        boolean inReach = mc.hitResult != null && mc.hitResult.getType() != HitResult.Type.MISS;
        if (!trigger || !ready || inReach) {
            return -1.0;
        }
        HitResult far = player.pick(ToolReach.FAR, 1f, false);
        double ahead = far.getType() == HitResult.Type.BLOCK ? far.getLocation().distanceTo(player.getEyePosition()) : -1.0;
        return ToolReach.outOfReach(true, true, false, ahead, reach) ? ahead : -1.0;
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
