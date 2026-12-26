package com.voidreclaimer.client.camera;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.input.ClientControls;
import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.flight.FlightAttitude;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.ShipCameraMath;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import javax.annotation.Nullable;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Quaterniond;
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
    /** The hull a rider who does not fly was last drawn on, and how it was turned: null for anyone who flies. */
    @Nullable
    private static java.util.UUID riddenHull;
    private static final Quaterniond RIDDEN = new Quaterniond();

    private ShipCamera() {}

    /**
     * How far the seat as drawn this frame is from where the hull as drawn says it should be. A client doesn't tick an entity in a chunk it
     * hasn't got yet, so at speed a seat can stop for a moment while the ship goes on. The camera goes by the hull, which keeps it on the ship
     * it is riding: {@code CameraPhotoMixin} adds this. The eyes stand over the chair along the ship's up as drawn, not the world's
     * ({@link HelmSeat#eyeShift}): rolled a quarter turn, a pilot looked out from inside the deck beside the chair. {@code eyeHeight} is the camera's own.
     */
    public static net.minecraft.world.phys.Vec3 seatGap(net.minecraft.world.entity.player.Player player, float partial, double eyeHeight) {
        if (!(player.getVehicle() instanceof HelmSeat seat)) {
            return net.minecraft.world.phys.Vec3.ZERO;
        }
        if (!(Ships.shipAt(player.level(), seat.helmPos()) instanceof ClientSubLevel client)) {
            if (seat.inBunk()) {
                return seat.lyingEyeShift(null, player, player.getPosition(partial).y - seat.getPosition(partial).y + eyeHeight);
            }
            return net.minecraft.world.phys.Vec3.ZERO;
        }
        net.minecraft.world.phys.Vec3 drawn = client.renderPose(partial).transformPosition(net.minecraft.world.phys.Vec3.atBottomCenterOf(seat.helmPos()));
        net.minecraft.world.phys.Vec3 at = seat.getPosition(partial);
        double height = player.getPosition(partial).y - at.y + eyeHeight;
        net.minecraft.world.phys.Vec3 shift = seat.inBunk() ? seat.lyingEyeShift(client.renderPose(partial), player, height) : HelmSeat.eyeShift(client.renderPose(partial), height);
        return drawn.add(0.0, HelmSeat.SEAT_HEIGHT, 0.0).subtract(at).add(shift);
    }

    /**
     * Someone in a chair who does not fly looks about freely, and their look turns with the hull, so a turn someone else flies does not swing
     * the bridge past them. A pilot's never needs it: it follows the nose, or the nose follows it.
     */
    private static void turnWithHull(ViewportEvent.ComputeCameraAngles event, LocalPlayer player, ClientSubLevel hull) {
        if (ClientControls.flies(player)) {
            riddenHull = null;
            return;
        }
        Quaterniond now = new Quaterniond(hull.renderPose((float) event.getPartialTick()).orientation());
        if (hull.getUniqueId().equals(riddenHull)) {
            FlightAttitude look = FlightAttitude.level(player.getYRot(), player.getXRot());
            FlightAttitude turned = look.levelTurnedBy(now.mul(RIDDEN.conjugate(new Quaterniond()), new Quaterniond()));
            float yaw = turned.yaw() - look.yaw();
            float pitch = turned.pitch() - look.pitch();
            player.setYRot(player.getYRot() + yaw);
            player.yRotO += yaw;
            player.setXRot(player.getXRot() + pitch);
            player.xRotO += pitch;
            event.setYaw(event.getYaw() + yaw);
            event.setPitch(event.getPitch() + pitch);
        }
        riddenHull = hull.getUniqueId();
        RIDDEN.set(now);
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
            riddenHull = null;
            return;
        }
        SubLevel ship = Ships.shipAt(mc.level, seat.helmPos());
        if (!(ship instanceof ClientSubLevel client)) {
            lastRoll = 0f;
            return;
        }
        turnWithHull(event, player, client);
        Direction facing = ClientPilotController.steersWithMouse(player) ? ClientControls.nose(player) : null;
        if (facing != null) {
            Vector3d nose = client.renderPose((float) event.getPartialTick()).orientation().transform(Ships.unit(facing));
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
