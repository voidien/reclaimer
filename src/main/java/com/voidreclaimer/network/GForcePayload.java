package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.flight.GForceMeter;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: the G-force a body its own client flies read, in g (G-force, step 2b), sent when it changes and once a second while it
 * is not 0. The server holds it to what the body's flight can do ({@link GForceMeter#heard}).
 */
public record GForcePayload(float g) implements CustomPacketPayload {
    public static final Type<GForcePayload> TYPE = new Type<>(VoidReclaimer.id("g_force"));
    public static final StreamCodec<ByteBuf, GForcePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, GForcePayload::g,
            GForcePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the server thread. */
    static void handle(GForcePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            GForceMeter.heard(player, payload.g());
        }
    }
}
