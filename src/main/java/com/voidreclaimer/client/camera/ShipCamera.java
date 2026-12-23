package com.voidreclaimer.client.camera;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.ShipCameraMath;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3d;

/**
 * The camera rides the ship: while the player sits at a Helm, the view rolls with the ship (unless the client config's
 * {@code camera.shipViewRoll} is off) so its deck stays level on
 * screen (Sable carries the pilot along, but nothing turns a seated pilot's view, and vanilla's camera only knows yaw and pitch).
 * When the mouse steers the ship the view follows the nose, or the nose would swing off screen. Free Look and aim steering leave the
 * view to the mouse, the orbit camera still swings round the body, and photo mode, which owns the roll, is left alone.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ShipCamera {
    private static float lastRoll;

    private ShipCamera() {}

    /**
     * How far the seat as drawn this frame is from where the hull as drawn says it should be. A client doesn't tick an entity in a chunk it
     * hasn't got yet, so at speed a seat can stop for a moment while the ship goes on. The camera goes by the hull, which keeps it on the ship
     * it is riding: {@code CameraPhotoMixin} adds this. The eyes stand over the chair along the ship's up as drawn, not the world's
     * ({@link HelmSeat#eyeShift}): rolled a quarter turn, a pilot looked out from inside the deck beside the chair. {@code eyeHeight} is the camera's own.
     */
    public static net.minecraft.world.phys.Vec3 seatGap(net.minecraft.world.entity.player.Player player, float partial, double eyeHeight) {
        if (!(player.getVehicle() instanceof HelmSeat seat) || !(Ships.shipAt(player.level(), seat.helmPos()) instanceof ClientSubLevel client)) {
            return net.minecraft.world.phys.Vec3.ZERO;
        }
        net.minecraft.world.phys.Vec3 drawn = client.renderPose(partial).transformPosition(net.minecraft.world.phys.Vec3.atBottomCenterOf(seat.helmPos()));
        net.minecraft.world.phys.Vec3 at = seat.getPosition(partial);
        double height = player.getPosition(partial).y - at.y + eyeHeight;
        return drawn.add(0.0, HelmSeat.SEAT_HEIGHT, 0.0).subtract(at).add(HelmSeat.eyeShift(client.renderPose(partial), height));
    }

    @SubscribeEvent
    static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        long started = FrameCost.start();
        cameraAngles(event);
        FrameCost.end(FrameCost.SHIP_CAMERA_ANGLES, started);
    }

    private static void cameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        HelmSeat seat = player == null ? null : ClientPilotController.seat(player);
        if (seat == null || mc.level == null || PhotoMode.active()) {
            lastRoll = 0f;
            return;
        }
        SubLevel ship = Ships.shipAt(mc.level, seat.helmPos());
        if (!(ship instanceof ClientSubLevel client)) {
            lastRoll = 0f;
            return;
        }
        if (ClientPilotController.steersWithMouse(player) && mc.level.getBlockState(seat.helmPos()).hasProperty(HelmBlock.FACING)) {
            Vector3d nose = client.renderPose((float) event.getPartialTick()).orientation()
                    .transform(Ships.unit(mc.level.getBlockState(seat.helmPos()).getValue(HelmBlock.FACING)));
            float yaw = ShipCameraMath.yaw(nose);
            float pitch = ShipCameraMath.pitch(nose);
            player.setYRot(yaw);
            player.yRotO = yaw;
            player.setXRot(pitch);
            player.xRotO = pitch;
            event.setYaw(yaw);
            event.setPitch(pitch);
        }
        if (!ClientConfig.SHIP_VIEW_ROLL.get()) {
            // The player turned the roll off: the view stays upright and the ship rolls around it.
            lastRoll = 0f;
            return;
        }
        lastRoll = ShipCameraMath.roll(client.renderPose((float) event.getPartialTick()).orientation(), event.getYaw(), event.getPitch(), lastRoll);
        event.setRoll(event.getRoll() + lastRoll);
    }
}
