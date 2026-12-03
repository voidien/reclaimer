package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.ZeroGravity;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * The gravity a body feels in deep space, in the stack right of the hotbar above the flight readout: "GRAV 0.2 g" inside a field, a big
 * asteroid's own or a Gravity Generator's, and nothing in free space (the owner's answer of 2026-11-10). It is how a pilot learns why a
 * rock draws the body in, and where its pull ends. At a Helm it takes the Leave Seat line's place, and gives way to the G-force meter.
 */
public final class GravityHudLine {
    private static final int COLOR = Kit.TEXT & 0xFFFFFF;

    private GravityHudLine() {}

    static void piece(Player player, int room, List<HudPiece> out) {
        String share = share(player);
        // At a Helm it takes the Leave Seat line's place, and gives way to the hull row and the G-force meter there (HudSlots.leaveLineShows).
        if (share != null && (!atHelm(player) || HudSlots.gravityShowsAtHelm(PilotHudLayer.hullWarns(player), GForceHudLine.shows()))) {
            out.add(HudPiece.fitted(room, COLOR, false, Component.translatable("hud.void_reclaimer.gravity", share)));
        }
    }

    /** Whether the body feels a field's pull, so the line has something to say (at a Helm it may still give way). */
    static boolean shows(Player player) {
        return share(player) != null;
    }

    /** The pull as a share of normal gravity, as the line shows it, or null outside deep space or any field. */
    private static String share(Player player) {
        return ModDimensions.isDeepSpace(player.level()) ? GravityField.shown(ZeroGravity.pullOn(player)) : null;
    }

    private static boolean atHelm(Player player) {
        return player instanceof LocalPlayer local && ClientPilotController.isPiloting(local);
    }
}
