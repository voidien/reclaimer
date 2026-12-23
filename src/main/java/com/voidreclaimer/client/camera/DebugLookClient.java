package com.voidreclaimer.client.camera;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.hud.ToolReach;
import com.voidreclaimer.debug.DebugLook;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.DebugLookPayload;
import com.voidreclaimer.space.hold.AimLook;
import com.voidreclaimer.ship.Ships;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/**
 * The client's half of {@code debug look <pos>} ({@link DebugLook}): after each frame it reads where the camera was drawn from and how
 * far the middle of the screen is off the point, and turns the player's view as the mouse would. A camera that moves as the view turns
 * (a cockpit, a big body's lagging view) takes a few frames; it stops when the view is within {@link DebugLook#CLOSE_DEGREES} or after
 * {@link #MOST_FRAMES}, and says in chat and the log where it ended and what the crosshair is on. Photo mode owns its own camera and is
 * left alone: the look waits until it is left. A body held in a frame it walks in is turned by its hold's look ({@link AimLook}), which
 * its view is drawn from; set alone, its world yaw and pitch would be set back from that look at once.
 * What it names last is the client's own pick, which goes from the eyes: in a cockpit that is not the middle of the screen.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class DebugLookClient {
    private DebugLookClient() {}

    /** Frames a look may take before it gives up and says how far off it still is. */
    static final int MOST_FRAMES = 60;

    @Nullable
    private static Vec3 point;
    private static int frames;
    /** A bare {@code debug look} waits for the next frame, so it reads a camera that has been drawn. */
    private static boolean report;

    /** Installed as {@link DebugLookPayload#clientHandler}. */
    public static void onLook(DebugLookPayload payload) {
        Minecraft.getInstance().execute(() -> {
            if (!payload.turn()) {
                report = true;
                return;
            }
            point = new Vec3(payload.x(), payload.y(), payload.z());
            frames = 0;
        });
    }

    @SubscribeEvent
    static void onFrame(RenderFrameEvent.Post event) {
        long started = FrameCost.start();
        frame(event);
        FrameCost.end(FrameCost.DEBUG_LOOK_FRAME_END, started);
    }

    private static void frame(RenderFrameEvent.Post event) {
        Vec3 to = point;
        if (to == null && !report) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            point = null;
            report = false;
            return;
        }
        Camera camera = mc.gameRenderer.getMainCamera();
        if (PhotoMode.active() || !camera.isInitialized()) {
            return;
        }
        if (report) {
            report = false;
            sayOnly(mc, player, camera);
        }
        if (to == null) {
            return;
        }
        // A third-person camera sits on the view's own line behind the eyes, so the eyes are where its view turns about.
        Vec3 from = camera.isDetached() ? player.getEyePosition() : camera.getPosition();
        Vec3 look = camera.isDetached() ? player.getViewVector(1f) : new Vec3(camera.getLookVector());
        double off = DebugLook.off(from, look, to);
        // The first frame after the point came was drawn before any turn of ours: it only tells where the camera is.
        if (frames > 0 && off <= DebugLook.CLOSE_DEGREES || frames >= MOST_FRAMES) {
            point = null;
            say(mc, player, from, to, off);
            return;
        }
        frames++;
        // A held body that walks in its frame looks by its hold's look, which each tick and the held camera set its view from: turn that.
        if (AimLook.aim(player, to.subtract(from))) {
            return;
        }
        DebugLook.Angles angles = DebugLook.angles(from, to, player.getYRot());
        player.setYRot(angles.yaw());
        player.setXRot(angles.pitch());
        player.yRotO = angles.yaw();
        player.xRotO = angles.pitch();
        player.setYHeadRot(angles.yaw());
    }

    /** What the client's own pick is on, as both looks name it, or null for nothing in reach. */
    @Nullable
    private static String pick(LocalPlayer player, @Nullable HitResult hit) {
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = block.getBlockPos();
            return String.format(Locale.ROOT, "%s at %d %d %d, its %s face", player.level().getBlockState(pos).getBlock().getName().getString(),
                    pos.getX(), pos.getY(), pos.getZ(), block.getDirection().getName());
        } else if (hit instanceof EntityHitResult entity) {
            return entity.getEntity().getName().getString();
        }
        return null;
    }

    /** How far what {@code hit} landed on is from {@code eyes}: a hit aboard a ship is told in the ship's plot, millions of blocks off. */
    private static double away(LocalPlayer player, HitResult hit, Vec3 eyes) {
        Vec3 at = hit instanceof BlockHitResult block ? Ships.inWorld(player.level(), block.getBlockPos(), hit.getLocation()) : hit.getLocation();
        return (at == null ? hit.getLocation() : at).distanceTo(eyes);
    }

    /** The bare look: nothing turns. With nothing in reach it names the first block along the eyes' view within {@link ToolReach#FAR}. */
    private static void sayOnly(Minecraft mc, LocalPlayer player, Camera camera) {
        Vec3 from = camera.isDetached() ? player.getEyePosition() : camera.getPosition();
        Vec3 eyes = player.getEyePosition();
        // An entity is clicked from nearer than a block (4.0 against 5.5 for a Mech): the line names the reach of what it landed on.
        double bodyReach = player.entityInteractionRange();
        double reach = mc.hitResult instanceof EntityHitResult ? bodyReach : player.blockInteractionRange();
        String on = pick(player, mc.hitResult);
        double away = on == null ? 0 : away(player, mc.hitResult, eyes);
        String ahead = null;
        double aheadAway = 0;
        if (on == null) {
            BlockHitResult far = player.level().clip(new net.minecraft.world.level.ClipContext(eyes, eyes.add(player.getViewVector(1f).scale(ToolReach.FAR)),
                    net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
            ahead = pick(player, far);
            aheadAway = away(player, far, eyes);
        }
        String line = DebugLook.reportLine(from, player.getYRot(), player.getXRot(), on, away, reach, bodyReach, ahead, aheadAway);
        mc.gui.getChat().addMessage(Component.literal(line));
        VoidReclaimer.LOGGER.info("Debug look: {}", line);
    }

    private static void say(Minecraft mc, LocalPlayer player, Vec3 from, Vec3 to, double off) {
        String found = pick(player, mc.hitResult);
        String on = found == null ? "nothing in reach" : found;
        String line = String.format(Locale.ROOT, "Looking at %.2f %.2f %.2f from the camera at %.2f %.2f %.2f (%.1f b): yaw %.1f, pitch %.1f%s; "
                        + "a click lands on %s", to.x, to.y, to.z, from.x, from.y, from.z, from.distanceTo(to), player.getYRot(), player.getXRot(),
                off <= DebugLook.CLOSE_DEGREES ? "" : String.format(Locale.ROOT, ", still %.2f degrees off after %d frames", off, frames), on);
        mc.gui.getChat().addMessage(Component.literal(line));
        VoidReclaimer.LOGGER.info("Debug look: {}", line);
    }
}
