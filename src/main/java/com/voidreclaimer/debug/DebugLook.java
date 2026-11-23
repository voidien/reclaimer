package com.voidreclaimer.debug;

import com.voidreclaimer.network.DebugLookPayload;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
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
        PacketDistributor.sendToPlayer(player, new DebugLookPayload(point.x, point.y, point.z));
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Turning %s's camera at %.2f %.2f %.2f; its client says where it lands",
                player.getGameProfile().getName(), point.x, point.y, point.z)), false);
        return 1;
    }
}
