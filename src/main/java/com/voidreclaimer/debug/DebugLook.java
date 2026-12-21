package com.voidreclaimer.debug;

import com.voidreclaimer.network.DebugLookPayload;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * {@code debug look <pos>} (the owner's yes of 2026-11-23, row n1123c-debug-look): turns the player's real camera at a point, whatever
 * the body. Where the camera is, only the client knows: a Mech's is not at the server's eye, and a big ship's sits in its cockpit and moves
 * as the view turns, so a {@code /tp} with angles worked out from the server's eye misses. The server only passes the point on; the client
 * turns the view from where its camera really is, frame by frame until the middle of the screen is on the point
 * ({@code client/camera/DebugLookClient}), and says in chat what the crosshair is on.
 */
public final class DebugLook {
    private DebugLook() {}

    /** A view within this many degrees of the point is on it. */
    public static final double CLOSE_DEGREES = 0.05;

    /** The yaw and pitch (the game's degrees: yaw 0 looks south and grows clockwise from above, pitch 90 looks down). */
    public record Angles(float yaw, float pitch) {}

    /** The view from {@code from} at {@code to}. Straight up or down, and a point where the view already is, keep {@code yawNow}. */
    public static Angles angles(Vec3 from, Vec3 to, float yawNow) {
        Vec3 line = to.subtract(from);
        double flat = Math.sqrt(line.x * line.x + line.z * line.z);
        if (flat < 1.0e-9) {
            return new Angles(yawNow, line.y > 1.0e-9 ? -90f : line.y < -1.0e-9 ? 90f : 0f);
        }
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-line.x, line.z)));
        float pitch = (float) -Math.toDegrees(Math.atan2(line.y, flat));
        return new Angles(yaw, pitch);
    }

    /** How far, in degrees, a view along {@code look} from {@code from} is off the point {@code to}; 0 when the view is at the point itself. */
    public static double off(Vec3 from, Vec3 look, Vec3 to) {
        Vec3 line = to.subtract(from);
        if (line.lengthSqr() < 1.0e-18 || look.lengthSqr() < 1.0e-18) {
            return 0.0;
        }
        return Math.toDegrees(Math.acos(Mth.clamp(line.normalize().dot(look.normalize()), -1.0, 1.0)));
    }

    /** Sends the point to the player's client, which turns its camera at it. */
    public static int command(CommandSourceStack source, ServerPlayer player, Vec3 point) {
        PacketDistributor.sendToPlayer(player, new DebugLookPayload(point.x, point.y, point.z, true));
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Turning %s's camera at %.2f %.2f %.2f; its client says where it lands",
                player.getGameProfile().getName(), point.x, point.y, point.z)), false);
        return 1;
    }

    /**
     * {@code debug look <pos> <face>} (aim-face, 2026-12-20): turns the real camera at the centre of the block's {@code face}, from the
     * body's real eye as the look with a point does, whatever the body's up; a ship's block is found in its plot and its face named in the
     * ship's frame. A buried face is still aimed at, with a warning: the view lands on what stands against it.
     */
    public static int face(CommandSourceStack source, ServerPlayer player, BlockPos pos, Direction face) {
        Vec3 point = DebugUse.faceCentre(player.serverLevel(), pos, face);
        boolean open = DebugUse.isOpen(player.serverLevel(), pos, face);
        PacketDistributor.sendToPlayer(player, new DebugLookPayload(point.x, point.y, point.z, true));
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Turning %s's camera at the %s face of %d %d %d (%.2f %.2f %.2f)%s; its client says where it lands",
                player.getGameProfile().getName(), face.getName(), pos.getX(), pos.getY(), pos.getZ(), point.x, point.y, point.z,
                open ? "" : ", but that face is buried: the view lands on what stands against it")), false);
        return open ? 1 : 0;
    }

    /**
     * A bare {@code debug look} (the owner's "Build it" of 2026-11-25, row n1125d-debug-look-read-only): asks the player's client to say
     * what its crosshair is on, how far, and whether the active tool reaches, without turning the view or taking the controls. The look
     * with a point owns the view for about a second, a held body's too (its hold's look, held-look-turn).
     */
    public static int report(CommandSourceStack source, ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new DebugLookPayload(0, 0, 0, false));
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Asking %s's client what its crosshair is on", player.getGameProfile().getName())), false);
        return 1;
    }

    /**
     * The line a bare {@code debug look} says. {@code on} is what a click lands on, {@code away} blocks off, or null when nothing is
     * within reach ({@code reach} for what it lands on: a block's, or a body's when it is an entity; {@code bodyReach} is the reach for
     * entities, shorter than a block's, and both are said when nothing is in reach); then {@code ahead} is the first block along the view, {@code aheadAway} blocks off, or null for none.
     */
    public static String reportLine(Vec3 from, float yaw, float pitch, String on, double away, double reach, double bodyReach, String ahead, double aheadAway) {
        String head = String.format(Locale.ROOT, "Camera at %.2f %.2f %.2f: yaw %.1f, pitch %.1f; ", from.x, from.y, from.z, yaw, pitch);
        if (on != null) {
            return head + String.format(Locale.ROOT, "a click lands on %s, %.1f b away (reach %.1f b)", on, away, reach);
        }
        if (ahead != null) {
            return head + String.format(Locale.ROOT, "a click lands on nothing in reach (blocks %.1f b, entities %.1f b); %s is %.1f b ahead, out of reach", reach, bodyReach, ahead, aheadAway);
        }
        return head + String.format(Locale.ROOT, "a click lands on nothing in reach (blocks %.1f b, entities %.1f b), and nothing stands ahead", reach, bodyReach);
    }
}
