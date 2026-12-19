package com.voidreclaimer.client.camera;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.space.hold.Holds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Settling upright (held bodies, plan step 2.11): when the way the view is rolled changes over at once, the camera eases there at a capped
 * rate ({@link RollSettle}) rather than snapping. A rolled flyer that lands in a vessel's field and is held turns onto the frame's floor
 * ({@link HeldCamera}), one that lands anywhere else back to level, and one that sits down onto its seat's roll ({@link ShipCamera}). It
 * eases from what was drawn last, after every other camera handler has rolled the view; a roll that changes smoothly, as a turning
 * vessel's does, is never eased, but a jump between two frames in the same mode is ({@link RollSettle#jumped}): a hold moving to
 * another face, or a take-off's roll set on the tick after the hold's release was drawn. A jump counts by the whole view, so a loop over the
 * top, which flips the yaw and the roll half round together into the same view, is drawn as it is. Photo mode owns the roll and is left alone.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class CameraSettle {
    /** How the view is rolled: on thrusters or adrift, held in a frame, seated, or none of them (level). */
    private enum Mode { FLYING, HELD, SEATED, LEVEL }

    private static Mode lastMode;
    private static float lastTarget;
    private static float lastYaw;
    private static float lastPitch;
    private static float shown;
    private static float offset;
    private static long lastNanos;

    private CameraSettle() {}

    /** How far the roll drawn this frame is from the one the camera should have, in degrees; 0 when nothing is easing. */
    public static float rollOffset() {
        return offset;
    }

    private static Mode mode(LocalPlayer player) {
        if (Holds.isHeld(player)) {
            return Mode.HELD;
        }
        if (ThrusterFlight.keepsAttitude(player)) {
            // Adrift with the thrusters off is the same mode: switching them off in zero-G turns nothing.
            return Mode.FLYING;
        }
        return player.isPassenger() ? Mode.SEATED : Mode.LEVEL;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        long started = FrameCost.start();
        cameraAngles(event);
        // After the roll is worked out, so a shake never reads as a jump to ease (crash damage PR 2).
        CrashShake.apply(event);
        FrameCost.end(FrameCost.CAMERA_SETTLE_ANGLES, started);
    }

    private static void cameraAngles(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || PhotoMode.active()) {
            lastMode = null;
            offset = 0f;
            return;
        }
        long now = System.nanoTime();
        Mode mode = mode(player);
        float target = event.getRoll();
        float yaw = event.getYaw();
        float pitch = event.getPitch();
        if (lastMode != null && (mode != lastMode || RollSettle.jumped(lastYaw, lastPitch, lastTarget, yaw, pitch, target))) {
            offset = RollSettle.offset(shown, target);
        } else if (offset != 0f) {
            offset = RollSettle.ease(offset, (now - lastNanos) / 1.0e9);
        }
        lastMode = mode;
        lastTarget = target;
        lastYaw = yaw;
        lastPitch = pitch;
        lastNanos = now;
        shown = target + offset;
        if (offset != 0f) {
            event.setRoll(shown);
        }
    }
}
