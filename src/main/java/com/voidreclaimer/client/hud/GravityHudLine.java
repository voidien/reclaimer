package com.voidreclaimer.client.hud;

import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.ZeroGravity;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * The gravity a body feels in deep space, in the stack right of the hotbar above the flight readout: "GRAV 0.2 g" inside a field, a big
 * asteroid's own or a Gravity Generator's, and nothing in free space (the owner's answer of 2026-11-10). It is how a pilot learns why a
 * rock draws the body in, and where its pull ends.
 */
public final class GravityHudLine {
    private static final int COLOR = 0x9FE8FF;

    private GravityHudLine() {}

    static void piece(Player player, int room, List<HudPiece> out) {
        if (!ModDimensions.isDeepSpace(player.level())) {
            return;
        }
        String share = GravityField.shown(ZeroGravity.pullOn(player));
        if (share != null) {
            out.add(HudPiece.fitted(room, COLOR, false, Component.translatable("hud.void_reclaimer.gravity", share)));
        }
    }
}
