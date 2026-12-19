package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the vessel this player is aboard crashed, with a hit of {@code g} (crash damage PR 2, {@code ship/CrashShake}). The
 * client shakes its camera by it, as its own settings say ({@code client/camera/CrashShake}).
 */
public record CrashShakePayload(float g) implements CustomPacketPayload {
    public static final Type<CrashShakePayload> TYPE = new Type<>(VoidReclaimer.id("crash_shake"));

    public static final StreamCodec<ByteBuf, CrashShakePayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.FLOAT, CrashShakePayload::g, CrashShakePayload::new);

    /** Client-side receiver, installed by the client entrypoint; keeps this class free of client references. */
    public static volatile Consumer<CrashShakePayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(CrashShakePayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
