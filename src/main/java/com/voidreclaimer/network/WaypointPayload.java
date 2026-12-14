package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.marks.PlayerWaypoints;
import com.voidreclaimer.marks.Waypoint;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: a change to the player's own waypoints (the {@code gps-marks} PR; the GPS tab and the HUD's keys send it in later PRs).
 * The server checks and makes it ({@link PlayerWaypoints#edit}) and says what came of it on the action bar; the list itself reaches the
 * client through the {@code hud_marks} sync.
 *
 * @param action what to do
 * @param name   the waypoint's name: the new one's, or the one to change
 * @param text   the new name, for {@link Action#RENAME}; empty otherwise
 * @param point  the point, for {@link Action#ADD_AT}, in the player's own dimension
 * @param colour the colour as 0xRRGGBB, for an add and {@link Action#RECOLOUR}
 * @param shown  whether the HUD shows it, for an add and {@link Action#SHOW}
 */
public record WaypointPayload(Action action, String name, String text, Optional<Vec3> point, int colour, boolean shown)
        implements CustomPacketPayload {
    public static final Type<WaypointPayload> TYPE = new Type<>(VoidReclaimer.id("waypoint"));

    /** What a {@link WaypointPayload} asks (a fixed set: `docs/design/extension-points.md`). */
    public enum Action {
        /** A waypoint where the player is: the middle of the vessel they are aboard, or their own spot. */
        ADD_HERE,
        /** A waypoint at a point the player looks at, within their view distance. */
        ADD_AT,
        RENAME,
        RECOLOUR,
        SHOW,
        REMOVE
    }

    private static final StreamCodec<ByteBuf, Vec3> VEC3 = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);

    public static final StreamCodec<ByteBuf, WaypointPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal), WaypointPayload::action,
            ByteBufCodecs.stringUtf8(Waypoint.LONGEST_NAME * 4), WaypointPayload::name,
            ByteBufCodecs.stringUtf8(Waypoint.LONGEST_NAME * 4), WaypointPayload::text,
            VEC3.apply(ByteBufCodecs::optional), WaypointPayload::point,
            ByteBufCodecs.INT, WaypointPayload::colour,
            ByteBufCodecs.BOOL, WaypointPayload::shown,
            WaypointPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(WaypointPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            receive(player, payload);
        }
    }

    /**
     * The change as {@link #handle} takes it: refused for a spectator, then against {@code player}'s write budget for this tick, shared with
     * the Control Panel's writes ({@link ControlSettingPayload#spend}), then {@link PlayerWaypoints#edit}, its answer to the action bar.
     * False for one dropped unanswered. Server thread only.
     */
    public static boolean receive(ServerPlayer player, WaypointPayload payload) {
        if (player.isSpectator() || !ControlSettingPayload.spend(player)) {
            return false;
        }
        Component said = PlayerWaypoints.edit(player, payload);
        player.displayClientMessage(said, true);
        return true;
    }
}
