package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the player's next objectives for the Codex Journal's panel, worked out on the server (it alone knows the Dyson Sphere,
 * the sectors and the archive), sent when they change ({@code replicator/ObjectivesSync}).
 */
public record ObjectivesPayload(List<Entry> objectives) implements CustomPacketPayload {
    public static final Type<ObjectivesPayload> TYPE = new Type<>(VoidReclaimer.id("objectives"));

    /** One objective: the milestone's title and hint, how far toward it from 0 to 1, and the line with its numbers. */
    public record Entry(Component title, Component hint, float share, Component line) {
        static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                ComponentSerialization.TRUSTED_STREAM_CODEC, Entry::title,
                ComponentSerialization.TRUSTED_STREAM_CODEC, Entry::hint,
                ByteBufCodecs.FLOAT, Entry::share,
                ComponentSerialization.TRUSTED_STREAM_CODEC, Entry::line,
                Entry::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, ObjectivesPayload> STREAM_CODEC =
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list()).map(ObjectivesPayload::new, ObjectivesPayload::objectives);

    /** Set by the client: where the objectives go. */
    public static volatile Consumer<ObjectivesPayload> clientHandler = payload -> {};

    public ObjectivesPayload {
        objectives = List.copyOf(objectives);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ObjectivesPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
