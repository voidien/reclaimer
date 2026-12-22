package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: engage this player's thrusters now, as Space would. Sent on a body's first arrival over Ruined Earth
 * ({@code earth/EngageHint}, row n1220d-earth-first-fall), after the dimension change has synced the body, so the client reads the
 * body that arrived, and to one that logs in off the ground there (row n1221j-earth-rejoin-thrusters). The client keeps its own flight input, so only it can engage them.
 */
public record EngageThrustersPayload() implements CustomPacketPayload {
    public static final EngageThrustersPayload INSTANCE = new EngageThrustersPayload();
    public static final Type<EngageThrustersPayload> TYPE = new Type<>(VoidReclaimer.id("engage_thrusters"));
    public static final StreamCodec<ByteBuf, EngageThrustersPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    /** Client-side receiver, installed by the client entrypoint, so the dedicated server never loads a client class. */
    public static volatile Runnable clientHandler = () -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(EngageThrustersPayload payload, IPayloadContext context) {
        clientHandler.run();
    }
}
