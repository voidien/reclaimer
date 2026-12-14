package com.voidreclaimer.client.camera;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.input.ClientFlightRoll;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.flight.FlightAttitude;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.ship.ShipCameraMath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3d;

/**
 * The camera of a rolled flyer (held bodies, plan step 2.10), or of a rolled body adrift with its thrusters off ({@link ThrusterFlight#adrift}): it rolls so the body's own up, rolled about its view by
 * {@link ClientFlightRoll}, is the top of the screen, so the screen shows the axes the thrust goes along. Run after the orbit camera has
 * moved the angles, so an orbiting or front view still rolls with the body. Photo mode owns the roll and is left alone.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class FlightCamera {
    private FlightCamera() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        long started = FrameCost.start();
        cameraAngles(event);
        FrameCost.end(FrameCost.FLIGHT_CAMERA_ANGLES, started);
    }

    private static void cameraAngles(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || PhotoMode.active() || !ThrusterFlight.keepsAttitude(player)) {
            return;
        }
        float partial = (float) event.getPartialTick();
        float roll = ClientFlightRoll.roll(player, partial);
        if (roll == 0f) {
            return;
        }
        // Swung by Free Look or the orbit key, the view's own up (OrbitCamera, which ran first); else the body's.
        Vec3 swung = OrbitCamera.swungUp();
        Vec3 up = swung != null ? swung : new FlightAttitude(player.getViewYRot(partial), player.getViewXRot(partial), roll).basis().up();
        event.setRoll(event.getRoll() + ShipCameraMath.roll(new Vector3d(up.x, up.y, up.z), event.getYaw(), event.getPitch(), 0f));
    }
}
