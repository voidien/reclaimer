package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.OreProspector;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client, once a second to a body with an Ore Prospector: the nearest block of each ore in reach. */
public record OreProspectorPayload(List<OreProspector.Mark> marks) implements CustomPacketPayload {
    public static final Type<OreProspectorPayload> TYPE = new Type<>(VoidReclaimer.id("ore_prospector"));
    private static final StreamCodec<RegistryFriendlyByteBuf, OreProspector.Mark> MARK = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OreProspector.Mark::at,
            ByteBufCodecs.registry(Registries.BLOCK), OreProspector.Mark::block,
            OreProspector.Mark::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, OreProspectorPayload> STREAM_CODEC = MARK.apply(ByteBufCodecs.list()).map(OreProspectorPayload::new, OreProspectorPayload::marks);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<OreProspectorPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(OreProspectorPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
