package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.BodyUplink;
import com.voidreclaimer.link.ShellOrder;
import com.voidreclaimer.link.ShellOrders;
import com.voidreclaimer.link.UplinkSeatBlockEntity;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: an order was given from the picker, at the seat at {@code seat}, or at the seat the body carries if there is none. */
public record OrderShellPayload(Optional<BlockPos> seat, UUID shell, ShellOrder order) implements CustomPacketPayload {
    public static final Type<OrderShellPayload> TYPE = new Type<>(VoidReclaimer.id("order_shell"));
    public static final StreamCodec<ByteBuf, OrderShellPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), OrderShellPayload::seat,
            UUIDUtil.STREAM_CODEC, OrderShellPayload::shell,
            ShellOrder.STREAM_CODEC, OrderShellPayload::order,
            OrderShellPayload::new);
    /** As far as a Backup Core's screen stays open. */
    private static final double USE_DISTANCE = 8.0;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(OrderShellPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            apply(player, payload);
        }
    }

    /** A client can send anything: the seat must be there and in reach, or the body must carry one, and {@link ShellOrders} checks the rest. */
    public static void apply(ServerPlayer player, OrderShellPayload payload) {
        boolean seated = payload.seat().filter(seat -> player.distanceToSqr(seat.getCenter()) <= USE_DISTANCE * USE_DISTANCE
                && player.level().getBlockEntity(seat) instanceof UplinkSeatBlockEntity).isPresent();
        if (seated || payload.seat().isEmpty() && BodyUplink.has(player)) {
            ShellOrders.give(player, payload.shell(), payload.order());
        }
    }
}
