package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.DebugStill;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: whether {@code debug still} holds this client's player ({@code debug/DebugStill}). Flight runs on the client, so the hold does too. */
public record DebugStillPayload(boolean on) implements CustomPacketPayload {
    public static final Type<DebugStillPayload> TYPE = new Type<>(VoidReclaimer.id("debug_still"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DebugStillPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, DebugStillPayload::on,
            DebugStillPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(DebugStillPayload payload, IPayloadContext context) {
        DebugStill.heard(context.player(), payload.on());
    }
}
