package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.SeatReach;
import com.voidreclaimer.link.UplinkSeatBlockEntity;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: a shell was picked, at the seat at {@code seat}, or at the seat the body carries if there is none. */
public record PickShellPayload(java.util.Optional<BlockPos> seat, UUID shell) implements CustomPacketPayload {
    public static final Type<PickShellPayload> TYPE = new Type<>(VoidReclaimer.id("pick_shell"));
    public static final StreamCodec<ByteBuf, PickShellPayload> STREAM_CODEC = StreamCodec.composite(
            net.minecraft.network.codec.ByteBufCodecs.optional(BlockPos.STREAM_CODEC), PickShellPayload::seat,
            UUIDUtil.STREAM_CODEC, PickShellPayload::shell,
            PickShellPayload::new);
    /** How far from a seat's middle the player's box may be for a pick from its list; the picker shuts past it too ({@link SeatReach}). */
    public static final double USE_DISTANCE = SeatReach.USE_DISTANCE;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(PickShellPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            payload.seat().ifPresentOrElse(seat -> apply(player, seat, payload.shell()), () -> com.voidreclaimer.link.BodyUplink.connect(player, payload.shell()));
        }
    }

    /** A client can send anything: the seat must be there and in reach, and the link makes the rest of the checks. */
    public static void apply(ServerPlayer player, BlockPos seat, UUID shell) {
        if (SeatReach.inReach(player, seat) && player.level().getBlockEntity(seat) instanceof UplinkSeatBlockEntity found) {
            found.connect(player, shell);
        }
    }
}
