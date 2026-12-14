package com.voidreclaimer.client.camera;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.ship.ShipCameraMath;
import com.voidreclaimer.space.hold.FrameLook;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3d;

/**
 * The camera of a body held in a ship's frame (held bodies, plan step 2.3). The view looks along the body's look in the frame, turned by the
 * ship as it is drawn this frame, so a turning ship doesn't smear the look across ticks; it rolls so the frame's floor is level on screen; and
 * the eyes sit along the frame's up from the feet ({@code CameraPhotoMixin} adds {@link #eyeShift}), not along the world's. Photo mode, a
 * rider (its seat's camera is {@link ShipCamera}'s), a flyer (its look is the world's) and a body not held are left alone; the orbit camera
 * and the front view keep their own angles but still roll. Raycasts start at the same eyes ({@code HeldEntityMixin}; the crosshair, {@link HeldPick}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class HeldCamera {
    private static float lastRoll;
    private static final EyeSettle EYES = new EyeSettle();
    private static long lastEyeNanos;

    private HeldCamera() {}

    /** The frame that holds {@code player} as the client draws it at {@code partial}, or null: not held, riding, or its ship not here. */
    private static Pose3dc frame(Player player, Hold hold, float partial) {
        if (hold == null || player.isPassenger()) {
            return null;
        }
        return com.voidreclaimer.client.hold.HeldClient.drawnPose(player.level(), hold, partial);
    }

    /** How far the camera moves for a held body's eyes to be along its frame's up, by the ship as drawn at {@code partial}; zero if not held. */
    public static Vec3 eyeShift(Player player, float partial) {
        Hold hold = Holds.of(player);
        Pose3dc frame = frame(player, hold, partial);
        if (frame == null || PhotoMode.active()) {
            return Vec3.ZERO;
        }
        // Along the up its box stands along, as its eyes are (Holds.eyes): off its face's axis that leans (plan step 3.2d).
        Vec3 boxUp = Holds.drawnUp(player, hold, partial);
        Vector3d up = frame.orientation().transform(new Vector3d(boxUp.x, boxUp.y, boxUp.z));
        return FrameLook.eyeShift(new Vec3(up.x, up.y, up.z), player.getEyeHeight());
    }

    /**
     * {@link #eyeShift} as the camera draws it for the local player: when a frame lets the body go or takes it, the eyes ease round from
     * the old up to the new one with the camera's roll ({@link EyeSettle}) rather than jumping twice the eye height (known issue
     * let-go-eye-jump). {@code cameraEyeHeight} is the camera's own, eased, eye height this frame. Only the camera eases; the body's eyes for raycasts, its box and the server's are where {@link #eyeShift} says.
     */
    public static Vec3 drawnEyeShift(Player player, float partial, org.joml.Quaternionf camera, double cameraEyeHeight) {
        Vec3 shift = eyeShift(player, partial);
        if (player != Minecraft.getInstance().player || PhotoMode.active()) {
            EYES.reset();
            return shift;
        }
        long now = System.nanoTime();
        double seconds = lastEyeNanos == 0L ? 0.0 : (now - lastEyeNanos) / 1.0e9;
        lastEyeNanos = now;
        // From the feet, as the camera puts them: vanilla's eye height, which eases after a change of pose, then the frame's shift.
        double height = cameraEyeHeight;
        Vector3d target = new Vector3d(shift.x, shift.y + height, shift.z);
        boolean held = frame(player, Holds.of(player), partial) != null;
        Vector3d shown = EYES.shown(target, held, camera, CameraSettle.rollOffset(), seconds);
        return new Vec3(shown.x, shown.y - height, shown.z);
    }

    @SubscribeEvent
    static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        long started = FrameCost.start();
        cameraAngles(event);
        FrameCost.end(FrameCost.HELD_CAMERA_ANGLES, started);
    }

    private static void cameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Hold hold = player == null ? null : Holds.of(player);
        float partial = (float) event.getPartialTick();
        Pose3dc pose = hold == null ? null : frame(player, hold, partial);
        if (pose == null || PhotoMode.active()) {
            lastRoll = 0f;
            return;
        }
        if (hold.look == null || !Holds.walksInFrame(player)) {
            // A flyer turns its view in the world, so the view stays the world's: rolled, the mouse would turn it about a tilted axis.
            lastRoll = 0f;
            return;
        }
        // The view rolls to the up the look is measured about: off its face's axis, the body's own leaning up (plan step 3.2d).
        Vec3 lookUp = Holds.drawnUp(player, hold, partial);
        if (mc.options.getCameraType() != CameraType.THIRD_PERSON_FRONT && !OrbitCamera.orbiting()) {
            // Between ticks the frame leans from last tick's up to this one's, and the look with it (plan step 3.2e).
            FrameLook.Angles drawn = Holds.drawnLook(player, hold, partial);
            FrameLook.Basis basis = Holds.drawnBasis(player, hold, partial);
            Vec3 look = pose.transformNormal(FrameLook.look(basis, drawn.yaw(), drawn.pitch()));
            // The same roll as to that up, but one that still follows the yaw when the look is straight along it.
            lookUp = FrameLook.viewUp(basis, drawn.yaw(), drawn.pitch());
            FrameLook.Angles angles = FrameLook.world(look, event.getYaw());
            event.setYaw(angles.yaw());
            event.setPitch(angles.pitch());
        }
        if (!ClientConfig.SHIP_VIEW_ROLL.get()) {
            // The same switch as a pilot's: the view stays upright and the frame turns around it.
            lastRoll = 0f;
            return;
        }
        Vector3d up = pose.orientation().transform(new Vector3d(lookUp.x, lookUp.y, lookUp.z));
        lastRoll = ShipCameraMath.roll(up, event.getYaw(), event.getPitch(), lastRoll);
        event.setRoll(event.getRoll() + lastRoll);
    }
}
