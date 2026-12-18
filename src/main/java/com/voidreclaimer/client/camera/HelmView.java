package com.voidreclaimer.client.camera;

import com.mojang.blaze3d.platform.InputConstants;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.client.hud.HudPiece;
import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.client.render.camera.CameraBenchMath;
import com.voidreclaimer.client.render.camera.CameraFeeds;
import com.voidreclaimer.client.render.camera.RealPicture;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.shipcam.HullCameraBlockEntity;
import com.voidreclaimer.shipcam.LoadedCameras;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.lwjgl.glfw.GLFW;

/**
 * The Helm's full camera view (ship cameras PR 8, {@code cam-helm-view}): at a Helm, the Helm Cameras key
 * ({@link ModKeyMappings#HELM_CAMERAS}) steps through the Hull Cameras aboard the pilot's vessel in their number's order, moving the main
 * view to each one's eye, turned and zoomed as its computer set it and eased as its screens draw it ({@link CameraFeeds#eyeOf}); the key
 * past the last camera, or Esc, comes back to the pilot's own view. The pilot flies as normal meanwhile: only the view moves, so it costs
 * no second render. The view sees as far as the camera's own range, as its pictures do. Getting up from the Helm, the vessel changing, or
 * the camera leaving the vessel (broken, unloaded, split off) ends it. Rules pure in {@link HelmViewRules}; the camera is placed by
 * {@code mixin/CameraPhotoMixin} after {@code Camera.setup}, which no NeoForge event can move.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class HelmView {
    /** The camera watched, or null in the pilot's own view. */
    @Nullable
    private static HullCameraBlockEntity camera;
    /** The vessel it was chosen on. */
    @Nullable
    private static SubLevel vessel;
    /** Its place among the cameras aboard, from 1, and how many there are, as last counted (each tick while watching). */
    private static int position;
    private static int count;

    static {
        ClientResets.register("helm camera view", () -> camera == null ? 0 : 1, HelmView::leave);
    }

    private HelmView() {}

    /** The camera the main view looks from now, or null. */
    @Nullable
    public static HullCameraBlockEntity camera() {
        return camera;
    }

    /** Whether the main view is a camera's now (photo mode, which owns the camera while open, aside). */
    public static boolean watching() {
        return camera != null && !PhotoMode.active();
    }

    /** The watched camera's eye this frame, or null while not {@link #watching}. */
    @Nullable
    public static CameraFeeds.Eye eye(float partial) {
        Minecraft mc = Minecraft.getInstance();
        HullCameraBlockEntity watched = camera;
        if (!watching() || mc.level == null || watched == null || watched.isRemoved() || watched.getLevel() != mc.level) {
            return null;
        }
        return CameraFeeds.eyeOf(mc.level, watched, partial);
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick();
        FrameCost.end(FrameCost.HELM_VIEW_TICK, started);
    }

    private static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        HelmSeat seat = player == null ? null : ClientPilotController.seat(player);
        SubLevel ship = seat == null || mc.level == null ? null : Ships.shipAt(mc.level, seat.helmPos());
        int presses = 0;
        while (ModKeyMappings.HELM_CAMERAS.consumeClick()) {
            presses++;
        }
        if (camera == null && presses == 0) {
            return;
        }
        List<HelmViewRules.Cam> order = ship == null ? List.of() : aboard(mc.level, ship);
        if (camera != null) {
            HelmViewRules.Cam current = cam(camera);
            position = camera.isRemoved() ? 0 : HelmViewRules.position(order, current);
            count = order.size();
            if (!HelmViewRules.goesOn(seat != null, ship != null && ship == vessel, position)) {
                // Still at the same Helm: the camera itself went (broken, unloaded, split off), so say so; getting up says nothing.
                if (seat != null && ship == vessel && player != null) {
                    player.displayClientMessage(Component.translatable("message.void_reclaimer.helm_view.lost", current.id())
                            .withStyle(ChatFormatting.GRAY), true);
                }
                leave();
                return;
            }
        }
        if (ship == null || player == null) {
            return;
        }
        for (int i = 0; i < presses; i++) {
            HelmViewRules.Cam next = HelmViewRules.next(order, camera == null ? null : cam(camera));
            if (next == null && camera == null) {
                player.displayClientMessage(Component.translatable("message.void_reclaimer.helm_view.none").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            HullCameraBlockEntity found = next != null && mc.level.getBlockEntity(net.minecraft.core.BlockPos.of(next.place())) instanceof HullCameraBlockEntity at
                    ? at : null;
            if (found == null) {
                leave();
                continue;
            }
            camera = found;
            vessel = ship;
            position = HelmViewRules.position(order, next);
            count = order.size();
        }
    }

    /** The Hull Cameras with a number on {@code ship}, in the key's order. */
    private static List<HelmViewRules.Cam> aboard(ClientLevel level, SubLevel ship) {
        List<HelmViewRules.Cam> found = new ArrayList<>();
        for (HullCameraBlockEntity loaded : LoadedCameras.in(level)) {
            if (Ships.shipAt(level, loaded.getBlockPos()) == ship) {
                found.add(cam(loaded));
            }
        }
        return HelmViewRules.order(found);
    }

    private static HelmViewRules.Cam cam(HullCameraBlockEntity camera) {
        return new HelmViewRules.Cam(camera.existingId(), camera.getBlockPos().asLong());
    }

    /** Back to the pilot's own view. */
    public static void leave() {
        camera = null;
        vessel = null;
        position = 0;
        count = 0;
    }

    /** Esc while watching comes back to the pilot's view instead of opening the pause menu. */
    @SubscribeEvent
    static void onScreenOpening(ScreenEvent.Opening event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getNewScreen() instanceof PauseScreen && HelmViewRules.escEnds(watching(), event.getCurrentScreen() != null,
                InputConstants.isKeyDown(mc.getWindow().getWindow(), GLFW.GLFW_KEY_ESCAPE))) {
            event.setCanceled(true);
            leave();
            // Vanilla's pauseGame pauses the sounds right after opening the menu, and only a screen closing resumes them: resume them
            // once it has returned.
            mc.tell(() -> mc.getSoundManager().resume());
        }
    }

    /** The camera's own view, narrowed by its zoom, so the full view frames what its screens show. Only the world's view, not the hand's. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onFov(ViewportEvent.ComputeFov event) {
        long started = FrameCost.start();
        HullCameraBlockEntity watched = camera;
        if (event.usedConfiguredFov() && watching() && watched != null) {
            CameraFeeds.Eye eye = eye((float) event.getPartialTick());
            if (eye != null) {
                event.setFOV(HelmViewRules.fov(eye.zoom()));
            }
        }
        FrameCost.end(FrameCost.HELM_VIEW_FOV, started);
    }

    /** The full view sees as far as its camera's range, as its pictures do: the terrain fog closes in there (never a picture's own render). */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onFog(ViewportEvent.RenderFog event) {
        long started = FrameCost.start();
        HullCameraBlockEntity watched = camera;
        if (watching() && watched != null && !RealPicture.drawingAny() && event.getMode() == FogRenderer.FogMode.FOG_TERRAIN) {
            float[] fog = CameraBenchMath.fog(watched.range(), event.getNearPlaneDistance(), event.getFarPlaneDistance());
            event.setNearPlaneDistance(fog[0]);
            event.setFarPlaneDistance(fog[1]);
            event.setCanceled(true);
        }
        FrameCost.end(FrameCost.HELM_VIEW_FOG, started);
    }

    /** The top centre's line while watching: the camera's number, its place among those aboard, and the keys. */
    public static void piece(Minecraft mc, int room, List<HudPiece> out) {
        HullCameraBlockEntity watched = camera;
        if (!watching() || watched == null) {
            return;
        }
        Component line = Component.translatable("hud.void_reclaimer.helm_view.camera", watched.existingId(), position, count,
                ModKeyMappings.HELM_CAMERAS.getTranslatedKeyMessage());
        out.add(HudPiece.centredIn(room, line, com.voidreclaimer.client.screen.Kit.ACCENT));
    }
}
