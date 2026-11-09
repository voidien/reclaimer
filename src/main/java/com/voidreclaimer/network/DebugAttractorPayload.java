package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: the level's test black hole ({@code debug/DebugAttractor}), to draw, or none. */
public record DebugAttractorPayload(boolean on, double x, double y, double z, float edge) implements CustomPacketPayload {
    public static final DebugAttractorPayload NONE = new DebugAttractorPayload(false, 0, 0, 0, 0f);
    public static final Type<DebugAttractorPayload> TYPE = new Type<>(VoidReclaimer.id("debug_attractor"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DebugAttractorPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, DebugAttractorPayload::on,
            ByteBufCodecs.DOUBLE, DebugAttractorPayload::x,
            ByteBufCodecs.DOUBLE, DebugAttractorPayload::y,
            ByteBufCodecs.DOUBLE, DebugAttractorPayload::z,
            ByteBufCodecs.FLOAT, DebugAttractorPayload::edge,
            DebugAttractorPayload::new);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<DebugAttractorPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(DebugAttractorPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
