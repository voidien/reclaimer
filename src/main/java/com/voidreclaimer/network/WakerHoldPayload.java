package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.waker.Wakers;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: the use key is held for the body's Waker, or has been let go. The server decides all else ({@link Wakers}). */
public record WakerHoldPayload(boolean held) implements CustomPacketPayload {
    public static final Type<WakerHoldPayload> TYPE = new Type<>(VoidReclaimer.id("waker_hold"));
    public static final StreamCodec<ByteBuf, WakerHoldPayload> STREAM_CODEC = ByteBufCodecs.BOOL.map(WakerHoldPayload::new, WakerHoldPayload::held);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(WakerHoldPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Wakers.hold(player, payload.held());
        }
    }
}
