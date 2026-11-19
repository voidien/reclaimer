package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.GravitySync;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the placed gravity sources whose fields come near the player, in their vessels' own blocks (i084,
 * {@link GravitySync}), sent when that set changes. The whole set each time: an empty list says none is near. With them, the places of
 * their vessels outside the chunks the player is sent ({@link GravitySync.Far}, Running page row {@code n1119f-grav-unseen-vessel}).
 */
public record GravityFieldsPayload(List<GravitySync.Sent> fields, List<GravitySync.Far> far) implements CustomPacketPayload {
    public static final Type<GravityFieldsPayload> TYPE = new Type<>(VoidReclaimer.id("gravity_fields"));
    public static final StreamCodec<ByteBuf, GravityFieldsPayload> STREAM_CODEC = StreamCodec.composite(
            GravitySync.Sent.STREAM_CODEC.apply(ByteBufCodecs.list()), GravityFieldsPayload::fields,
            GravitySync.Far.STREAM_CODEC.apply(ByteBufCodecs.list()), GravityFieldsPayload::far,
            GravityFieldsPayload::new);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<GravityFieldsPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(GravityFieldsPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
