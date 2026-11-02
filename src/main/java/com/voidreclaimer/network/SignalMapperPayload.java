package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client, every two seconds to a body with a Signal Mapper: its map, and how far out that goes in blocks. */
public record SignalMapperPayload(byte[] image, int radius) implements CustomPacketPayload {
    public static final Type<SignalMapperPayload> TYPE = new Type<>(VoidReclaimer.id("signal_mapper"));
    public static final StreamCodec<ByteBuf, SignalMapperPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE_ARRAY, SignalMapperPayload::image,
            ByteBufCodecs.VAR_INT, SignalMapperPayload::radius,
            SignalMapperPayload::new);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<SignalMapperPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(SignalMapperPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
