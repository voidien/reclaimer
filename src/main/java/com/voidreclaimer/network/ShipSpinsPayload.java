package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.SpinSync;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the spin of every vessel near the player turning fast enough to send, with the point it turns on in its own blocks
 * (i084, gravity sync PR 3, {@link SpinSync}), sent when one changes. The whole set each time: a vessel not in it is still.
 */
public record ShipSpinsPayload(List<SpinSync.Spin> spins) implements CustomPacketPayload {
    public static final Type<ShipSpinsPayload> TYPE = new Type<>(VoidReclaimer.id("ship_spins"));
    public static final StreamCodec<ByteBuf, ShipSpinsPayload> STREAM_CODEC =
            SpinSync.Spin.STREAM_CODEC.apply(ByteBufCodecs.list()).map(ShipSpinsPayload::new, ShipSpinsPayload::spins);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<ShipSpinsPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ShipSpinsPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
