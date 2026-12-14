package com.voidreclaimer.client.camera;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.input.ClientFlightRoll;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.flight.FlightAttitude;
import com.voidreclaimer.flight.ThrusterFlight;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import javax.annotation.Nullable;

/**
 * Orbit camera: in third person, press the orbit key (O by default) and move the mouse to look around your body, scroll to zoom;
 * press it again to stop. The body does not turn while it is on; stopping eases the camera back. A press in first person says it
 * needs third person, and going to first person stops it. The angles are added in NeoForge's
 * {@code ViewportEvent.ComputeCameraAngles}, which fires before the third-person camera is moved back along its rotation, so the
 * camera swings round the body. Holding the Free Look key (Left Alt by default, Space Engineers' way) does the same for as long as it
 * is held, in first person too, where the view turns in place; there the scroll wheel stays the hotbar's.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class OrbitCamera {
    private static final OrbitState STATE = new OrbitState();
    /** Switched on and off by the orbit key; it stays on while a screen is open, without orbiting. */
    private static boolean on;
    private static boolean held;
    /** Whether the scroll wheel zooms: swinging the camera in third person. */
    private static boolean zooms;
    private static boolean wasBehind;
    /** Vanilla's mouse turn is the cube of this sum, sensitivity x 0.6 + 0.2, so this gives no turn at all. */
    public static final double NO_TURN = -1.0 / 3.0;
    private static double lastX;
    private static double lastY;
    private static boolean haveLast;
    /** This frame's swung view's own up, for {@link FlightCamera}'s roll, or null when no rolled swing was put on the camera. */
    @Nullable
    private static Vec3 swungUp;

    private OrbitCamera() {}

    public static float yawOffset(float partialTick) {
        return STATE.yaw(partialTick);
    }

    public static float pitchOffset(float partialTick) {
        return STATE.pitch(partialTick);
    }

    public static float zoom() {
        return STATE.zoom();
    }

    /** Whether the orbit key has the camera on: the HUD says so ({@code client/hud/OrbitHudLine}). */
    public static boolean isOn() {
        return on;
    }

    /** Whether mouse movement currently orbits instead of turning the body. */
    public static boolean orbiting() {
        return held;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.ORBIT_CAMERA_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        boolean behind = mc.player != null && mc.options.getCameraType() != CameraType.FIRST_PERSON;
        int presses = 0;
        while (ModKeyMappings.ORBIT_CAMERA.consumeClick()) {
            presses++;
        }
        boolean was = on;
        on = OrbitState.nextOn(on, presses, behind);
        if (presses > 0 && mc.player != null) {
            Component key = Component.keybind(ModKeyMappings.ORBIT_CAMERA.getName());
            mc.player.displayClientMessage(!behind
                    ? Component.translatable("message.void_reclaimer.orbit_third_person", Component.keybind("key.togglePerspective"))
                    : Component.translatable(on ? "message.void_reclaimer.orbit_on" : "message.void_reclaimer.orbit_off", key)
                            .withStyle(ChatFormatting.AQUA), true);
        } else if (was && !on && mc.player != null) {
            mc.player.displayClientMessage(Component.translatable("message.void_reclaimer.orbit_off")
                    .withStyle(ChatFormatting.AQUA), true);
        }
        held = mc.player != null && OrbitState.swings(behind, on, ModKeyMappings.FLY_FREE_LOOK.isDown(), mc.screen != null);
        zooms = held && behind;
        double x = mc.mouseHandler.xpos();
        double y = mc.mouseHandler.ypos();
        double dx = haveLast ? x - lastX : 0;
        double dy = haveLast ? y - lastY : 0;
        lastX = x;
        lastY = y;
        haveLast = true;
        boolean left = wasBehind && !behind;
        wasBehind = behind;
        if (mc.player == null || left) {
            // Going to first person stops an orbit at once; a free look there starts from the view.
            STATE.reset();
            return;
        }
        STATE.tick(held, dx, dy, ClientConfig.ORBIT_SENSITIVITY.get(), ClientConfig.ORBIT_INVERT_Y.get());
    }

    /**
     * Adds the orbit offsets to the angles the third-person camera is positioned from. First, so that a listener that works a roll out
     * from the event's yaw and pitch (a body held in a frame, a pilot, a flyer's roll) works it out for the view the camera ends up with,
     * whatever order the bus keeps for listeners of one priority (known issue L36, 2026-11-28; {@code CameraOrderTest}).
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        long started = FrameCost.start();
        cameraAngles(event);
        FrameCost.end(FrameCost.ORBIT_CAMERA_ANGLES, started);
    }

    private static void cameraAngles(ViewportEvent.ComputeCameraAngles event) {
        swungUp = null;
        if (STATE.offset()) {
            float partial = (float) event.getPartialTick();
            float roll = rolledView(partial);
            if (roll != 0f) {
                // A rolled flyer's swing goes along the screen's own axes: the yaw offset about the body's up, the pitch offset about its
                // right (known issue L18). FlightCamera then rolls the camera so the body's up, projected on this view, is the screen's top:
                // the swung view's own up, as the swing turned it.
                FlightAttitude swung = new FlightAttitude(event.getYaw(), event.getPitch(), roll).turn(yawOffset(partial), pitchOffset(partial));
                event.setYaw(swung.yaw());
                event.setPitch(swung.pitch());
                swungUp = swung.basis().up();
                return;
            }
            event.setYaw(event.getYaw() + yawOffset(partial));
            event.setPitch(Math.max(-90f, Math.min(90f, event.getPitch() + pitchOffset(partial))));
        }
    }

    /**
     * The roll {@link FlightCamera} puts on this frame's camera, or 0 when it puts none (photo mode, a body that does not keep its
     * attitude, no roll) or the camera looks back at the body from the front, whose angles vanilla has already turned round.
     */
    private static float rolledView(float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || PhotoMode.active() || mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT
                || !ThrusterFlight.keepsAttitude(player)) {
            return 0f;
        }
        return ClientFlightRoll.roll(player, partial);
    }

    /**
     * The up of the view a rolled flyer's Free Look or orbit swing turned this frame's camera to, or null with none. Not the body's up:
     * swung a quarter turn up, the look lies along the body's up and its roll would be lost (camcheck freelook-rolled at double speed).
     */
    @Nullable
    static Vec3 swungUp() {
        return swungUp;
    }

    /** While orbiting the mouse must not turn the body. */
    @SubscribeEvent
    static void onTurn(CalculatePlayerTurnEvent event) {
        long started = FrameCost.start();
        turn(event);
        FrameCost.end(FrameCost.ORBIT_CAMERA_TURN, started);
    }

    private static void turn(CalculatePlayerTurnEvent event) {
        if (held) {
            event.setMouseSensitivity(NO_TURN);
        }
    }

    @SubscribeEvent
    static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (zooms) {
            STATE.scroll(event.getScrollDeltaY());
            event.setCanceled(true);
        }
    }
}
