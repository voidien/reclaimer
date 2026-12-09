package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: what a body's Swarm Uplink reads ({@code dyson/SwarmUplink}, the Dyson plan's {@code swarm-hud-module}): the live
 * satellites, the Dyson tier and the next solar flare. Sent to a wearer when it changes, and none once the module comes out or the power
 * fails; a body that never wore one is sent nothing.
 */
public record SwarmStatusPayload(Optional<Status> status) implements CustomPacketPayload {
    public static final SwarmStatusPayload NONE = new SwarmStatusPayload(Optional.empty());
    public static final Type<SwarmStatusPayload> TYPE = new Type<>(VoidReclaimer.id("swarm_status"));

    /**
     * One reading.
     *
     * @param live      the live satellites ({@code DysonSphereData.satellites})
     * @param tier      the Dyson tier, never below the tier reached
     * @param flareIn   seconds until a flare the swarm watches for starts, while its warning runs; 0 when none is coming
     * @param flareLeft seconds a flare that has started has left; 0 when none is here
     */
    public record Status(long live, int tier, int flareIn, int flareLeft) {}

    private static final StreamCodec<ByteBuf, Status> STATUS = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, Status::live,
            ByteBufCodecs.VAR_INT, Status::tier,
            ByteBufCodecs.VAR_INT, Status::flareIn,
            ByteBufCodecs.VAR_INT, Status::flareLeft,
            Status::new);
    public static final StreamCodec<ByteBuf, SwarmStatusPayload> STREAM_CODEC =
            ByteBufCodecs.optional(STATUS).map(SwarmStatusPayload::new, SwarmStatusPayload::status);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<SwarmStatusPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(SwarmStatusPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
