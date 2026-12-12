package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.ShipPush;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: a big body was stopped with a ship near it, and this is how fast it was going that way, in blocks a tick. */
public record BodyPushPayload(double x, double y, double z) implements CustomPacketPayload {
    public static final Type<BodyPushPayload> TYPE = new Type<>(VoidReclaimer.id("body_push"));
    public static final StreamCodec<ByteBuf, BodyPushPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, BodyPushPayload::x,
            ByteBufCodecs.DOUBLE, BodyPushPayload::y,
            ByteBufCodecs.DOUBLE, BodyPushPayload::z,
            BodyPushPayload::new);

    public static BodyPushPayload of(Vec3 lost) {
        return new BodyPushPayload(lost.x, lost.y, lost.z);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the server thread. */
    static void handle(BodyPushPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            receive(player, payload);
        }
    }

    /**
     * The report as {@link #handle} takes it: through the per-tick gate ({@link ImpactReports#push}), then {@code ShipPush.heard}. False for one
     * past the gate this tick, dropped unread. Server thread only.
     */
    public static boolean receive(ServerPlayer player, BodyPushPayload payload) {
        if (!ImpactReports.push(player)) {
            return false;
        }
        ShipPush.heard(player, new Vec3(payload.x(), payload.y(), payload.z()));
        return true;
    }
}
