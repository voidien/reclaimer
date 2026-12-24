package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.identity.VesselRegister;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the log of the vessel the block at {@code pos} stands for ({@code ship/identity}), as it is now, for the screen it opens:
 * its number and name, the world's day it was built on, and what it has flown.
 */
public record VesselLogPayload(BlockPos pos, String name, boolean transponder, Log log) implements CustomPacketPayload {
    /** The part of a log nobody writes by hand. */
    public record Log(int number, long builtDay, double distance, int jumps, int crashes) {
        static final StreamCodec<ByteBuf, Log> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Log::number, ByteBufCodecs.VAR_LONG, Log::builtDay,
                ByteBufCodecs.DOUBLE, Log::distance, ByteBufCodecs.VAR_INT, Log::jumps, ByteBufCodecs.VAR_INT, Log::crashes, Log::new);
    }

    public static final Type<VesselLogPayload> TYPE = new Type<>(VoidReclaimer.id("vessel_log"));
    public static final StreamCodec<ByteBuf, VesselLogPayload> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, VesselLogPayload::pos,
            ByteBufCodecs.stringUtf8(4 * VesselRegister.NAME_LENGTH), VesselLogPayload::name, ByteBufCodecs.BOOL, VesselLogPayload::transponder,
            Log.STREAM_CODEC, VesselLogPayload::log, VesselLogPayload::new);

    /** Client-side receiver, installed by the client entrypoint; keeps this class free of client references. */
    public static volatile Consumer<VesselLogPayload> clientHandler = payload -> {};

    public static VesselLogPayload of(BlockPos pos, VesselRegister.Entry entry) {
        return new VesselLogPayload(pos, entry.name(), !entry.quiet(),
                new Log(entry.number(), entry.builtDay(), entry.distance(), entry.jumps(), entry.crashes()));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(VesselLogPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
