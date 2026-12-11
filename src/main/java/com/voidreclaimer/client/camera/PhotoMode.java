package com.voidreclaimer.client.camera;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Photo mode: the photo-mode key detaches the camera from the body and hides the HUD. {@link PhotoModeScreen} reads the input
 * (mouse drag to look, WASD, Space and Shift to move, scroll for the field of view, Q and E to roll), the game keeps running,
 * and {@code CameraPhotoMixin} puts the camera where {@link PhotoState} says; the roll and field of view go through NeoForge's
 * viewport events.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class PhotoMode {
    private static final PhotoState STATE = new PhotoState();
    private static boolean active;
    private static boolean hudWasHidden;
    /** Chat is open from inside photo mode: the camera stays free and the control screen comes back when it closes. */
    private static boolean chatting;

    private PhotoMode() {}

    public static boolean active() {
        return active;
    }

    public static PhotoState state() {
        return STATE;
    }

    public static Vec3 position() {
        return STATE.position();
    }

    /** Starts at the current camera and opens the control screen, with no key strip (a script's entry). */
    public static void enter(Minecraft mc) {
        enter(mc, false);
    }

    /** Starts at the current camera and opens the control screen; {@code withStrip} shows its key strip ({@link PhotoStrip}). */
    static void enter(Minecraft mc, boolean withStrip) {
        if (active || mc.player == null) {
            return;
        }
        var camera = mc.gameRenderer.getMainCamera();
        STATE.start(camera.getPosition(), camera.getYRot(), camera.getXRot(), mc.options.fov().get());
        hudWasHidden = mc.options.hideGui;
        mc.options.hideGui = true;
        active = true;
        mc.setScreen(new PhotoModeScreen(withStrip));
    }

    /** Opens chat without leaving photo mode. */
    public static void openChat(Minecraft mc) {
        chatting = true;
        mc.setScreen(new net.minecraft.client.gui.screens.ChatScreen(""));
    }

    public static boolean chatting() {
        return chatting;
    }

    /** Called by the screen when it closes. */
    public static void exit(Minecraft mc) {
        if (!active) {
            return;
        }
        active = false;
        chatting = false;
        PhotoDebug.set(mc, false);
        PhotoDebug.setLabels(false);
        PhotoDebug.setOverlay(false);
        PhotoDebug.setPaint(PhotoDebug.Paint.ALL);
        PhotoDebug.resetTime(mc);
        mc.options.hideGui = hudWasHidden;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.PHOTO_MODE_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            if (active) {
                exit(mc);
            }
            return;
        }
        if (active && chatting && mc.screen == null) {
            chatting = false;
            mc.setScreen(new PhotoModeScreen());
        }
        while (ModKeyMappings.PHOTO_MODE.consumeClick()) {
            if (!active && mc.screen == null) {
                enter(mc, true);
            }
        }
    }

    @SubscribeEvent
    static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        long started = FrameCost.start();
        cameraAngles(event);
        FrameCost.end(FrameCost.PHOTO_MODE_ANGLES, started);
    }

    private static void cameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (active) {
            event.setRoll(STATE.roll());
        }
    }

    @SubscribeEvent
    static void onFov(ViewportEvent.ComputeFov event) {
        long started = FrameCost.start();
        fov(event);
        FrameCost.end(FrameCost.PHOTO_MODE_FOV, started);
    }

    private static void fov(ViewportEvent.ComputeFov event) {
        if (active) {
            event.setFOV(STATE.fov());
        }
    }
}
