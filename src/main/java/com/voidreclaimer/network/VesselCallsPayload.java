package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.identity.VesselRegister;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: what every vessel whose transponder is on calls itself, by Sable's id for it ({@code ship/identity}). Whole each time: on
 * joining and when one changes. A vessel left out has no name, or its transponder off, and a contacts list calls it "Vessel".
 */
public record VesselCallsPayload(Map<UUID, String> names) implements CustomPacketPayload {
    public static final Type<VesselCallsPayload> TYPE = new Type<>(VoidReclaimer.id("vessel_calls"));
    public static final StreamCodec<ByteBuf, VesselCallsPayload> STREAM_CODEC = ByteBufCodecs.<ByteBuf, UUID, String, Map<UUID, String>>map(HashMap::new,
            UUIDUtil.STREAM_CODEC, ByteBufCodecs.stringUtf8(4 * VesselRegister.NAME_LENGTH)).map(VesselCallsPayload::new, VesselCallsPayload::names);

    /** Client-side receiver, installed by the client entrypoint; keeps this class free of client references. */
    public static volatile Consumer<VesselCallsPayload> clientHandler = payload -> {};

    public VesselCallsPayload {
        names = Map.copyOf(names);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(VesselCallsPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
