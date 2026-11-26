package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: the point {@code debug look} turns this client's camera at, or with {@code turn} false (a bare {@code debug look}) a
 * request to say what the crosshair is on without turning; ({@code debug/DebugLook}). Only the client knows where its camera is. */
public record DebugLookPayload(double x, double y, double z, boolean turn) implements CustomPacketPayload {
    public static final Type<DebugLookPayload> TYPE = new Type<>(VoidReclaimer.id("debug_look"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DebugLookPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, DebugLookPayload::x,
            ByteBufCodecs.DOUBLE, DebugLookPayload::y,
            ByteBufCodecs.DOUBLE, DebugLookPayload::z,
            ByteBufCodecs.BOOL, DebugLookPayload::turn,
            DebugLookPayload::new);

    /** Client-side receiver, installed by the client entrypoint, so this common class stays loadable on a dedicated server. */
    public static volatile Consumer<DebugLookPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(DebugLookPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
