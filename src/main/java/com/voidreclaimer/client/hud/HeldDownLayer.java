package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * Which way is down while a frame holds the player, a ship's or the world's own (held bodies plan, steps 2.7 and 3.3). Since the UI redo's
 * gravity circle (docs/design/ui.md, "Redo (2026-12)"; the 12-02 audit: "drawn inside the gravity circle's place") it is no box of its own:
 * the gravity row in the stack right of the hotbar ({@link GravityHudLine}) becomes "DOWN" ("BOOTS", bright, while its Mag Boots are what
 * holds it) with the circle half filled on the frame's floor side ({@link GravityCircle#HELD}), as the screen shows that side
 * ({@link HeldDownMark}). This class keeps the id the HUD screen and {@code hud.hiddenLayers} name it by, and what the row asks of the hold.
 */
public final class HeldDownLayer {
    public static final ResourceLocation ID = VoidReclaimer.id("held_down");

    private HeldDownLayer() {}

    /** Whether the player is held in a frame this client has (the world's own, or a ship that is here), riding nothing. */
    public static boolean shows(LocalPlayer player) {
        return frame(player, Holds.of(player), 1.0f) != null;
    }

    /** The frame's floor side as the camera sees it this frame, or null when nothing holds the player. */
    @Nullable
    static HeldDownMark.Mark mark(LocalPlayer player) {
        Vector3d down = down(player, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
        if (down == null) {
            return null;
        }
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        return HeldDownMark.of(down, of(camera.getLookVector()), of(camera.getUpVector()), of(camera.getLeftVector()));
    }

    /** What the row says: "BOOTS" while the body's Mag Boots are what holds it (the server's mark), "DOWN" otherwise. */
    static HeldDownMark.Label label(LocalPlayer player) {
        Hold hold = Holds.of(player);
        return HeldDownMark.label(hold != null && hold.boots);
    }

    @Nullable
    private static dev.ryanhcode.sable.companion.math.Pose3dc frame(LocalPlayer player, @Nullable Hold hold, float partial) {
        if (hold == null || player.isPassenger()) {
            return null;
        }
        return com.voidreclaimer.client.hold.HeldClient.drawnPose(player.level(), hold, partial);
    }

    /** The frame's down in the world, by the frame as drawn at {@code partial}; null if {@link #shows} would say no. */
    @Nullable
    private static Vector3d down(LocalPlayer player, float partial) {
        Hold hold = Holds.of(player);
        var frame = frame(player, hold, partial);
        if (frame == null) {
            return null;
        }
        return frame.orientation().transform(Ships.unit(hold.up)).negate().normalize();
    }

    private static Vector3d of(Vector3f v) {
        return new Vector3d(v.x(), v.y(), v.z());
    }
}
