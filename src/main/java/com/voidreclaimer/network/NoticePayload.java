package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: a notice for the player, shown as a toast on the kit's card ({@code client/screen/NoticeToast}) and not in chat:
 * something of theirs needs them, such as a Station Anchor's reserve running low (the owner's answer of 2026-11-12).
 *
 * @param title   whose notice it is: the name of the station or the block
 * @param body    what happened and what to do about it
 * @param warning whether it warns (an amber title) rather than tells
 */
public record NoticePayload(Component title, Component body, boolean warning) implements CustomPacketPayload {
    public static final Type<NoticePayload> TYPE = new Type<>(VoidReclaimer.id("notice"));

    public static final StreamCodec<RegistryFriendlyByteBuf, NoticePayload> STREAM_CODEC = StreamCodec.composite(
            ComponentSerialization.TRUSTED_STREAM_CODEC, NoticePayload::title,
            ComponentSerialization.TRUSTED_STREAM_CODEC, NoticePayload::body,
            ByteBufCodecs.BOOL, NoticePayload::warning,
            NoticePayload::new);

    /** Client-side receiver, installed by the client entrypoint, so this common class stays loadable on a dedicated server. */
    public static volatile Consumer<NoticePayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(NoticePayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
