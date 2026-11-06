package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: show a hint's card, or take it down because the player did what it teaches (docs/design/ui.md, "Hints"). A card
 * whose time is up goes on its own: the client times it, longer for a player who set a longer Notification Time.
 *
 * @param id   the hint, in the synced {@code void_reclaimer:hint} registry
 * @param show true to show it, false to take it down if it is the card on show
 */
public record HintPayload(ResourceLocation id, boolean show) implements CustomPacketPayload {
    public static final Type<HintPayload> TYPE = new Type<>(VoidReclaimer.id("hint"));

    public static final StreamCodec<ByteBuf, HintPayload> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, HintPayload::id,
            ByteBufCodecs.BOOL, HintPayload::show,
            HintPayload::new);

    /** Client-side receiver, installed by the client entrypoint, so the dedicated server never loads a client class. */
    public static volatile Consumer<HintPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(HintPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
