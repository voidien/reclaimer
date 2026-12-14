package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.flight.DampenerPick;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the server's ruling on the body's dampener frame key ({@link DampenerPick}): {@code taken} with the frame it took (a
 * vessel, or none for deep space), or refused. The client takes the frame only from this, so it never flies a frame the server refused.
 */
public record DampenerFrameVerdictPayload(boolean taken, Optional<UUID> vessel) implements CustomPacketPayload {
    public static final Type<DampenerFrameVerdictPayload> TYPE = new Type<>(VoidReclaimer.id("dampener_frame_verdict"));
    public static final StreamCodec<ByteBuf, DampenerFrameVerdictPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, DampenerFrameVerdictPayload::taken,
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), DampenerFrameVerdictPayload::vessel,
            DampenerFrameVerdictPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the client's main thread. A refusal changes nothing: the frame stays as it was, and the readout says which it is. */
    static void handle(DampenerFrameVerdictPayload payload, IPayloadContext context) {
        if (payload.taken() && context.player() != null) {
            DampenerPick.taken(context.player(), payload.vessel().orElse(null));
        }
    }
}
