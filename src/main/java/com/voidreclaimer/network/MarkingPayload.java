package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.Marking;
import com.voidreclaimer.hull.MarkingChoice;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server, from the marking wheel: the {@link Marking}, by its id, that the player's next one goes on as. An id of none changes nothing. */
public record MarkingPayload(ResourceLocation marking) implements CustomPacketPayload {
    public static final Type<MarkingPayload> TYPE = new Type<>(VoidReclaimer.id("marking"));
    public static final StreamCodec<FriendlyByteBuf, MarkingPayload> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, MarkingPayload::marking, MarkingPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the server thread. */
    static void handle(MarkingPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            take(player, payload);
        }
    }

    /** Keeps {@code player}'s choice. Public for tests. */
    public static void take(ServerPlayer player, MarkingPayload payload) {
        Marking marking = Marking.of(player.registryAccess(), payload.marking());
        if (marking != null) {
            MarkingChoice.set(player, marking);
        }
    }
}
