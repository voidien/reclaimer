package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.relic.WreckWords;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: the player has woken a wreck, and this is the text its one line comes from ({@link WreckWords}). */
public record WreckWordsPayload(WreckWords words) implements CustomPacketPayload {
    public static final Type<WreckWordsPayload> TYPE = new Type<>(VoidReclaimer.id("wreck_words"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WreckWordsPayload> STREAM_CODEC = StreamCodec.composite(
            ComponentSerialization.TRUSTED_STREAM_CODEC, payload -> payload.words().title(),
            ComponentSerialization.TRUSTED_STREAM_CODEC, payload -> payload.words().text(),
            ByteBufCodecs.BOOL, payload -> payload.words().signal(),
            (title, text, signal) -> new WreckWordsPayload(new WreckWords(title, text, signal)));

    /** Client-side receiver, installed by the client entrypoint, so this common class stays loadable on a dedicated server. */
    public static volatile Consumer<WreckWordsPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(WreckWordsPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
