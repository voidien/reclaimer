package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dyson.SwarmMapping;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client, every five seconds to a body with a Signal Mapper (swarm-mapping-marks): what the swarm's mapping satellites see round
 * it, wrecks and black holes ({@link SwarmMapping}); empty while no satellite maps.
 */
public record SwarmMarksPayload(List<SwarmMapping.Mark> marks) implements CustomPacketPayload {
    public static final Type<SwarmMarksPayload> TYPE = new Type<>(VoidReclaimer.id("swarm_marks"));
    public static final StreamCodec<ByteBuf, SwarmMarksPayload> STREAM_CODEC = StreamCodec.composite(
            SwarmMapping.Mark.STREAM_CODEC.apply(ByteBufCodecs.list(SwarmMapping.MOST_WRECKS + SwarmMapping.MOST_HOLES)), SwarmMarksPayload::marks,
            SwarmMarksPayload::new);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<SwarmMarksPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(SwarmMarksPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
