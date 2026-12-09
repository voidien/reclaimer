package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client, every few seconds: the wrecks in range that still blink, each with the kind of signal it sends. */
public record RelicBeaconsPayload(List<com.voidreclaimer.relic.RelicBeacons.Beacon> beacons) implements CustomPacketPayload {
    private static final StreamCodec<RegistryFriendlyByteBuf, com.voidreclaimer.relic.RelicBeacons.Beacon> BEACON = StreamCodec.composite(
            BlockPos.STREAM_CODEC, com.voidreclaimer.relic.RelicBeacons.Beacon::at,
            net.minecraft.resources.ResourceLocation.STREAM_CODEC, com.voidreclaimer.relic.RelicBeacons.Beacon::signal,
            com.voidreclaimer.relic.RelicBeacons.Beacon::new);
    public static final Type<RelicBeaconsPayload> TYPE = new Type<>(VoidReclaimer.id("relic_beacons"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RelicBeaconsPayload> STREAM_CODEC =
            BEACON.apply(ByteBufCodecs.list()).map(RelicBeaconsPayload::new, RelicBeaconsPayload::beacons);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<RelicBeaconsPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(RelicBeaconsPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
