package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.replicator.NewDesigns;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: the Replicator screen showed these new designs' rows, so they lose their dot ({@link NewDesigns}). */
public record DesignsSeenPayload(List<ResourceLocation> recipes) implements CustomPacketPayload {
    public static final Type<DesignsSeenPayload> TYPE = new Type<>(VoidReclaimer.id("designs_seen"));
    public static final StreamCodec<ByteBuf, DesignsSeenPayload> STREAM_CODEC = ResourceLocation.STREAM_CODEC
            .apply(ByteBufCodecs.list(NewDesigns.MAX_SEEN)).map(DesignsSeenPayload::new, DesignsSeenPayload::recipes);

    public DesignsSeenPayload {
        recipes = List.copyOf(recipes);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(DesignsSeenPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            NewDesigns.seen(player, payload.recipes());
        }
    }
}
