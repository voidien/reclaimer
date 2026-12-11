package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.ZeroGravity;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The gravity a body feels in deep space, in the stack right of the hotbar: the gravity circle and "GRAV 0.2 g" inside a field, a big
 * asteroid's own or a Gravity Generator's, and nothing in free space (the owner's answer of 2026-11-10). It is how a pilot learns why a
 * rock draws the body in, and where its pull ends. At a Helm it takes the Leave Seat line's place, and gives way to the hull row.
 */
public final class GravityHudLine {
    private static final int COLOR = Kit.TEXT & 0xFFFFFF;

    private GravityHudLine() {}

    static void piece(Player player, int room, List<HudPiece> out) {
        String share = share(player);
        // At a Helm it takes the Leave Seat line's place, and gives way to the hull row there (HudSlots.leaveLineShows).
        if (share != null && (!atHelm(player) || HudSlots.gravityShowsAtHelm(PilotHudLayer.hullWarns(player)))) {
            out.add(withCircle(player, room, share));
        }
    }

    /**
     * The gravity circle ({@link GravityCircle}) and, after it, the numbers: "GRAV 0.2 g", or "0.2 g" where that does not fit beside the
     * circle.
     */
    private static HudPiece withCircle(Player player, int room, String share) {
        Vec3 pull = ZeroGravity.pullOn(player);
        double g = pull.length() / GravityField.NORMAL;
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 down = pull.normalize();
        HeldDownMark.Mark mark = HeldDownMark.of(new Vector3d(down.x, down.y, down.z), of(camera.getLookVector()), of(camera.getUpVector()),
                of(camera.getLeftVector()));
        HudPiece numbers = HudPiece.fitted(Math.max(0, room - GravityCircle.ROOM), COLOR, false,
                Component.translatable("hud.void_reclaimer.gravity", share), Component.translatable("hud.void_reclaimer.gravity.short", share));
        return new HudPiece(GravityCircle.ROOM + numbers.width(), numbers.height(), (graphics, x, y, slotRoom) -> {
            GravityCircle.draw(graphics, x, y - 1, mark, g);
            numbers.drawer().draw(graphics, x + GravityCircle.ROOM, y, Math.max(0, slotRoom - GravityCircle.ROOM));
        });
    }

    private static Vector3d of(Vector3f v) {
        return new Vector3d(v.x(), v.y(), v.z());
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
