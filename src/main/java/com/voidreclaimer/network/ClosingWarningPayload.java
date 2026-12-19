package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the vessel this player is aboard will hit something hard enough to break blocks in {@code seconds}, closing at
 * {@code closing} blocks a second (crash damage PR 4, {@code ship/ClosingWarning}); sent every look while it holds, and once with
 * {@link #CLEAR} when it ends. The client sounds the alarm under three seconds ({@code client/hud/ClientClosing}).
 */
public record ClosingWarningPayload(float seconds, float closing) implements CustomPacketPayload {
    public static final Type<ClosingWarningPayload> TYPE = new Type<>(VoidReclaimer.id("closing_warning"));

    /** Nothing ahead any more. */
    public static final ClosingWarningPayload CLEAR = new ClosingWarningPayload(-1f, 0f);

    public static final StreamCodec<ByteBuf, ClosingWarningPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, ClosingWarningPayload::seconds,
            ByteBufCodecs.FLOAT, ClosingWarningPayload::closing,
            ClosingWarningPayload::new);

    /** Client-side receiver, installed by the client entrypoint; keeps this class free of client references. */
    public static volatile Consumer<ClosingWarningPayload> clientHandler = payload -> {};

    /** Whether this says something is ahead. */
    public boolean warns() {
        return seconds >= 0f;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ClosingWarningPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
